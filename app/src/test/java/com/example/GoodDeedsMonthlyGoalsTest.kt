package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.local.entities.PrayerTime
import com.example.data.preferences.GoodDeedsStore
import com.example.domain.gooddeeds.ArchivedGoodDeedsMonth
import com.example.domain.gooddeeds.GoodDeedsArchiveEntry
import com.example.domain.gooddeeds.GoodDeedsFormatters
import com.example.domain.gooddeeds.GoodDeedsPlanner
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.notifications.GoodDeedsReminderScheduler
import com.example.ui.LocationSyncState
import com.example.ui.screens.GoodDeedsArchiveScreen
import com.example.ui.screens.GoodDeedsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.hoda.HodaTheme
import java.io.File
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class GoodDeedsMonthlyGoalsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun newTempPrefsFile(prefix: String): File {
        val dir = File(context.cacheDir, "good_deeds_test_${System.nanoTime()}").apply { mkdirs() }
        return File(dir, "$prefix.preferences_pb")
    }

    private fun createStore(prefsFile: File, scope: CoroutineScope): GoodDeedsStore {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { prefsFile },
        )
        return GoodDeedsStore(context = context, dataStore = dataStore)
    }

    private fun samplePrayerTime(dateIso: String, ishaEpochMs: Long): PrayerTime = PrayerTime(
        scheduleKey = "$dateIso|cairo|EGYPT|SHAFI",
        dateIso = dateIso,
        cityId = "cairo",
        cityNameAr = "القاهرة",
        timeZoneId = "Africa/Cairo",
        latitude = 30.0444,
        longitude = 31.2357,
        altitudeMeters = 23.0,
        calculationMethod = "EGYPT",
        asrMadhab = "SHAFI",
        fajrEpochMs = ishaEpochMs - 14 * 3_600_000L,
        sunriseEpochMs = ishaEpochMs - 12 * 3_600_000L,
        dhuhrEpochMs = ishaEpochMs - 7 * 3_600_000L,
        asrEpochMs = ishaEpochMs - 4 * 3_600_000L,
        maghribEpochMs = ishaEpochMs - 1 * 3_600_000L,
        ishaEpochMs = ishaEpochMs,
        hijriYear = 1448,
        hijriMonth = 6,
        hijriDay = 15,
        computedAtEpochMs = ishaEpochMs - 20 * 3_600_000L,
    )

    // 1. Asset loading: 12 categories, 100 unique items, zero empty titles/how_to
    @Test
    fun catalogAsset_loads12CategoriesAnd100UniqueItems() = runBlocking {
        val prefsFile = newTempPrefsFile("catalog")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = createStore(prefsFile, scope)
            val catalog = store.loadCatalog()

            assertEquals(12, catalog.categories.size)
            assertEquals(100, catalog.items.size)
            assertEquals(100, catalog.items.map { it.id }.toSet().size)
            val categoryIds = catalog.categories.map { it.id }.toSet()
            assertEquals(12, categoryIds.size)

            catalog.items.forEach { item ->
                assertTrue("Title empty for ${item.id}", item.titleAr.isNotBlank())
                assertTrue("how_to empty for ${item.id}", item.howToAr.isNotBlank())
                assertTrue("Unknown category ${item.categoryId} for ${item.id}", item.categoryId in categoryIds)
            }
        } finally {
            scope.cancel()
            prefsFile.parentFile?.deleteRecursively()
        }
    }

    // 2. Monthly plan generation (60 unique goals, 2/day, 28-day Feb keeps all 60) + persistence across restarts
    @Test
    fun monthlyPlan_generates60UniqueGoalsAndPersistsAcrossRestart() = runBlocking {
        val prefsFile = newTempPrefsFile("persist_plan")
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val firstIds: List<String>
        try {
            val store1 = createStore(prefsFile, scope1)
            val catalog = store1.loadCatalog()

            // Verify 28-day February keeps all 60 unique goals clamped to days 1..28
            val febPlan = GoodDeedsPlanner.generateMonthlyPlan(
                catalog = catalog,
                year = 2026,
                month = 2,
                nowEpochMs = 1_000L,
                random = Random(42),
            )
            assertEquals(60, febPlan.totalGoals)
            assertEquals(60, febPlan.goals.size)
            assertEquals(60, febPlan.goals.map { it.id }.toSet().size)
            febPlan.goals.forEach { goal ->
                val date = CalendarDate.tryParseIso(goal.originalDateIso)
                assertNotNull(date)
                assertEquals(2026, date!!.year)
                assertEquals(2, date.month)
                assertTrue(date.day in 1..28)
            }
            // Days 1..27 each receive exactly 2 goals
            val countsByDay = febPlan.goals.groupingBy { it.originalDateIso }.eachCount()
            for (day in 1..27) {
                assertEquals(2, countsByDay[CalendarDate(2026, 2, day).toIsoString()])
            }

            // Persist December 2026 plan in DataStore
            val created = store1.ensurePlanForDate(
                todayDate = CalendarDate(2026, 12, 1),
                nowEpochMs = 10_000L,
                random = Random(7),
            )
            assertEquals("2026-12", created.monthKey)
            assertEquals(60, created.goals.size)
            assertEquals(60, created.goals.map { it.id }.toSet().size)
            firstIds = created.goals.map { it.id }
        } finally {
            scope1.cancel()
        }

        // Simulate app restart with a new DataStore instance backed by the same file
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store2 = createStore(prefsFile, scope2)
            val reloaded = store2.ensurePlanForDate(
                todayDate = CalendarDate(2026, 12, 3),
                nowEpochMs = 20_000L,
                random = Random(999), // different seed must NOT change active month plan
            )
            assertEquals("2026-12", reloaded.monthKey)
            assertEquals(firstIds, reloaded.goals.map { it.id })
        } finally {
            scope2.cancel()
            prefsFile.parentFile?.deleteRecursively()
        }
    }

    // 3. Rollover/postponement: unfinished day-1 goals move to day-2; displayedGoals strictly 2; others queued
    @Test
    fun rollover_postponesUnfinishedGoalsAndKeepsDisplayStrictly2() = runBlocking {
        val prefsFile = newTempPrefsFile("rollover")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = createStore(prefsFile, scope)
            val day1 = CalendarDate(2026, 12, 1)
            val day2 = CalendarDate(2026, 12, 2)
            val initialPlan = store.ensurePlanForDate(day1, nowEpochMs = 1_000L, random = Random(123))
            val day1Goals = initialPlan.goals.filter { it.originalDateIso == day1.toIsoString() }
            assertEquals(2, day1Goals.size)

            // Move to day 2 without completing day 1 goals
            val rolledPlan = store.ensurePlanForDate(day2, nowEpochMs = 2_000L, random = Random(123))
            assertEquals(60, rolledPlan.totalGoals)
            val movedDay1Goals = rolledPlan.goals.filter { it.id in day1Goals.map { g -> g.id } }
            movedDay1Goals.forEach { goal ->
                assertEquals(day2.toIsoString(), goal.assignedDateIso)
                assertEquals(day1.toIsoString(), goal.carriedOverFromDateIso)
                assertTrue(goal.isCarriedOver)
            }

            val snapshot = GoodDeedsPlanner.buildDaySnapshot(rolledPlan, day2.toIsoString())
            // Strictly 2 primary cards shown, remaining 2 wait safely in postponed queue
            assertEquals(2, snapshot.displayedGoals.size)
            assertEquals(2, snapshot.queuedPostponedGoals.size)
            assertEquals(day1Goals.map { it.id }.toSet(), snapshot.displayedGoals.map { it.id }.toSet())
            assertTrue(store.hasPendingGoalsForToday(day2))
        } finally {
            scope.cancel()
            prefsFile.parentFile?.deleteRecursively()
        }
    }

    // 4. Completion, undo, and optional "اكتب حصل إيه" note persistence
    @Test
    fun completionUndoAndNote_persistAccuratelyInDataStore() = runBlocking {
        val prefsFile = newTempPrefsFile("complete_note")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = createStore(prefsFile, scope)
            val today = CalendarDate(2026, 12, 1)
            val plan = store.ensurePlanForDate(today, nowEpochMs = 1_000L, random = Random(5))
            val todaySnapshot = GoodDeedsPlanner.buildDaySnapshot(plan, today.toIsoString())
            val firstGoal = todaySnapshot.displayedGoals[0]
            val secondGoal = todaySnapshot.displayedGoals[1]

            // Save note independently before completing
            assertTrue(store.saveGoalNote(firstGoal.id, "  تصدقت على محتاج بعد الظهر  "))
            assertTrue(store.completeGoal(firstGoal.id, today, nowEpochMs = 2_000L))
            // Complete second goal with inline note
            assertTrue(store.completeGoal(secondGoal.id, today, noteText = "اتصلت بوالدتي واطمأننت عليها", nowEpochMs = 3_000L))

            val afterComplete = store.currentPlanFlow.first()!!
            assertEquals(2, afterComplete.completedGoals)
            val savedFirst = afterComplete.goals.first { it.id == firstGoal.id }
            assertEquals(today.toIsoString(), savedFirst.completedDateIso)
            assertEquals("تصدقت على محتاج بعد الظهر", savedFirst.noteText)

            val savedSecond = afterComplete.goals.first { it.id == secondGoal.id }
            assertEquals(today.toIsoString(), savedSecond.completedDateIso)
            assertEquals("اتصلت بوالدتي واطمأننت عليها", savedSecond.noteText)
            assertFalse(store.hasPendingGoalsForToday(today))

            // Undo keeps the saved note intact and restores pending state
            assertTrue(store.undoCompleteGoal(secondGoal.id))
            val afterUndo = store.currentPlanFlow.first()!!
            assertEquals(1, afterUndo.completedGoals)
            val undoneSecond = afterUndo.goals.first { it.id == secondGoal.id }
            assertFalse(undoneSecond.isCompleted)
            assertEquals("اتصلت بوالدتي واطمأننت عليها", undoneSecond.noteText)
            assertTrue(store.hasPendingGoalsForToday(today))
        } finally {
            scope.cancel()
            prefsFile.parentFile?.deleteRecursively()
        }
    }

    // 5. Streak counter counts consecutive days with >= 2 completed goals (including across month boundary)
    @Test
    fun streakCounter_countsConsecutiveDaysAcrossMonthRollover() = runBlocking {
        val prefsFile = newTempPrefsFile("streak_archive")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = createStore(prefsFile, scope)
            val nov29 = CalendarDate(2026, 11, 29)
            val nov30 = CalendarDate(2026, 11, 30)
            val dec01 = CalendarDate(2026, 12, 1)

            val novPlan = store.ensurePlanForDate(nov29, nowEpochMs = 1_000L, random = Random(11))
            val day29Goals = novPlan.goals.filter { it.originalDateIso == nov29.toIsoString() }
            val day30Goals = novPlan.goals.filter { it.originalDateIso == nov30.toIsoString() }

            store.completeGoal(day29Goals[0].id, nov29, noteText = "ملاحظة ٢٩", nowEpochMs = 1_100L)
            store.completeGoal(day29Goals[1].id, nov29, nowEpochMs = 1_200L)
            store.completeGoal(day30Goals[0].id, nov30, noteText = "ملاحظة ٣٠", nowEpochMs = 2_100L)
            store.completeGoal(day30Goals[1].id, nov30, nowEpochMs = 2_200L)

            // 6. Rollover into December automatically archives November and preserves streak history
            val decPlan = store.ensurePlanForDate(dec01, nowEpochMs = 3_000L, random = Random(22))
            assertEquals("2026-12", decPlan.monthKey)

            val archives = store.archiveMonthsFlow.first()
            assertEquals(1, archives.size)
            val novArchive = archives.first()
            assertEquals("2026-11", novArchive.monthKey)
            assertEquals(60, novArchive.totalGoals)
            assertEquals(4, novArchive.completedGoals)
            assertEquals(6, novArchive.completionPercent)
            assertEquals(4, novArchive.completedEntries.size)
            assertTrue(novArchive.completedEntries.any { it.completedDateIso == "2026-11-30" && it.noteText == "ملاحظة ٣٠" })
            assertTrue(novArchive.completedEntries.any { it.completedDateIso == "2026-11-29" && it.noteText == "ملاحظة ٢٩" })

            // Before completing Dec 1, streak from Nov 29-30 is already 2
            val historyBeforeDec1 = store.completedHistoryCountsFlow.first()
            val snapBefore = GoodDeedsPlanner.buildDaySnapshot(decPlan, dec01.toIsoString(), historyBeforeDec1)
            assertEquals(2, snapBefore.streakDays)

            // Complete 2 goals on Dec 1 -> streak becomes 3 across the month boundary
            val dec1Goals = snapBefore.displayedGoals
            store.completeGoal(dec1Goals[0].id, dec01, nowEpochMs = 3_100L)
            store.completeGoal(dec1Goals[1].id, dec01, nowEpochMs = 3_200L)
            val updatedDecPlan = store.currentPlanFlow.first()!!
            val updatedHistory = store.completedHistoryCountsFlow.first()
            val snapAfter = GoodDeedsPlanner.buildDaySnapshot(updatedDecPlan, dec01.toIsoString(), updatedHistory)
            assertEquals(3, snapAfter.streakDays)
        } finally {
            scope.cancel()
            prefsFile.parentFile?.deleteRecursively()
        }
    }

    // 7. Reminder scheduler: Isha + 20m, tomorrow Isha + 20m, fallback 21:00
    @Test
    fun reminderScheduler_computesNextPostIshaTriggerAndFallback() {
        val tzId = "Africa/Cairo"
        val tz = TimeZone.getTimeZone(tzId)
        val cal = GregorianCalendar(tz).apply {
            clear()
            set(2026, Calendar.DECEMBER, 1, 18, 0, 0)
        }
        val nowBeforeIsha = cal.timeInMillis
        val todayIshaMs = nowBeforeIsha + 60 * 60_000L // 19:00
        val tomorrowIshaMs = todayIshaMs + 24 * 3_600_000L
        val todayPrayer = samplePrayerTime("2026-12-01", todayIshaMs)
        val tomorrowPrayer = samplePrayerTime("2026-12-02", tomorrowIshaMs)

        // Case 1: before Isha + 20m -> today Isha + 20m
        val triggerToday = GoodDeedsReminderScheduler.computeNextTriggerEpochMs(
            todayPrayerTime = todayPrayer,
            tomorrowPrayerTime = tomorrowPrayer,
            timeZoneId = tzId,
            nowEpochMs = nowBeforeIsha,
        )
        assertEquals(todayIshaMs + 20 * 60_000L, triggerToday)

        // Case 2: after Isha + 20m -> tomorrow Isha + 20m
        val nowAfterIshaWindow = todayIshaMs + 30 * 60_000L
        val triggerTomorrow = GoodDeedsReminderScheduler.computeNextTriggerEpochMs(
            todayPrayerTime = todayPrayer,
            tomorrowPrayerTime = tomorrowPrayer,
            timeZoneId = tzId,
            nowEpochMs = nowAfterIshaWindow,
        )
        assertEquals(tomorrowIshaMs + 20 * 60_000L, triggerTomorrow)

        // Case 3: missing prayer schedule -> fallback 21:00 local time
        val fallbackTrigger = GoodDeedsReminderScheduler.computeNextTriggerEpochMs(
            todayPrayerTime = null,
            tomorrowPrayerTime = null,
            timeZoneId = tzId,
            nowEpochMs = nowBeforeIsha,
        )
        val fallbackCal = GregorianCalendar(tz).apply { timeInMillis = fallbackTrigger }
        assertEquals(21, fallbackCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, fallbackCal.get(Calendar.MINUTE))
    }

    // 8a. Compose UI check for GoodDeedsScreen (goals_3d icon, progress, streak, 2 cards, Done click, note, postponed toggle)
    @Test
    fun goodDeedsScreen_rendersHeaderMetricsTwoCardsAndInteractions() = runBlocking {
        val prefsFile = newTempPrefsFile("ui_screen")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = createStore(prefsFile, scope)
            val catalog = store.loadCatalog()
            val basePlan = GoodDeedsPlanner.generateMonthlyPlan(
                catalog = catalog,
                year = 2026,
                month = 12,
                nowEpochMs = 1_000L,
                random = Random(3),
            )
            // Roll into day 2 so there are 2 postponed goals in the queue
            val rolled = GoodDeedsPlanner.rolloverUnfinishedGoals(basePlan, "2026-12-02")
            val snapshot = GoodDeedsPlanner.buildDaySnapshot(rolled, "2026-12-02")
            val firstGoal = snapshot.displayedGoals[0]
            val secondGoal = snapshot.displayedGoals[1]
            var completedGoalId: String? = null
            var savedNote: Pair<String, String>? = null
            var archiveClicked = false

            composeTestRule.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HodaTheme(themeMode = AppThemeMode.LIGHT) {
                        GoodDeedsScreen(
                            snapshot = snapshot,
                            onBack = {},
                            onOpenArchive = { archiveClicked = true },
                            onCompleteGoal = { id, _ -> completedGoalId = id },
                            onUndoGoal = {},
                            onSaveNote = { id, note -> savedNote = id to note },
                        )
                    }
                }
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("good_deeds_header_icon").assertIsDisplayed()
            composeTestRule.onNodeWithTag("good_deeds_month_progress_text").assertIsDisplayed()
            composeTestRule.onNodeWithTag("good_deeds_streak_text").assertIsDisplayed()
            composeTestRule.onNodeWithText("٠ من ٦٠").assertIsDisplayed()
            composeTestRule.onNodeWithTag("good_deed_card_${firstGoal.id}").assertIsDisplayed()
            composeTestRule.onNodeWithTag("good_deed_card_${secondGoal.id}").assertExists()

            // Click Done on first goal
            composeTestRule.onNodeWithTag("good_deed_done_button_${firstGoal.id}").performClick()
            composeTestRule.waitForIdle()
            assertEquals(firstGoal.id, completedGoalId)

            // Expand optional note and save it
            composeTestRule.onNodeWithTag("good_deed_note_toggle_${firstGoal.id}").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("good_deed_note_input_${firstGoal.id}").performTextInput("تم بفضل الله")
            composeTestRule.onNodeWithTag("good_deed_note_save_${firstGoal.id}").performClick()
            composeTestRule.waitForIdle()
            assertEquals(firstGoal.id to "تم بفضل الله", savedNote)

            // Toggle postponed queue badge
            composeTestRule.onNodeWithTag("good_deeds_postponed_badge").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("good_deeds_list")
                .performScrollToNode(hasTestTag("good_deeds_postponed_section"))
            composeTestRule.onNodeWithTag("good_deeds_postponed_section").assertIsDisplayed()

            // Click Archive button
            composeTestRule.onNodeWithTag("good_deeds_list")
                .performScrollToNode(hasTestTag("good_deeds_open_archive_button"))
            composeTestRule.onNodeWithTag("good_deeds_open_archive_button").performClick()
            composeTestRule.waitForIdle()
            assertTrue(archiveClicked)
        } finally {
            scope.cancel()
            prefsFile.parentFile?.deleteRecursively()
        }
    }

    // 8b. Compose UI check for GoodDeedsArchiveScreen
    @Test
    fun goodDeedsArchiveScreen_displaysCurrentAndPreviousMonths() {
        val currentMonth = ArchivedGoodDeedsMonth(
            monthKey = "2026-12",
            totalGoals = 60,
            completedGoals = 2,
            completionPercent = 3,
            completedEntries = listOf(
                GoodDeedsArchiveEntry(
                    goalId = "deed_1",
                    titleAr = "ابتسامة في وجه أخيك",
                    categoryNameAr = "الأخلاق",
                    completedDateIso = "2026-12-01",
                    noteText = "ابتسمت للجميع اليوم",
                ),
            ),
        )
        val previousMonth = ArchivedGoodDeedsMonth(
            monthKey = "2026-11",
            totalGoals = 60,
            completedGoals = 24,
            completionPercent = 40,
            completedEntries = listOf(
                GoodDeedsArchiveEntry(
                    goalId = "deed_2",
                    titleAr = "بر الوالدين",
                    categoryNameAr = "الأسرة",
                    completedDateIso = "2026-11-15",
                    noteText = "",
                ),
            ),
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HodaTheme(themeMode = AppThemeMode.LIGHT) {
                    GoodDeedsArchiveScreen(
                        currentMonthArchive = currentMonth,
                        previousMonths = listOf(previousMonth),
                        onBack = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("good_deeds_archive_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("good_deeds_archive_month_2026-12").assertIsDisplayed()
        composeTestRule.onNodeWithText("ابتسامة في وجه أخيك").assertIsDisplayed()
        composeTestRule.onNodeWithText("تم في: ١ ديسمبر ٢٠٢٦").assertIsDisplayed()
        composeTestRule.onNodeWithTag("good_deeds_archive_month_2026-11").assertIsDisplayed()
        composeTestRule.onNodeWithText("٢٤ من ٦٠").assertIsDisplayed()

        // Expand previous month to view its completed entry and date
        composeTestRule.onNodeWithTag("good_deeds_archive_month_2026-11").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("بر الوالدين").assertIsDisplayed()
        composeTestRule.onNodeWithText("تم في: ١٥ نوفمبر ٢٠٢٦").assertIsDisplayed()
    }

    // 8c. SettingsScreen toggle check for Good Deeds post-Isha reminder
    @Test
    fun settingsScreen_togglesGoodDeedsReminderSwitch() {
        var toggledTo: Boolean? = null
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HodaTheme(themeMode = AppThemeMode.LIGHT) {
                    SettingsScreen(
                        preferences = UserPreferences(goodDeedsReminderEnabled = true),
                        todayDateIso = "2026-12-01",
                        locationSyncState = LocationSyncState.Idle,
                        adhanPreviewState = AdhanPreviewState.Idle,
                        adhanRecordingState = AdhanVoiceRecordingState.Idle,
                        adhanFeedback = null,
                        onBack = {},
                        onThemeModeChange = {},
                        onToggleMeetingMode = {},
                        onOpenCitySetup = {},
                        onOpenPrayerSettings = {},
                        onRequestGpsUpdate = {},
                        onLocationPermissionDenied = {},
                        onSetGlobalAdhanSound = {},
                        onSetPrayerAdhanSound = { _, _ -> },
                        onToggleAdhanPreview = { _, _ -> },
                        onStopAdhanPreview = {},
                        onStartAdhanVoiceRecording = {},
                        onStopAdhanVoiceRecording = {},
                        onDiscardAdhanVoiceRecording = {},
                        onToggleDraftAdhanPreview = {},
                        onSaveRecordedAdhan = { _, _ -> },
                        onImportCustomAdhanFile = { _, _, _ -> },
                        onDeleteCustomAdhanRecording = {},
                        onReportAdhanMessage = {},
                        onClearAdhanFeedback = {},
                        onScheduleTestAdhan = {},
                        onToggleNextPrayerNotification = {},
                        onNotificationPermissionGranted = {},
                        onUpdateHijriOffset = {},
                        onToggleFastingReminder = {},
                        onUpdateFastingReminderTime = { _, _ -> },
                        onOpenSalawatSettings = {},
                        onOpenAppHealth = {},
                        onOpenAbout = {},
                        onToggleGoodDeedsReminder = { toggledTo = it },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("settings_good_deeds_reminder_switch"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_good_deeds_reminder_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_good_deeds_reminder_switch").performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, toggledTo)
    }

    // 9. Pure Arabic check: zero Latin letters across all good_deeds_* strings and formatters
    @Test
    fun allGoodDeedsStringsAndFormatters_containZeroLatinLetters() {
        val latinRegex = Regex("[A-Za-z]")
        val formatPlaceholderRegex = Regex("%\\d+\\$[sd]")

        val stringResIds = listOf(
            R.string.good_deeds_screen_subtitle,
            R.string.good_deeds_archive_button,
            R.string.good_deeds_archive_title,
            R.string.good_deeds_month_progress_title,
            R.string.good_deeds_month_progress_value,
            R.string.good_deeds_streak_label,
            R.string.good_deeds_streak_hint,
            R.string.good_deeds_today_section,
            R.string.good_deeds_done_button,
            R.string.good_deeds_undo_button,
            R.string.good_deeds_note_label,
            R.string.good_deeds_note_hint,
            R.string.good_deeds_note_saved_prefix,
            R.string.good_deeds_note_save_cd,
            R.string.good_deeds_postponed_badge,
            R.string.good_deeds_postponed_from_prefix,
            R.string.good_deeds_postponed_section_title,
            R.string.good_deeds_day_complete_title,
            R.string.good_deeds_day_complete_body,
            R.string.good_deeds_day_complete_with_postponed,
            R.string.good_deeds_month_complete_title,
            R.string.good_deeds_archive_current_month,
            R.string.good_deeds_archive_previous_months,
            R.string.good_deeds_archive_empty,
            R.string.good_deeds_archive_no_completed_yet,
            R.string.good_deeds_archive_done_on,
            R.string.good_deeds_cd_goals_icon,
            R.string.good_deeds_cd_archive_back,
            R.string.good_deeds_reminder_toggle_title,
            R.string.good_deeds_reminder_toggle_desc,
            R.string.good_deeds_reminder_notif_title,
            R.string.good_deeds_reminder_notif_body,
        )

        stringResIds.forEach { resId ->
            val raw = context.getString(resId)
            val withoutPlaceholders = formatPlaceholderRegex.replace(raw, "")
            assertFalse(
                "Latin letter found in string resource: $raw",
                latinRegex.containsMatchIn(withoutPlaceholders),
            )
        }

        val formattedMonth = GoodDeedsFormatters.formatMonthKey("2026-12")
        val formattedDate = GoodDeedsFormatters.formatDateArabic("2026-12-05")
        assertEquals("ديسمبر ٢٠٢٦", formattedMonth)
        assertEquals("٥ ديسمبر ٢٠٢٦", formattedDate)
        assertFalse(latinRegex.containsMatchIn(formattedMonth))
        assertFalse(latinRegex.containsMatchIn(formattedDate))
    }
}
