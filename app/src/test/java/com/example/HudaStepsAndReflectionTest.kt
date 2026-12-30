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
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.data.repository.NoorLocalRepository
import com.example.data.repository.SelfReflectionRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.reflection.ReflectionFocusArea
import com.example.domain.reflection.ReflectionQuestionCatalog
import com.example.ui.screens.HomeFoundationScreen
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
    private lateinit var reflectionRepository: SelfReflectionRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        reflectionRepository = SelfReflectionRepository(
            selfReflectionDao = database.selfReflectionDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    // 1. Self-reflection persistence across simulated app restart (real file-backed Room DB)
    @Test
    fun selfReflection_persistsAcrossAppRestartWithFileBackedDatabase() = runBlocking {
        val dbName = "test_hoda_reflection_restart_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        try {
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

    // 2. Edit, Delete, Question Change & Factual Weekly Summary (Repository + Compose UI)
    @Test
    fun selfReflectionScreen_savesEditsDeletesCyclesQuestionAndComputesWeeklySummary() {
        val today = CalendarDate(2026, 12, 6)
        val todayIso = today.toIsoString()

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

        composeTestRule.onNodeWithTag("reflection_privacy_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reflection_question_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("reflection_change_question_button").performClick()
        composeTestRule.waitForIdle()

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

        val savedToday = runBlocking { reflectionRepository.observeReflectionForDate(todayIso).first()!! }
        val weekly = runBlocking { reflectionRepository.observeWeeklySummary(today).first() }
        assertEquals(3, weekly.daysUsedInWeek)
        assertEquals(ReflectionFocusArea.PRAYER, weekly.topFocusAreas.first().first)
        assertEquals(2, weekly.nextWeekGoals.size)

        composeTestRule.onNodeWithTag("self_reflection_list")
            .performScrollToNode(hasTestTag("reflection_weekly_summary_card"))
        composeTestRule.onNodeWithTag("reflection_weekly_days_count")
            .assertTextContains("3 / 7", substring = true)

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

    // 3. Strict Privacy Verification: Home never displays personal reflection note text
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
                        todayPrayerTime = null,
                        tomorrowPrayerTime = null,
                        hasSavedTodayReflection = true,
                        onOpenCitySetup = {},
                        onNavigateToPrayer = {},
                        onNavigateToAdhkar = {},
                        onNavigateToSelfReflection = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(0, composeTestRule.onAllNodesWithTag("home_huda_steps_card").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_self_reflection_card").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("home_screen_list")
            .performScrollToNode(hasTestTag("home_shortcuts_grid"))
        composeTestRule.onNodeWithTag("home_shortcut_goals").assertIsDisplayed()

        composeTestRule.onNodeWithText(secretNote, substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("هدف خاص سري", substring = true).assertDoesNotExist()
    }

    @Test
    fun moreScreen_keepsSelfReflectionAccessibleWithoutHudaSteps() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                NoorTheme(themeMode = AppThemeMode.DARK) {
                    MoreShellScreen(
                        onOpenSelfReflection = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(0, composeTestRule.onAllNodesWithTag("more_open_huda_steps_button").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("more_shell_screen")
            .performScrollToNode(hasTestTag("more_open_reflection_button"))
        composeTestRule.onNodeWithTag("more_open_reflection_button").assertIsDisplayed()
    }

    // 4. Safe non-destructive Room Migration(5 -> 6 -> 7) preserving existing user data and dropping legacy table
    @Test
    fun roomMigration5To7_preservesAllExistingUserDataAndDropsLegacyStepsTable() = runBlocking {
        val dbName = "test_migration_5_to_7_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        try {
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

            // Downgrade schema to exact v5 state (drop self_reflections & set user_version = 5)
            val sqliteDb = prepDb.openHelper.writableDatabase
            sqliteDb.execSQL("DROP TABLE IF EXISTS `huda_daily_steps`")
            sqliteDb.execSQL("DROP TABLE IF EXISTS `self_reflections`")
            sqliteDb.execSQL("PRAGMA user_version = 5")
            prepDb.close()

            // Reopen using migrations 5->6 and 6->7
            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7)
                .allowMainThreadQueries()
                .build()

            val survivingWird = migratedDb.dailyWirdDao().getWirdItemById(customWirdId)
            assertNotNull(survivingWird)
            assertEquals("ورد المستخدم المحفوظ قبل التحديث", survivingWird!!.titleAr)

            val survivingBookmarks = migratedDb.quranBookmarkDao().observeBookmarks().first()
            assertEquals(1, survivingBookmarks.size)
            assertEquals(18, survivingBookmarks.first().surahNumber)
            assertEquals("علامة محفوظة قبل التحديث", survivingBookmarks.first().note)

            val survivingTasbeeh = migratedDb.tasbeehDao().observeTasbeehItems().first()
            assertTrue(survivingTasbeeh.isNotEmpty())

            // Legacy huda_daily_steps table must NOT exist after migration 6->7
            val cursor = migratedDb.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='huda_daily_steps'",
            )
            assertEquals(0, cursor.count)
            cursor.close()

            val migratedRefRepo = SelfReflectionRepository(migratedDb.selfReflectionDao())
            val date = CalendarDate(2026, 12, 8)
            val q = ReflectionQuestionCatalog.defaultForDate(date.toIsoString())
            migratedRefRepo.saveOrUpdateForDate(
                dateIso = date.toIsoString(),
                questionId = q.id,
                questionTextAr = q.textAr,
                noteText = "تم الحفظ بنجاح بعد الترقية الآمنة من الإصدار 5 إلى 7",
                focusArea = ReflectionFocusArea.GENERAL,
                nextWeekGoal = "الاستمرار بهدوء",
            )
            assertNotNull(migratedRefRepo.observeReflectionForDate(date.toIsoString()).first())
            migratedDb.close()
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    // 5. Self-Reflection catalog integrity & non-repeating date rotation
    @Test
    fun selfReflectionCatalog_hasTwentyPlusCalmPromptsAndNeverRepeatsAdjacentDays() {
        val catalog = ReflectionQuestionCatalog.allQuestions
        assertTrue("Expected 20+ reflective prompts", catalog.size >= 20)
        assertEquals(catalog.size, catalog.map { it.id }.toSet().size)
        assertTrue(catalog.all { it.textAr.isNotBlank() })
        assertTrue(catalog.all { it.contentTypeLabelAr == "سؤال تأملي" })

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

        var cursor = catalog.first()
        val visited = mutableSetOf<String>()
        repeat(catalog.size) {
            visited += cursor.id
            cursor = ReflectionQuestionCatalog.nextAfter(cursor.id)
        }
        assertEquals(catalog.size, visited.size)
        assertEquals(catalog.first().id, cursor.id)
    }

    // 6. Self-Reflection in-place same-day update, optional focus area (null), and 7-day weekly window boundary
    @Test
    fun selfReflectionRepository_updatesSameDayInPlaceHandlesOptionalFocusAndFiltersWeeklyWindow() = runBlocking {
        val today = CalendarDate(2026, 12, 15)
        val todayIso = today.toIsoString()
        val q1 = ReflectionQuestionCatalog.allQuestions[0]
        val q2 = ReflectionQuestionCatalog.allQuestions[1]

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
        assertEquals(2, summary.daysUsedInWeek)
        assertEquals(listOf(ReflectionFocusArea.KINDNESS_CHARITY to 1), summary.topFocusAreas)
        assertEquals(2, summary.nextWeekGoals.size)
        assertTrue(summary.nextWeekGoals.none { it.second == "هدف قديم خارج الأسبوع" })
    }

    // 7. SelfReflectionScreen Light & Dark themes + RTL + optional weekly summary toggle + empty history state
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

        composeTestRule.onNodeWithTag("self_reflection_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reflection_privacy_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reflection_question_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("self_reflection_list")
            .performScrollToNode(hasTestTag("reflection_weekly_summary_section"))
        composeTestRule.onNodeWithTag("reflection_weekly_summary_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("reflection_weekly_summary_toggle").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            composeTestRule.onAllNodesWithTag("reflection_weekly_summary_card")
                .fetchSemanticsNodes().isEmpty(),
        )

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
}
