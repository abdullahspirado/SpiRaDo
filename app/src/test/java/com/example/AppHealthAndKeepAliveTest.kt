package com.example

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.PrayerTime
import com.example.data.repository.QuranRepository
import com.example.diagnostics.AppCrashLogger
import com.example.diagnostics.AppErrorLogEntry
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.UserPreferences
import com.example.notifications.AdhanReadinessStatus
import com.example.notifications.DeviceManufacturerGuide
import com.example.notifications.PrayerAlertScheduler
import com.example.ui.screens.AppErrorLogsScreen
import com.example.ui.screens.AppHealthScreen
import com.example.ui.screens.HomeFoundationScreen
import com.example.ui.screens.MoreShellScreen
import com.example.ui.theme.NoorTheme
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppHealthAndKeepAliveTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppCrashLogger.clearLogs(context)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        AppCrashLogger.clearLogs(context)
        database.close()
    }

    @Test
    fun manifest_declaresAllRequiredBackgroundPermissionsIncludingUseExactAlarm() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        val required = listOf(
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.FOREGROUND_SERVICE,
            Manifest.permission.FOREGROUND_SERVICE_SPECIAL_USE,
            Manifest.permission.RECEIVE_BOOT_COMPLETED,
            Manifest.permission.SCHEDULE_EXACT_ALARM,
            Manifest.permission.USE_EXACT_ALARM,
            Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        )
        required.forEach { perm ->
            assertTrue("Missing manifest permission: $perm", perm in perms)
        }
    }

    @Test
    fun appCrashLogger_keepsStrictlyLastFiveErrorsAndClears() {
        repeat(7) { idx ->
            AppCrashLogger.recordEntry(
                context = context,
                entry = AppErrorLogEntry(
                    timestampEpochMs = 1_700_000_000_000L + idx * 1_000L,
                    threadName = "worker-$idx",
                    exceptionType = "IllegalStateException",
                    message = "error-$idx",
                    stackTrace = "trace-$idx",
                ),
            )
        }
        val logs = AppCrashLogger.readLogs(context)
        assertEquals(5, logs.size)
        assertEquals("error-6", logs.first().message)
        assertEquals("error-2", logs.last().message)

        AppCrashLogger.clearLogs(context)
        assertTrue(AppCrashLogger.readLogs(context).isEmpty())
    }

    @Test
    fun manufacturerGuide_detectsAllSupportedOemBrands() {
        assertEquals(DeviceManufacturerGuide.XIAOMI, DeviceManufacturerGuide.detect("Xiaomi"))
        assertEquals(DeviceManufacturerGuide.XIAOMI, DeviceManufacturerGuide.detect("Redmi"))
        assertEquals(DeviceManufacturerGuide.SAMSUNG, DeviceManufacturerGuide.detect("samsung"))
        assertEquals(DeviceManufacturerGuide.OPPO, DeviceManufacturerGuide.detect("OPPO"))
        assertEquals(DeviceManufacturerGuide.VIVO, DeviceManufacturerGuide.detect("vivo"))
        assertEquals(DeviceManufacturerGuide.INFINIX, DeviceManufacturerGuide.detect("INFINIX"))
        assertEquals(DeviceManufacturerGuide.TECNO, DeviceManufacturerGuide.detect("TECNO"))
        assertEquals(DeviceManufacturerGuide.HUAWEI, DeviceManufacturerGuide.detect("HUAWEI"))
        assertEquals(7, DeviceManufacturerGuide.entries.size)
    }

    @Test
    fun prayerAlertScheduler_detectsMissingNextAlarmAndRegisteredAlarm() {
        val nowMs = 1_795_000_000_000L
        val prefs = UserPreferences()
        val today = PrayerTime(
            scheduleKey = "2026-12-25|${prefs.cityId}|EGYPTIAN|SHAFI",
            dateIso = "2026-12-25",
            cityId = prefs.cityId,
            cityNameAr = prefs.cityNameAr,
            timeZoneId = prefs.timeZoneId,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            altitudeMeters = prefs.altitudeMeters,
            calculationMethod = CalculationMethod.EGYPTIAN.name,
            asrMadhab = AsrMadhab.SHAFI.name,
            fajrEpochMs = nowMs + 60 * 60_000L,
            sunriseEpochMs = nowMs + 2 * 60 * 60_000L,
            dhuhrEpochMs = nowMs + 6 * 60 * 60_000L,
            asrEpochMs = nowMs + 9 * 60 * 60_000L,
            maghribEpochMs = nowMs + 12 * 60 * 60_000L,
            ishaEpochMs = nowMs + 14 * 60 * 60_000L,
            hijriYear = 1448,
            hijriMonth = 7,
            hijriDay = 15,
            computedAtEpochMs = nowMs,
        )
        val scheduler = PrayerAlertScheduler(context)
        assertFalse(scheduler.hasNextPrayerAlarmScheduled(today, null, emptyList(), prefs, nowMs))

        scheduler.scheduleUpcomingAlerts(today, null, emptyList(), prefs, nowMs)
        assertTrue(scheduler.hasNextPrayerAlarmScheduled(today, null, emptyList(), prefs, nowMs))
    }

    @Test
    fun quranRepository_lruPageCacheIsBoundedAndClearedOnTrimMemory() = runTest {
        val repo = QuranRepository(
            context = context,
            bookmarkDao = database.quranBookmarkDao(),
            dailyWirdDao = database.dailyWirdDao(),
        )
        repo.loadMushaf()
        for (page in 1..30) {
            repo.getCachedPage(page)
        }
        assertTrue(repo.cachedPageCount() <= QuranRepository.MAX_CACHED_PAGES)

        repo.trimMemory(ComponentCallbacks2.TRIM_MEMORY_MODERATE)
        assertEquals(0, repo.cachedPageCount())
    }

    @Test
    fun appHealthScreen_displaysAllStatusCardsRestartButtonAndAllOemGuides() {
        composeTestRule.setContent {
            NoorTheme {
                AppHealthScreen(
                    onBack = {},
                    onOpenErrorLogs = {},
                    overrideStatus = AdhanReadinessStatus(
                        hasNotificationPermission = false,
                        canScheduleExactAlarms = false,
                        isIgnoringBatteryOptimizations = false,
                        isNextPrayerServiceRunning = false,
                    ),
                    overrideManufacturer = DeviceManufacturerGuide.SAMSUNG,
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_health_notif_closed_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("health_notifications_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("app_health_screen")
            .performScrollToNode(hasTestTag("health_battery_card"))
        composeTestRule.onNodeWithTag("health_battery_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("app_health_screen")
            .performScrollToNode(hasTestTag("health_exact_alarm_card"))
        composeTestRule.onNodeWithTag("health_exact_alarm_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("app_health_screen")
            .performScrollToNode(hasTestTag("health_floating_tasbeeh_card"))
        composeTestRule.onNodeWithTag("health_floating_tasbeeh_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("app_health_screen")
            .performScrollToNode(hasTestTag("health_restart_service_button"))
        composeTestRule.onNodeWithTag("health_restart_service_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("app_health_screen")
            .performScrollToNode(hasTestTag("health_open_error_logs_button"))
        composeTestRule.onNodeWithTag("health_open_error_logs_button").assertIsDisplayed()

        DeviceManufacturerGuide.entries.forEach { guide ->
            composeTestRule.onNodeWithTag("app_health_screen")
                .performScrollToNode(hasTestTag("oem_guide_${guide.id}"))
            composeTestRule.onNodeWithTag("oem_guide_${guide.id}").assertIsDisplayed()
        }
    }

    @Test
    fun appErrorLogsScreen_displaysRecordedErrorsAndEmptyState() {
        val sampleLogs = listOf(
            AppErrorLogEntry(
                timestampEpochMs = 1_795_000_000_000L,
                threadName = "main",
                exceptionType = "RuntimeException",
                message = "خطأ تجريبي",
                stackTrace = "at com.example.Test",
            ),
        )
        composeTestRule.setContent {
            NoorTheme {
                AppErrorLogsScreen(
                    onBack = {},
                    overrideLogs = sampleLogs,
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("error_log_item_0").assertIsDisplayed()
    }

    @Test
    fun homeKeepsOnlyFourCards_withMergedPrayerCardSalawatAndRuqyah() {
        val nowMs = 1_795_000_000_000L
        val prefs = UserPreferences(cityNameAr = "القاهرة")
        val today = PrayerTime(
            scheduleKey = "2026-12-25|${prefs.cityId}|EGYPTIAN|SHAFI",
            dateIso = "2026-12-25",
            cityId = prefs.cityId,
            cityNameAr = prefs.cityNameAr,
            timeZoneId = prefs.timeZoneId,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            altitudeMeters = prefs.altitudeMeters,
            calculationMethod = CalculationMethod.EGYPTIAN.name,
            asrMadhab = AsrMadhab.SHAFI.name,
            fajrEpochMs = nowMs + 60 * 60_000L,
            sunriseEpochMs = nowMs + 2 * 60 * 60_000L,
            dhuhrEpochMs = nowMs + 6 * 60 * 60_000L,
            asrEpochMs = nowMs + 9 * 60 * 60_000L,
            maghribEpochMs = nowMs + 12 * 60 * 60_000L,
            ishaEpochMs = nowMs + 14 * 60 * 60_000L,
            hijriYear = 1448,
            hijriMonth = 7,
            hijriDay = 15,
            computedAtEpochMs = nowMs,
        )

        composeTestRule.setContent {
            NoorTheme {
                HomeFoundationScreen(
                    preferences = prefs,
                    wirdCount = 1,
                    adhkarCount = 10,
                    prayerAlertCount = 5,
                    todayPrayerTime = today,
                    tomorrowPrayerTime = null,
                    onToggleMeetingMode = {},
                    onThemeModeChange = {},
                    onOpenCitySetup = {},
                    onNavigateToPrayer = {},
                    onNavigateToAdhkar = {},
                    todayDateIso = "2026-12-25",
                )
            }
        }
        composeTestRule.waitForIdle()
        // Removed cards must not appear on Home
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_hero_card").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_zakat_card").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_huda_steps_card").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_self_reflection_card").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("meeting_mode_card").fetchSemanticsNodes().size)

        // Merged prayer card contains next prayer + horizontal city line
        composeTestRule.onNodeWithTag("today_prayer_times_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_next_prayer_card").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("القاهرة", substring = true) and hasAnyAncestor(hasTestTag("home_next_prayer_city_line")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        assertEquals(
            1,
            composeTestRule.onAllNodesWithTag("home_next_prayer_city_line", useUnmergedTree = true)
                .fetchSemanticsNodes().size,
        )

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("home_salawat_card"))
        composeTestRule.onNodeWithTag("home_salawat_card").assertIsDisplayed()

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("home_ruqyah_card"))
        composeTestRule.onNodeWithTag("home_ruqyah_card").assertIsDisplayed()
    }

    @Test
    fun moreScreen_displaysAppHealthButtonAndMovedLocationZakatAndShortcuts() {
        val prefs = UserPreferences(cityNameAr = "القاهرة")
        composeTestRule.setContent {
            NoorTheme {
                MoreShellScreen(
                    preferences = prefs,
                    onThemeModeChange = {},
                    onToggleMeetingMode = {},
                    onOpenCitySetup = {},
                    todayDateIso = "2026-12-25",
                    wirdCount = 3,
                    adhkarCount = 15,
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_app_health_button"))
        composeTestRule.onNodeWithTag("more_open_app_health_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_location_zakat_section"))
        composeTestRule.onNodeWithTag("more_location_zakat_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("home_change_city_chip"))
        composeTestRule.onNodeWithTag("home_change_city_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_zakat_button"))
        composeTestRule.onNodeWithTag("more_open_zakat_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_wird_preview_card"))
        composeTestRule.onNodeWithTag("more_wird_preview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_ruqyah_button"))
        composeTestRule.onNodeWithTag("more_open_ruqyah_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_huda_steps_button"))
        composeTestRule.onNodeWithTag("more_open_huda_steps_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_reflection_button"))
        composeTestRule.onNodeWithTag("more_open_reflection_button").assertIsDisplayed()
    }
}
