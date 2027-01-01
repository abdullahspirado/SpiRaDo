package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.adhan.CustomAdhanImportResult
import com.example.data.adhan.CustomAdhanStorage
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.adhan.AdhanAudioSource
import com.example.domain.adhan.AdhanSoundPreferences
import com.example.domain.adhan.AdhanSoundResolver
import com.example.domain.adhan.BuiltInMuezzin
import com.example.domain.adhan.CustomAdhanRecording
import com.example.domain.adhan.DownloadedMuezzin
import com.example.domain.model.AppThemeMode
import com.example.domain.prayer.PrayerType
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.PrayerAlertReceiver
import com.example.notifications.PrayerAlertScheduler
import com.example.ui.components.AdhanSoundSectionCard
import com.example.ui.theme.NoorTheme
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AdhanSoundSelectionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var repository: UserPreferencesRepository
    private lateinit var storage: CustomAdhanStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "adhan_test_${UUID.randomUUID()}").apply { mkdirs() }
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(tempDir, "test_prefs.preferences_pb") },
        )
        repository = UserPreferencesRepository(dataStore)
        storage = CustomAdhanStorage(context)
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
        tempDir.deleteRecursively()
        storage.getCustomAdhanDir().deleteRecursively()
    }

    private val sampleShaA = "a".repeat(64)
    private val sampleDownloadedMuezzins = listOf(
        DownloadedMuezzin(
            id = "madinah",
            displayNameAr = "المسجد النبوي",
            normalFileName = "adhan_madinah.mp3",
            fajrFileName = "adhan_madinah_fajr.mp3",
            normalSizeBytes = 100L,
            fajrSizeBytes = 100L,
            normalSha256 = sampleShaA,
            fajrSha256 = sampleShaA,
        ),
        DownloadedMuezzin(
            id = "alafasy",
            displayNameAr = "مشاري العفاسي",
            normalFileName = "adhan_alafasy.mp3",
            fajrFileName = "adhan_alafasy_fajr.mp3",
            normalSizeBytes = 100L,
            fajrSizeBytes = 100L,
            normalSha256 = sampleShaA,
            fajrSha256 = sampleShaA,
        ),
        DownloadedMuezzin(
            id = "dosari",
            displayNameAr = "ياسر الدوسري",
            normalFileName = "adhan_dosari.mp3",
            fajrFileName = "adhan_dosari_fajr.mp3",
            normalSizeBytes = 100L,
            fajrSizeBytes = 100L,
            normalSha256 = sampleShaA,
            fajrSha256 = sampleShaA,
        ),
        DownloadedMuezzin(
            id = "qatami",
            displayNameAr = "ناصر القطامي",
            normalFileName = "adhan_qatami.mp3",
            fajrFileName = "adhan_qatami_fajr.mp3",
            normalSizeBytes = 100L,
            fajrSizeBytes = 100L,
            normalSha256 = sampleShaA,
            fajrSha256 = sampleShaA,
        ),
    )

    @Test
    fun bundledMakkahAdhanMp3RawResourcesExistAndAreNonEmpty() {
        assertEquals(listOf(BuiltInMuezzin.MAKKAH), BuiltInMuezzin.entries)
        BuiltInMuezzin.entries.forEach { muezzin ->
            val normalSize = context.resources.openRawResource(muezzin.normalRawResId).use { it.readBytes().size }
            val fajrSize = context.resources.openRawResource(muezzin.fajrRawResId).use { it.readBytes().size }
            assertTrue("Missing normal MP3 for ${muezzin.id}", normalSize > 10_000)
            assertTrue("Missing Fajr MP3 for ${muezzin.id}", fajrSize > 10_000)
        }
    }

    @Test
    fun dataStorePersistsGlobalAndPerPrayerOverridesWithMakkahAsDefault() = runBlocking {
        repository.setDownloadedAdhanMuezzins(sampleDownloadedMuezzins)
        val initial = repository.preferencesFlow.first()
        assertEquals(BuiltInMuezzin.MAKKAH.id, initial.adhanSoundPreferences.normalizedGlobalSoundId)
        AdhanSoundPreferences.OBLIGATORY_PRAYERS.forEach { prayer ->
            assertEquals(BuiltInMuezzin.MAKKAH.id, initial.adhanSoundPreferences.effectiveSoundIdFor(prayer))
        }

        // Override global to Madinah, Fajr to Dosari, Isha to Alafasy
        repository.setGlobalAdhanSound("madinah")
        repository.setPrayerAdhanSound(PrayerType.FAJR, "dosari")
        repository.setPrayerAdhanSound(PrayerType.ISHA, "alafasy")

        val updated = repository.preferencesFlow.first().adhanSoundPreferences
        assertEquals("madinah", updated.normalizedGlobalSoundId)
        assertEquals("dosari", updated.effectiveSoundIdFor(PrayerType.FAJR))
        assertEquals("madinah", updated.effectiveSoundIdFor(PrayerType.DHUHR))
        assertEquals("madinah", updated.effectiveSoundIdFor(PrayerType.ASR))
        assertEquals("madinah", updated.effectiveSoundIdFor(PrayerType.MAGHRIB))
        assertEquals("alafasy", updated.effectiveSoundIdFor(PrayerType.ISHA))

        // Clear Fajr override -> returns to global (Madinah)
        repository.setPrayerAdhanSound(PrayerType.FAJR, null)
        val afterReset = repository.preferencesFlow.first().adhanSoundPreferences
        assertNull(afterReset.overrideFor(PrayerType.FAJR))
        assertEquals("madinah", afterReset.effectiveSoundIdFor(PrayerType.FAJR))
    }

    @Test
    fun resolverUsesFajrVariantStrictlyForFajrAndNormalForOtherPrayers() {
        val customDir = storage.getCustomAdhanDir()
        BuiltInMuezzin.entries.forEach { muezzin ->
            val prefs = AdhanSoundPreferences(globalSoundId = muezzin.id)
            val fajrSource = AdhanSoundResolver.resolveForPrayer(PrayerType.FAJR, prefs, customDir)
            assertTrue(fajrSource is AdhanAudioSource.BuiltInRaw)
            fajrSource as AdhanAudioSource.BuiltInRaw
            assertEquals(muezzin.fajrRawResId, fajrSource.rawResId)
            assertTrue(fajrSource.isFajrVariant)

            listOf(PrayerType.DHUHR, PrayerType.ASR, PrayerType.MAGHRIB, PrayerType.ISHA).forEach { prayer ->
                val standardSource = AdhanSoundResolver.resolveForPrayer(prayer, prefs, customDir)
                assertTrue(standardSource is AdhanAudioSource.BuiltInRaw)
                standardSource as AdhanAudioSource.BuiltInRaw
                assertEquals(muezzin.normalRawResId, standardSource.rawResId)
                assertFalse(standardSource.isFajrVariant)
            }
        }
    }

    @Test
    fun customRecordingSavesInternallyAssignsPerPrayerAndDeletesCleanly() = runBlocking {
        val draftFile = storage.createRecordingOutputFile().apply {
            writeBytes(ByteArray(2048) { 0x55 })
        }
        val importResult = storage.finalizeRecordedFile(
            recordedFile = draftFile,
            displayNameAr = "أذان المسجد القريب",
            fallbackDurationMs = 15_000L,
        )
        assertTrue(importResult is CustomAdhanImportResult.Success)
        val rec = (importResult as CustomAdhanImportResult.Success).recording

        repository.addCustomAdhanRecording(rec)
        repository.setPrayerAdhanSound(PrayerType.MAGHRIB, rec.id)

        val prefsAfterAdd = repository.preferencesFlow.first().adhanSoundPreferences
        assertEquals(1, prefsAfterAdd.customRecordings.size)
        assertEquals("أذان المسجد القريب", prefsAfterAdd.displayNameArFor(PrayerType.MAGHRIB))

        val resolvedMaghrib = AdhanSoundResolver.resolveForPrayer(
            prayerType = PrayerType.MAGHRIB,
            preferences = prefsAfterAdd,
            customFilesDir = storage.getCustomAdhanDir(),
        )
        assertTrue(resolvedMaghrib is AdhanAudioSource.CustomFile)
        assertTrue((resolvedMaghrib as AdhanAudioSource.CustomFile).file.exists())

        // Delete custom recording -> removes metadata, override, and internal file
        val removed = repository.removeCustomAdhanRecording(rec.id)
        assertNotNull(removed)
        storage.deleteAudioFile(removed!!.fileName)

        val prefsAfterDelete = repository.preferencesFlow.first().adhanSoundPreferences
        assertTrue(prefsAfterDelete.customRecordings.isEmpty())
        assertEquals(BuiltInMuezzin.MAKKAH.id, prefsAfterDelete.effectiveSoundIdFor(PrayerType.MAGHRIB))
        assertFalse(storage.resolveAudioFile(rec.fileName).exists())
    }

    @Test
    fun adhanUiDisplaysPureArabicLabelsAndHandlesPrayerSelectionAndPreview() {
        val customRecording = CustomAdhanRecording(
            id = "custom_1",
            displayNameAr = "صوتي الشخصي",
            fileName = "custom_1.m4a",
            durationMs = 12_000L,
        )
        val adhanPrefs = AdhanSoundPreferences(
            globalSoundId = BuiltInMuezzin.MAKKAH.id,
            perPrayerOverrides = mapOf(PrayerType.DHUHR to "alafasy"),
            customRecordings = listOf(customRecording),
            downloadedMuezzins = sampleDownloadedMuezzins,
        )

        var selectedGlobalId: String? = null
        var selectedPrayerPair: Pair<PrayerType, String?>? = null
        var previewRequested: Pair<String, Boolean>? = null
        var deletedId: String? = null

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdhanSoundSectionCard(
                        adhanPreferences = adhanPrefs,
                        previewState = AdhanPreviewState.Idle,
                        recordingState = AdhanVoiceRecordingState.Idle,
                        feedbackMessage = null,
                        onSetGlobalSound = { selectedGlobalId = it },
                        onSetPrayerSound = { p, s -> selectedPrayerPair = p to s },
                        onTogglePreview = { id, isFajr -> previewRequested = id to isFajr },
                        onStopPreview = {},
                        onStartVoiceRecording = {},
                        onStopVoiceRecording = {},
                        onDiscardVoiceRecording = {},
                        onToggleDraftRecordingPreview = {},
                        onSaveRecordedAdhan = { _, _ -> },
                        onImportCustomFile = { _, _, _ -> },
                        onDeleteCustomRecording = { deletedId = it },
                        onReportMessage = {},
                        onClearFeedback = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Pure Arabic section header and all 5 muezzin names visible
        composeTestRule.onNodeWithTag("adhan_section_title").assertTextContains("صوت الأذان")
        BuiltInMuezzin.entries.forEach { muezzin ->
            composeTestRule.onNodeWithTag("adhan_muezzin_row_${muezzin.id}")
                .performScrollTo()
                .assertIsDisplayed()
                .assertTextContains(muezzin.displayNameAr)
            composeTestRule.onNodeWithTag("adhan_preview_button_${muezzin.id}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        // Custom recording appears in the list
        composeTestRule.onNodeWithTag("adhan_muezzin_row_custom_1")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("صوتي الشخصي")

        // Preview in global mode -> useFajrVariant = false
        composeTestRule.onNodeWithTag("adhan_preview_button_qatami").performScrollTo().performClick()
        assertEquals("qatami" to false, previewRequested)

        // Select Fajr tab -> Fajr notice appears, preview uses Fajr variant, and assigning selects for Fajr
        composeTestRule.onNodeWithTag("adhan_target_fajr").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("adhan_fajr_variant_notice").assertIsDisplayed()

        composeTestRule.onNodeWithTag("adhan_preview_button_dosari").performScrollTo().performClick()
        assertEquals("dosari" to true, previewRequested)

        composeTestRule.onNodeWithTag("adhan_muezzin_row_dosari").performScrollTo().performClick()
        assertEquals(PrayerType.FAJR to "dosari", selectedPrayerPair)

        // Reset global selection from Global tab
        composeTestRule.onNodeWithTag("adhan_target_global").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("adhan_muezzin_row_madinah").performScrollTo().performClick()
        assertEquals("madinah", selectedGlobalId)

        // Delete custom recording via Arabic confirmation dialog
        composeTestRule.onNodeWithTag("adhan_delete_custom_button_custom_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("adhan_confirm_delete_button").performClick()
        assertEquals("custom_1", deletedId)

        // Verify all Adhan UI string resources contain ZERO English letters
        val adhanStringResIds = listOf(
            R.string.adhan_section_title,
            R.string.adhan_section_subtitle,
            R.string.adhan_global_tab,
            R.string.adhan_use_global_option,
            R.string.adhan_fajr_variant_note,
            R.string.adhan_custom_recording_title,
            R.string.adhan_custom_recording_desc,
            R.string.adhan_upload_file_button,
            R.string.adhan_record_mic_button,
            R.string.adhan_mic_permission_denied,
            R.string.adhan_custom_name_title,
            R.string.adhan_custom_name_label,
            R.string.adhan_custom_name_default,
            R.string.adhan_save_button,
            R.string.adhan_delete_confirm_title,
            R.string.adhan_delete_confirm_body,
            R.string.adhan_stop_alarm_button,
        )
        val latinRegex = Regex("[A-Za-z]")
        adhanStringResIds.forEach { resId ->
            val value = context.getString(resId)
            assertFalse("Adhan UI string contains Latin text: $value", latinRegex.containsMatchIn(value))
        }
        BuiltInMuezzin.entries.forEach { muezzin ->
            assertFalse(latinRegex.containsMatchIn(muezzin.displayNameAr))
        }
    }

    @Test
    fun prayerAlertReceiverTriggersAdhanPlaybackServiceWhenEnabledAndNotSilent() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<NoorApplication>()
        val container = app.appContainer
        container.prayerRepository.ensureDefaultAlertConfigs()
        container.prayerRepository.setPrayerAlertEnabled(PrayerType.FAJR.key, true)
        container.preferencesRepository.setMeetingModeEnabled(false)
        container.preferencesRepository.setDownloadedAdhanMuezzins(sampleDownloadedMuezzins)
        container.preferencesRepository.setPrayerAdhanSound(PrayerType.FAJR, "qatami")

        val shadowApp = Shadows.shadowOf(app as Application)
        shadowApp.clearStartedServices()

        val receiver = PrayerAlertReceiver()
        val intent = Intent(context, PrayerAlertReceiver::class.java).apply {
            action = PrayerAlertScheduler.ACTION_PRAYER_ALERT
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_KEY, PrayerType.FAJR.key)
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_NAME_AR, PrayerType.FAJR.displayNameAr)
            putExtra(PrayerAlertScheduler.EXTRA_CITY_NAME_AR, "مكة المكرمة")
        }
        receiver.handlePrayerAlert(app, intent)

        val serviceIntent = shadowApp.nextStartedService
        assertNotNull("Expected AdhanPlaybackService to start for Fajr alarm", serviceIntent)
        assertEquals(AdhanPlaybackService::class.java.name, serviceIntent!!.component?.className)
        assertEquals(AdhanPlaybackService.ACTION_PLAY_ADHAN, serviceIntent.action)
        assertEquals(PrayerType.FAJR.key, serviceIntent.getStringExtra(AdhanPlaybackService.EXTRA_PRAYER_KEY))
        assertEquals(1.0f, serviceIntent.getFloatExtra(AdhanPlaybackService.EXTRA_VOLUME_SCALE, 0f))

        // Silent meeting mode -> must NOT start AdhanPlaybackService
        shadowApp.clearStartedServices()
        container.preferencesRepository.setMeetingModeEnabled(true)
        container.preferencesRepository.setMeetingModeBehavior(com.example.domain.model.MeetingModeBehavior.SILENT)
        receiver.handlePrayerAlert(app, intent)
        assertNull("Silent meeting mode must not start AdhanPlaybackService", shadowApp.nextStartedService)

        // Disabled prayer alert -> must NOT start AdhanPlaybackService
        container.preferencesRepository.setMeetingModeEnabled(false)
        shadowApp.clearStartedServices()
        container.prayerRepository.setPrayerAlertEnabled(PrayerType.FAJR.key, false)
        receiver.handlePrayerAlert(app, intent)
        assertNull("Disabled prayer alert must not start AdhanPlaybackService", shadowApp.nextStartedService)
    }
}
