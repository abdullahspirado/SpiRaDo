package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.NoorLocalRepository
import com.example.data.repository.QuranRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.quran.MushafFormatting
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.QuranScreen
import com.example.ui.screens.TasbeehScreen
import com.example.ui.theme.NoorTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
class TasbeehAndQuranTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var localRepository: NoorLocalRepository
    private lateinit var quranRepository: QuranRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localRepository = NoorLocalRepository(
            database = database,
            prayerTimeDao = database.prayerTimeDao(),
            athkarDao = database.athkarDao(),
            dailyWirdDao = database.dailyWirdDao(),
            tasbeehDao = database.tasbeehDao(),
        )
        runBlocking {
            localRepository.initializeDefaults()
        }
        quranRepository = QuranRepository(
            context = context,
            bookmarkDao = database.quranBookmarkDao(),
            dailyWirdDao = database.dailyWirdDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun mushafJsonAsset_hasExact604Pages6236AyahsAndRequiredBoundaries() {
        val mushaf = runBlocking { quranRepository.loadMushaf() }

        // Core structural assertions (Requirement #9)
        assertEquals(114, mushaf.surahs.size)
        assertEquals(604, mushaf.pages.size)
        assertEquals(6236, mushaf.totalAyahCount)
        assertEquals(6236, mushaf.surahs.sumOf { it.ayahCount })
        assertEquals(30, mushaf.juzEntries.size)

        // Page 1 has exactly 7 ayahs (Al-Fatihah 1:1..1:7) and 1:1 IS the Basmalah
        val page1 = mushaf.pages[0]
        assertEquals(1, page1.page)
        assertEquals(1, page1.juz)
        assertEquals(7, page1.ayahs.size)
        assertEquals(1, page1.ayahs.first().surah)
        assertEquals(1, page1.ayahs.first().ayah)
        assertEquals(MushafFormatting.STATIC_BASMALAH, page1.ayahs.first().text)

        // Page 2 first ayah is Al-Baqarah 1 (2:1) without duplicated Basmalah inside ayah text
        val page2 = mushaf.pages[1]
        assertEquals(2, page2.page)
        assertEquals(2, page2.ayahs.first().surah)
        assertEquals(1, page2.ayahs.first().ayah)
        assertEquals("الم", page2.ayahs.first().text)

        // Last ayah on Page 604 is An-Nas 6 (114:6)
        val page604 = mushaf.pages[603]
        assertEquals(604, page604.page)
        assertEquals(30, page604.juz)
        assertEquals(114, page604.ayahs.last().surah)
        assertEquals(6, page604.ayahs.last().ayah)

        // Basmalah display rules: Al-Fatihah (1) & At-Tawbah (9) do NOT show static header Basmalah
        assertFalse(MushafFormatting.shouldShowStaticBasmalah(1, 1))
        assertFalse(MushafFormatting.shouldShowStaticBasmalah(9, 1))
        assertTrue(MushafFormatting.shouldShowStaticBasmalah(2, 1))
        assertTrue(MushafFormatting.shouldShowStaticBasmalah(114, 1))
        assertFalse(MushafFormatting.shouldShowStaticBasmalah(2, 2))
    }

    @Test
    fun tasbeehScreen_incrementsUpdatesTargetAndResetsWithRoomPersistence() {
        val dateIso = "2026-11-30"

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val items by localRepository.tasbeehItems.collectAsState(initial = emptyList())
            val todayTotal by localRepository.observeTodayTasbeehTotal(dateIso).collectAsState(initial = 0)
            val recentLogs by localRepository.tasbeehRecentLogs.collectAsState(initial = emptyList())
            var hapticEnabled by remember { mutableStateOf(true) }

            NoorTheme(themeMode = AppThemeMode.DARK) {
                TasbeehScreen(
                    items = items,
                    todayTotalCount = todayTotal,
                    recentLogs = recentLogs,
                    hapticEnabled = hapticEnabled,
                    onToggleHaptic = { hapticEnabled = it },
                    onIncrement = { item ->
                        scope.launch { localRepository.incrementTasbeeh(item, dateIso) }
                    },
                    onReset = { item ->
                        scope.launch { localRepository.resetTasbeehCurrentCount(item) }
                    },
                    onUpdateTarget = { item, target ->
                        scope.launch { localRepository.updateTasbeehTarget(item, target) }
                    },
                    onAddCustomPhrase = { phrase, target ->
                        scope.launch { localRepository.addCustomTasbeeh(phrase, target) }
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tasbeeh_screen")
            .performScrollToNode(hasTestTag("tasbeeh_tap_button"))
        composeTestRule.onNodeWithTag("tasbeeh_tap_button").assertIsDisplayed()

        repeat(3) {
            composeTestRule.onNodeWithTag("tasbeeh_tap_button").performClick()
            composeTestRule.waitForIdle()
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { database.tasbeehDao().observeTasbeehItems().first().first().currentCount == 3 }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tasbeeh_count_text", useUnmergedTree = true)
            .assertTextContains("3")

        val afterTaps = runBlocking { database.tasbeehDao().observeTasbeehItems().first().first() }
        val todayTotalAfterTaps = runBlocking { database.tasbeehDao().observeTodayTotalCount(dateIso).first() }
        assertEquals(3, afterTaps.currentCount)
        assertEquals(3, afterTaps.totalAllTime)
        assertEquals(3, todayTotalAfterTaps)

        // Change target to 99
        composeTestRule.onNodeWithTag("tasbeeh_screen")
            .performScrollToNode(hasTestTag("tasbeeh_target_99"))
        composeTestRule.onNodeWithTag("tasbeeh_target_99").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { database.tasbeehDao().observeTasbeehItems().first().first().targetCount == 99 }
        }

        val afterTargetUpdate = runBlocking { database.tasbeehDao().observeTasbeehItems().first().first() }
        assertEquals(99, afterTargetUpdate.targetCount)

        // Reset current counter via confirmation dialog
        composeTestRule.onNodeWithTag("tasbeeh_screen")
            .performScrollToNode(hasTestTag("tasbeeh_reset_button"))
        composeTestRule.onNodeWithTag("tasbeeh_reset_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tasbeeh_confirm_reset_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { database.tasbeehDao().observeTasbeehItems().first().first().currentCount == 0 }
        }

        val afterReset = runBlocking { database.tasbeehDao().observeTasbeehItems().first().first() }
        assertEquals(0, afterReset.currentCount)
        assertEquals(3, afterReset.totalAllTime)
    }

    @Test
    fun tasbeehRepository_capsAtTargetWithoutExtraIncrementsOrLogs() = runBlocking {
        val dateIso = "2026-12-29"
        val item = database.tasbeehDao().observeTasbeehItems().first().first()
        localRepository.updateTasbeehTarget(item, 3)
        val targetItem = database.tasbeehDao().getTasbeehItemById(item.id)!!

        assertFalse(localRepository.incrementTasbeeh(targetItem, dateIso))
        assertFalse(localRepository.incrementTasbeeh(targetItem, dateIso))
        assertTrue(localRepository.incrementTasbeeh(targetItem, dateIso))
        // Extra taps after reaching target MUST be ignored
        assertFalse(localRepository.incrementTasbeeh(targetItem, dateIso))
        assertFalse(localRepository.incrementTasbeeh(targetItem, dateIso))

        val finalItem = database.tasbeehDao().getTasbeehItemById(item.id)!!
        val todayTotal = database.tasbeehDao().observeTodayTotalCount(dateIso).first()
        assertEquals(3, finalItem.currentCount)
        assertEquals(3L, finalItem.totalAllTime)
        assertEquals(3, todayTotal)
    }

    @Test
    fun tasbeehScreen_showsDoneAutoAdvancesToNextAtZeroAndSupportsPrevNext() {
        val dateIso = "2026-12-29"
        val itemsInitial = runBlocking {
            val all = database.tasbeehDao().observeTasbeehItems().first()
            localRepository.updateTasbeehTarget(all[0], 2)
            localRepository.updateTasbeehTarget(all[1], 3)
            database.tasbeehDao().observeTasbeehItems().first()
        }
        val firstPhrase = itemsInitial[0].phraseAr
        val secondPhrase = itemsInitial[1].phraseAr

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val items by localRepository.tasbeehItems.collectAsState(initial = emptyList())
            val todayTotal by localRepository.observeTodayTasbeehTotal(dateIso).collectAsState(initial = 0)
            val recentLogs by localRepository.tasbeehRecentLogs.collectAsState(initial = emptyList())

            NoorTheme(themeMode = AppThemeMode.LIGHT) {
                TasbeehScreen(
                    items = items,
                    todayTotalCount = todayTotal,
                    recentLogs = recentLogs,
                    hapticEnabled = false,
                    onToggleHaptic = {},
                    onIncrement = { item ->
                        scope.launch { localRepository.incrementTasbeeh(item, dateIso) }
                    },
                    onIncrementWithResult = { item, cb ->
                        scope.launch {
                            val hit = localRepository.incrementTasbeeh(item, dateIso)
                            cb(hit)
                        }
                    },
                    onReset = { item ->
                        scope.launch { localRepository.resetTasbeehCurrentCount(item) }
                    },
                    onUpdateTarget = { item, target ->
                        scope.launch { localRepository.updateTasbeehTarget(item, target) }
                    },
                    onAddCustomPhrase = { phrase, target ->
                        scope.launch { localRepository.addCustomTasbeeh(phrase, target) }
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbeeh_screen")
            .performScrollToNode(hasTestTag("tasbeeh_tap_button"))

        // Tap 1 and 2 on item 0 (target = 2) -> shows "تم", then auto-advances to item 1 starting at 0
        composeTestRule.onNodeWithTag("tasbeeh_tap_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            runBlocking { database.tasbeehDao().getTasbeehItemById(itemsInitial[0].id)!!.currentCount == 1 }
        }
        composeTestRule.onNodeWithTag("tasbeeh_tap_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            runBlocking { database.tasbeehDao().getTasbeehItemById(itemsInitial[0].id)!!.currentCount == 2 }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbeeh_screen")
            .performScrollToNode(hasTestTag("tasbeeh_goal_reached_badge"))
        composeTestRule.onNodeWithTag("tasbeeh_goal_reached_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("تم", substring = true, useUnmergedTree = true).assertIsDisplayed()

        // Extra tap while waiting must NOT push count to 3
        composeTestRule.onNodeWithTag("tasbeeh_tap_button").performClick()

        // Wait for auto-advance (~900ms) -> resets item 0 to 0, selects item 1 at 0, keeps totalAllTime & today total
        composeTestRule.waitUntil(timeoutMillis = 4_000L) {
            runBlocking { database.tasbeehDao().getTasbeehItemById(itemsInitial[0].id)!!.currentCount == 0 }
        }
        composeTestRule.waitForIdle()
        val afterAdvanceFirst = runBlocking { database.tasbeehDao().getTasbeehItemById(itemsInitial[0].id)!! }
        val todayTotalAfter = runBlocking { database.tasbeehDao().observeTodayTotalCount(dateIso).first() }
        assertEquals(0, afterAdvanceFirst.currentCount)
        assertEquals(2L, afterAdvanceFirst.totalAllTime)
        assertEquals(2, todayTotalAfter)
        composeTestRule.onNodeWithTag("tasbeeh_count_text", useUnmergedTree = true).assertTextContains("0")
        composeTestRule.onNodeWithTag("tasbeeh_screen")
            .performScrollToNode(hasTestTag("tasbeeh_prev_button"))
        composeTestRule.onNodeWithTag("tasbeeh_prev_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasText(firstPhrase) and hasAnySibling(hasTestTag("tasbeeh_tap_button")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("tasbeeh_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasText(secondPhrase) and hasAnySibling(hasTestTag("tasbeeh_tap_button")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun quranMushafScreen_navigatesPagesAppliesBasmalahRulesAndBookmarksOnLongPress() {
        val mushaf = runBlocking { quranRepository.loadMushaf() }
        val initialWirdCount = runBlocking { database.dailyWirdDao().getWirdItemCount() }
        var savedLastPage = 1
        var currentFontSize = 22f
        var currentThemeMode = AppThemeMode.LIGHT

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val bookmarks by quranRepository.bookmarks.collectAsState(initial = emptyList())
            var lastPage by remember { mutableIntStateOf(savedLastPage) }
            var fontSize by remember { mutableStateOf(currentFontSize) }
            var themeMode by remember { mutableStateOf(currentThemeMode) }
            var feedback by remember { mutableStateOf<String?>(null) }

            NoorTheme(themeMode = themeMode) {
                QuranScreen(
                    mushaf = mushaf,
                    lastQuranPage = lastPage,
                    bookmarks = bookmarks,
                    fontSizeSp = fontSize,
                    themeMode = themeMode,
                    actionFeedback = feedback,
                    onClearFeedback = { feedback = null },
                    onLastPageChanged = {
                        lastPage = it
                        savedLastPage = it
                    },
                    onFontSizeChange = {
                        fontSize = it
                        currentFontSize = it
                    },
                    onToggleNightMode = { night ->
                        val next = if (night) AppThemeMode.DARK else AppThemeMode.LIGHT
                        themeMode = next
                        currentThemeMode = next
                    },
                    onToggleAyahBookmark = { surah, ayah, pageNum, juzNum ->
                        scope.launch {
                            quranRepository.toggleAyahBookmark(surah, ayah, pageNum, juzNum)
                        }
                    },
                    onAddAyahToDailyWird = { surah, ayah, pageNum, juzNum ->
                        scope.launch {
                            quranRepository.bookmarkAyahForDailyWird(surah, ayah, pageNum, juzNum)
                        }
                    },
                    onRemoveBookmark = { id ->
                        scope.launch { quranRepository.removeBookmark(id) }
                    },
                    onOpenAbout = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Page 1: Al-Fatihah without duplicated static Basmalah
        composeTestRule.onNodeWithTag("mushaf_page_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_header_surah").assertTextContains("الفاتحة", substring = true)
        composeTestRule.onNodeWithTag("mushaf_header_juz").assertTextContains("١", substring = true)
        composeTestRule.onNodeWithTag("mushaf_page_juz_margin_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_surah_header_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_basmalah_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("mushaf_page_number_1").assertTextContains("١", substring = true)

        // Check smallest font size (16sp) renders cleanly without clipping, then increase font size & toggle Night Mode
        repeat(4) { composeTestRule.onNodeWithTag("mushaf_font_decrease").performClick() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_page_1").assertIsDisplayed()
        assertEquals(16f, currentFontSize, 0.01f)
        repeat(4) { composeTestRule.onNodeWithTag("mushaf_font_increase").performClick() }
        composeTestRule.onNodeWithTag("mushaf_night_mode_toggle").performClick()
        composeTestRule.waitForIdle()
        assertEquals(24f, currentFontSize, 0.01f)
        assertEquals(AppThemeMode.DARK, currentThemeMode)

        // Open Index -> Jump to Page 2 (Al-Baqarah 1) and verify static Basmalah appears
        composeTestRule.onNodeWithTag("mushaf_index_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_index_tab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_page_number_input").performTextClearance()
        composeTestRule.onNodeWithTag("mushaf_page_number_input").performTextInput("2")
        composeTestRule.onNodeWithTag("mushaf_jump_page_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mushaf_page_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_surah_header_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_basmalah_2").assertIsDisplayed()
        assertEquals(2, savedLastPage)

        // Open Index -> Jump to At-Tawbah (Surah 9, page 187) and confirm NO static Basmalah
        composeTestRule.onNodeWithTag("mushaf_index_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_index_tab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_page_number_input").performTextClearance()
        composeTestRule.onNodeWithTag("mushaf_page_number_input").performTextInput("187")
        composeTestRule.onNodeWithTag("mushaf_jump_page_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mushaf_page_187").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_surah_header_9").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_basmalah_9").assertDoesNotExist()

        // Jump to Page 604 and long-press paragraph to bookmark & add to Daily Wird
        composeTestRule.onNodeWithTag("mushaf_index_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_index_tab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_quick_page_604")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mushaf_page_604").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_paragraph_604_112_0")
            .assertIsDisplayed()
            .performTouchInput { longClick() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mushaf_tafsir_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_action_wird_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { database.quranBookmarkDao().observeBookmarks().first().isNotEmpty() }
        }

        val savedBookmarks = runBlocking { database.quranBookmarkDao().observeBookmarks().first() }
        val savedWirdItems = runBlocking { database.dailyWirdDao().getWirdItemsOnce() }
        assertEquals(1, savedBookmarks.size)
        assertEquals(112, savedBookmarks.first().surahNumber)
        assertEquals(604, savedBookmarks.first().pageNumber)
        assertEquals(initialWirdCount + 1, savedWirdItems.size)
        assertTrue(savedWirdItems.any { it.sourceNote.contains("الإخلاص") && it.sourceNote.contains("وردي اليومي") })
    }

    @Test
    fun aboutScreen_displaysTanzilAttributionCcByLicenseAndWebsiteLink() {
        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                AboutScreen(onBack = {})
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("about_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("حول التطبيق").assertIsDisplayed()
        composeTestRule.onNodeWithText("هدى | Hoda").assertIsDisplayed()
        composeTestRule.onNodeWithTag("about_tanzil_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("about_license_text").assertTextContains("CC BY 3.0", substring = true)
        composeTestRule.onNodeWithTag("about_tanzil_link").assertIsDisplayed()
        composeTestRule.onNodeWithText("https://tanzil.net").assertIsDisplayed()
    }
}
