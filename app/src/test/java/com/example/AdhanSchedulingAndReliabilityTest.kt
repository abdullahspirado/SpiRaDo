package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanReadinessStatus
import com.example.notifications.PrayerAlertReceiver
import com.example.notifications.PrayerAlertScheduler
import com.example.notifications.PrayerBootReceiver
import com.example.ui.components.AdhanReadinessAndTestCard
import com.example.ui.theme.NoorTheme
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
class AdhanSchedulingAndReliabilityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: NoorApplication
    private lateinit var calculator: PrayerTimeCalculator

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        calculator = PrayerTimeCalculator()
        Shadows.shadowOf(app as Application).clearStartedServices()
    }

    @Test
    fun computeUpcomingAlarmTargetsSchedulesRemainingTodayAndRollsPastToTomorrow() {
        val prefs = UserPreferences(timeZoneId = "Africa/Cairo")
        val todayDate = CalendarDate(2026, 12, 3)
        val tomorrowDate = todayDate.plusDays(1)
        val todayTimes = calculator.calculateForPreferences(todayDate, prefs)
        val tomorrowTimes = calculator.calculateForPreferences(tomorrowDate, prefs)
        val configs = listOf(
            PrayerAlertConfigEntity(PrayerType.FAJR.key, "الفجر", 1, enabled = true),
            PrayerAlertConfigEntity(PrayerType.DHUHR.key, "الظهر", 2, enabled = true),
            PrayerAlertConfigEntity(PrayerType.ASR.key, "العصر", 3, enabled = false), // disabled
            PrayerAlertConfigEntity(PrayerType.MAGHRIB.key, "المغرب", 4, enabled = true),
            PrayerAlertConfigEntity(PrayerType.ISHA.key, "العشاء", 5, enabled = true),
        )

        // Now = 2 minutes after Dhuhr today -> Fajr & Dhuhr move to tomorrow, Maghrib & Isha today, Asr skipped
        val nowMs = todayTimes.dhuhrEpochMs + 120_000L
        val scheduler = PrayerAlertScheduler(app)
        val targets = scheduler.computeUpcomingAlarmTargets(
            today = todayTimes,
            tomorrow = tomorrowTimes,
            alertConfigs = configs,
            preferences = prefs,
            nowEpochMs = nowMs,
        )

        assertEquals(4, targets.size)
        val byPrayer = targets.associateBy { it.prayerType }
        assertEquals(tomorrowTimes.fajrEpochMs, byPrayer.getValue(PrayerType.FAJR).triggerEpochMs)
        assertEquals(tomorrowTimes.dhuhrEpochMs, byPrayer.getValue(PrayerType.DHUHR).triggerEpochMs)
        assertFalse(byPrayer.containsKey(PrayerType.ASR))
        assertEquals(todayTimes.maghribEpochMs, byPrayer.getValue(PrayerType.MAGHRIB).triggerEpochMs)
        assertEquals(todayTimes.ishaEpochMs, byPrayer.getValue(PrayerType.ISHA).triggerEpochMs)

        // Fallback works cleanly even if DB rows are null
        val fallbackTargets = scheduler.computeUpcomingAlarmTargets(
            today = null,
            tomorrow = null,
            alertConfigs = configs,
            preferences = prefs,
            nowEpochMs = nowMs,
        )
        assertEquals(4, fallbackTargets.size)
        assertTrue(fallbackTargets.all { it.triggerEpochMs > nowMs })
    }

    @Test
    fun justTriggeredPrayerNeverReschedulesSameOccurrenceEvenIfDeliveredSlightlyEarly() {
        val prefs = UserPreferences(timeZoneId = "Asia/Riyadh")
        val todayDate = CalendarDate(2026, 12, 3)
        val tomorrowDate = todayDate.plusDays(1)
        val todayTimes = calculator.calculateForPreferences(todayDate, prefs)
        val tomorrowTimes = calculator.calculateForPreferences(tomorrowDate, prefs)
        val configs = listOf(
            PrayerAlertConfigEntity(PrayerType.FAJR.key, "الفجر", 1, enabled = true),
            PrayerAlertConfigEntity(PrayerType.DHUHR.key, "الظهر", 2, enabled = true),
            PrayerAlertConfigEntity(PrayerType.ASR.key, "العصر", 3, enabled = true),
            PrayerAlertConfigEntity(PrayerType.MAGHRIB.key, "المغرب", 4, enabled = true),
            PrayerAlertConfigEntity(PrayerType.ISHA.key, "العشاء", 5, enabled = true),
        )

        // Simulate Android AlarmManager waking up 10 seconds BEFORE Dhuhr exact timestamp
        val earlyNowMs = todayTimes.dhuhrEpochMs - 10_000L
        val scheduler = PrayerAlertScheduler(app)
        val targets = scheduler.computeUpcomingAlarmTargets(
            today = todayTimes,
            tomorrow = tomorrowTimes,
            alertConfigs = configs,
            preferences = prefs,
            nowEpochMs = earlyNowMs,
            justTriggeredPrayerKey = PrayerType.DHUHR.key,
        ).associateBy { it.prayerType }

        assertEquals(tomorrowTimes.dhuhrEpochMs, targets.getValue(PrayerType.DHUHR).triggerEpochMs)
        assertEquals(todayTimes.asrEpochMs, targets.getValue(PrayerType.ASR).triggerEpochMs)
    }

    @Test
    fun receiverPostsFullScreenHighPriorityNotificationStartsServiceAndRecalculatesMissingSchedules() = runBlocking {
        Shadows.shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val container = app.appContainer
        container.prayerRepository.ensureDefaultAlertConfigs()
        container.prayerRepository.setPrayerAlertEnabled(PrayerType.DHUHR.key, true)
        container.preferencesRepository.setMeetingModeEnabled(false)

        val shadowApp = Shadows.shadowOf(app as Application)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = Shadows.shadowOf(notifManager)
        shadowApp.clearStartedServices()
        shadowAlarm.scheduledAlarms.clear()

        val prefs = UserPreferences(timeZoneId = "Africa/Cairo")
        val nowMs = System.currentTimeMillis()
        val today = CalendarDate.todayIn(prefs.timeZoneId, nowMs)
        val tomorrow = today.plusDays(1)

        val receiver = PrayerAlertReceiver()
        val intent = Intent(app, PrayerAlertReceiver::class.java).apply {
            action = PrayerAlertScheduler.ACTION_PRAYER_ALERT
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_KEY, PrayerType.DHUHR.key)
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_NAME_AR, PrayerType.DHUHR.displayNameAr)
            putExtra(PrayerAlertScheduler.EXTRA_CITY_NAME_AR, "القاهرة")
        }
        receiver.handlePrayerAlert(app, intent, nowEpochMs = nowMs)

        // 1. Foreground playback service started
        val serviceIntent = shadowApp.nextStartedService
        assertNotNull(serviceIntent)
        assertEquals(AdhanPlaybackService::class.java.name, serviceIntent!!.component?.className)
        assertEquals(PrayerType.DHUHR.key, serviceIntent.getStringExtra(AdhanPlaybackService.EXTRA_PRAYER_KEY))

        // 2. High-priority full-screen notification posted with Stop action
        val postedNotifs = shadowNotif.allNotifications
        assertTrue("Expected high-priority prayer notification", postedNotifs.isNotEmpty())
        val notif = postedNotifs.last()
        assertEquals(Notification.CATEGORY_ALARM, notif.category)
        assertNotNull("Expected fullScreenIntent on Adhan notification", notif.fullScreenIntent)
        assertEquals(Notification.VISIBILITY_PUBLIC, notif.visibility)
        assertTrue(notif.actions?.any { it.title?.toString() == "إيقاف الأذان" } == true)

        // 3. Today & tomorrow recalculated and upcoming alarms scheduled
        assertNotNull(
            container.prayerRepository.getPrayerTimeForDate(
                today.toIsoString(),
                UserPreferences().cityId,
                UserPreferences().calculationMethod,
                UserPreferences().asrMadhab,
            ),
        )
        assertNotNull(
            container.prayerRepository.getPrayerTimeForDate(
                tomorrow.toIsoString(),
                UserPreferences().cityId,
                UserPreferences().calculationMethod,
                UserPreferences().asrMadhab,
            ),
        )
        assertEquals(5, shadowAlarm.scheduledAlarms.size)
    }

    @Test
    fun oneMinuteTestAdhanSchedulesDedicatedAlarmAndTriggersAudioPlayback() = runBlocking {
        Shadows.shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        val shadowApp = Shadows.shadowOf(app as Application)
        shadowAlarm.scheduledAlarms.clear()
        shadowApp.clearStartedServices()

        val prefs = UserPreferences(cityNameAr = "مكة المكرمة")
        val nowMs = 1_796_280_000_000L
        val scheduler = PrayerAlertScheduler(app)
        val scheduledEpoch = scheduler.scheduleTestAdhanInOneMinute(prefs, nowEpochMs = nowMs)

        assertEquals(nowMs + 60_000L, scheduledEpoch)
        val testAlarm = shadowAlarm.scheduledAlarms.lastOrNull()
        assertNotNull(testAlarm)
        assertEquals(nowMs + 60_000L, testAlarm!!.triggerAtTime)

        val receiver = PrayerAlertReceiver()
        val testIntent = Intent(app, PrayerAlertReceiver::class.java).apply {
            action = PrayerAlertScheduler.ACTION_PRAYER_ALERT
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_KEY, PrayerType.DHUHR.key)
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_NAME_AR, "تجربة الأذان")
            putExtra(PrayerAlertScheduler.EXTRA_CITY_NAME_AR, "مكة المكرمة")
            putExtra(PrayerAlertScheduler.EXTRA_IS_TEST_ADHAN, true)
        }
        receiver.handlePrayerAlert(app, testIntent, nowEpochMs = scheduledEpoch!!)

        val startedService = shadowApp.nextStartedService
        assertNotNull(startedService)
        assertEquals(AdhanPlaybackService::class.java.name, startedService!!.component?.className)
        assertTrue(startedService.getBooleanExtra(AdhanPlaybackService.EXTRA_IS_TEST_ADHAN, false))
    }

    @Test
    fun bootReceiverReschedulesAllPrayersAfterRebootUpdateAndTimezoneChange() = runBlocking {
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        val receiver = PrayerBootReceiver()

        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
        ).forEach { action ->
            shadowAlarm.scheduledAlarms.clear()
            receiver.handleBootOrSystemChange(app, action)
            assertTrue(
                "Expected 5 prayer alarms rescheduled after $action",
                shadowAlarm.scheduledAlarms.size >= 5,
            )
        }
    }

    @Test
    fun readinessUiDisplaysArabicWarningsBatteryExemptionAndTestAdhanButton() {
        var testTriggered = false
        val statusState = androidx.compose.runtime.mutableStateOf(
            AdhanReadinessStatus(
                hasNotificationPermission = false,
                canScheduleExactAlarms = false,
                isIgnoringBatteryOptimizations = false,
            ),
        )

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                AdhanReadinessAndTestCard(
                    onScheduleTestAdhan = { testTriggered = true },
                    overrideReadinessStatus = statusState.value,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("adhan_notification_warning_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhan_grant_notifications_button")
            .assertIsDisplayed()
            .assertTextContains("السماح بالإشعارات")
        composeTestRule.onNodeWithTag("adhan_open_notifications_settings_button")
            .assertIsDisplayed()
            .assertTextContains("فتح إعدادات الإشعارات")

        composeTestRule.onNodeWithTag("adhan_exact_alarm_warning_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhan_exact_alarm_button")
            .assertIsDisplayed()
            .assertTextContains("تفعيل المنبهات الدقيقة للأذان")

        composeTestRule.onNodeWithTag("adhan_battery_optimization_button")
            .assertIsDisplayed()
            .assertTextContains("السماح بالعمل في الخلفية")

        composeTestRule.onNodeWithTag("adhan_test_one_minute_button")
            .assertIsDisplayed()
            .assertTextContains("تجربة الأذان بعد دقيقة")
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(testTriggered)
        composeTestRule.onNodeWithTag("adhan_test_one_minute_status")
            .assertTextContains("تم حجز تجربة الأذان", substring = true)

        // When battery optimization & permissions become granted, readiness card shows ready state
        statusState.value = AdhanReadinessStatus(
            hasNotificationPermission = true,
            canScheduleExactAlarms = true,
            isIgnoringBatteryOptimizations = true,
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("adhan_notification_warning_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("adhan_battery_exempted_badge").assertIsDisplayed()

        // Ensure ALL new Adhan readiness & test strings contain ZERO English letters
        val pureArabicResIds = listOf(
            R.string.adhan_readiness_title,
            R.string.adhan_readiness_subtitle,
            R.string.adhan_readiness_all_ready,
            R.string.adhan_notif_permission_title,
            R.string.adhan_notif_permission_warning,
            R.string.adhan_notif_grant_button,
            R.string.adhan_notif_settings_button,
            R.string.adhan_exact_alarm_title,
            R.string.adhan_exact_alarm_warning,
            R.string.adhan_exact_alarm_button,
            R.string.adhan_battery_title,
            R.string.adhan_battery_explanation,
            R.string.adhan_battery_button,
            R.string.adhan_battery_enabled_badge,
            R.string.adhan_test_one_minute_button,
            R.string.adhan_test_one_minute_hint,
            R.string.adhan_test_scheduled_feedback,
            R.string.adhan_alert_now_title,
            R.string.adhan_alert_open_app_button,
        )
        val latinRegex = Regex("[A-Za-z]")
        pureArabicResIds.forEach { resId ->
            val value = app.getString(resId)
            assertFalse("Adhan UI string contains Latin text: $value", latinRegex.containsMatchIn(value))
        }
    }
}
