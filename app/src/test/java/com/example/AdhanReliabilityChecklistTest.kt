package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.UserPreferences
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanReadinessStatus
import com.example.notifications.AdhanSystemStatusHelper
import com.example.notifications.OemAutostartTarget
import com.example.notifications.PrayerAlertScheduler
import com.example.notifications.PrayerBootReceiver
import com.example.ui.screens.AdhanReliabilityScreen
import com.example.ui.theme.hoda.HodaTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class AdhanReliabilityChecklistTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: NoorApplication

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        Shadows.shadowOf(alarmManager).scheduledAlarms.clear()
        Shadows.shadowOf(app as Application).clearStartedServices()
    }

    @Test
    fun adhanPlaybackService_hasStopWithTaskFalseInManifest() {
        val component = ComponentName(app, AdhanPlaybackService::class.java)
        val serviceInfo = app.packageManager.getServiceInfo(component, 0)
        assertEquals(
            "AdhanPlaybackService must NOT be stopped when swiped from recents",
            0,
            serviceInfo.flags and ServiceInfo.FLAG_STOP_WITH_TASK,
        )
    }

    @Test
    fun scheduler_usesSetAlarmClockForUpcomingAndTestAlarms() {
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        val shadowApp = Shadows.shadowOf(app as Application)
        shadowApp.grantPermissions("android.permission.USE_EXACT_ALARM")
        val scheduler = PrayerAlertScheduler(app)
        val nowMs = 1_796_280_000_000L

        val scheduledAt = scheduler.scheduleTestAdhanInOneMinute(
            preferences = UserPreferences(cityNameAr = "القاهرة"),
            nowEpochMs = nowMs,
        )
        assertEquals(nowMs + 60_000L, scheduledAt)

        val alarmClock = alarmManager.nextAlarmClock
        assertNotNull("Expected AlarmManager.setAlarmClock to be used as primary", alarmClock)
        assertEquals(nowMs + 60_000L, alarmClock!!.triggerTime)

        // When exact alarm permission is denied, scheduler must fall back without crashing.
        shadowAlarm.scheduledAlarms.clear()
        shadowApp.denyPermissions("android.permission.USE_EXACT_ALARM")
        val fallbackScheduledAt = scheduler.scheduleTestAdhanInOneMinute(
            preferences = UserPreferences(cityNameAr = "القاهرة"),
            nowEpochMs = nowMs,
        )
        assertEquals(nowMs + 60_000L, fallbackScheduledAt)
        assertTrue("Expected fallback alarm scheduled", shadowAlarm.scheduledAlarms.isNotEmpty())
    }

    @Test
    fun bootReceiver_reschedulesAcrossAllSystemEvents() = runBlocking {
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        val receiver = PrayerBootReceiver()

        val events = listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        events.forEach { action ->
            shadowAlarm.scheduledAlarms.clear()
            receiver.handleBootOrSystemChange(app, action)
            assertTrue(
                "Expected alarms rescheduled for $action",
                shadowAlarm.scheduledAlarms.isNotEmpty(),
            )
        }
    }

    @Test
    fun oemTargets_detectAllSixBrandsAndOpenSafelyWithoutCrashing() {
        assertEquals(OemAutostartTarget.REALME, OemAutostartTarget.detect("realme"))
        assertEquals(OemAutostartTarget.OPPO, OemAutostartTarget.detect("OPPO"))
        assertEquals(OemAutostartTarget.XIAOMI, OemAutostartTarget.detect("Xiaomi"))
        assertEquals(OemAutostartTarget.VIVO, OemAutostartTarget.detect("vivo"))
        assertEquals(OemAutostartTarget.HUAWEI, OemAutostartTarget.detect("HUAWEI"))
        assertEquals(OemAutostartTarget.SAMSUNG, OemAutostartTarget.detect("samsung"))

        OemAutostartTarget.entries.forEach { target ->
            assertTrue("Expected direct intents for ${target.id}", AdhanSystemStatusHelper.buildOemAutostartIntents(target).isNotEmpty())
            // Must never throw even when OEM activities do not exist on generic Android
            val handled = AdhanSystemStatusHelper.openOemAutostartSettings(app, target)
            assertTrue("Expected safe fallback for ${target.id}", handled)
        }
    }

    @Test
    fun adhanReliabilityScreen_showsWarningAllChecklistItemsOemsAndTestButtonInPureArabic() {
        var testTriggered = false
        composeTestRule.setContent {
            HodaTheme {
                AdhanReliabilityScreen(
                    onBack = {},
                    onScheduleTestAdhan = { testTriggered = true },
                    overrideStatus = AdhanReadinessStatus(
                        hasNotificationPermission = false,
                        canScheduleExactAlarms = false,
                        isIgnoringBatteryOptimizations = false,
                        canUseFullScreenIntent = false,
                    ),
                    overrideManufacturer = OemAutostartTarget.REALME,
                    overrideAutostartReviewed = false,
                    overrideLockRecentsReviewed = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("adhan_reliability_screen")
            .performScrollToNode(hasTestTag("adhan_reliability_warning_card"))
        composeTestRule.onNodeWithTag("adhan_reliability_warning_card").assertIsDisplayed()

        listOf(
            "adhan_reliability_item_notifications",
            "adhan_reliability_item_exact_alarms",
            "adhan_reliability_item_fullscreen",
            "adhan_reliability_item_battery",
            "adhan_reliability_item_autostart",
            "adhan_reliability_item_lock_recents",
        ).forEach { tag ->
            composeTestRule.onNodeWithTag("adhan_reliability_screen").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        composeTestRule.onNodeWithTag("adhan_reliability_screen")
            .performScrollToNode(hasTestTag("adhan_reliability_test_button"))
        composeTestRule.onNodeWithTag("adhan_reliability_test_button")
            .assertTextContains("جرّب الأذان بعد دقيقة")
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(testTriggered)
        composeTestRule.onNodeWithTag("adhan_reliability_test_feedback").assertIsDisplayed()

        OemAutostartTarget.entries.forEach { oem ->
            val tag = "adhan_reliability_oem_${oem.id}"
            composeTestRule.onNodeWithTag("adhan_reliability_screen").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        // Strict pure Arabic check (zero English letters)
        val latinRegex = Regex("[A-Za-z]")
        val pureArabicResIds = listOf(
            R.string.adhan_reliability_title,
            R.string.adhan_reliability_more_subtitle,
            R.string.adhan_reliability_back_cd,
            R.string.adhan_reliability_intro,
            R.string.adhan_reliability_warning_title,
            R.string.adhan_reliability_warning_notif_body,
            R.string.adhan_reliability_warning_exact_body,
            R.string.adhan_reliability_warning_both_body,
            R.string.adhan_reliability_all_ready,
            R.string.adhan_reliability_fix_button,
            R.string.adhan_reliability_status_ready,
            R.string.adhan_reliability_status_missing,
            R.string.adhan_reliability_status_reviewed,
            R.string.adhan_reliability_status_manual,
            R.string.adhan_reliability_item_notif_title,
            R.string.adhan_reliability_item_notif_desc,
            R.string.adhan_reliability_item_exact_title,
            R.string.adhan_reliability_item_exact_desc,
            R.string.adhan_reliability_item_fullscreen_title,
            R.string.adhan_reliability_item_fullscreen_desc,
            R.string.adhan_reliability_item_battery_title,
            R.string.adhan_reliability_item_battery_desc,
            R.string.adhan_reliability_item_autostart_title,
            R.string.adhan_reliability_item_autostart_desc,
            R.string.adhan_reliability_item_lock_title,
            R.string.adhan_reliability_item_lock_desc,
            R.string.adhan_reliability_oem_section_title,
            R.string.adhan_reliability_oem_section_subtitle,
            R.string.adhan_reliability_oem_current_badge,
            R.string.adhan_reliability_oem_open_button,
            R.string.adhan_reliability_test_title,
            R.string.adhan_reliability_test_button,
            R.string.adhan_reliability_test_hint,
            R.string.adhan_reliability_test_scheduled,
        )
        pureArabicResIds.forEach { resId ->
            val value = app.getString(resId)
            assertFalse("UI string contains Latin text: $value", latinRegex.containsMatchIn(value))
        }
        OemAutostartTarget.entries.forEach { oem ->
            assertFalse("OEM label contains Latin text: ${oem.displayNameAr}", latinRegex.containsMatchIn(oem.displayNameAr))
            assertFalse("OEM autostart steps contain Latin text: ${oem.autostartStepsAr}", latinRegex.containsMatchIn(oem.autostartStepsAr))
            assertFalse("OEM lock steps contain Latin text: ${oem.lockRecentsStepsAr}", latinRegex.containsMatchIn(oem.lockRecentsStepsAr))
        }
    }
}
