package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.AudioDownloadsManager
import com.example.data.audio.AudioDownloadsUiState
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.adhan.AdhanAudioSource
import com.example.domain.adhan.AdhanSoundPreferences
import com.example.domain.adhan.AdhanSoundResolver
import com.example.domain.adhan.BuiltInMuezzin
import com.example.domain.audio.AudioDownloadCategory
import com.example.domain.audio.AudioItemDownloadState
import com.example.domain.audio.AudioManifestFileEntry
import com.example.domain.audio.AudioManifestParser
import com.example.domain.audio.AudioNetworkType
import com.example.domain.audio.AudioSha256
import com.example.domain.audio.AudioSizeFormatter
import com.example.domain.audio.DownloadableAudioItem
import com.example.domain.prayer.PrayerType
import com.example.ui.screens.AudioDownloadsScreen
import com.example.ui.theme.hoda.HodaTheme
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioDownloadsAndManifestTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "audio_dl_test_${System.nanoTime()}").apply { mkdirs() }
        context.getSharedPreferences("hoda_audio_downloads_registry", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun buildTestPreferencesRepo(): UserPreferencesRepository {
        val dsFile = File(tempDir, "prefs_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { dsFile },
        )
        return UserPreferencesRepository(dataStore)
    }

    @Test
    fun rootAndAssetAudioManifestsMatchAndVerifyMovedMediaFiles() {
        val rootManifestFile = File("../audio_manifest.json").takeIf { it.exists() }
            ?: File("audio_manifest.json")
        val assetJson = context.assets.open("audio_manifest.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val manifest = AudioManifestParser.parse(assetJson)
        assertNotNull("assets/audio_manifest.json must parse cleanly", manifest)
        manifest!!
        assertEquals(1, manifest.version)
        assertEquals(4, manifest.adhan.size)
        assertEquals(2, manifest.ruqyah.size)

        if (rootManifestFile.exists()) {
            assertEquals(rootManifestFile.readText(Charsets.UTF_8).trim(), assetJson.trim())
            val repoRoot = rootManifestFile.parentFile ?: File(".")
            manifest.adhan.forEach { entry ->
                listOf(entry.normal, entry.fajr).forEach { fileEntry ->
                    val rel = fileEntry.url.substringAfter("/main/")
                    val mediaFile = File(repoRoot, rel)
                    assertTrue("Missing media file: $rel", mediaFile.exists())
                    assertEquals("Size mismatch for $rel", fileEntry.size, mediaFile.length())
                    assertTrue(
                        "SHA-256 mismatch for $rel",
                        AudioSha256.verify(mediaFile, fileEntry.size, fileEntry.sha256),
                    )
                }
            }
            manifest.ruqyah.forEach { entry ->
                val rel = entry.file.url.substringAfter("/main/")
                val mediaFile = File(repoRoot, rel)
                assertTrue("Missing media file: $rel", mediaFile.exists())
                assertEquals("Size mismatch for $rel", entry.file.size, mediaFile.length())
                assertTrue(
                    "SHA-256 mismatch for $rel",
                    AudioSha256.verify(mediaFile, entry.file.size, entry.file.sha256),
                )
            }
        }

        // Verify removed files are NOT in assets/ruqyah/
        val ruqyahAssets = context.assets.list("ruqyah")?.toSet().orEmpty()
        assertTrue("ruqyah_afasy.m4a must remain bundled", "ruqyah_afasy.m4a" in ruqyahAssets)
        assertFalse("ruqyah_ghamdi.m4a must be removed", "ruqyah_ghamdi.m4a" in ruqyahAssets)
        assertFalse("ruqyah_qatami.m4a must be removed", "ruqyah_qatami.m4a" in ruqyahAssets)
    }

    @Test
    fun loadManifestFallsBackToAssetsWhenNetworkUnavailable() = runBlocking {
        val manager = AudioDownloadsManager(
            context = context,
            manifestFetcher = { null },
            baseFilesDir = tempDir,
        )
        manager.loadManifest()
        val state = manager.uiState.value
        val manifest = requireNotNull(state.manifest)
        assertTrue(state.isUsingOfflineManifest)
        assertEquals(4, manifest.adhan.size)
        assertEquals(2, manifest.ruqyah.size)
        assertTrue(state.wifiOnlyEnabled)
    }

    @Test
    fun downloadVerifiesPartFileRetriesOnceAndRejectsCorruptData() = runBlocking {
        val validBytes = "authentic-audio-bytes-1234567890".toByteArray()
        val validSha = sha256(validBytes)
        val item = DownloadableAudioItem(
            key = AudioDownloadsManager.adhanNormalKey("test_muezzin"),
            category = AudioDownloadCategory.ADHAN_NORMAL,
            itemId = "test_muezzin",
            authorAr = "مؤذن تجريبي",
            variantLabelAr = "العادي",
            fileEntry = AudioManifestFileEntry(
                url = "https://raw.githubusercontent.com/abdullahspirado/SpiRaDo/main/media/adhan/adhan_test.mp3",
                size = validBytes.size.toLong(),
                sha256 = validSha,
            ),
        )

        var attempts = 0
        val managerRetrySuccess = AudioDownloadsManager(
            context = context,
            fileDownloader = { _, partFile, _, onProgress ->
                attempts++
                onProgress(50)
                if (attempts == 1) {
                    // Corrupt first attempt -> must retry once
                    partFile.writeBytes("corrupt".toByteArray())
                } else {
                    partFile.writeBytes(validBytes)
                }
                onProgress(100)
                true
            },
            networkStatusProvider = { AudioNetworkType.WIFI },
            baseFilesDir = tempDir,
        )
        assertTrue(managerRetrySuccess.downloadItemBlocking(item))
        assertEquals(2, attempts)
        val targetFile = File(managerRetrySuccess.adhanDir, "adhan_test.mp3")
        assertTrue(targetFile.exists())
        assertFalse(File(managerRetrySuccess.adhanDir, "adhan_test.mp3.part").exists())
        assertTrue(
            managerRetrySuccess.uiState.value.itemStates[item.key] is AudioItemDownloadState.Downloaded,
        )

        // Both attempts fail SHA -> deletes partial file and enters Failed state
        val tempDir2 = File(tempDir, "fail_case").apply { mkdirs() }
        var failAttempts = 0
        val managerFail = AudioDownloadsManager(
            context = context,
            fileDownloader = { _, partFile, _, _ ->
                failAttempts++
                partFile.writeBytes("bad-bytes-same-length-1234567890".toByteArray())
                true
            },
            networkStatusProvider = { AudioNetworkType.WIFI },
            baseFilesDir = tempDir2,
        )
        assertFalse(managerFail.downloadItemBlocking(item))
        assertEquals(2, failAttempts)
        assertFalse(File(managerFail.adhanDir, "adhan_test.mp3").exists())
        assertFalse(File(managerFail.adhanDir, "adhan_test.mp3.part").exists())
        val failedState = managerFail.uiState.value.itemStates[item.key]
        assertTrue(failedState is AudioItemDownloadState.Failed)
        assertEquals(
            "فشل التحميل، حاول تاني",
            (failedState as AudioItemDownloadState.Failed).messageAr,
        )
    }

    @Test
    fun deletingSelectedDownloadedMuezzinRevertsToMakkahWithArabicFeedback() = runBlocking {
        val prefsRepo = buildTestPreferencesRepo()
        val audioBytes = "verified-adhan-stream-data-abcdef".toByteArray()
        val audioSha = sha256(audioBytes)
        val item = DownloadableAudioItem(
            key = AudioDownloadsManager.adhanNormalKey("alafasy"),
            category = AudioDownloadCategory.ADHAN_NORMAL,
            itemId = "alafasy",
            authorAr = "مشاري العفاسي",
            variantLabelAr = "العادي",
            fileEntry = AudioManifestFileEntry(
                url = "https://raw.githubusercontent.com/abdullahspirado/SpiRaDo/main/media/adhan/adhan_alafasy.mp3",
                size = audioBytes.size.toLong(),
                sha256 = audioSha,
            ),
        )
        val manager = AudioDownloadsManager(
            context = context,
            preferencesRepository = prefsRepo,
            fileDownloader = { _, partFile, _, _ ->
                partFile.writeBytes(audioBytes)
                true
            },
            networkStatusProvider = { AudioNetworkType.WIFI },
            baseFilesDir = tempDir,
        )

        assertTrue(manager.downloadItemBlocking(item))
        prefsRepo.setGlobalAdhanSound("alafasy")
        prefsRepo.setPrayerAdhanSound(PrayerType.DHUHR, "alafasy")
        assertEquals("alafasy", prefsRepo.preferencesFlow.first().adhanSoundPreferences.normalizedGlobalSoundId)

        val resolved = AdhanSoundResolver.resolveForPrayer(
            prayerType = PrayerType.DHUHR,
            preferences = prefsRepo.preferencesFlow.first().adhanSoundPreferences,
            customFilesDir = File(tempDir, "custom"),
            downloadedAdhanDir = manager.adhanDir,
        )
        assertTrue(resolved is AdhanAudioSource.DownloadedFile)

        // Tampered file on disk MUST NEVER play -> falls back to Makkah!
        val diskFile = File(manager.adhanDir, "adhan_alafasy.mp3")
        val originalBytes = diskFile.readBytes()
        diskFile.writeBytes("TAMPERED".toByteArray())
        val tamperedResolved = AdhanSoundResolver.resolveForPrayer(
            prayerType = PrayerType.DHUHR,
            preferences = prefsRepo.preferencesFlow.first().adhanSoundPreferences,
            customFilesDir = File(tempDir, "custom"),
            downloadedAdhanDir = manager.adhanDir,
        )
        assertTrue(tamperedResolved is AdhanAudioSource.BuiltInRaw)
        assertEquals(BuiltInMuezzin.MAKKAH.id, tamperedResolved.soundId)
        diskFile.writeBytes(originalBytes)

        // Delete item -> reverts automatically to Makkah with Arabic feedback
        val feedback = manager.deleteItem(item)
        assertNotNull(feedback)
        assertTrue(feedback!!.contains("الحرم المكي"))
        val afterDelete = prefsRepo.preferencesFlow.first().adhanSoundPreferences
        assertEquals(BuiltInMuezzin.MAKKAH.id, afterDelete.normalizedGlobalSoundId)
        assertEquals(BuiltInMuezzin.MAKKAH.id, afterDelete.effectiveSoundIdFor(PrayerType.DHUHR))
    }

    @Test
    fun wifiOnlyBlocksCellularUntilUserConfirms() = runBlocking {
        val manager = AudioDownloadsManager(
            context = context,
            networkStatusProvider = { AudioNetworkType.CELLULAR },
            baseFilesDir = tempDir,
        )
        val item = DownloadableAudioItem(
            key = AudioDownloadsManager.ruqyahKey("ghamdi"),
            category = AudioDownloadCategory.RUQYAH,
            itemId = "ghamdi",
            authorAr = "سعد الغامدي",
            variantLabelAr = "الرقية الكاملة",
            fileEntry = AudioManifestFileEntry(
                url = "https://raw.githubusercontent.com/abdullahspirado/SpiRaDo/main/media/ruqyah/ruqyah_ghamdi.m4a",
                size = 1024L,
                sha256 = "b".repeat(64),
            ),
        )
        assertTrue(manager.uiState.value.wifiOnlyEnabled)
        manager.requestDownload(item)
        assertEquals(item, manager.uiState.value.pendingMobileDataConfirm)
        manager.dismissMobileDataConfirm()
        assertNull(manager.uiState.value.pendingMobileDataConfirm)
    }

    @Test
    fun audioDownloadsScreenShowsAllFourArabicStatesAndContainsZeroLatinText() {
        val manifestJson = context.assets.open("audio_manifest.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val manifest = AudioManifestParser.parse(manifestJson)!!
        val uiState = AudioDownloadsUiState(
            manifest = manifest,
            totalDownloadedBytes = 1_929_297L,
            wifiOnlyEnabled = true,
            itemStates = mapOf(
                AudioDownloadsManager.adhanNormalKey("alafasy") to AudioItemDownloadState.Downloaded(1_929_297L),
                AudioDownloadsManager.adhanFajrKey("alafasy") to AudioItemDownloadState.Downloading(45),
                AudioDownloadsManager.adhanNormalKey("dosari") to AudioItemDownloadState.Failed(),
                AudioDownloadsManager.adhanFajrKey("dosari") to AudioItemDownloadState.NotDownloaded,
            ),
        )

        var deleteConfirmed = false
        composeTestRule.setContent {
            HodaTheme {
                AudioDownloadsScreen(
                    uiState = uiState,
                    feedbackMessage = null,
                    onBack = {},
                    onRefreshManifest = {},
                    onToggleWifiOnly = {},
                    onRequestDownload = {},
                    onConfirmMobileDataDownload = {},
                    onDismissMobileDataConfirm = {},
                    onDeleteItem = { deleteConfirmed = true },
                    onClearFeedback = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_downloads_total_size_text")
            .assertTextContains(AudioSizeFormatter.formatArabicBytes(1_929_297L), substring = true)

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("audio_adhan_card_alafasy"))
        composeTestRule.onNodeWithTag("audio_item_status_adhan_alafasy_normal")
            .performScrollTo().assertTextContains("محمّل")
        composeTestRule.onNodeWithTag("audio_item_status_adhan_alafasy_fajr")
            .performScrollTo().assertTextContains("جاري التحميل ٤٥٪")

        // Delete button shows Arabic confirmation dialog
        composeTestRule.onNodeWithTag("audio_delete_button_adhan_alafasy_normal")
            .performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_downloads_delete_confirm_button").performClick()
        assertTrue(deleteConfirmed)

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("audio_adhan_card_dosari"))
        composeTestRule.onNodeWithTag("audio_item_status_adhan_dosari_normal")
            .performScrollTo().assertTextContains("فشل التحميل، حاول تاني")
        composeTestRule.onNodeWithTag("audio_download_button_adhan_dosari_fajr")
            .performScrollTo().assertIsDisplayed()

        // Ensure zero English characters in all new audio_downloads_* string resources
        val latin = Regex("[A-Za-z]")
        val ids = listOf(
            R.string.audio_downloads_title,
            R.string.audio_downloads_more_subtitle,
            R.string.audio_downloads_total_size_fmt,
            R.string.audio_downloads_network_note,
            R.string.audio_downloads_wifi_only_label,
            R.string.audio_downloads_section_adhan,
            R.string.audio_downloads_section_ruqyah,
            R.string.audio_downloads_variant_normal,
            R.string.audio_downloads_variant_fajr,
            R.string.audio_downloads_action_download,
            R.string.audio_downloads_status_downloaded,
            R.string.audio_downloads_delete_button,
            R.string.audio_downloads_cancel_button,
            R.string.audio_downloads_continue_button,
            R.string.audio_downloads_mobile_data_title,
            R.string.audio_downloads_delete_title,
        )
        ids.forEach { resId ->
            val value = if (resId == R.string.audio_downloads_total_size_fmt) {
                context.getString(resId, "١٫٠ م.ب")
            } else {
                context.getString(resId)
            }
            assertFalse("Unexpected Latin letters in: $value", latin.containsMatchIn(value))
        }
    }
}
