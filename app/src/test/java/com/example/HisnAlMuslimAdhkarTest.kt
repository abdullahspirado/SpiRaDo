package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.AthkarProgressEntity
import com.example.data.repository.HisnAlMuslimRepository
import com.example.domain.adhkar.HisnAlMuslimConstants
import com.example.domain.adhkar.HisnAlMuslimParser
import com.example.domain.adhkar.HisnCategory
import com.example.domain.adhkar.HisnDhikr
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AdhkarAndWirdScreen
import com.example.ui.screens.HisnCategoryReader
import com.example.ui.theme.NoorTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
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
@Config(sdk = [36])
class HisnAlMuslimAdhkarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var hisnRepository: HisnAlMuslimRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        hisnRepository = HisnAlMuslimRepository(
            context = context,
            athkarDao = database.athkarDao(),
            favoriteDao = database.favoriteDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun offlineAsset_preservesEveryDhikrTextAndCountVerbatimAndSplitsMorningEvening() = runTest {
        val rawJson = context.assets.open(HisnAlMuslimConstants.ASSET_FILE)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val root = JSONObject(rawJson)
        val rawCategories = root.getJSONArray("categories")

        val document = hisnRepository.loadDocument()
        assertEquals("حصن المسلم - سعيد بن علي بن وهف القحطاني", document.source)
        // 132 raw categories, with Category 1 ("أذكار الصباح والمساء") split into 2 categories = 133
        assertEquals(rawCategories.length() + 1, document.categories.size)
        assertEquals(133, document.categories.size)

        val morning = document.morningCategory
        val evening = document.eveningCategory
        assertNotNull(morning)
        assertNotNull(evening)
        assertEquals("أذكار الصباح", morning!!.nameAr)
        assertEquals("أذكار المساء", evening!!.nameAr)

        // Morning-only items (ids 19, 20, 21) appear ONLY in Morning; Evening-only item (id 23) ONLY in Evening
        val morningItemIds = morning.adhkar.map { it.itemId }.toSet()
        val eveningItemIds = evening.adhkar.map { it.itemId }.toSet()
        assertTrue(setOf(19, 20, 21).all { it in morningItemIds })
        assertTrue(setOf(19, 20, 21).none { it in eveningItemIds })
        assertTrue(23 in eveningItemIds)
        assertFalse(23 in morningItemIds)
        assertEquals(23, morning.adhkar.size)
        assertEquals(21, evening.adhkar.size)

        // Verify EVERY dhikr text and count across ALL categories matches the JSON file verbatim (zero edits)
        val rawByCatAndItem = mutableMapOf<Pair<Int, Int>, Pair<String, Int>>()
        for (i in 0 until rawCategories.length()) {
            val catObj = rawCategories.getJSONObject(i)
            val catId = catObj.getInt("id")
            val adhkar = catObj.getJSONArray("adhkar")
            for (j in 0 until adhkar.length()) {
                val item = adhkar.getJSONObject(j)
                rawByCatAndItem[catId to item.getInt("id")] =
                    item.getString("text") to item.getInt("count").coerceAtLeast(1)
            }
        }

        document.categories.forEach { category ->
            category.adhkar.forEach { dhikr ->
                val expected = rawByCatAndItem[dhikr.sourceCategoryId to dhikr.itemId]
                assertNotNull(
                    "Dhikr (${dhikr.sourceCategoryId}, ${dhikr.itemId}) must come exclusively from JSON",
                    expected,
                )
                assertEquals(
                    "Dhikr text must remain 100% verbatim without modification",
                    expected!!.first,
                    dhikr.text,
                )
                assertEquals(
                    "Dhikr count must match JSON count exactly",
                    expected.second,
                    dhikr.count,
                )
            }
        }
    }

    @Test
    fun morningAndEveningProgress_trackedIndependentlyAndReflectedInDailyWirdSummary() = runTest {
        val document = hisnRepository.loadDocument()
        val morning = document.morningCategory!!
        val evening = document.eveningCategory!!
        val dateIso = "2026-12-01"

        // Complete 2 adhkar in Morning and 1 dhikr in Evening
        hisnRepository.saveDhikrProgress(dateIso, morning.adhkar[0], morning.adhkar[0].count)
        hisnRepository.saveDhikrProgress(dateIso, morning.adhkar[1], morning.adhkar[1].count)
        hisnRepository.saveDhikrProgress(dateIso, evening.adhkar[0], evening.adhkar[0].count)

        val todayProgress = hisnRepository.observeProgressForDate(dateIso).first()
        val summary = HisnAlMuslimParser.computeMorningEveningWirdSummary(document, todayProgress)

        assertEquals(2, summary.morning.completedCount)
        assertEquals(morning.adhkar.size, summary.morning.totalCount)
        assertEquals(1, summary.evening.completedCount)
        assertEquals(evening.adhkar.size, summary.evening.totalCount)
        assertEquals(3, summary.completedMorningAndEvening)
        assertEquals(morning.adhkar.size + evening.adhkar.size, summary.totalMorningAndEvening)
    }

    @Test
    fun hisnCategoryReader_countsUpOnEachTapAndCompletesOnlyAtExactTarget() = runTest {
        val document = hisnRepository.loadDocument()
        val morning = document.morningCategory!!
        // Verify audited fix: item 9 ("حسبى الله لا إله إلا هو...") has repeat count 7
        val hasbiItem = morning.adhkar.first { it.itemId == 9 }
        assertEquals(7, hasbiItem.count)
        // Pick two actual verbatim adhkar from Hisn Al-Muslim: one with count = 3 followed by another
        val firstMultiCount = morning.adhkar.first { it.count == 3 }
        val secondDhikr = morning.adhkar.first { it.uniqueId != firstMultiCount.uniqueId }
        val testCategory = HisnCategory(
            key = morning.key,
            sourceCategoryId = morning.sourceCategoryId,
            displayOrder = 1,
            nameAr = morning.nameAr,
            adhkar = listOf(firstMultiCount, secondDhikr),
            isMorning = true,
        )

        composeTestRule.setContent {
            NoorTheme {
                val progressMap = remember { mutableStateMapOf<String, AthkarProgressEntity>() }
                HisnCategoryReader(
                    category = testCategory,
                    progressById = progressMap,
                    favoriteIds = emptySet(),
                    hapticEnabled = false,
                    onBack = {},
                    onSaveDhikrProgress = { dhikr: HisnDhikr, completed: Int ->
                        progressMap[dhikr.uniqueId] = AthkarProgressEntity(
                            dateIso = "2026-12-01",
                            athkarId = dhikr.uniqueId,
                            category = dhikr.categoryKey,
                            completedCount = completed,
                            targetCount = dhikr.count,
                            updatedAtEpochMs = 1L,
                        )
                    },
                    onToggleFavorite = { _, _ -> },
                    onResetCategory = { progressMap.clear() },
                )
            }
        }

        composeTestRule.waitForIdle()
        // Initial state: full verbatim text displayed and count-up starts at 0
        composeTestRule.onNodeWithTag("hisn_dhikr_text_0").assertTextContains(firstMultiCount.text)
        composeTestRule.onNodeWithTag("hisn_countdown_value_0", useUnmergedTree = true).assertTextContains("0")

        // Tap 1 -> 1 (must NOT complete early)
        composeTestRule.onNodeWithTag("hisn_countdown_button_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hisn_countdown_value_0", useUnmergedTree = true).assertTextContains("1")

        // Tap 2 -> 2 (must NOT complete early)
        composeTestRule.onNodeWithTag("hisn_countdown_button_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hisn_countdown_value_0", useUnmergedTree = true).assertTextContains("2")

        // Tap 3 -> "تم" and auto-advances after 420ms to page 1 (secondDhikr)
        composeTestRule.onNodeWithTag("hisn_countdown_button_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hisn_countdown_value_0", useUnmergedTree = true).assertTextContains("تم")
        composeTestRule.mainClock.advanceTimeBy(1000L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hisn_dhikr_page_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hisn_dhikr_text_1").assertTextContains(secondDhikr.text)
    }

    @Test
    fun hisnAsset_hasAllAuditedCountsFixedAndNoZeroOrNegativeCounts() = runTest {
        val rawJson = context.assets.open(HisnAlMuslimConstants.ASSET_FILE)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val categories = JSONObject(rawJson).getJSONArray("categories")
        val countsByCatAndItem = mutableMapOf<Pair<Int, Int>, Int>()
        for (i in 0 until categories.length()) {
            val catObj = categories.getJSONObject(i)
            val catId = catObj.getInt("id")
            val adhkar = catObj.getJSONArray("adhkar")
            for (j in 0 until adhkar.length()) {
                val item = adhkar.getJSONObject(j)
                val count = item.optInt("count", 0)
                assertTrue("Category $catId item ${item.getInt("id")} must have count >= 1", count >= 1)
                countsByCatAndItem[catId to item.getInt("id")] = count
            }
        }
        assertEquals(7, countsByCatAndItem[1 to 9])
        assertEquals(3, countsByCatAndItem[33 to 1])
        assertEquals(3, countsByCatAndItem[37 to 2])
        assertEquals(3, countsByCatAndItem[42 to 1])
        assertEquals(7, countsByCatAndItem[49 to 2])
    }

    @Test
    fun dailyWirdScreen_displaysTodaysCompletedMorningAndEveningCounts() = runTest {
        val document = hisnRepository.loadDocument()
        val morning = document.morningCategory!!
        val evening = document.eveningCategory!!
        val progress = listOf(
            AthkarProgressEntity(
                dateIso = "2026-12-01",
                athkarId = morning.adhkar[0].uniqueId,
                category = morning.key,
                completedCount = morning.adhkar[0].count,
                targetCount = morning.adhkar[0].count,
                updatedAtEpochMs = 1L,
            ),
            AthkarProgressEntity(
                dateIso = "2026-12-01",
                athkarId = morning.adhkar[1].uniqueId,
                category = morning.key,
                completedCount = morning.adhkar[1].count,
                targetCount = morning.adhkar[1].count,
                updatedAtEpochMs = 2L,
            ),
            AthkarProgressEntity(
                dateIso = "2026-12-01",
                athkarId = evening.adhkar[0].uniqueId,
                category = evening.key,
                completedCount = evening.adhkar[0].count,
                targetCount = evening.adhkar[0].count,
                updatedAtEpochMs = 3L,
            ),
        )
        val summary = HisnAlMuslimParser.computeMorningEveningWirdSummary(document, progress)

        composeTestRule.setContent {
            NoorTheme {
                AdhkarAndWirdScreen(
                    hisnDocument = document,
                    hisnLoadError = null,
                    todayAthkarProgress = progress,
                    hisnFavoriteIds = emptySet(),
                    morningEveningWirdSummary = summary,
                    todayDateIso = "2026-12-01",
                    dailyWirdItems = emptyList(),
                    todayWirdLogs = emptyList(),
                    wirdStreakCount = 0,
                    todayWirdCompletionPercent = 0,
                    tasbeehItems = emptyList(),
                    todayTasbeehTotal = 0,
                    tasbeehRecentLogs = emptyList(),
                    hapticEnabled = false,
                    onToggleHaptic = {},
                    onSaveHisnDhikrProgress = { _, _ -> },
                    onToggleHisnFavorite = { _, _, _ -> },
                    onResetHisnCategory = {},
                    onRetryLoadHisn = {},
                    onUpdateWirdProgress = { _, _ -> },
                    onAddDailyWird = { _, _, _ -> },
                    onDeleteDailyWird = {},
                    onIncrementTasbeeh = { _, _ -> },
                    onResetTasbeeh = {},
                    onUpdateTasbeehTarget = { _, _ -> },
                    onAddCustomTasbeeh = { _, _ -> },
                    onDeleteCustomTasbeeh = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        // Switch to "وردي اليومي" tab
        composeTestRule.onNodeWithTag("adhkar_segment_wird").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("daily_wird_list")
            .performScrollToNode(hasTestTag("wird_morning_card"))
        composeTestRule.onNodeWithTag("wird_morning_count_text")
            .assertTextContains("أكملت 2 من ${morning.adhkar.size} ذِكرًا")

        composeTestRule.onNodeWithTag("daily_wird_list")
            .performScrollToNode(hasTestTag("wird_evening_card"))
        composeTestRule.onNodeWithTag("wird_evening_count_text")
            .assertTextContains("أكملت 1 من ${evening.adhkar.size} ذِكرًا")
    }

    @Test
    fun aboutScreen_displaysHisnAlMuslimSourceAttribution() {
        composeTestRule.setContent {
            NoorTheme {
                AboutScreen(onBack = {})
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("about_hisn_card"))
        composeTestRule.onNodeWithTag("about_hisn_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("about_hisn_source_text")
            .assertTextContains("كتاب حصن المسلم لسعيد القحطاني")

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("about_developer_card"))
        composeTestRule.onNodeWithTag("about_developer_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("about_developer_name_text")
            .assertTextContains("عبد الله محمد")
        composeTestRule.onNodeWithTag("about_whatsapp_button")
            .assertIsDisplayed()
            .assertTextContains("01145489651", substring = true)

        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("about_dedication_card"))
        composeTestRule.onNodeWithTag("about_dedication_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("about_dedication_title")
            .assertTextContains("إهداء")

        val dedicationTitle = context.getString(R.string.about_dedication_title)
        val dedicationBody = context.getString(R.string.about_dedication_body)
        val latinRegex = Regex("[A-Za-z]")
        assertFalse(latinRegex.containsMatchIn(dedicationTitle))
        assertFalse(latinRegex.containsMatchIn(dedicationBody))
        assertTrue(dedicationBody.contains("إلى والدي الغالي، أسأل الله له واسع الرحمة والمغفرة."))
        assertTrue(dedicationBody.contains("وإلى والدتي العزيزة، أسأل الله لها دوام الصحة والعافية."))
        assertTrue(dedicationBody.contains("وإلى زوجتي الحبيبة، ووالديها الكريمين، أسأل الله لهم جميعا الخير والبركة في الدنيا والآخرة."))
        assertTrue(dedicationBody.contains("وإلى إخوتي وأخواتي، أسأل الله أن يديم بيننا المحبة وأن يجمعنا على خير."))
        assertTrue(dedicationBody.contains("وإلى ولديّ حمزة ولين، أسأل الله أن يحفظهما ويجعلهما قرة عين لنا."))
    }
}
