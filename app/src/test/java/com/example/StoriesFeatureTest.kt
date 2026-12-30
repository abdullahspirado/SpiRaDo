package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.StoriesRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.stories.StoriesCatalog
import com.example.ui.screens.StoriesScreen
import com.example.ui.theme.hoda.HodaTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoriesFeatureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun repository_loadsAll65StoriesFromAssetsAndCachesInstance() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StoriesRepository(context)
        val first = repo.loadCatalog()
        val second = repo.loadCatalog()

        assertNotNull(first)
        assertSame(first, second)
        val catalog = first!!
        assertEquals(65, catalog.items.size)
        assertEquals(25, catalog.prophets().size)

        val groups = catalog.companionsByGroup()
        assertEquals(StoriesCatalog.COMPANION_GROUP_ORDER, groups.map { it.first })
        assertEquals(40, groups.sumOf { it.second.size })

        val amr = catalog.items.first { it.id == "amribnalas" }
        assertFalse(amr.hasVideoUrl)
        assertNull(amr.video)
        assertTrue(amr.hasDeathSection)
        assertFalse(amr.hasQuranSection)

        val muhammad = catalog.items.first { it.id == "muhammad" }
        assertTrue(muhammad.hasVideoUrl)
        assertTrue(muhammad.video!!.url.contains("playlist"))
    }

    @Test
    fun storiesScreen_showsProphetsAndCompanionsAndConditionalDetailSections() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = StoriesRepository(context).loadCatalog()!!
        var openedUrl: String? = null

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                StoriesScreen(
                    catalog = catalog,
                    isLoading = false,
                    onBack = {},
                    onOpenVideoUrl = { openedUrl = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("stories_tab_prophets").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_tab_companions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_card_adam").assertIsDisplayed()

        // Open Adam (has Quran, lessons, video; no hadith, sira, death)
        composeTestRule.onNodeWithTag("story_card_adam").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("story_detail_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_detail_list")
            .performScrollToNode(hasTestTag("story_section_quran"))
        composeTestRule.onNodeWithTag("story_section_quran").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("story_section_hadith").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("story_section_sira").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("story_section_death").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("story_detail_list")
            .performScrollToNode(hasTestTag("story_watch_video_button"))
        composeTestRule.onNodeWithTag("story_watch_video_button").performClick()
        assertEquals("https://www.youtube.com/watch?v=1jM7uOPHmAo", openedUrl)
        // Must not display English channel name anywhere on screen
        composeTestRule.onNodeWithText("Othman Alkamees", substring = true).assertDoesNotExist()

        // Return to list, switch to Companions tab, verify group header and Amr (no video, has death)
        composeTestRule.onNodeWithTag("stories_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stories_tab_companions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stories_group_header_العشرة المبشرون بالجنة").assertIsDisplayed()

        composeTestRule.onNodeWithTag("stories_companions_list")
            .performScrollToNode(hasTestTag("story_card_amribnalas"))
        composeTestRule.onNodeWithTag("story_card_amribnalas").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, composeTestRule.onAllNodesWithTag("story_section_quran").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("story_watch_video_button").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("story_detail_list")
            .performScrollToNode(hasTestTag("story_section_death"))
        composeTestRule.onNodeWithTag("story_section_death").assertIsDisplayed()
    }

    @Test
    fun storiesScreen_showsNoStoriesMessageWhenCatalogIsNullOrCorrupt() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StoriesRepository(context)
        val corruptParsed = runCatching { repo.parseCatalogJson("{bad json") }.getOrNull()
        assertNull(corruptParsed)

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                StoriesScreen(
                    catalog = null,
                    isLoading = false,
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("لا توجد قصص").assertIsDisplayed()
    }

    @Test
    fun storiesRepository_ignoresNullAndMissingFieldsSafely() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StoriesRepository(context)
        val partial = repo.parseCatalogJson(
            """
            {
              "name": "قصص",
              "items": [
                { "id": "p1", "category": "prophets", "order": 1, "name": "قصة ناقصة", "video": null, "ayahs": [null, ""], "hadith": null, "lessons": null, "death": null },
                "not_an_object",
                { "id": "", "category": "prophets" }
              ]
            }
            """.trimIndent(),
        )
        assertEquals(1, partial.items.size)
        val item = partial.items.first()
        assertFalse(item.hasVideoUrl)
        assertFalse(item.hasQuranSection)
        assertFalse(item.hasHadithSection)
        assertFalse(item.hasSiraSection)
        assertFalse(item.hasLessonsSection)
        assertFalse(item.hasDeathSection)
    }

    @Test
    fun storiesScreen_opensAll65StoriesAcrossBothTabsWithoutCrashing() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = StoriesRepository(context).loadCatalog()!!
        val prophets = catalog.prophets()
        val companions = catalog.companionsByGroup().flatMap { it.second }
        assertEquals(65, prophets.size + companions.size)

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                StoriesScreen(
                    catalog = catalog,
                    isLoading = false,
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open every single prophet story (25)
        prophets.forEach { story ->
            composeTestRule.onNodeWithTag("stories_prophets_list")
                .performScrollToNode(hasTestTag("story_card_${story.id}"))
            composeTestRule.onNodeWithTag("story_card_${story.id}").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("story_detail_screen").assertIsDisplayed()
            composeTestRule.onNodeWithTag("stories_back_button").performClick()
            composeTestRule.waitForIdle()
        }

        // Switch to companions tab and open every single companion story (40)
        composeTestRule.onNodeWithTag("stories_tab_companions").performClick()
        composeTestRule.waitForIdle()
        companions.forEach { story ->
            composeTestRule.onNodeWithTag("stories_companions_list")
                .performScrollToNode(hasTestTag("story_card_${story.id}"))
            composeTestRule.onNodeWithTag("story_card_${story.id}").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("story_detail_screen").assertIsDisplayed()
            composeTestRule.onNodeWithTag("stories_back_button").performClick()
            composeTestRule.waitForIdle()
        }

        // Switch back to prophets tab cleanly
        composeTestRule.onNodeWithTag("stories_tab_prophets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stories_prophets_list").assertIsDisplayed()
    }
}
