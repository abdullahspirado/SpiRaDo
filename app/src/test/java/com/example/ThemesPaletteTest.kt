package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entities.PrayerTime
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.UserPreferences
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.HodaHomeScreen
import com.example.ui.theme.hoda.HodaColors
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.hoda.resolveHodaPalette
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemesPaletteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun selectableThemes_containsFifteenDistinctThemesWithValidContrastAndPureArabicNewNames() {
        val selectable = AppThemeMode.SELECTABLE_THEMES
        assertEquals(
            listOf(
                AppThemeMode.LIGHT,
                AppThemeMode.NAVY,
                AppThemeMode.BLACK,
                AppThemeMode.PURPLE,
                AppThemeMode.TEAL,
                AppThemeMode.DEEP_EMERALD,
                AppThemeMode.BURGUNDY,
                AppThemeMode.CHARCOAL,
                AppThemeMode.SAND_BEIGE,
                AppThemeMode.CRIMSON_BURGUNDY,
                AppThemeMode.TURQUOISE_TERRACOTTA,
                AppThemeMode.NAVY_ORANGE,
                AppThemeMode.WARM_EMERALD,
                AppThemeMode.WARM_CREAM,
                AppThemeMode.CHARCOAL_TERRACOTTA,
            ),
            selectable,
        )

        val palettes = selectable.map { resolveHodaPalette(it, systemIsDark = it.isDarkPalette) }
        val byMode = palettes.associateBy { it.mode }

        assertEquals(15, palettes.map { it.background }.toSet().size)
        // LIGHT and WARM_CREAM both explicitly use #FFFFFF for cards
        assertEquals(14, palettes.map { it.card }.toSet().size)
        assertEquals(15, palettes.map { it.shortcutTile }.toSet().size)

        palettes.forEach { palette ->
            if (palette.mode == AppThemeMode.LIGHT) {
                assertFalse(palette.isDark)
                assertEquals(Color.Transparent, palette.heroOverlayTop)
                assertEquals(Color.Transparent, palette.heroOverlayBottom)
            } else if (palette.mode == AppThemeMode.SAND_BEIGE || palette.mode == AppThemeMode.WARM_CREAM) {
                assertFalse(palette.isDark)
                assertTrue(palette.heroOverlayTop.alpha > 0f)
                assertTrue(palette.heroOverlayBottom.alpha > 0f)
            } else {
                assertTrue(palette.isDark)
                assertTrue(palette.heroOverlayTop.alpha > 0f)
                assertTrue(palette.heroOverlayBottom.alpha > 0f)
            }
        }

        // Exact user-specified values for the existing 4 extended themes (untouched)
        val deepEmerald = byMode.getValue(AppThemeMode.DEEP_EMERALD)
        assertEquals(Color(0xFF07231B), deepEmerald.background)
        assertEquals(Color(0xFF0C3128), deepEmerald.card)
        assertEquals(Color(0xFFC9A75E), deepEmerald.gold)
        assertEquals(Color(0xFFFFFFFF), deepEmerald.primaryText)

        val burgundy = byMode.getValue(AppThemeMode.BURGUNDY)
        assertEquals(Color(0xFF2A0E14), burgundy.background)
        assertEquals(Color(0xFF3A151D), burgundy.card)
        assertEquals(Color(0xFFD4AF6A), burgundy.gold)
        assertEquals(Color(0xFFFFFFFF), burgundy.primaryText)

        val charcoal = byMode.getValue(AppThemeMode.CHARCOAL)
        assertEquals(Color(0xFF17181A), charcoal.background)
        assertEquals(Color(0xFF212326), charcoal.card)
        assertEquals(Color(0xFFC9A75E), charcoal.gold)
        assertEquals(Color(0xFFFFFFFF), charcoal.primaryText)

        val sandBeige = byMode.getValue(AppThemeMode.SAND_BEIGE)
        assertEquals(Color(0xFFF2ECE0), sandBeige.background)
        assertEquals(Color(0xFFFBF7EF), sandBeige.card)
        assertEquals(Color(0xFF0B4A38), sandBeige.colorScheme.primary)
        assertEquals(Color(0xFFB08D4F), sandBeige.gold)
        assertFalse(sandBeige.isDark)

        // Exact user-specified values & contrast >= 4.5:1 & pure Arabic for the 6 new themes
        val expectedNew = listOf(
            Triple(AppThemeMode.CRIMSON_BURGUNDY, Color(0xFF45111F), Color(0xFF5A1829)) to
                Triple(Color(0xFFE9A13B), Color(0xFFFFF3E3), "عنابي وقرمزي"),
            Triple(AppThemeMode.TURQUOISE_TERRACOTTA, Color(0xFF1E5A63), Color(0xFF276E78)) to
                Triple(Color(0xFFE2725B), Color(0xFFFFF7EF), "تركواز وطوبي"),
            Triple(AppThemeMode.NAVY_ORANGE, Color(0xFF101B3B), Color(0xFF1B2B5A)) to
                Triple(Color(0xFFFF8A3D), Color(0xFFFFF3E6), "كحلي وبرتقالي"),
            Triple(AppThemeMode.WARM_EMERALD, Color(0xFF0E3B2E), Color(0xFF14513F)) to
                Triple(Color(0xFFF2A65A), Color(0xFFFFF8EC), "زمردي دافي"),
            Triple(AppThemeMode.WARM_CREAM, Color(0xFFFFF4E4), Color(0xFFFFFFFF)) to
                Triple(Color(0xFFC2410C), Color(0xFF2A1A12), "كريمي دافي"),
            Triple(AppThemeMode.CHARCOAL_TERRACOTTA, Color(0xFF1C1917), Color(0xFF292524)) to
                Triple(Color(0xFFE25822), Color(0xFFFDF6EC), "فحمي وطوبي"),
        )
        val latinRegex = Regex("[A-Za-z]")
        expectedNew.forEach { (base, rest) ->
            val (mode, bg, card) = base
            val (accent, text, labelAr) = rest
            val palette = byMode.getValue(mode)
            assertEquals(labelAr, mode.labelAr)
            assertEquals(bg, palette.background)
            assertEquals(card, palette.card)
            assertEquals(accent, palette.gold)
            assertEquals(accent, palette.colorScheme.primary)
            assertEquals(text, palette.primaryText)
            assertFalse("Theme label contains Latin text: ${mode.labelAr}", latinRegex.containsMatchIn(mode.labelAr))
            assertFalse("Theme description contains Latin text: ${mode.descriptionAr}", latinRegex.containsMatchIn(mode.descriptionAr))
            assertTrue("Contrast text/bg < 4.5 for ${mode.name}", contrastRatio(palette.primaryText, palette.background) >= 4.5)
            assertTrue("Contrast text/card < 4.5 for ${mode.name}", contrastRatio(palette.primaryText, palette.card) >= 4.5)
            assertTrue("Contrast secondary/bg < 4.5 for ${mode.name}", contrastRatio(palette.secondaryText, palette.background) >= 4.5)
            assertTrue("Contrast secondary/card < 4.5 for ${mode.name}", contrastRatio(palette.secondaryText, palette.card) >= 4.5)
            assertTrue("Contrast onPrimary/primary < 4.5 for ${mode.name}", contrastRatio(palette.colorScheme.onPrimary, palette.colorScheme.primary) >= 4.5)
        }
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else Math.pow((d + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrastRatio(c1: Color, c2: Color): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        val bright = maxOf(l1, l2)
        val dark = minOf(l1, l2)
        return (bright + 0.05) / (dark + 0.05)
    }

    @Test
    fun userPreferencesRepository_persistsAllNineThemeModes() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val tempFile = File.createTempFile("themes_pref_test", ".preferences_pb", context.cacheDir)
        tempFile.deleteOnExit()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFile },
        )
        val repo = UserPreferencesRepository(dataStore)

        for (mode in AppThemeMode.SELECTABLE_THEMES) {
            repo.setThemeMode(mode)
            assertEquals(mode, repo.preferencesFlow.first().themeMode)
        }
    }

    @Test
    fun appearanceScreen_displaysNineThemesAndTriggersSelection() {
        var selected: AppThemeMode? = null

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.DEEP_EMERALD) {
                AppearanceScreen(
                    selectedMode = AppThemeMode.DEEP_EMERALD,
                    onSelectTheme = { selected = it },
                    onBack = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("appearance_screen").assertIsDisplayed()
        composeTestRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("appearance_theme_card_DEEP_EMERALD"))
        composeTestRule.onNodeWithTag("appearance_theme_selected_DEEP_EMERALD", useUnmergedTree = true)
            .assertIsDisplayed()

        for (mode in AppThemeMode.SELECTABLE_THEMES) {
            composeTestRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
                .performScrollToNode(hasTestTag("appearance_theme_card_${mode.name}"))
            composeTestRule.onNodeWithTag("appearance_theme_card_${mode.name}").assertIsDisplayed()
        }

        composeTestRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("appearance_theme_card_SAND_BEIGE"))
        composeTestRule.onNodeWithTag("appearance_theme_card_SAND_BEIGE").performClick()

        assertEquals(AppThemeMode.SAND_BEIGE, selected)
    }

    @Test
    fun hodaHomeScreen_showsHeroOverlayOnlyInDarkThemes() {
        val nowMs = System.currentTimeMillis()
        val prefs = UserPreferences(cityNameAr = "القاهرة")
        val today = PrayerTime(
            scheduleKey = "test-hero-today",
            dateIso = "2026-12-27",
            cityId = prefs.cityId,
            cityNameAr = prefs.cityNameAr,
            timeZoneId = prefs.timeZoneId,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            altitudeMeters = prefs.altitudeMeters,
            calculationMethod = CalculationMethod.EGYPTIAN.name,
            asrMadhab = AsrMadhab.SHAFI.name,
            fajrEpochMs = nowMs - 4 * 60 * 60_000L,
            sunriseEpochMs = nowMs - 3 * 60 * 60_000L,
            dhuhrEpochMs = nowMs + 2 * 60 * 60_000L,
            asrEpochMs = nowMs + 5 * 60 * 60_000L,
            maghribEpochMs = nowMs + 7 * 60 * 60_000L,
            ishaEpochMs = nowMs + 9 * 60 * 60_000L,
            hijriYear = 1448,
            hijriMonth = 7,
            hijriDay = 17,
            computedAtEpochMs = nowMs,
        )

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                HodaHomeScreen(
                    preferences = prefs,
                    todayPrayerTime = today,
                    tomorrowPrayerTime = null,
                    todayDateIso = today.dateIso,
                    hasSavedTodayReflection = false,
                    lastQuranPage = 1,
                    lastQuranSurahNameAr = null,
                    hasQuranBookmarks = false,
                    onOpenCitySetup = {},
                    onOpenSettings = {},
                    onOpenHijriSettings = {},
                    onNavigateToPrayer = {},
                    onNavigateToQibla = {},
                    onNavigateToAdhkar = {},
                    onNavigateToTasbeeh = {},
                    onNavigateToQuran = {},
                    onNavigateToRuqyah = {},
                    onNavigateToSelfReflection = {},
                )
            }
        }
        assertTrue(
            composeTestRule.onAllNodesWithTag("home_hero_theme_overlay", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    @Test
    fun hodaHomeScreen_navyThemeRendersHeroOverlay() {
        val nowMs = System.currentTimeMillis()
        val prefs = UserPreferences(cityNameAr = "القاهرة")
        val today = PrayerTime(
            scheduleKey = "test-hero-navy",
            dateIso = "2026-12-27",
            cityId = prefs.cityId,
            cityNameAr = prefs.cityNameAr,
            timeZoneId = prefs.timeZoneId,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            altitudeMeters = prefs.altitudeMeters,
            calculationMethod = CalculationMethod.EGYPTIAN.name,
            asrMadhab = AsrMadhab.SHAFI.name,
            fajrEpochMs = nowMs - 4 * 60 * 60_000L,
            sunriseEpochMs = nowMs - 3 * 60 * 60_000L,
            dhuhrEpochMs = nowMs + 2 * 60 * 60_000L,
            asrEpochMs = nowMs + 5 * 60 * 60_000L,
            maghribEpochMs = nowMs + 7 * 60 * 60_000L,
            ishaEpochMs = nowMs + 9 * 60 * 60_000L,
            hijriYear = 1448,
            hijriMonth = 7,
            hijriDay = 17,
            computedAtEpochMs = nowMs,
        )

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.NAVY) {
                HodaHomeScreen(
                    preferences = prefs,
                    todayPrayerTime = today,
                    tomorrowPrayerTime = null,
                    todayDateIso = today.dateIso,
                    hasSavedTodayReflection = false,
                    lastQuranPage = 1,
                    lastQuranSurahNameAr = null,
                    hasQuranBookmarks = false,
                    onOpenCitySetup = {},
                    onOpenSettings = {},
                    onOpenHijriSettings = {},
                    onNavigateToPrayer = {},
                    onNavigateToQibla = {},
                    onNavigateToAdhkar = {},
                    onNavigateToTasbeeh = {},
                    onNavigateToQuran = {},
                    onNavigateToRuqyah = {},
                    onNavigateToSelfReflection = {},
                )
            }
        }
        composeTestRule.onNodeWithTag("home_hero_theme_overlay", useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
