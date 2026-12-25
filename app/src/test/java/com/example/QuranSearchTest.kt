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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.QuranRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.quran.ArabicQuranNormalizer
import com.example.domain.quran.QuranSearchIndex
import com.example.ui.screens.QuranScreen
import com.example.ui.theme.NoorTheme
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
class QuranSearchTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var quranRepository: QuranRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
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
    fun quranSearchIndex_ignoresTashkeelAndPreservesOriginalTashkeelInResults() {
        val mushaf = runBlocking { quranRepository.loadMushaf() }
        val index = QuranSearchIndex.buildFrom(mushaf)

        // Searching "الرحمن" without Tashkeel must match Uthmani/Tashkeel "الرَّحْمَـٰنِ" in 1:1 & 1:3
        val response = index.search("الرحمن")
        assertTrue(response.totalMatchesCount > 0)

        val fatihaFirst = response.results.firstOrNull { it.surahNumber == 1 && it.ayahNumber == 1 }
        assertTrue("Expected Al-Fatihah 1:1 to match 'الرحمن'", fatihaFirst != null)
        assertEquals(1, fatihaFirst!!.pageNumber)
        assertTrue(
            "Expected original ayah text with Tashkeel",
            fatihaFirst.snippetText.contains("الرَّحْمَـٰنِ"),
        )
        assertTrue("Expected highlight range for matched word", fatihaFirst.snippetHighlights.isNotEmpty())
        val firstRange = fatihaFirst.snippetHighlights.first()
        val highlightedWord = fatihaFirst.snippetText.substring(firstRange.start, firstRange.endExclusive)
        assertTrue(highlightedWord.contains("الرَّحْم"))

        // Multi-word phrase without Tashkeel
        val hamdResponse = index.search("الحمد لله رب العالمين")
        assertTrue(hamdResponse.results.any { it.surahNumber == 1 && it.ayahNumber == 2 })
    }

    @Test
    fun quranSearchIndex_unifiesAlefFormsAndTaMarbutaWithHa() {
        assertEquals("ا ا ا ا", ArabicQuranNormalizer.normalize("أ إ آ ٱ"))
        assertEquals("رحمه الله", ArabicQuranNormalizer.normalize("رَحْمَةُ اللَّهِ"))
        assertEquals("الرحمن", ArabicQuranNormalizer.normalize("ٱلرَّحْمَٰنِ"))

        val mushaf = runBlocking { quranRepository.loadMushaf() }
        val index = QuranSearchIndex.buildFrom(mushaf)

        // إِيَّاكَ نَعْبُدُ matched with plain Alef "اياك نعبد"
        val iyakaResponse = index.search("اياك نعبد")
        assertTrue(iyakaResponse.results.any { it.surahNumber == 1 && it.ayahNumber == 5 })

        // أَهْلِ الْكِتَابِ matched with plain "اهل الكتاب"
        val ahlResponse = index.search("اهل الكتاب")
        assertTrue(ahlResponse.totalMatchesCount > 0)

        // الْآخِرَةِ matched with plain Alef + Ha "الاخره"
        val akhirahResponse = index.search("الاخره")
        assertTrue(akhirahResponse.totalMatchesCount > 0)

        // الْقِيَامَةِ matched with Ha "القيامه"
        val qiyamahResponse = index.search("القيامه")
        assertTrue(qiyamahResponse.results.any { it.surahNumber == 75 && it.ayahNumber == 1 })
    }

    @Test
    fun quranSearchUi_opensFromMushafShowsHighlightedResultsAndNavigatesToExactPage() {
        val mushaf = runBlocking { quranRepository.loadMushaf() }
        val precomputedIndex = QuranSearchIndex.buildFrom(mushaf)
        var savedLastPage = 1

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val bookmarks by quranRepository.bookmarks.collectAsState(initial = emptyList())
            var lastPage by remember { mutableIntStateOf(savedLastPage) }
            var feedback by remember { mutableStateOf<String?>(null) }

            NoorTheme(themeMode = AppThemeMode.LIGHT) {
                QuranScreen(
                    mushaf = mushaf,
                    lastQuranPage = lastPage,
                    bookmarks = bookmarks,
                    fontSizeSp = 22f,
                    themeMode = AppThemeMode.LIGHT,
                    actionFeedback = feedback,
                    onClearFeedback = { feedback = null },
                    onLastPageChanged = {
                        lastPage = it
                        savedLastPage = it
                    },
                    onFontSizeChange = {},
                    onToggleNightMode = {},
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
                    precomputedSearchIndex = precomputedIndex,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Prominent "بحث" button visible on Mushaf page 1
        composeTestRule.onNodeWithTag("mushaf_page_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_search_button")
            .assertIsDisplayed()
            .assertTextContains("بحث", substring = true)
            .performClick()
        composeTestRule.waitForIdle()

        // Search screen opens in pure Arabic
        composeTestRule.onNodeWithTag("quran_search_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quran_search_title").assertTextContains("البحث في القرآن الكريم")
        composeTestRule.onNodeWithTag("quran_search_input").assertIsDisplayed()

        // Query nonexistent word -> polite Arabic empty state
        composeTestRule.onNodeWithTag("quran_search_input").performTextInput("كلمةغيرموجودةبالقران")
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            composeTestRule.onAllNodesWithTag("quran_search_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("quran_search_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("لم يتم العثور على آيات مطابقة لبحثك", substring = true)
            .assertIsDisplayed()

        // Clear search using Arabic clear button, then query Ayat al-Kursi without Tashkeel or Alef hamza
        composeTestRule.onNodeWithTag("quran_search_clear_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quran_search_input")
            .performTextInput("لا اله الا هو الحي القيوم")

        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            composeTestRule.onAllNodesWithTag("quran_search_result_2_255")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // Verify Surah name, Ayah number, Page number badge, and Tashkeel text are displayed
        val resultNode = composeTestRule.onNodeWithTag("quran_search_result_2_255")
        resultNode.performScrollTo()
        resultNode.assertIsDisplayed()
        composeTestRule.onNodeWithTag("quran_search_result_text_2_255", useUnmergedTree = true)
            .assertTextContains("الْحَيُّ الْقَيُّومُ", substring = true)

        // Tap the result -> opens Mushaf directly on Page 42
        resultNode.performClick()
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            composeTestRule.onAllNodesWithTag("mushaf_page_42")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mushaf_page_42").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_header_surah").assertTextContains("البقرة", substring = true)
        assertEquals(42, savedLastPage)
    }

    @Test
    fun quranSearchUiStrings_containZeroEnglishLetters() {
        val searchStringResIds = listOf(
            R.string.quran_search_button,
            R.string.quran_search_screen_title,
            R.string.quran_search_input_placeholder,
            R.string.quran_search_initial_hint,
            R.string.quran_search_quick_suggestions,
            R.string.quran_search_empty_results,
            R.string.cd_quran_search_back,
            R.string.cd_quran_search_button,
        )
        val asciiLetters = Regex("[A-Za-z]")
        for (resId in searchStringResIds) {
            val text = context.getString(resId)
            assertFalse("Unexpected English letters in Arabic search UI string: $text", asciiLetters.containsMatchIn(text))
        }
    }
}
