package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AdhanPlaybackTracker
import com.example.audio.SalawatPreviewState
import com.example.data.local.entities.PrayerTime
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.salawat.SalawatReminderPreferences
import com.example.domain.salawat.SalawatScheduleCalculator
import com.example.domain.salawat.SalawatSoundOption
import com.example.notifications.SalawatAlarmReceiver
import com.example.notifications.SalawatForegroundService
import com.example.notifications.SalawatReminderScheduler
import com.example.ui.screens.SalawatSettingsScreen
import com.example.ui.theme.NoorTheme
import java.io.File
import java.util.TimeZone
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
class SalawatReminderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var repository: UserPreferencesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "salawat_test_${UUID.randomUUID()}").apply { mkdirs() }
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(tempDir, "salawat_prefs.preferences_pb") },
        )
        repository = UserPreferencesRepository(dataStore)
        AdhanPlaybackTracker.resetForTest()
    }

    @After
    fun tearDown() {
        AdhanPlaybackTracker.resetForTest()
        dataStoreScope.cancel()
        tempDir.deleteRecursively()
    }

    @Test
    fun allThreeBundledSalawatMp3ResourcesExistAndMatchExpectedSizes() {
        val sizes = SalawatSoundOption.entries.associateWith { option ->
            context.resources.openRawResource(option.rawResId).use { it.readBytes().size }
        }
        sizes.forEach { (option, size) ->
            assertTrue("Missing or empty raw MP3 for ${option.id}", size > 10_000)
        }
        // Calm recitation (salli_2) > spoken full (salli_1) > short phrase (salli_3)
        assertTrue(sizes.getValue(SalawatSoundOption.SALLI_2) > sizes.getValue(SalawatSoundOption.SALLI_1))
        assertTrue(sizes.getValue(SalawatSoundOption.SALLI_1) > sizes.getValue(SalawatSoundOption.SALLI_3))
    }

    @Test
    fun dataStorePersistsAllSalawatChoicesAndDefaultsToSalli1() = runBlocking {
        val initial = repository.preferencesFlow.first().salawatPreferences
        assertFalse(initial.enabled)
        assertEquals(SalawatSoundOption.SALLI_1.id, initial.soundId)
        assertEquals(SalawatSoundOption.SALLI_1, initial.selectedSound)
        assertEquals(SalawatReminderPreferences.DEFAULT_INTERVAL_SECONDS, initial.safeIntervalSeconds)
        assertFalse(initial.usesForegroundService)
        assertFalse(initial.endAtFajr)

        repository.setSalawatEnabled(true)
        repository.setSalawatSoundId(SalawatSoundOption.SALLI_2.id)
        repository.setSalawatIntervalSeconds(10)
        repository.setSalawatStartMinuteOfDay(20 * 60)
        repository.setSalawatEndMinuteOfDay(5 * 60)
        repository.setSalawatEndAtFajr(true)

        val updated = repository.preferencesFlow.first().salawatPreferences
        assertTrue(updated.enabled)
        assertEquals(SalawatSoundOption.SALLI_2.id, updated.soundId)
        assertEquals(SalawatSoundOption.SALLI_2, updated.selectedSound)
        assertEquals(10, updated.safeIntervalSeconds)
        assertTrue(updated.usesForegroundService)
        assertEquals(20 * 60, updated.safeStartMinute)
        assertEquals(5 * 60, updated.safeEndMinute)
        assertTrue(updated.endAtFajr)
    }

    @Test
    fun scheduleCalculatorHandlesMidnightCrossingWindowProperly() {
        val tzId = "Africa/Cairo"
        val tz = TimeZone.getTimeZone(tzId)
        val day1 = CalendarDate(2026, 12, 3)
        val day2 = CalendarDate(2026, 12, 4)

        val prefs = SalawatReminderPreferences(
            enabled = true,
            soundId = SalawatSoundOption.SALLI_1.id,
            intervalSeconds = 300, // 5 minutes
            startMinuteOfDay = 20 * 60, // 8:00 PM
            endMinuteOfDay = 5 * 60, // 5:00 AM
            endAtFajr = false,
        )

        // 22:30 on day1 -> active, crossesMidnight, ends at 05:00 day2
        val eveningMs = SalawatScheduleCalculator.epochAtLocalMinute(day1, 22 * 60 + 30, tz)
        val eveningEval = SalawatScheduleCalculator.evaluateWindow(eveningMs, prefs, tzId)
        assertTrue(eveningEval.isActiveNow)
        assertTrue(eveningEval.crossesMidnight)
        assertEquals(
            SalawatScheduleCalculator.epochAtLocalMinute(day2, 5 * 60, tz),
            eveningEval.resolvedEndEpochMs,
        )

        // 02:15 on day2 (after midnight, before 05:00) -> active, ends at 05:00 day2
        val lateNightMs = SalawatScheduleCalculator.epochAtLocalMinute(day2, 2 * 60 + 15, tz)
        val lateNightEval = SalawatScheduleCalculator.evaluateWindow(lateNightMs, prefs, tzId)
        assertTrue(lateNightEval.isActiveNow)
        assertTrue(lateNightEval.crossesMidnight)
        assertEquals(
            SalawatScheduleCalculator.epochAtLocalMinute(day2, 5 * 60, tz),
            lateNightEval.resolvedEndEpochMs,
        )

        // 04:58 on day2 -> 5-minute interval would land at 05:03 (outside), so next trigger jumps to 20:00 day2
        val nearEndMs = SalawatScheduleCalculator.epochAtLocalMinute(day2, 4 * 60 + 58, tz)
        val nextTriggerAfterEnd = SalawatScheduleCalculator.computeNextTriggerEpochMs(nearEndMs, prefs, tzId)
        assertEquals(
            SalawatScheduleCalculator.epochAtLocalMinute(day2, 20 * 60, tz),
            nextTriggerAfterEnd,
        )

        // 14:00 on day2 (daytime outside window) -> inactive, next window starts at 20:00 day2
        val afternoonMs = SalawatScheduleCalculator.epochAtLocalMinute(day2, 14 * 60, tz)
        val afternoonEval = SalawatScheduleCalculator.evaluateWindow(afternoonMs, prefs, tzId)
        assertFalse(afternoonEval.isActiveNow)
        assertTrue(afternoonEval.crossesMidnight)
        assertEquals(
            SalawatScheduleCalculator.epochAtLocalMinute(day2, 20 * 60, tz),
            afternoonEval.nextWindowStartEpochMs,
        )
    }

    @Test
    fun scheduleCalculatorResolvesUntilFajrFromPrayerTimesAndSupportsFallback() {
        val tzId = "Asia/Riyadh"
        val tz = TimeZone.getTimeZone(tzId)
        val day1 = CalendarDate(2026, 12, 3)
        val day2 = CalendarDate(2026, 12, 4)

        val todayFajrMs = SalawatScheduleCalculator.epochAtLocalMinute(day1, 5 * 60 + 12, tz)
        val tomorrowFajrMs = SalawatScheduleCalculator.epochAtLocalMinute(day2, 5 * 60 + 13, tz)

        val todayPrayer = PrayerTime(
            scheduleKey = "${day1.toIsoString()}|makkah|umm_al_qura|shafii",
            dateIso = day1.toIsoString(),
            cityId = "makkah",
            cityNameAr = "مكة المكرمة",
            timeZoneId = tzId,
            latitude = 21.4225,
            longitude = 39.8262,
            altitudeMeters = 277.0,
            calculationMethod = "umm_al_qura",
            asrMadhab = "shafii",
            fajrEpochMs = todayFajrMs,
            sunriseEpochMs = todayFajrMs + 4_500_000L,
            dhuhrEpochMs = todayFajrMs + 25_200_000L,
            asrEpochMs = todayFajrMs + 37_200_000L,
            maghribEpochMs = todayFajrMs + 46_800_000L,
            ishaEpochMs = todayFajrMs + 52_200_000L,
            computedAtEpochMs = todayFajrMs,
        )
        val tomorrowPrayer = todayPrayer.copy(
            scheduleKey = "${day2.toIsoString()}|makkah|umm_al_qura|shafii",
            dateIso = day2.toIsoString(),
            fajrEpochMs = tomorrowFajrMs,
            sunriseEpochMs = tomorrowFajrMs + 4_500_000L,
            dhuhrEpochMs = tomorrowFajrMs + 25_200_000L,
            asrEpochMs = tomorrowFajrMs + 37_200_000L,
            maghribEpochMs = tomorrowFajrMs + 46_800_000L,
            ishaEpochMs = tomorrowFajrMs + 52_200_000L,
            computedAtEpochMs = tomorrowFajrMs,
        )

        val prefs = SalawatReminderPreferences(
            enabled = true,
            soundId = SalawatSoundOption.SALLI_1.id,
            intervalSeconds = 600,
            startMinuteOfDay = 20 * 60, // 8:00 PM
            endMinuteOfDay = 22 * 60, // Ignored when endAtFajr = true
            endAtFajr = true,
        )

        // 21:30 on day1 -> active until tomorrow's Fajr (05:13 on day2)
        val eveningMs = SalawatScheduleCalculator.epochAtLocalMinute(day1, 21 * 60 + 30, tz)
        val eveningEval = SalawatScheduleCalculator.evaluateWindow(
            nowEpochMs = eveningMs,
            salawatPrefs = prefs,
            timeZoneId = tzId,
            todayPrayerTime = todayPrayer,
            tomorrowPrayerTime = tomorrowPrayer,
        )
        assertTrue(eveningEval.isActiveNow)
        assertTrue(eveningEval.crossesMidnight)
        assertEquals(tomorrowFajrMs, eveningEval.resolvedEndEpochMs)

        // 04:00 on day1 (before today's Fajr 05:12) -> active until today's Fajr
        val preFajrMs = SalawatScheduleCalculator.epochAtLocalMinute(day1, 4 * 60, tz)
        val preFajrEval = SalawatScheduleCalculator.evaluateWindow(
            nowEpochMs = preFajrMs,
            salawatPrefs = prefs,
            timeZoneId = tzId,
            todayPrayerTime = todayPrayer,
            tomorrowPrayerTime = tomorrowPrayer,
        )
        assertTrue(preFajrEval.isActiveNow)
        assertEquals(todayFajrMs, preFajrEval.resolvedEndEpochMs)

        // 05:15 on day1 (after today's Fajr 05:12) -> inactive, resumes at 20:00 day1
        val afterFajrMs = SalawatScheduleCalculator.epochAtLocalMinute(day1, 5 * 60 + 15, tz)
        val afterFajrEval = SalawatScheduleCalculator.evaluateWindow(
            nowEpochMs = afterFajrMs,
            salawatPrefs = prefs,
            timeZoneId = tzId,
            todayPrayerTime = todayPrayer,
            tomorrowPrayerTime = tomorrowPrayer,
        )
        assertFalse(afterFajrEval.isActiveNow)
        assertEquals(
            SalawatScheduleCalculator.epochAtLocalMinute(day1, 20 * 60, tz),
            afterFajrEval.nextWindowStartEpochMs,
        )

        // Fallback via UserPreferences when PrayerTime rows are null
        val fallbackFajrMinute = SalawatScheduleCalculator.resolveDisplayFajrMinuteOfDay(
            nowEpochMs = eveningMs,
            timeZoneId = tzId,
            todayPrayerTime = null,
            tomorrowPrayerTime = null,
            userPreferencesForFallback = UserPreferences(timeZoneId = tzId),
        )
        assertNotNull(fallbackFajrMinute)
        assertTrue(fallbackFajrMinute in (2 * 60)..(7 * 60))
    }

    @Test
    fun salawatAlarmReceiverSkipsPlaybackDuringAdhanAndSchedulesNextAlarm() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<NoorApplication>()
        val container = app.appContainer
        // Always-active window: start == end == 0
        container.preferencesRepository.setSalawatEnabled(true)
        container.preferencesRepository.setSalawatSoundId(SalawatSoundOption.SALLI_3.id)
        container.preferencesRepository.setSalawatIntervalSeconds(300)
        container.preferencesRepository.setSalawatStartMinuteOfDay(0)
        container.preferencesRepository.setSalawatEndMinuteOfDay(0)
        container.preferencesRepository.setSalawatEndAtFajr(false)

        val shadowApp = Shadows.shadowOf(app as Application)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)

        val receiver = SalawatAlarmReceiver()
        val intent = Intent(app, SalawatAlarmReceiver::class.java).apply {
            action = SalawatReminderScheduler.ACTION_SALAWAT_TICK
        }

        // Case 1: Adhan IS currently active -> Salawat playback MUST NOT start, but next alarm IS scheduled
        shadowApp.clearStartedServices()
        AdhanPlaybackTracker.setAlarmAdhanPlaying(true)
        receiver.handleSalawatTick(
            appContext = app,
            intent = intent,
            nowEpochMs = System.currentTimeMillis(),
            isAdhanCurrentlyPlaying = AdhanPlaybackTracker.isAdhanActive(),
        )
        assertNull("Salawat must never start while Adhan is playing", shadowApp.nextStartedService)
        assertTrue("Next alarm must still be scheduled after Adhan skip", shadowAlarm.scheduledAlarms.isNotEmpty())

        // Case 2: Adhan is NOT playing -> SalawatForegroundService starts single prompt
        AdhanPlaybackTracker.setAlarmAdhanPlaying(false)
        shadowApp.clearStartedServices()
        receiver.handleSalawatTick(
            appContext = app,
            intent = intent,
            nowEpochMs = System.currentTimeMillis(),
            isAdhanCurrentlyPlaying = AdhanPlaybackTracker.isAdhanActive(),
        )
        val started = shadowApp.nextStartedService
        assertNotNull("Expected SalawatForegroundService to start when Adhan is inactive", started)
        assertEquals(SalawatForegroundService::class.java.name, started!!.component?.className)
        assertEquals(SalawatForegroundService.ACTION_PLAY_SINGLE_ALARM, started.action)
        assertEquals(
            SalawatSoundOption.SALLI_3.id,
            started.getStringExtra(SalawatForegroundService.EXTRA_SOUND_ID),
        )
    }

    @Test
    fun salawatSettingsScreenDisplaysPureArabicUiBatteryWarningAndUntilFajr() {
        var latestSalawat = SalawatReminderPreferences(
            enabled = true,
            soundId = SalawatSoundOption.SALLI_1.id,
            intervalSeconds = 10, // < 60s -> battery warning visible initially
            startMinuteOfDay = 20 * 60,
            endMinuteOfDay = 5 * 60,
            endAtFajr = false,
        )

        var selectedIntervalState = 10
        var previewRequested: String? = null
        var endAtFajrRequested = false

        val prefsState = androidx.compose.runtime.mutableStateOf(
            UserPreferences(salawatPreferences = latestSalawat),
        )

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                SalawatSettingsScreen(
                    preferences = prefsState.value,
                    todayPrayerTime = null,
                    tomorrowPrayerTime = null,
                    previewState = SalawatPreviewState.Idle,
                    feedbackMessage = null,
                    onBack = {},
                    onToggleEnabled = {},
                    onSelectSound = { id ->
                        latestSalawat = latestSalawat.copy(soundId = id)
                        prefsState.value = prefsState.value.copy(salawatPreferences = latestSalawat)
                    },
                    onTogglePreview = { previewRequested = it },
                    onStopPreview = {},
                    onSelectIntervalSeconds = { seconds ->
                        selectedIntervalState = seconds
                        latestSalawat = latestSalawat.copy(intervalSeconds = seconds)
                        prefsState.value = prefsState.value.copy(salawatPreferences = latestSalawat)
                    },
                    onUpdateStartMinute = {},
                    onUpdateEndMinute = {},
                    onToggleEndAtFajr = { enabled ->
                        endAtFajrRequested = enabled
                        latestSalawat = latestSalawat.copy(endAtFajr = enabled)
                        prefsState.value = prefsState.value.copy(salawatPreferences = latestSalawat)
                    },
                    onClearFeedback = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. All 3 Arabic sound choices & preview buttons visible
        SalawatSoundOption.entries.forEach { option ->
            composeTestRule.onNodeWithTag("salawat_settings_list")
                .performScrollToNode(hasTestTag("salawat_sound_row_${option.id}"))
            composeTestRule.onNodeWithTag("salawat_sound_row_${option.id}")
                .assertIsDisplayed()
                .assertTextContains(option.displayNameAr)
            composeTestRule.onNodeWithTag("salawat_preview_button_${option.id}")
                .assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("salawat_preview_button_salli_2").performClick()
        assertEquals("salli_2", previewRequested)

        // 2. Battery warning is shown for 10s interval (< 60s)
        composeTestRule.onNodeWithTag("salawat_settings_list")
            .performScrollToNode(hasTestTag("salawat_battery_warning"))
        composeTestRule.onNodeWithTag("salawat_battery_warning").assertIsDisplayed()

        // 3. Selecting 300s (5 minutes) hides battery warning
        composeTestRule.onNodeWithTag("salawat_settings_list")
            .performScrollToNode(hasTestTag("salawat_preset_300"))
        composeTestRule.onNodeWithTag("salawat_preset_300").performClick()
        composeTestRule.waitForIdle()
        assertEquals(300, selectedIntervalState)
        composeTestRule.onNodeWithTag("salawat_battery_warning").assertDoesNotExist()

        // 4. Custom manual input "25" in seconds (< 60s) applies and brings back battery warning
        composeTestRule.onNodeWithTag("salawat_settings_list")
            .performScrollToNode(hasTestTag("salawat_custom_interval_input"))
        composeTestRule.onNodeWithTag("salawat_custom_interval_input").performTextReplacement("25")
        composeTestRule.onNodeWithTag("salawat_custom_unit_SECONDS").performClick()
        composeTestRule.onNodeWithTag("salawat_custom_interval_apply").performClick()
        composeTestRule.waitForIdle()
        assertEquals(25, selectedIntervalState)
        composeTestRule.onNodeWithTag("salawat_settings_list")
            .performScrollToNode(hasTestTag("salawat_battery_warning"))
        composeTestRule.onNodeWithTag("salawat_battery_warning").assertIsDisplayed()

        // 5. Quick option "حتى أذان الفجر" & midnight-crossing badge work
        composeTestRule.onNodeWithTag("salawat_settings_list")
            .performScrollToNode(hasTestTag("salawat_until_fajr_toggle"))
        composeTestRule.onNodeWithTag("salawat_until_fajr_toggle").performClick()
        composeTestRule.waitForIdle()
        assertTrue(endAtFajrRequested)
        composeTestRule.onNodeWithTag("salawat_end_time_button")
            .assertTextContains("أذان الفجر", substring = true)
        composeTestRule.onNodeWithTag("salawat_midnight_badge").assertIsDisplayed()

        // 6. Verify ZERO English letters appear anywhere in Salawat UI strings or sound names
        val salawatStringIds = listOf(
            R.string.salawat_title,
            R.string.salawat_subtitle,
            R.string.salawat_enable_title,
            R.string.salawat_enabled_desc,
            R.string.salawat_disabled_desc,
            R.string.salawat_foreground_mode_label,
            R.string.salawat_alarm_mode_label,
            R.string.salawat_sound_section_title,
            R.string.salawat_sound_section_desc,
            R.string.salawat_interval_section_title,
            R.string.salawat_battery_warning_title,
            R.string.salawat_battery_warning_body,
            R.string.salawat_custom_interval_title,
            R.string.salawat_custom_interval_hint,
            R.string.salawat_custom_interval_apply,
            R.string.salawat_hours_section_title,
            R.string.salawat_hours_section_desc,
            R.string.salawat_start_time_label,
            R.string.salawat_end_time_label,
            R.string.salawat_until_fajr_option,
            R.string.salawat_until_fajr_desc,
            R.string.salawat_midnight_crossing_badge,
            R.string.salawat_adhan_guard_note,
            R.string.salawat_service_stop_action,
            R.string.cd_salawat_back,
        )
        val latinRegex = Regex("[A-Za-z]")
        salawatStringIds.forEach { resId ->
            val value = context.getString(resId)
            assertFalse("Salawat UI string contains Latin text: $value", latinRegex.containsMatchIn(value))
        }
        SalawatSoundOption.entries.forEach { option ->
            assertFalse("Sound option contains Latin text: ${option.displayNameAr}", latinRegex.containsMatchIn(option.displayNameAr))
        }
        SalawatReminderPreferences.PRESET_INTERVALS.forEach { preset ->
            assertFalse("Preset label contains Latin text: ${preset.labelAr}", latinRegex.containsMatchIn(preset.labelAr))
        }
    }
}
