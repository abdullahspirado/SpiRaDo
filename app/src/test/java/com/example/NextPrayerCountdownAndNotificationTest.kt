package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.NextPrayerInfo
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanReadinessStatus
import com.example.notifications.AdhanSystemStatusHelper
import com.example.notifications.NextPrayerForegroundService
import com.example.notifications.NextPrayerNotificationFormatter
import com.example.notifications.PrayerAlertReceiver
import com.example.notifications.PrayerAlertScheduler
import com.example.notifications.PrayerBootReceiver
import com.example.ui.components.AdhanReadinessAndTestCard
import com.example.ui.theme.NoorTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class NextPrayerCountdownAndNotificationTest {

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
    fun formatterRendersExactArabicCountdownStringsAndMinuteTicks() {
        val asrOneHourTwentyThree = NextPrayerInfo(
            prayerType = PrayerType.ASR,
            epochMs = 0L,
            remainingMs = (1 * 60 + 23) * 60_000L + 15_000L,
            isTomorrow = false,
        )
        assertEquals(
            "متبقي على صلاة العصر: ساعة و٢٣ دقيقة",
            NextPrayerNotificationFormatter.format(asrOneHourTwentyThree),
        )

        val underMinute = NextPrayerInfo(
            prayerType = PrayerType.FAJR,
            epochMs = 0L,
            remainingMs = 45_000L,
            isTomorrow = false,
        )
        assertEquals(
            "متبقي على صلاة الفجر: أقل من دقيقة",
            NextPrayerNotificationFormatter.format(underMinute),
        )

        val twoHoursFiveMin = NextPrayerInfo(
            prayerType = PrayerType.ISHA,
            epochMs = 0L,
            remainingMs = (2 * 60 + 5) * 60_000L,
            isTomorrow = false,
        )
        assertEquals(
            "متبقي على صلاة العشاء: ساعتان و٥ دقائق",
            NextPrayerNotificationFormatter.format(twoHoursFiveMin),
        )

        val threeHoursTwoMin = NextPrayerInfo(
            prayerType = PrayerType.DHUHR,
            epochMs = 0L,
            remainingMs = (3 * 60 + 2) * 60_000L,
            isTomorrow = false,
        )
        assertEquals(
            "متبقي على صلاة الظهر: ٣ ساعات ودقيقتان",
            NextPrayerNotificationFormatter.format(threeHoursTwoMin),
        )

        val nowZero = NextPrayerInfo(
            prayerType = PrayerType.MAGHRIB,
            epochMs = 0L,
            remainingMs = 0L,
            isTomorrow = false,
        )
        assertEquals(
            "حان وقت صلاة المغرب الآن",
            NextPrayerNotificationFormatter.format(nowZero),
        )

        // Minute boundary math
        assertEquals(45_000L, NextPrayerNotificationFormatter.millisUntilNextMinuteTick(60_015_000L))
        assertEquals(60_000L, NextPrayerNotificationFormatter.millisUntilNextMinuteTick(60_000_000L))

        val latinRegex = Regex("[A-Za-z]")
        listOf(
            NextPrayerNotificationFormatter.format(asrOneHourTwentyThree),
            NextPrayerNotificationFormatter.format(underMinute),
            NextPrayerNotificationFormatter.format(twoHoursFiveMin),
            NextPrayerNotificationFormatter.format(threeHoursTwoMin),
            NextPrayerNotificationFormatter.format(nowZero),
        ).forEach { rendered ->
            assertFalse("Countdown string contained Latin letters: $rendered", latinRegex.containsMatchIn(rendered))
        }
    }

    @Test
    fun schedulerCreatesHighImportanceSoundAdhanV3ChannelAndSilentLowNextPrayerChannel() {
        val scheduler = PrayerAlertScheduler(app)
        scheduler.ensureNotificationChannels()

        val manager = app.getSystemService(NotificationManager::class.java)
        val adhanV3 = manager.getNotificationChannel(PrayerAlertScheduler.CHANNEL_ADHAN_HEADSUP_V3)
        assertNotNull("Expected new CHANNEL_ADHAN_HEADSUP_V3 channel", adhanV3)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, adhanV3.importance)
        assertNotNull("High-importance Adhan channel must have sound so Android SystemUI shows heads-up", adhanV3.sound)
        assertTrue(adhanV3.shouldVibrate())
        assertEquals(Notification.VISIBILITY_PUBLIC, adhanV3.lockscreenVisibility)

        val nextPrayerChannel = manager.getNotificationChannel(PrayerAlertScheduler.CHANNEL_NEXT_PRAYER_ONGOING)
        assertNotNull("Expected silent CHANNEL_NEXT_PRAYER_ONGOING channel", nextPrayerChannel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, nextPrayerChannel.importance)
        assertNull("Ongoing countdown channel must be silent", nextPrayerChannel.sound)
        assertFalse("Ongoing countdown channel must not vibrate", nextPrayerChannel.shouldVibrate())
    }

    @Test
    fun oneMinuteTestAdhanPostsOngoingHeadsUpV3NotificationInSystemShade() = runBlocking {
        Shadows.shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.appContainer.prayerRepository.ensureDefaultAlertConfigs()
        app.appContainer.preferencesRepository.setMeetingModeEnabled(false)

        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = Shadows.shadowOf(notifManager)
        shadowNotif.allNotifications.clear()

        val testIntent = Intent(app, PrayerAlertReceiver::class.java).apply {
            action = PrayerAlertScheduler.ACTION_PRAYER_ALERT
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_KEY, PrayerType.DHUHR.key)
            putExtra(PrayerAlertScheduler.EXTRA_PRAYER_NAME_AR, "تجربة الأذان")
            putExtra(PrayerAlertScheduler.EXTRA_CITY_NAME_AR, "القاهرة")
            putExtra(PrayerAlertScheduler.EXTRA_IS_TEST_ADHAN, true)
        }
        PrayerAlertReceiver().handlePrayerAlert(app, testIntent, nowEpochMs = System.currentTimeMillis())

        val posted = shadowNotif.getNotification(AdhanPlaybackService.NOTIFICATION_ID)
        assertNotNull("Test Adhan must post notification using shared AdhanPlaybackService.NOTIFICATION_ID", posted)
        assertEquals(PrayerAlertScheduler.CHANNEL_ADHAN_PLAYBACK, posted!!.channelId)
        val playbackChannel = notifManager.getNotificationChannel(PrayerAlertScheduler.CHANNEL_ADHAN_PLAYBACK)
        assertNotNull(playbackChannel)
        assertNull("Adhan playback notification channel must be silent so no ding plays over Adhan", playbackChannel.sound)
        assertTrue((posted.flags and Notification.FLAG_ONGOING_EVENT) != 0)
        assertNotNull(posted.fullScreenIntent)
        assertTrue(posted.actions?.any { it.title?.toString() == "إيقاف الأذان" } == true)
    }

    @Test
    fun nextPrayerNotificationDefaultsTruePersistsToggleBuildsOngoingNotificationAndDeepLinks() = runBlocking {
        Shadows.shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val repo = app.appContainer.preferencesRepository

        // Enabled by default
        assertTrue(repo.preferencesFlow.first().nextPrayerNotificationEnabled)
        repo.setNextPrayerNotificationEnabled(false)
        assertFalse(repo.preferencesFlow.first().nextPrayerNotificationEnabled)
        repo.setNextPrayerNotificationEnabled(true)
        assertTrue(repo.preferencesFlow.first().nextPrayerNotificationEnabled)

        val notification = NextPrayerForegroundService.buildNotification(
            context = app,
            bodyAr = "متبقي على صلاة العصر: ساعة و٢٣ دقيقة",
        )
        assertEquals(PrayerAlertScheduler.CHANNEL_NEXT_PRAYER_ONGOING, notification.channelId)
        assertEquals("الصلاة القادمة", notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(
            "متبقي على صلاة العصر: ساعة و٢٣ دقيقة",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
        )
        assertNotNull("Persistent prayer notification should attach custom RemoteViews", notification.contentView)
        assertTrue(
            "Ongoing notification should contain Play Adhan action",
            notification.actions?.any { it.title?.toString() == "شغّل الأذان" } == true,
        )
        assertEquals(app.getColor(R.color.hoda_notification_bg), notification.color)
        assertTrue((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0)
        assertTrue((notification.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0)
        assertNotNull(notification.contentIntent)
        val launchedIntent = Shadows.shadowOf(notification.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, launchedIntent.component?.className)
        assertTrue(launchedIntent.getBooleanExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, false))

        // Sync starts foreground service when enabled & permission granted
        val shadowApp = Shadows.shadowOf(app as Application)
        shadowApp.clearStartedServices()
        val prefs = UserPreferences(nextPrayerNotificationEnabled = true)
        val todayDate = CalendarDate(2026, 12, 3)
        val today = calculator.calculateForPreferences(todayDate, prefs)
        val tomorrow = calculator.calculateForPreferences(todayDate.plusDays(1), prefs)
        NextPrayerForegroundService.sync(
            context = app,
            enabled = true,
            preferences = prefs,
            today = today,
            tomorrow = tomorrow,
            nowEpochMs = today.dhuhrEpochMs - 3_600_000L,
        )
        val started = shadowApp.nextStartedService
        assertNotNull(started)
        assertEquals(NextPrayerForegroundService::class.java.name, started!!.component?.className)
        assertEquals(NextPrayerForegroundService.ACTION_START_OR_UPDATE, started.action)

        // Boot receiver syncs NextPrayerForegroundService alongside prayer alarms
        shadowApp.clearStartedServices()
        PrayerBootReceiver().handleBootOrSystemChange(app, Intent.ACTION_BOOT_COMPLETED)
        var foundNextPrayerServiceAfterBoot = false
        while (true) {
            val svc = shadowApp.nextStartedService ?: break
            if (svc.component?.className == NextPrayerForegroundService::class.java.name) {
                foundNextPrayerServiceAfterBoot = true
                break
            }
        }
        assertTrue("Boot receiver should restart NextPrayerForegroundService", foundNextPrayerServiceAfterBoot)
    }

    @Test
    fun readinessUiShowsNotificationIndicatorPermanentDenialGuidanceAndNextPrayerSwitchInPureArabic() {
        val statusState = mutableStateOf(
            AdhanReadinessStatus(
                hasNotificationPermission = true,
                canScheduleExactAlarms = true,
                isIgnoringBatteryOptimizations = true,
                isNotificationPermanentlyDenied = false,
            ),
        )
        val nextPrayerEnabled = mutableStateOf(true)

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                AdhanReadinessAndTestCard(
                    onScheduleTestAdhan = {},
                    overrideReadinessStatus = statusState.value,
                    nextPrayerNotificationEnabled = nextPrayerEnabled.value,
                    onToggleNextPrayerNotification = { nextPrayerEnabled.value = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Always-visible indicator when enabled
        composeTestRule.onNodeWithTag("adhan_notif_status_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhan_notif_status_text").assertTextContains("الإشعارات مفعلة")
        composeTestRule.onNodeWithTag("adhan_status_open_settings_button")
            .assertIsDisplayed()
            .assertTextContains("فتح إعدادات التطبيق")

        // Next prayer toggle starts ON and can be toggled
        composeTestRule.onNodeWithTag("next_prayer_notif_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("next_prayer_notif_switch").assertIsOn().performClick()
        composeTestRule.waitForIdle()
        assertFalse(nextPrayerEnabled.value)
        composeTestRule.onNodeWithTag("next_prayer_notif_switch").assertIsOff()

        // Permanently denied state shows disabled badge, explanation message, and App Settings button
        statusState.value = AdhanReadinessStatus(
            hasNotificationPermission = false,
            canScheduleExactAlarms = true,
            isIgnoringBatteryOptimizations = true,
            isNotificationPermanentlyDenied = true,
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("adhan_notif_status_text").assertTextContains("الإشعارات غير مفعلة")
        composeTestRule.onNodeWithTag("adhan_notification_warning_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhan_notif_warning_message")
            .assertTextContains("تم رفض إذن الإشعارات نهائيًا", substring = true)
        composeTestRule.onNodeWithTag("adhan_open_app_settings_button")
            .assertIsDisplayed()
            .assertTextContains("فتح إعدادات التطبيق")
        composeTestRule.onNodeWithTag("adhan_grant_notifications_button").assertDoesNotExist()

        // Mark requested helper persists across reads
        AdhanSystemStatusHelper.markNotificationPermissionRequested(app)
        assertTrue(AdhanSystemStatusHelper.wasNotificationPermissionRequested(app))

        // Verify ALL new strings are pure Arabic (zero Latin letters)
        val pureArabicIds = listOf(
            R.string.adhan_notif_status_enabled,
            R.string.adhan_notif_status_disabled,
            R.string.adhan_notif_permanently_denied_message,
            R.string.adhan_open_app_settings_button,
            R.string.next_prayer_notif_title,
            R.string.next_prayer_notif_toggle_title,
            R.string.next_prayer_notif_toggle_desc,
            R.string.next_prayer_channel_name,
            R.string.next_prayer_channel_desc,
        )
        val latinRegex = Regex("[A-Za-z]")
        pureArabicIds.forEach { resId ->
            val value = app.getString(resId)
            assertFalse("New UI/notification string contains Latin letters: $value", latinRegex.containsMatchIn(value))
        }
    }

    @Test
    fun sunriseBetweenFajrAndSunriseShowsRemainingOnSunriseThenReturnsToDhuhr() {
        val prefs = UserPreferences()
        val today = calculator.calculateForPreferences(CalendarDate(2026, 12, 3), prefs)
        val tomorrow = calculator.calculateForPreferences(CalendarDate(2026, 12, 4), prefs)

        val afterFajrIqamahBeforeSunrise = today.fajrEpochMs + 25 * 60_000L
        assertTrue(afterFajrIqamahBeforeSunrise < today.sunriseEpochMs)
        val sunriseContent = NextPrayerNotificationFormatter.formatContentForSchedule(
            today = today,
            tomorrow = tomorrow,
            preferences = prefs,
            nowEpochMs = afterFajrIqamahBeforeSunrise,
        )
        assertNotNull(sunriseContent)
        assertEquals("متبقي على الشروق", sunriseContent!!.titleAr)
        assertTrue(sunriseContent.bodyAr.startsWith("متبقي على الشروق:"))
        assertEquals(PrayerType.FAJR, sunriseContent.adhanTargetPrayer)

        val afterSunrise = today.sunriseEpochMs + 5 * 60_000L
        val dhuhrContent = NextPrayerNotificationFormatter.formatContentForSchedule(
            today = today,
            tomorrow = tomorrow,
            preferences = prefs,
            nowEpochMs = afterSunrise,
        )
        assertNotNull(dhuhrContent)
        assertEquals("الصلاة القادمة", dhuhrContent!!.titleAr)
        assertTrue(dhuhrContent.bodyAr.contains("الظهر"))
    }

    @Test
    fun sunriseReminderDefaultsEnabledUsesBundledToneAndFiresOncePerDay() = runBlocking {
        Shadows.shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val repo = app.appContainer.preferencesRepository
        assertTrue(repo.preferencesFlow.first().sunriseAlertEnabled)

        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = Shadows.shadowOf(notifManager)
        shadowNotif.allNotifications.clear()

        val scheduler = com.example.notifications.SunriseReminderScheduler(app)
        scheduler.ensureNotificationChannel()
        val channel = notifManager.getNotificationChannel(com.example.notifications.SunriseReminderScheduler.CHANNEL_SUNRISE_ALERT)
        assertNotNull(channel)
        assertTrue(
            "Sunrise channel must use bundled offline sunrise_chime raw resource",
            channel.sound?.toString()?.contains(R.raw.sunrise_chime.toString()) == true,
        )

        val nowMs = CalendarDate(2026, 12, 30).let {
            calculator.calculateForPreferences(it, UserPreferences()).sunriseEpochMs
        }
        val receiver = com.example.notifications.SunriseReminderReceiver()
        receiver.handleSunriseAlert(app, nowEpochMs = nowMs)

        val posted = shadowNotif.getNotification(com.example.notifications.SunriseReminderScheduler.NOTIFICATION_ID)
        assertNotNull("Expected Sunrise notification", posted)
        assertEquals("الشروق", posted!!.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("وقت صلاة الضحى", posted.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())

        // Second trigger on same day must NOT repost
        notifManager.cancelAll()
        receiver.handleSunriseAlert(app, nowEpochMs = nowMs + 60_000L)
        assertEquals(
            "Sunrise alert must not repeat on the same date",
            null,
            shadowNotif.getNotification(com.example.notifications.SunriseReminderScheduler.NOTIFICATION_ID),
        )
    }

    @Test
    fun iqamahCountdownShowsInOngoingNotificationWithDefaultDurationsAndPersistsEdits() = runBlocking {
        val repo = app.appContainer.preferencesRepository
        val initial = repo.preferencesFlow.first().iqamahDurations
        assertEquals(20, initial.fajrMinutes)
        assertEquals(15, initial.dhuhrMinutes)
        assertEquals(15, initial.asrMinutes)
        assertEquals(10, initial.maghribMinutes)
        assertEquals(15, initial.ishaMinutes)

        val prefs = UserPreferences()
        val today = calculator.calculateForPreferences(CalendarDate(2026, 12, 3), prefs)
        val tomorrow = calculator.calculateForPreferences(CalendarDate(2026, 12, 4), prefs)

        // 28 seconds after Dhuhr enters => 14:32 remaining -> "الإقامة بعد ١٤:٣٢"
        val duringDhuhrIqamah = today.dhuhrEpochMs + 28_000L
        val iqamahContent = NextPrayerNotificationFormatter.formatContentForSchedule(
            today = today,
            tomorrow = tomorrow,
            preferences = prefs,
            nowEpochMs = duringDhuhrIqamah,
        )
        assertNotNull(iqamahContent)
        assertTrue(iqamahContent!!.isIqamahActive)
        assertEquals("الإقامة", iqamahContent.titleAr)
        assertEquals("الإقامة بعد ١٤:٣٢", iqamahContent.bodyAr)
        assertEquals(PrayerType.DHUHR, iqamahContent.adhanTargetPrayer)

        // After 15 minutes end => reverts to next prayer (Asr)
        val afterDhuhrIqamah = today.dhuhrEpochMs + 15 * 60_000L + 1_000L
        val afterContent = NextPrayerNotificationFormatter.formatContentForSchedule(
            today = today,
            tomorrow = tomorrow,
            preferences = prefs,
            nowEpochMs = afterDhuhrIqamah,
        )
        assertNotNull(afterContent)
        assertFalse(afterContent!!.isIqamahActive)
        assertEquals("الصلاة القادمة", afterContent.titleAr)
        assertTrue(afterContent.bodyAr.contains("العصر"))

        // Persist custom Maghrib duration
        repo.setIqamahMinutesForPrayer(PrayerType.MAGHRIB, 7)
        assertEquals(7, repo.preferencesFlow.first().iqamahDurations.maghribMinutes)
        repo.setIqamahMinutesForPrayer(PrayerType.MAGHRIB, 10)
    }

    @Test
    fun iqamahAlertFiresOncePerPrayerWithGentleChime() = runBlocking {
        Shadows.shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = Shadows.shadowOf(notifManager)
        notifManager.cancelAll()

        val scheduler = com.example.notifications.IqamahAlertScheduler(app)
        scheduler.ensureNotificationChannel()
        val channel = notifManager.getNotificationChannel(com.example.notifications.IqamahAlertScheduler.CHANNEL_IQAMAH_ALERT)
        assertNotNull(channel)
        assertTrue(
            "Iqamah channel must use bundled short gentle chime",
            channel.sound?.toString()?.contains(R.raw.sunrise_chime.toString()) == true,
        )

        val receiver = com.example.notifications.IqamahAlertReceiver()
        val intent = Intent(app, com.example.notifications.IqamahAlertReceiver::class.java).apply {
            action = com.example.notifications.IqamahAlertScheduler.ACTION_IQAMAH_ALERT
            putExtra(com.example.notifications.IqamahAlertScheduler.EXTRA_PRAYER_KEY, PrayerType.DHUHR.key)
            putExtra(com.example.notifications.IqamahAlertScheduler.EXTRA_EVENT_KEY, "2026-12-30:DHUHR")
        }
        receiver.handleIqamahAlert(app, intent)

        val posted = shadowNotif.getNotification(com.example.notifications.IqamahAlertScheduler.NOTIFICATION_ID)
        assertNotNull("Expected Iqamah notification", posted)
        assertEquals("الإقامة", posted!!.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("قد قامت الصلاة", posted.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())

        // Repeat with same event key must NOT repost
        notifManager.cancelAll()
        receiver.handleIqamahAlert(app, intent)
        assertEquals(
            "Iqamah alert must not repeat for the same prayer event",
            null,
            shadowNotif.getNotification(com.example.notifications.IqamahAlertScheduler.NOTIFICATION_ID),
        )
    }
}
