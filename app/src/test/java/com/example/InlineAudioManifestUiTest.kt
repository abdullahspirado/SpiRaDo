package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.audio.AudioDownloadsManager
import com.example.data.audio.AudioDownloadsUiState
import com.example.domain.adhan.AdhanSoundPreferences
import com.example.domain.audio.AudioDownloadCategory
import com.example.domain.audio.AudioItemDownloadState
import com.example.domain.audio.AudioManifest
import com.example.domain.audio.AudioManifestAdhanEntry
import com.example.domain.audio.AudioManifestFileEntry
import com.example.domain.audio.AudioManifestRuqyahEntry
import com.example.domain.audio.AudioNetworkType
import com.example.domain.audio.AudioSha256
import com.example.domain.audio.DownloadableAudioItem
import com.example.domain.model.AppThemeMode
import com.example.domain.ruqyah.RuqyahAudioTrack
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReciter
import com.example.ui.components.AdhanSoundSectionCard
import com.example.ui.screens.RuqyahScreen
import com.example.ui.theme.NoorTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class InlineAudioManifestUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun dummySha(ch: Char): String = ch.toString().repeat(64)

    private fun sampleManifest(): AudioManifest = AudioManifest(
        version = 1,
        adhan = listOf(
            AudioManifestAdhanEntry(
                id = "alafasy",
                author = "مشاري العفاسي",
                normal = AudioManifestFileEntry("https://example.com/adhan_alafasy.mp3", 1_900_000L, dummySha('a')),
                fajr = AudioManifestFileEntry("https://example.com/adhan_alafasy_fajr.mp3", 1_500_000L, dummySha('b')),
            ),
            AudioManifestAdhanEntry(
                id = "dosari",
                author = "ياسر الدوسري",
                normal = AudioManifestFileEntry("https://example.com/adhan_dosari.mp3", 1_400_000L, dummySha('c')),
                fajr = AudioManifestFileEntry("https://example.com/adhan_dosari_fajr.mp3", 780_000L, dummySha('d')),
            ),
            AudioManifestAdhanEntry(
                id = "madinah",
                author = "المسجد النبوي",
                normal = AudioManifestFileEntry("https://example.com/adhan_madinah.mp3", 470_000L, dummySha('e')),
                fajr = AudioManifestFileEntry("https://example.com/adhan_madinah_fajr.mp3", 550_000L, dummySha('f')),
            ),
            AudioManifestAdhanEntry(
                id = "qatami",
                author = "ناصر القطامي",
                normal = AudioManifestFileEntry("https://example.com/adhan_qatami.mp3", 2_100_000L, dummySha('1')),
                fajr = AudioManifestFileEntry("https://example.com/adhan_qatami_fajr.mp3", 2_100_000L, dummySha('2')),
            ),
        ),
        ruqyah = listOf(
            AudioManifestRuqyahEntry(
                id = "ghamdi",
                author = "سعد الغامدي",
                file = AudioManifestFileEntry("https://example.com/ruqyah_ghamdi.m4a", 11_600_000L, dummySha('3')),
            ),
            AudioManifestRuqyahEntry(
                id = "qatami",
                author = "ناصر القطامي",
                file = AudioManifestFileEntry("https://example.com/ruqyah_qatami.m4a", 14_300_000L, dummySha('4')),
            ),
        ),
    )

    @Test
    fun adhanSection_showsAllManifestMuezzinsWithAllStatesAndOfflineNotice() {
        val manifest = sampleManifest()
        val downloadsState = AudioDownloadsUiState(
            manifest = manifest,
            isUsingOfflineManifest = true,
            itemStates = mapOf(
                AudioDownloadsManager.adhanNormalKey("alafasy") to AudioItemDownloadState.Downloaded(1_900_000L),
                AudioDownloadsManager.adhanFajrKey("alafasy") to AudioItemDownloadState.Downloaded(1_500_000L),
                AudioDownloadsManager.adhanNormalKey("dosari") to AudioItemDownloadState.NotDownloaded,
                AudioDownloadsManager.adhanFajrKey("dosari") to AudioItemDownloadState.NotDownloaded,
                AudioDownloadsManager.adhanNormalKey("madinah") to AudioItemDownloadState.Downloading(45),
                AudioDownloadsManager.adhanFajrKey("madinah") to AudioItemDownloadState.Downloading(45),
                AudioDownloadsManager.adhanNormalKey("qatami") to AudioItemDownloadState.Failed("فشل التحميل، حاول تاني"),
                AudioDownloadsManager.adhanFajrKey("qatami") to AudioItemDownloadState.NotDownloaded,
            ),
        )

        var downloadAllClicked = false
        var lastDownloadedItems: List<DownloadableAudioItem> = emptyList()
        var selectedGlobalId: String? = null
        var previewedId: String? = null

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdhanSoundSectionCard(
                        adhanPreferences = AdhanSoundPreferences(),
                        previewState = AdhanPreviewState.Idle,
                        recordingState = AdhanVoiceRecordingState.Idle,
                        feedbackMessage = null,
                        onSetGlobalSound = { selectedGlobalId = it },
                        onSetPrayerSound = { _, _ -> },
                        onTogglePreview = { id, _ -> previewedId = id },
                        onStopPreview = {},
                        onStartVoiceRecording = {},
                        onStopVoiceRecording = {},
                        onDiscardVoiceRecording = {},
                        onToggleDraftRecordingPreview = {},
                        onSaveRecordedAdhan = { _, _ -> },
                        onImportCustomFile = { _, _, _ -> },
                        onDeleteCustomRecording = {},
                        onReportMessage = {},
                        onClearFeedback = {},
                        showReadinessSection = false,
                        audioDownloadsState = downloadsState,
                        onDownloadAdhanItems = { lastDownloadedItems = it },
                        onDownloadAllAdhan = { downloadAllClicked = true },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Offline manifest notice banner and download-all button are displayed
        composeTestRule.onNodeWithTag("adhan_offline_manifest_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhan_download_all_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(downloadAllClicked)

        // Built-in Makkah row remains present with check mark & listen button
        composeTestRule.onNodeWithTag("adhan_muezzin_row_makkah").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhan_preview_button_makkah").performScrollTo().assertIsDisplayed()

        // Downloaded alafasy: check mark + selectable + "استماع" preview button
        composeTestRule.onNodeWithTag("adhan_muezzin_check_alafasy", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhan_muezzin_row_alafasy").performScrollTo().performClick()
        assertEquals("alafasy", selectedGlobalId)
        composeTestRule.onNodeWithTag("adhan_preview_button_alafasy").performScrollTo().performClick()
        assertEquals("alafasy", previewedId)

        // Not downloaded dosari: "تنزيل" button triggers both normal and fajr items
        composeTestRule.onNodeWithTag("adhan_download_button_dosari").performScrollTo().performClick()
        assertEquals(2, lastDownloadedItems.size)
        assertTrue(lastDownloadedItems.any { it.category == AudioDownloadCategory.ADHAN_NORMAL && it.itemId == "dosari" })
        assertTrue(lastDownloadedItems.any { it.category == AudioDownloadCategory.ADHAN_FAJR && it.itemId == "dosari" })

        // Downloading madinah: shows Arabic percentage 45٪
        composeTestRule.onNodeWithTag("adhan_progress_madinah", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNode(
            hasText("٤٥٪", substring = true) and hasAnyAncestor(hasTestTag("adhan_progress_madinah")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        // Failed qatami: shows Arabic error and "إعادة المحاولة" button
        composeTestRule.onNodeWithTag("adhan_error_qatami", useUnmergedTree = true)
            .performScrollTo()
            .assertTextContains("فشل التحميل", substring = true)
        composeTestRule.onNodeWithTag("adhan_retry_button_qatami").performScrollTo().performClick()
        assertEquals(2, lastDownloadedItems.size)
    }

    @Test
    fun ruqyahScreen_showsBundledAndAllManifestRecitersWithInlineControls() {
        val manifest = sampleManifest()
        val catalog = RuqyahCatalogState(
            isLoading = false,
            reciters = listOf(
                RuqyahReciter(
                    id = "afasy",
                    nameAr = "مشاري العفاسي",
                    tracks = listOf(
                        RuqyahAudioTrack(
                            id = "afasy_full",
                            titleAr = "الرقية الشرعية الكاملة — مشاري العفاسي",
                            fileName = "ruqyah_afasy.m4a",
                            reciterId = "afasy",
                            reciterNameAr = "مشاري العفاسي",
                        ),
                    ),
                ),
            ),
        )
        val downloadsState = AudioDownloadsUiState(
            manifest = manifest,
            isUsingOfflineManifest = true,
            itemStates = mapOf(
                AudioDownloadsManager.ruqyahKey("ghamdi") to AudioItemDownloadState.Downloading(60),
                AudioDownloadsManager.ruqyahKey("qatami") to AudioItemDownloadState.Failed("لا يوجد اتصال بالإنترنت، حاول تاني"),
            ),
        )

        var downloadAllClicked = false
        var retriedItem: DownloadableAudioItem? = null
        var backCalled = false

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                RuqyahScreen(
                    readItems = emptyList(),
                    isReadLoading = false,
                    audioCatalog = catalog,
                    fontSizeSp = 22,
                    onChangeFontSizeSp = {},
                    onBack = { backCalled = true },
                    audioDownloadsState = downloadsState,
                    onDownloadRuqyahItem = { retriedItem = it },
                    onDownloadAllRuqyah = { downloadAllClicked = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to "مسموع" tab
        composeTestRule.onNodeWithTag("ruqyah_tab_audio").performClick()
        composeTestRule.waitForIdle()

        // Offline notice & download-all button visible
        composeTestRule.onNodeWithTag("ruqyah_offline_manifest_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ruqyah_download_all_button").performClick()
        assertTrue(downloadAllClicked)

        // All 3 reciter chips visible (bundled + both manifest entries)
        composeTestRule.onNodeWithTag("ruqyah_reciter_chip_afasy").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ruqyah_reciter_chip_ghamdi").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ruqyah_reciter_chip_qatami").performScrollTo().assertIsDisplayed()

        // Bundled afasy has check mark and play button
        composeTestRule.onNodeWithTag("ruqyah_reciter_check_afasy", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ruqyah_play_reciter_afasy").performScrollTo().assertIsDisplayed()

        // Downloading ghamdi shows Arabic percentage ٦٠٪
        composeTestRule.onNodeWithTag("ruqyah_audio_list")
            .performScrollToNode(hasTestTag("ruqyah_reciter_row_ghamdi"))
        composeTestRule.onNode(
            hasText("٦٠٪", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_progress_ghamdi")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        // Failed qatami shows Arabic error and retry button without closing the screen
        composeTestRule.onNodeWithTag("ruqyah_audio_list")
            .performScrollToNode(hasTestTag("ruqyah_reciter_row_qatami"))
        composeTestRule.onNodeWithTag("ruqyah_error_qatami", useUnmergedTree = true)
            .performScrollTo()
            .assertTextContains("لا يوجد اتصال بالإنترنت", substring = true)
        composeTestRule.onNodeWithTag("ruqyah_retry_button_qatami").performScrollTo().performClick()
        assertNotNull(retriedItem)
        assertEquals("qatami", retriedItem?.itemId)
        assertFalse(backCalled)
    }

    @Test
    fun requestDownloadBatch_handlesCellularConfirmAndOfflineErrorsAndVerifiesSha256() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val tempRoot = File(context.cacheDir, "inline_batch_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val normalBytes = "valid-normal-adhan-bytes".toByteArray()
            val fajrBytes = "valid-fajr-adhan-bytes".toByteArray()
            val normalTmp = File(tempRoot, "src_n.mp3").apply { writeBytes(normalBytes) }
            val fajrTmp = File(tempRoot, "src_f.mp3").apply { writeBytes(fajrBytes) }
            val normalSha = AudioSha256.computeHex(normalTmp)!!
            val fajrSha = AudioSha256.computeHex(fajrTmp)!!

            var networkType = AudioNetworkType.CELLULAR
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val manager = AudioDownloadsManager(
                context = context,
                networkStatusProvider = { networkType },
                baseFilesDir = tempRoot,
                externalScope = scope,
                fileDownloader = { url, partFile, _, onProgress ->
                    val bytes = if (url.contains("fajr")) fajrBytes else normalBytes
                    partFile.writeBytes(bytes)
                    onProgress(100)
                    true
                },
            )
            manager.setWifiOnlyEnabled(true)

            val normalItem = DownloadableAudioItem(
                key = AudioDownloadsManager.adhanNormalKey("batch_test"),
                category = AudioDownloadCategory.ADHAN_NORMAL,
                itemId = "batch_test",
                authorAr = "مؤذن تجريبي",
                variantLabelAr = "العادي",
                fileEntry = AudioManifestFileEntry("https://example.com/batch_normal.mp3", normalBytes.size.toLong(), normalSha),
            )
            val fajrItem = DownloadableAudioItem(
                key = AudioDownloadsManager.adhanFajrKey("batch_test"),
                category = AudioDownloadCategory.ADHAN_FAJR,
                itemId = "batch_test",
                authorAr = "مؤذن تجريبي",
                variantLabelAr = "الفجر",
                fileEntry = AudioManifestFileEntry("https://example.com/batch_fajr.mp3", fajrBytes.size.toLong(), fajrSha),
            )

            // 1. Offline marks both items Failed with clear Arabic message
            networkType = AudioNetworkType.NONE
            manager.requestDownloadBatch(listOf(normalItem, fajrItem))
            assertTrue(manager.uiState.value.itemStates[normalItem.key] is AudioItemDownloadState.Failed)
            assertTrue(manager.uiState.value.itemStates[fajrItem.key] is AudioItemDownloadState.Failed)

            // 2. Cellular + wifiOnlyEnabled prompts single confirmation for whole batch
            networkType = AudioNetworkType.CELLULAR
            manager.requestDownloadBatch(listOf(normalItem, fajrItem))
            assertEquals(2, manager.uiState.value.pendingMobileDataBatch.size)
            assertNotNull(manager.uiState.value.pendingMobileDataConfirm)

            // 3. Confirming downloads both files and verifies size + SHA-256
            manager.confirmMobileDataDownload()
            assertNull(manager.uiState.value.pendingMobileDataConfirm)
            assertTrue(manager.uiState.value.pendingMobileDataBatch.isEmpty())
            assertTrue(manager.uiState.value.itemStates[normalItem.key] is AudioItemDownloadState.Downloaded)
            assertTrue(manager.uiState.value.itemStates[fajrItem.key] is AudioItemDownloadState.Downloaded)
            assertNotNull(manager.getVerifiedAdhanFile("batch_test", useFajrVariant = false))
            assertNotNull(manager.getVerifiedAdhanFile("batch_test", useFajrVariant = true))
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
