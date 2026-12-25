package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.HudaDailyStepEntity
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.data.repository.HudaStepsRepository
import com.example.data.repository.NoorLocalRepository
import com.example.data.repository.SelfReflectionRepository
import com.example.domain.huda.HudaCommitmentLevel
import com.example.domain.huda.HudaProgressSummary
import com.example.domain.huda.HudaStepCatalog
import com.example.domain.huda.HudaStepCategory
import com.example.domain.huda.HudaStepStatus
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.reflection.ReflectionFocusArea
import com.example.domain.reflection.ReflectionQuestionCatalog
import com.example.ui.screens.HomeFoundationScreen
import com.example.ui.screens.HudaStepsScreen
import com.example.ui.screens.MoreShellScreen
import com.example.ui.screens.SelfReflectionScreen
import com.example.ui.theme.NoorTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class HudaStepsAndReflectionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var hudaRepository: HudaStepsRepository
    private lateinit var reflectionRepository: SelfReflectionRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        hudaRepository = HudaStepsRepository(
            database = database,
            hudaStepDao = database.hudaStepDao(),
        )
        reflectionRepository = SelfReflectionRepository(
            selfReflectionDao = database.selfReflectionDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    // 1. Daily steps count matches commitment level + category diversity + catalog integrity
    @Test
    fun hudaSteps_commitmentLevelsGenerateExactCountsWithDiverseCategories() = runBlocking {
        // Catalog integrity: 30 steps across all 5 categories, clearly labeled behavioral suggestions
        assertEquals(30, HudaStepCatalog.allSteps.size)
        assertEquals(HudaStepCategory.entries.size, HudaStepCatalog.allSteps.map { it.category }.toSet().size)
        assertTrue(HudaStepCatalog.allSteps.all { it.contentTypeLabelAr == "اقتراح سلوكي عملي" })
        // Default preference is MEDIUM (2 steps/day)
        assertEquals(HudaCommitmentLevel.MEDIUM, UserPreferences().hudaCommitmentLevel)

        val day1 = CalendarDate(2026, 12, 1)
        hudaRepository.ensureDailySteps(day1, HudaCommitmentLevel.LIGHT)
        assertEquals(1, hudaRepository.observeStepsForDate(day1.toIsoString()).first().size)

        hudaRepository.ensureDailySteps(day1, HudaCommitmentLevel.MEDIUM)
        val mediumSteps = hudaRepository.observeStepsForDate(day1.toIsoString()).first()
        assertEquals(2, mediumSteps.size)
        assertEquals(2, mediumSteps.map { it.category }.toSet().size)

        hudaRepository.ensureDailySteps(day1, HudaCommitmentLevel.INTENSIVE)
        val intensiveSteps = hudaRepository.observeStepsForDate(day1.toIsoString()).first()
        assertEquals(3, intensiveSteps.size)
        assertEquals(3, intensiveSteps.map { it.category }.toSet().size)

        // Lowering commitment level trims ONLY pending steps and preserves completed steps
        hudaRepository.toggleStepCompleted(intensiveSteps[0].id)
        hudaRepository.toggleStepCompleted(intensiveSteps[1].id)
        hudaRepository.ensureDailySteps(day1, HudaCommitmentLevel.LIGHT)
        val afterTrim = hudaRepository.observeStepsForDate(day1.toIsoString()).first()
        assertEquals(2, afterTrim.size)
        assertTrue(afterTrim.all { it.status == HudaStepStatus.COMPLETED.name })
    }

    // 2. Swapping a step replaces ONLY that step and preserves completed steps
    @Test
    fun hudaSteps_swapReplacesTargetStepWithoutAffectingCompletedSteps() = runBlocking {
        val today = CalendarDate(2026, 12, 2)
        hudaRepository.ensureDailySteps(today, HudaCommitmentLevel.MEDIUM)
        val initial = hudaRepository.observeStepsForDate(today.toIsoString()).first()
        val firstStep = initial[0]
        val secondStep = initial[1]

        // Complete step 1, then swap step 2
        hudaRepository.toggleStepCompleted(firstStep.id)
        val swapped = hudaRepository.swapStep(secondStep.id, today)

        assertNotNull(swapped)
        assertNotEquals(secondStep.stepId, swapped!!.stepId)
        assertNotEquals(firstStep.stepId, swapped.stepId)

        val afterSwap = hudaRepository.observeStepsForDate(today.toIsoString()).first()
        assertEquals(2, afterSwap.size)
        val preservedFirst = afterSwap.first { it.id == firstStep.id }
        assertEquals(firstStep.stepId, preservedFirst.stepId)
        assertEquals(HudaStepStatus.COMPLETED.name, preservedFirst.status)
        assertNotNull(preservedFirst.completedAtEpochMs)
    }

    // 3. Complete + Undo + Postpone (to tomorrow, zero penalty) + Skip (quiet, zero penalty) + Restore
    @Test
    fun hudaSteps_completeUndoPostponeSkipAndRestoreWorkWithoutPenalty() = runBlocking {
        val today = CalendarDate(2026, 12, 3)
        val tomorrow = today.plusDays(1)
        hudaRepository.ensureDailySteps(today, HudaCommitmentLevel.INTENSIVE)
        val steps = hudaRepository.observeStepsForDate(today.toIsoString()).first()
        assertEquals(3, steps.size)

        // Complete then Undo step 0
        hudaRepository.toggleStepCompleted(steps[0].id)
        var summary = hudaRepository.observeProgressSummary(today).first()
        assertEquals(1, summary.todayCompleted)
        assertEquals(1, summary.totalCompletedAllTime)

        hudaRepository.toggleStepCompleted(steps[0].id) // Undo
        summary = hudaRepository.observeProgressSummary(today).first()
        assertEquals(0, summary.todayCompleted)
        assertEquals(0, summary.totalCompletedAllTime)

        // Complete step 0, postpone step 1 to tomorrow, skip step 2 quietly
        hudaRepository.toggleStepCompleted(steps[0].id)
        hudaRepository.postponeStepToTomorrow(steps[1].id, today)
        hudaRepository.skipStepQuietly(steps[2].id)

        summary = hudaRepository.observeProgressSummary(today).first()
        // Only 1 active step counted (postponed & skipped do NOT penalize percentage!)
        assertEquals(1, summary.todayActiveTotal)
        assertEquals(1, summary.todayCompleted)
        assertEquals(100, summary.weeklyPercent)

        // Verify postponed step was copied to tomorrow as PENDING and excluded from history up to today
        val tomorrowSteps = hudaRepository.observeStepsForDate(tomorrow.toIsoString()).first()
        assertEquals(1, tomorrowSteps.size)
        assertEquals(steps[1].stepId, tomorrowSteps.first().stepId)
        assertEquals(HudaStepStatus.PENDING.name, tomorrowSteps.first().status)

        val historyUpToToday = hudaRepository.observeHistoryUpTo(today.toIsoString()).first()
        assertTrue(historyUpToToday.none { it.dateIso > today.toIsoString() })

        // Restoring the postponed step back to today cleans up tomorrow's pending duplicate
        hudaRepository.restoreStepToPending(steps[1].id)
        val restoredPostponed = database.hudaStepDao().getById(steps[1].id)
        assertEquals(HudaStepStatus.PENDING.name, restoredPostponed?.status)
        assertTrue(hudaRepository.observeStepsForDate(tomorrow.toIsoString()).first().isEmpty())

        // Restore skipped step back to PENDING
        hudaRepository.restoreStepToPending(steps[2].id)
        val restored = database.hudaStepDao().getById(steps[2].id)
        assertEquals(HudaStepStatus.PENDING.name, restored?.status)
    }

    // 4. Weekly (7-day) and Monthly (30-day) percentage accuracy
    @Test
    fun hudaSteps_weeklyAndMonthlyPercentagesAreAccurate() = runBlocking {
        val today = CalendarDate(2026, 12, 20)
        // Inside 7-day window (today - 2): 2 completed, 0 pending
        val recentDay = today.plusDays(-2).toIsoString()
        // Today: 1 completed, 1 pending -> weekly = 3 / 4 = 75%
        val todayIso = today.toIsoString()
        // Inside 30-day window but outside 7-day window (today - 15): 1 completed, 3 pending -> monthly = 4 / 8 = 50%
        val olderInMonth = today.plusDays(-15).toIsoString()
        // Outside 30-day window (today - 40): 2 pending -> must NOT affect weekly or monthly
        val outsideMonth = today.plusDays(-40).toIsoString()

        database.hudaStepDao().insertSteps(
            listOf(
                makeStep(recentDay, 0, "faith_01", HudaStepStatus.COMPLETED),
                makeStep(recentDay, 1, "ethics_01", HudaStepStatus.COMPLETED),
                makeStep(todayIso, 0, "social_01", HudaStepStatus.COMPLETED),
                makeStep(todayIso, 1, "charity_01", HudaStepStatus.PENDING),
                makeStep(todayIso, 2, "habits_01", HudaStepStatus.SKIPPED), // excluded from penalty
                makeStep(olderInMonth, 0, "faith_02", HudaStepStatus.COMPLETED),
                makeStep(olderInMonth, 1, "ethics_02", HudaStepStatus.PENDING),
                makeStep(olderInMonth, 2, "social_02", HudaStepStatus.PENDING),
                makeStep(olderInMonth, 3, "charity_02", HudaStepStatus.PENDING),
                makeStep(outsideMonth, 0, "habits_02", HudaStepStatus.PENDING),
                makeStep(outsideMonth, 1, "faith_03", HudaStepStatus.PENDING),
            ),
        )

        val summary = hudaRepository.observeProgressSummary(today).first()
        assertEquals(4, summary.totalCompletedAllTime)
        assertEquals(3, summary.weeklyCompleted)
        assertEquals(4, summary.weeklyTotal)
        assertEquals(75, summary.weeklyPercent)
        assertEquals(4, summary.monthlyCompleted)
        assertEquals(8, summary.monthlyTotal)
        assertEquals(50, summary.monthlyPercent)
    }

    // 5. Date rollover generates non-repeating steps across consecutive days & keeps postponed carryover
    @Test
    fun hudaSteps_dateRolloverAvoidsRepetitionAndKeepsPostponedCarryover() = runBlocking {
        val day1 = CalendarDate(2026, 12, 10)
        val day2 = day1.plusDays(1)
        val day3 = day1.plusDays(2)

        hudaRepository.ensureDailySteps(day1, HudaCommitmentLevel.MEDIUM)
        val day1Steps = hudaRepository.observeStepsForDate(day1.toIsoString()).first()
        // Postpone day1's second step to day2
        hudaRepository.postponeStepToTomorrow(day1Steps[1].id, day1)

        // Rollover to day2 with MEDIUM (2 steps): should keep carried-over step + add 1 fresh step
        hudaRepository.ensureDailySteps(day2, HudaCommitmentLevel.MEDIUM)
        val day2Steps = hudaRepository.observeStepsForDate(day2.toIsoString()).first()
        assertEquals(2, day2Steps.size)
        assertTrue(day2Steps.any { it.stepId == day1Steps[1].stepId })
        val day2NewStep = day2Steps.first { it.stepId != day1Steps[1].stepId }
        assertNotEquals(day1Steps[0].stepId, day2NewStep.stepId)

        // Rollover to day3: zero overlap with day1 or day2 steps (30-step library avoids last 7 days)
        hudaRepository.ensureDailySteps(day3, HudaCommitmentLevel.MEDIUM)
        val day3Steps = hudaRepository.observeStepsForDate(day3.toIsoString()).first()
        assertEquals(2, day3Steps.size)
        val priorIds = (day1Steps + day2Steps).map { it.stepId }.toSet()
        assertTrue(day3Steps.none { it.stepId in priorIds })
    }

    // 6. Self-reflection persistence across simulated app restart (real file-backed Room DB)
    @Test
    fun selfReflection_persistsAcrossAppRestartWithFileBackedDatabase() = runBlocking {
        val dbName = "test_huda_restart_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        try {
            // Session 1: save personal reflection note and close DB
            val dbSession1 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val repo1 = SelfReflectionRepository(dbSession1.selfReflectionDao())
            val q = ReflectionQuestionCatalog.allQuestions.first()
            repo1.saveOrUpdateForDate(
                dateIso = "2026-12-05",
                questionId = q.id,
                questionTextAr = q.textAr,
                noteText = "ملاحظة خاصة جدًا: حافظت على هدوئي في موقف صعب اليوم.",
                focusArea = ReflectionFocusArea.PATIENCE_ANGER,
                nextWeekGoal = "البدء بصلاة الفجر في وقتها طوال الأسبوع القادم",
            )
            dbSession1.close()

            // Session 2: reopen fresh DB & repository (simulating cold app restart)
            val dbSession2 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val repo2 = SelfReflectionRepository(dbSession2.selfReflectionDao())
            val restored = repo2.observeReflectionForDate("2026-12-05").first()

            assertNotNull(restored)
            assertEquals("ملاحظة خاصة جدًا: حافظت على هدوئي في موقف صعب اليوم.", restored!!.noteText)
            assertEquals(ReflectionFocusArea.PATIENCE_ANGER.name, restored.focusArea)
            assertEquals("البدء بصلاة الفجر في وقتها طوال الأسبوع القادم", restored.nextWeekGoal)
            dbSession2.close()
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    // 7. Edit, Delete, Question Change & Factual Weekly Summary (Repository + Compose UI)
    @Test
    fun selfReflectionScreen_savesEditsDeletesCyclesQuestionAndComputesWeeklySummary() {
        val today = CalendarDate(2026, 12, 6)
        val todayIso = today.toIsoString()

        // Seed 2 earlier days in same week for factual weekly summary check
        runBlocking {
            val q1 = ReflectionQuestionCatalog.allQuestions[0]
            val q2 = ReflectionQuestionCatalog.allQuestions[1]
            reflectionRepository.saveOrUpdateForDate(
                dateIso = today.plusDays(-1).toIsoString(),
                questionId = q1.id,
                questionTextAr = q1.textAr,
                noteText = "أمس كنت أكثر تركيزًا في أذكار المساء.",
                focusArea = ReflectionFocusArea.PRAYER,
                nextWeekGoal = "تخصيص 10 دقائق للقرآن يوميًا",
            )
            reflectionRepository.saveOrUpdateForDate(
                dateIso = today.plusDays(-2).toIsoString(),
                questionId = q2.id,
                questionTextAr = q2.textAr,
                noteText = "تواصلت مع خالي واطمأننت عليه.",
                focusArea = ReflectionFocusArea.PRAYER,
                nextWeekGoal = "",
            )
        }

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val todayEntry by reflectionRepository.observeReflectionForDate(todayIso).collectAsState(initial = null)
            val allEntries by reflectionRepository.allReflections.collectAsState(initial = emptyList())
            val summary by reflectionRepository.observeWeeklySummary(today).collectAsState(
                initial = com.example.domain.reflection.WeeklyReflectionSummary(0, emptyList(), emptyList()),
            )
            var showSummary by remember { mutableStateOf(true) }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorTheme(themeMode = AppThemeMode.LIGHT) {
                    SelfReflectionScreen(
                        todayDateIso = todayIso,
                        todayReflection = todayEntry,
                        allReflections = allEntries,
                        weeklySummary = summary,
                        showWeeklySummary = showSummary,
                        feedbackMessage = null,
                        onBack = {},
                        onToggleWeeklySummary = { showSummary = it },
                        onSaveTodayReflection = { question, note, focus, goal ->
                            scope.launch {
                                reflectionRepository.saveOrUpdateForDate(
                                    dateIso = todayIso,
                                    questionId = question.id,
                                    questionTextAr = question.textAr,
                                    noteText = note,
                                    focusArea = focus,
                                    nextWeekGoal = goal,
                                )
                            }
                        },
                        onUpdateHistoricalReflection = { id, note, focus, goal ->
                            scope.launch {
                                reflectionRepository.updateExisting(id, note, focus, goal)
                            }
                        },
                        onDeleteReflection = { id ->
                            scope.launch {
                                reflectionRepository.deleteReflection(id)
                            }
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Privacy badge & question card visible
        composeTestRule.onNodeWithTag("reflection_privacy_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reflection_question_card").assertIsDisplayed()

        // Change question button cycles to next reflective prompt
        composeTestRule.onNodeWithTag("reflection_change_question_button").performClick()
        composeTestRule.waitForIdle()

        // Write today's private note and save
        composeTestRule.onNodeWithTag("reflection_note_input")
            .performTextInput("ملاحظة اليوم الأولى للتأمل")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("self_reflection_list")
            .performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reflection_goal_input")
            .performTextInput("هدوء أكبر في الكلام")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reflection_save_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { reflectionRepository.observeReflectionForDate(todayIso).first() != null }
        }
        composeTestRule.waitForIdle()

        // Factual weekly summary reflects 3 days used in week
        val savedToday = runBlocking { reflectionRepository.observeReflectionForDate(todayIso).first()!! }
        val weekly = runBlocking { reflectionRepository.observeWeeklySummary(today).first() }
        assertEquals(3, weekly.daysUsedInWeek)
        assertEquals(ReflectionFocusArea.PRAYER, weekly.topFocusAreas.first().first)
        assertEquals(2, weekly.nextWeekGoals.size)

        composeTestRule.onNodeWithTag("self_reflection_list")
            .performScrollToNode(hasTestTag("reflection_weekly_summary_card"))
        composeTestRule.onNodeWithTag("reflection_weekly_days_count")
            .assertTextContains("3 / 7", substring = true)

        // Edit saved entry via UI dialog
        composeTestRule.onNodeWithTag("self_reflection_list")
            .performScrollToNode(hasTestTag("reflection_edit_btn_${savedToday.id}"))
        composeTestRule.onNodeWithTag("reflection_edit_btn_${savedToday.id}").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reflection_edit_note_input").performTextClearance()
        composeTestRule.onNodeWithTag("reflection_edit_note_input")
            .performTextInput("تم تعديل ملاحظة اليوم بنجاح")
        composeTestRule.onNodeWithTag("reflection_edit_save_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking {
                reflectionRepository.observeReflectionForDate(todayIso).first()?.noteText ==
                    "تم تعديل ملاحظة اليوم بنجاح"
            }
        }
        composeTestRule.waitForIdle()

        // Delete saved entry via confirmation dialog
        composeTestRule.onNodeWithTag("self_reflection_list")
            .performScrollToNode(hasTestTag("reflection_delete_btn_${savedToday.id}"))
        composeTestRule.onNodeWithTag("reflection_delete_btn_${savedToday.id}").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reflection_delete_confirm_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { reflectionRepository.observeReflectionForDate(todayIso).first() == null }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("reflection_history_card_${savedToday.id}")
                .fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.waitForIdle()
        assertNull(runBlocking { reflectionRepository.observeReflectionForDate(todayIso).first() })
    }

    // 8. Strict Privacy Verification: Home never displays personal reflection note text
    @Test
    fun homeScreen_neverExposesPrivateSelfReflectionNoteContents() {
        val secretNote = "سر خاص جدًا لا يجوز ظهوره في الشاشة الرئيسية مطلقًا"
        runBlocking {
            val q = ReflectionQuestionCatalog.allQuestions.first()
            reflectionRepository.saveOrUpdateForDate(
                dateIso = "2026-12-06",
                questionId = q.id,
                questionTextAr = q.textAr,
                noteText = secretNote,
                focusArea = ReflectionFocusArea.GENERAL,
                nextWeekGoal = "هدف خاص سري",
            )
        }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorTheme(themeMode = AppThemeMode.DARK) {
                    HomeFoundationScreen(
                        preferences = UserPreferences(),
                        wirdCount = 7,
                        adhkarCount = 12,
                        prayerAlertCount = 6,
                        todayPrayerTime = null,
                        tomorrowPrayerTime = null,
                        hudaProgressSummary = HudaProgressSummary(
                            totalCompletedAllTime = 5,
                            todayCompleted = 1,
                            todayActiveTotal = 2,
                            weeklyCompleted = 5,
                            weeklyTotal = 8,
                            weeklyPercent = 63,
                            monthlyCompleted = 5,
                            monthlyTotal = 8,
                            monthlyPercent = 63,
                            encouragementAr = "بداية موفّقة اليوم!",
                        ),
                        hasSavedTodayReflection = true,
                        onToggleMeetingMode = {},
                        onThemeModeChange = {},
                        onOpenCitySetup = {},
                        onNavigateToPrayer = {},
                        onNavigateToAdhkar = {},
                        onNavigateToHudaSteps = {},
                        onNavigateToSelfReflection = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Home now keeps strictly 4 core cards without Huda Steps / Self Reflection shortcuts
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_huda_steps_card").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_self_reflection_card").fetchSemanticsNodes().size)

        // Secret note and private goal must NEVER exist anywhere in the Home UI tree
        composeTestRule.onNodeWithText(secretNote, substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("هدف خاص سري", substring = true).assertDoesNotExist()
    }

    @Test
    fun moreScreen_keepsHudaStepsAndSelfReflectionShortcutsAccessible() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorTheme(themeMode = AppThemeMode.DARK) {
                    MoreShellScreen(
                        preferences = UserPreferences(),
                        onThemeModeChange = {},
                        onToggleMeetingMode = {},
                        onOpenCitySetup = {},
                        onOpenHudaSteps = {},
                        onOpenSelfReflection = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_huda_steps_button"))
        composeTestRule.onNodeWithTag("more_open_huda_steps_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_reflection_button"))
        composeTestRule.onNodeWithTag("more_open_reflection_button").assertIsDisplayed()
    }

    // 9. Light and Dark themes + RTL UI flow on HudaStepsScreen
    @Test
    fun hudaStepsScreen_rendersInDarkAndLightThemesAndCompletesAndUndoesSteps() {
        val today = CalendarDate(2026, 12, 7)
        val todayIso = today.toIsoString()
        runBlocking {
            hudaRepository.ensureDailySteps(today, HudaCommitmentLevel.MEDIUM)
        }

        var currentTheme by mutableStateOf(AppThemeMode.DARK)

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val todaySteps by hudaRepository.observeStepsForDate(todayIso).collectAsState(initial = emptyList())
            val history by hudaRepository.observeAllHistory().collectAsState(initial = emptyList())
            val summary by hudaRepository.observeProgressSummary(today).collectAsState(
                initial = HudaProgressSummary(0, 0, 0, 0, 0, 0, 0, 0, 0, ""),
            )

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorTheme(themeMode = currentTheme) {
                    HudaStepsScreen(
                        todayDateIso = todayIso,
                        commitmentLevel = HudaCommitmentLevel.MEDIUM,
                        todaySteps = todaySteps,
                        historySteps = history,
                        progressSummary = summary,
                        feedbackMessage = null,
                        onBack = {},
                        onChangeCommitmentLevel = { level ->
                            scope.launch { hudaRepository.ensureDailySteps(today, level) }
                        },
                        onToggleComplete = { id ->
                            scope.launch { hudaRepository.toggleStepCompleted(id) }
                        },
                        onSwapStep = { id ->
                            scope.launch { hudaRepository.swapStep(id, today) }
                        },
                        onPostponeStep = { id ->
                            scope.launch { hudaRepository.postponeStepToTomorrow(id, today) }
                        },
                        onSkipStep = { id ->
                            scope.launch { hudaRepository.skipStepQuietly(id) }
                        },
                        onRestoreStep = { id ->
                            scope.launch { hudaRepository.restoreStepToPending(id) }
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Verify Dark Theme rendering
        composeTestRule.onNodeWithTag("huda_steps_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("huda_progress_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("huda_commitment_selector").assertIsDisplayed()

        // Complete first step in UI, verify Undo button appears
        val firstStepId = runBlocking { hudaRepository.observeStepsForDate(todayIso).first().first().id }
        composeTestRule.onNodeWithTag("huda_steps_list")
            .performScrollToNode(hasTestTag("huda_complete_btn_$firstStepId"))
        composeTestRule.onNodeWithTag("huda_complete_btn_$firstStepId").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking {
                database.hudaStepDao().getById(firstStepId)?.status == HudaStepStatus.COMPLETED.name
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("huda_undo_btn_$firstStepId").assertIsDisplayed()

        // Switch dynamically to Light Theme and verify screen stays crisp & intact
        composeTestRule.runOnUiThread { currentTheme = AppThemeMode.LIGHT }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("huda_steps_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("huda_undo_btn_$firstStepId").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking {
                database.hudaStepDao().getById(firstStepId)?.status == HudaStepStatus.PENDING.name
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("huda_complete_btn_$firstStepId")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
    }

    // 10 & 11. Safe non-destructive Room Migration(5, 6) preserving 100% of existing user data offline
    @Test
    fun roomMigration5To6_preservesAllExistingUserDataAndCreatesNewTablesCleanly() = runBlocking {
        val dbName = "test_migration_5_to_6_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        try {
            // Step 1: Create authentic v5 database snapshot populated with existing user data
            val prepDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val localRepo = NoorLocalRepository(
                database = prepDb,
                prayerTimeDao = prepDb.prayerTimeDao(),
                athkarDao = prepDb.athkarDao(),
                dailyWirdDao = prepDb.dailyWirdDao(),
                tasbeehDao = prepDb.tasbeehDao(),
            )
            localRepo.initializeDefaults()
            val customWirdId = prepDb.dailyWirdDao().insertWirdItem(
                DailyWird(
                    titleAr = "ورد المستخدم المحفوظ قبل التحديث",
                    sourceNote = "محفوظ من الإصدار 5",
                    targetCount = 33,
                    sortOrder = 99,
                    isDefault = false,
                ),
            )
            prepDb.quranBookmarkDao().insertBookmark(
                QuranBookmarkEntity(
                    surahNumber = 18,
                    ayahNumber = 10,
                    pageNumber = 294,
                    juzNumber = 15,
                    note = "علامة محفوظة قبل التحديث",
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
            )

            // Downgrade schema to exact v5 state (drop ONLY v6 tables & set user_version = 5)
            val sqliteDb = prepDb.openHelper.writableDatabase
            sqliteDb.execSQL("DROP TABLE IF EXISTS `huda_daily_steps`")
            sqliteDb.execSQL("DROP TABLE IF EXISTS `self_reflections`")
            sqliteDb.execSQL("PRAGMA user_version = 5")
            prepDb.close()

            // Step 2: Reopen using AppDatabase.MIGRATION_5_6 (WITHOUT fallbackToDestructiveMigration!)
            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_5_6)
                .allowMainThreadQueries()
                .build()

            // Verify existing user data survived 100% intact
            val survivingWird = migratedDb.dailyWirdDao().getWirdItemById(customWirdId)
            assertNotNull(survivingWird)
            assertEquals("ورد المستخدم المحفوظ قبل التحديث", survivingWird!!.titleAr)

            val survivingBookmarks = migratedDb.quranBookmarkDao().observeBookmarks().first()
            assertEquals(1, survivingBookmarks.size)
            assertEquals(18, survivingBookmarks.first().surahNumber)
            assertEquals("علامة محفوظة قبل التحديث", survivingBookmarks.first().note)

            val survivingTasbeeh = migratedDb.tasbeehDao().observeTasbeehItems().first()
            assertTrue(survivingTasbeeh.isNotEmpty())

            // Verify both new tables work completely offline right after migration
            val migratedHudaRepo = HudaStepsRepository(migratedDb, migratedDb.hudaStepDao())
            val migratedRefRepo = SelfReflectionRepository(migratedDb.selfReflectionDao())
            val date = CalendarDate(2026, 12, 8)
            migratedHudaRepo.ensureDailySteps(date, HudaCommitmentLevel.MEDIUM)
            assertEquals(2, migratedHudaRepo.observeStepsForDate(date.toIsoString()).first().size)

            val q = ReflectionQuestionCatalog.defaultForDate(date.toIsoString())
            migratedRefRepo.saveOrUpdateForDate(
                dateIso = date.toIsoString(),
                questionId = q.id,
                questionTextAr = q.textAr,
                noteText = "تم الحفظ بنجاح بعد الترقية الآمنة من الإصدار 5 إلى 6",
                focusArea = ReflectionFocusArea.GENERAL,
                nextWeekGoal = "الاستمرار بهدوء",
            )
            assertNotNull(migratedRefRepo.observeReflectionForDate(date.toIsoString()).first())
            migratedDb.close()
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    // 12. Self-Reflection catalog integrity (20+ prompts, strictly "سؤال تأملي") & non-repeating date rotation
    @Test
    fun selfReflectionCatalog_hasTwentyPlusCalmPromptsAndNeverRepeatsAdjacentDays() {
        val catalog = ReflectionQuestionCatalog.allQuestions
        assertTrue("Expected 20+ reflective prompts per approved plan", catalog.size >= 20)
        assertEquals(catalog.size, catalog.map { it.id }.toSet().size)
        assertTrue(catalog.all { it.textAr.isNotBlank() })
        assertTrue(catalog.all { it.contentTypeLabelAr == "سؤال تأملي" })

        // Verify zero repetition across consecutive days including month & year boundaries
        val boundaryDates = listOf(
            CalendarDate(2026, 11, 29),
            CalendarDate(2026, 11, 30),
            CalendarDate(2026, 12, 1),
            CalendarDate(2026, 12, 31),
            CalendarDate(2027, 1, 1),
            CalendarDate(2027, 1, 2),
        )
        for (i in 0 until boundaryDates.lastIndex) {
            val d1 = boundaryDates[i]
            val d2 = boundaryDates[i + 1]
            if (d1.plusDays(1) == d2) {
                val q1 = ReflectionQuestionCatalog.defaultForDate(d1.toIsoString())
                val q2 = ReflectionQuestionCatalog.defaultForDate(d2.toIsoString())
                assertNotEquals("Adjacent days ${d1.toIsoString()} and ${d2.toIsoString()} must not repeat", q1.id, q2.id)
            }
        }

        // Verify nextAfter cycles through the entire library cleanly and wraps around
        var cursor = catalog.first()
        val visited = mutableSetOf<String>()
        repeat(catalog.size) {
            visited += cursor.id
            cursor = ReflectionQuestionCatalog.nextAfter(cursor.id)
        }
        assertEquals(catalog.size, visited.size)
        assertEquals(catalog.first().id, cursor.id)
    }

    // 13. Self-Reflection in-place same-day update, optional focus area (null), and 7-day weekly window boundary
    @Test
    fun selfReflectionRepository_updatesSameDayInPlaceHandlesOptionalFocusAndFiltersWeeklyWindow() = runBlocking {
        val today = CalendarDate(2026, 12, 15)
        val todayIso = today.toIsoString()
        val q1 = ReflectionQuestionCatalog.allQuestions[0]
        val q2 = ReflectionQuestionCatalog.allQuestions[1]

        // Save initial today entry without optional focus area
        val firstId = reflectionRepository.saveOrUpdateForDate(
            dateIso = todayIso,
            questionId = q1.id,
            questionTextAr = q1.textAr,
            noteText = "تأمل أولي بدون تحديد جانب تركيز",
            focusArea = null,
            nextWeekGoal = "",
        )
        val firstRow = reflectionRepository.observeReflectionForDate(todayIso).first()!!
        assertEquals("", firstRow.focusArea)

        // Update same day in-place: must keep same row ID and avoid duplicates
        val secondId = reflectionRepository.saveOrUpdateForDate(
            dateIso = todayIso,
            questionId = q2.id,
            questionTextAr = q2.textAr,
            noteText = "تأمل محدّث لنفس اليوم",
            focusArea = null,
            nextWeekGoal = "الاستمرار على الهدوء",
        )
        assertEquals(firstId, secondId)
        assertEquals(1, reflectionRepository.allReflections.first().size)

        // Add one entry inside 7-day window (today - 6) and one entry outside 7-day window (today - 7)
        reflectionRepository.saveOrUpdateForDate(
            dateIso = today.plusDays(-6).toIsoString(),
            questionId = q1.id,
            questionTextAr = q1.textAr,
            noteText = "داخل نطاق ٧ أيام",
            focusArea = ReflectionFocusArea.KINDNESS_CHARITY,
            nextWeekGoal = "صدقة يسيرة",
        )
        reflectionRepository.saveOrUpdateForDate(
            dateIso = today.plusDays(-7).toIsoString(),
            questionId = q2.id,
            questionTextAr = q2.textAr,
            noteText = "خارج نطاق الأسبوع",
            focusArea = ReflectionFocusArea.HABITS_TIME,
            nextWeekGoal = "هدف قديم خارج الأسبوع",
        )

        val summary = reflectionRepository.observeWeeklySummary(today).first()
        // Only today + (today - 6) = 2 days in weekly window
        assertEquals(2, summary.daysUsedInWeek)
        // Null/blank focusArea on today's entry must NOT be counted as GENERAL
        assertEquals(listOf(ReflectionFocusArea.KINDNESS_CHARITY to 1), summary.topFocusAreas)
        assertEquals(2, summary.nextWeekGoals.size)
        assertTrue(summary.nextWeekGoals.none { it.second == "هدف قديم خارج الأسبوع" })
    }

    // 14. SelfReflectionScreen Light & Dark themes + RTL + optional weekly summary toggle + empty history state
    @Test
    fun selfReflectionScreen_rendersInDarkAndLightThemesTogglesWeeklySummaryAndShowsEmptyState() {
        val today = CalendarDate(2026, 12, 16)
        val todayIso = today.toIsoString()
        var currentTheme by mutableStateOf(AppThemeMode.DARK)

        composeTestRule.setContent {
            var showSummary by remember { mutableStateOf(true) }
            val allEntries by reflectionRepository.allReflections.collectAsState(initial = emptyList())
            val summary by reflectionRepository.observeWeeklySummary(today).collectAsState(
                initial = com.example.domain.reflection.WeeklyReflectionSummary(0, emptyList(), emptyList()),
            )

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorTheme(themeMode = currentTheme) {
                    SelfReflectionScreen(
                        todayDateIso = todayIso,
                        todayReflection = null,
                        allReflections = allEntries,
                        weeklySummary = summary,
                        showWeeklySummary = showSummary,
                        feedbackMessage = null,
                        onBack = {},
                        onToggleWeeklySummary = { showSummary = it },
                        onSaveTodayReflection = { _, _, _, _ -> },
                        onUpdateHistoricalReflection = { _, _, _, _ -> },
                        onDeleteReflection = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Verify Dark Theme rendering & privacy badge
        composeTestRule.onNodeWithTag("self_reflection_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reflection_privacy_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reflection_question_card").assertIsDisplayed()

        // Scroll to optional weekly summary and verify toggle hides and restores it
        composeTestRule.onNodeWithTag("self_reflection_list")
            .performScrollToNode(hasTestTag("reflection_weekly_summary_section"))
        composeTestRule.onNodeWithTag("reflection_weekly_summary_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("reflection_weekly_summary_toggle").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            composeTestRule.onAllNodesWithTag("reflection_weekly_summary_card")
                .fetchSemanticsNodes().isEmpty(),
        )

        // Switch dynamically to Light Theme, toggle summary back ON, and verify empty history message
        composeTestRule.runOnUiThread { currentTheme = AppThemeMode.LIGHT }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reflection_weekly_summary_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reflection_weekly_summary_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("self_reflection_list")
            .performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            context.getString(R.string.reflection_empty_history),
            substring = true,
        ).assertIsDisplayed()
    }

    private fun makeStep(
        dateIso: String,
        slotIndex: Int,
        stepId: String,
        status: HudaStepStatus,
    ): HudaDailyStepEntity {
        val def = HudaStepCatalog.findById(stepId)!!
        return HudaDailyStepEntity(
            dateIso = dateIso,
            slotIndex = slotIndex,
            stepId = def.id,
            category = def.category.name,
            titleAr = def.titleAr,
            descriptionAr = def.descriptionAr,
            status = status.name,
            completedAtEpochMs = if (status == HudaStepStatus.COMPLETED) 1_700_000_000_000L else null,
            updatedAtEpochMs = 1_700_000_000_000L,
        )
    }
}
