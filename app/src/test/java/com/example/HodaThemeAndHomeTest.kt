package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.data.local.entities.PrayerTime
import com.example.domain.hijri.UmmAlQuraCalendar
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.UserPreferences
import com.example.domain.model.CitiesCatalog
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.data.repository.RuqyahRepository
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.ui.components.HodaBottomNavigationBar
import com.example.ui.navigation.NoorTab
import com.example.ui.screens.HodaHomeScreen
import com.example.ui.screens.RuqyahScreen
import com.example.ui.isMainTabSwipeEnabled
import com.example.ui.theme.hoda.HodaColors
import com.example.ui.theme.hoda.HodaSpacing
import com.example.ui.theme.hoda.HodaTheme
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
class HodaThemeAndHomeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun hodaColorsAndSpacing_matchDesignSystemTokens() {
        assertEquals(Color(0xFF013B2C), HodaColors.PrimaryEmerald)
        assertEquals(Color(0xFF0B5A44), HodaColors.EmeraldGradientLight)
        assertEquals(Color(0xFFC5A45D), HodaColors.MutedGold)
        assertEquals(Color(0xFFF6F4ED), HodaColors.CreamBackground)
        assertEquals(Color(0xFFFFFFFF), HodaColors.WhiteCard)
        assertEquals(Color(0xFF293A35), HodaColors.PrimaryText)
        assertEquals(Color(0xFF6B7A74), HodaColors.SecondaryText)
        assertEquals(Color(0xFF0E1512), HodaColors.DarkBackground)
        assertEquals(Color(0xFF16211D), HodaColors.DarkCard)
        assertEquals(Color(0xFFFBF9F2), HodaColors.ShortcutCreamTile)
        assertEquals(Color(0xFF1A2722), HodaColors.DarkShortcutTile)
        assertEquals(Color(0xFFFBF7EA), HodaColors.MushafPaper)
        assertEquals(AppThemeMode.LIGHT, UserPreferences().themeMode)

        assertEquals(4.dp, HodaSpacing.xs)
        assertEquals(8.dp, HodaSpacing.sm)
        assertEquals(12.dp, HodaSpacing.md)
        assertEquals(16.dp, HodaSpacing.lg)
        assertEquals(20.dp, HodaSpacing.xl)
        assertEquals(24.dp, HodaSpacing.xxl)
    }

    @Test
    fun hijriDate_singleSourceMatchesBetweenPrayerCalculatorAndUmmAlQura() {
        val calculator = PrayerTimeCalculator()
        val city = CitiesCatalog.findById("cairo")!!
        val dates = listOf(
            CalendarDate(2026, 2, 18),
            CalendarDate(2026, 12, 27),
            CalendarDate(2027, 1, 1),
        )
        for (date in dates) {
            for (offset in -2..2) {
                val expected = UmmAlQuraCalendar.fromGregorian(date, offsetDays = offset)
                val calculated = calculator.calculateForCity(
                    date = date,
                    city = city,
                    method = CalculationMethod.EGYPTIAN,
                    madhab = AsrMadhab.SHAFI,
                    hijriOffsetDays = offset,
                )
                assertEquals(expected.year, calculated.hijriYear)
                assertEquals(expected.month, calculated.hijriMonth)
                assertEquals(expected.day, calculated.hijriDay)
            }
        }
    }

    @Test
    fun hodaHomeScreen_rendersAllRequiredSectionsAndConditionalContinueQuran() {
        val nowMs = System.currentTimeMillis()
        val prefs = UserPreferences(cityNameAr = "القاهرة")
        val today = PrayerTime(
            scheduleKey = "test-today",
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

        var qiblaClicked = false
        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                HodaHomeScreen(
                    preferences = prefs,
                    todayPrayerTime = today,
                    tomorrowPrayerTime = null,
                    todayDateIso = "2026-12-27",
                    hasSavedTodayReflection = false,
                    lastQuranPage = 1,
                    lastQuranSurahNameAr = null,
                    hasQuranBookmarks = false,
                    onOpenCitySetup = {},
                    onOpenSettings = {},
                    onOpenHijriSettings = {},
                    onNavigateToPrayer = {},
                    onNavigateToQibla = { qiblaClicked = true },
                    onNavigateToAdhkar = {},
                    onNavigateToTasbeeh = {},
                    onNavigateToQuran = {},
                    onNavigateToDua = {},
                    onNavigateToStories = {},
                    onNavigateToRuqyah = {},
                    onNavigateToSelfReflection = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_top_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_next_prayer_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hero_ornament_dome", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_hero_bg_image", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_next_prayer_countdown", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_times_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_item_fajr", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_item_isha", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_screen_list")
            .performScrollToNode(hasTestTag("home_shortcuts_grid"))
        listOf(
            "home_shortcut_qibla",
            "home_shortcut_adhkar",
            "home_shortcut_tasbeeh",
            "home_shortcut_quran",
            "home_shortcut_stories",
            "home_shortcut_goals",
            "home_shortcut_ruqyah",
            "home_shortcut_prayer_times",
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_shortcut_dua").fetchSemanticsNodes().size)
        composeTestRule.onNode(
            hasText("الأذكار والدعاء") and hasAnyAncestor(hasTestTag("home_shortcut_adhkar")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        listOf(
            "home_shortcut_qibla_image",
            "home_shortcut_adhkar_image",
            "home_shortcut_tasbeeh_image",
            "home_shortcut_quran_image",
            "home_shortcut_goals_image",
            "home_shortcut_prayer_times_image",
        ).forEach { imageTag ->
            composeTestRule.onNodeWithTag(imageTag, useUnmergedTree = true).assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("home_shortcut_stories_icon", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_shortcut_ruqyah_calligraphy_text", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNode(
            hasText("الرقية\nالشرعية") and hasTestTag("home_shortcut_ruqyah_calligraphy_text"),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_shortcut_ruqyah_image", useUnmergedTree = true).fetchSemanticsNodes().size)

        composeTestRule.onNodeWithTag("home_shortcut_qibla").performClick()
        assertEquals(true, qiblaClicked)

        // Duplicate «وقفة مع النفس» card removed; «الأهداف» shortcut remains as single Home entry
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_self_reflection_card").fetchSemanticsNodes().size)

        // Must NOT show continue Quran card when no saved progress/bookmark exists
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_continue_quran_card").fetchSemanticsNodes().size)
    }

    @Test
    fun hodaHomeScreen_showsContinueQuranCardWhenProgressExists() {
        val prefs = UserPreferences(cityNameAr = "القاهرة")
        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.DARK) {
                HodaHomeScreen(
                    preferences = prefs,
                    todayPrayerTime = null,
                    tomorrowPrayerTime = null,
                    todayDateIso = "2026-12-27",
                    hasSavedTodayReflection = true,
                    lastQuranPage = 42,
                    lastQuranSurahNameAr = "البقرة",
                    hasQuranBookmarks = false,
                    onOpenCitySetup = {},
                    onOpenSettings = {},
                    onOpenHijriSettings = {},
                    onNavigateToPrayer = {},
                    onNavigateToQibla = {},
                    onNavigateToAdhkar = {},
                    onNavigateToTasbeeh = {},
                    onNavigateToQuran = {},
                    onNavigateToDua = {},
                    onNavigateToRuqyah = {},
                    onNavigateToSelfReflection = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen_list")
            .performScrollToNode(hasTestTag("home_continue_quran_card"))
        composeTestRule.onNodeWithTag("home_continue_quran_card").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("البقرة", substring = true) and hasAnyAncestor(hasTestTag("home_continue_quran_card")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun hodaHomeScreen_showsSalawatCardWithStatusAndNavigates() {
        var salawatOpened = false
        val enabledPrefs = UserPreferences(
            cityNameAr = "القاهرة",
            salawatPreferences = com.example.domain.salawat.SalawatReminderPreferences(enabled = true),
        )
        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                HodaHomeScreen(
                    preferences = enabledPrefs,
                    todayPrayerTime = null,
                    tomorrowPrayerTime = null,
                    todayDateIso = "2026-12-27",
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
                    onNavigateToDua = {},
                    onNavigateToRuqyah = {},
                    onNavigateToSelfReflection = {},
                    onNavigateToSalawat = { salawatOpened = true },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen_list")
            .performScrollToNode(hasTestTag("home_salawat_card"))
        composeTestRule.onNodeWithTag("home_salawat_card").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("الصلاة على النبي") and hasAnyAncestor(hasTestTag("home_salawat_card")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("شغّال", substring = true) and hasTestTag("home_salawat_status_text"),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_salawat_card").performClick()
        assertEquals(true, salawatOpened)
    }

    @Test
    fun hodaBottomNavigationBar_rendersFiveTabsAndDispatchesSelection() {
        var selectedTab = NoorTab.HOME
        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                HodaBottomNavigationBar(
                    isTabSelected = { it == selectedTab },
                    onSelectTab = { selectedTab = it },
                )
            }
        }
        composeTestRule.waitForIdle()
        NoorTab.entries.forEach { tab ->
            composeTestRule.onNodeWithTag(tab.testTag).assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag(NoorTab.QURAN.testTag).performClick()
        assertEquals(NoorTab.QURAN, selectedTab)
    }

    @Test
    fun ruqyahScreen_rendersThreeCanonicalQuranAndSunnahSectionHeadings() {
        val sampleItems = RuqyahRepository.READ_SPECS.map { spec ->
            RuqyahReadItem(
                id = spec.id,
                titleAr = spec.titleAr,
                categoryAr = spec.categoryAr,
                textAr = spec.fallbackTextAr,
                defaultRepeats = spec.defaultRepeats,
                sourceAr = spec.sourceAr,
            )
        }
        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                RuqyahScreen(
                    readItems = sampleItems,
                    isReadLoading = false,
                    audioCatalog = RuqyahCatalogState(),
                    fontSizeSp = 22,
                    onChangeFontSizeSp = {},
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ruqyah_read_list")
            .performScrollToNode(hasTestTag("ruqyah_section_verses"))
        composeTestRule.onNodeWithTag("ruqyah_section_verses").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ruqyah_read_list")
            .performScrollToNode(hasTestTag("ruqyah_section_prophetic"))
        composeTestRule.onNodeWithTag("ruqyah_section_prophetic").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ruqyah_read_list")
            .performScrollToNode(hasTestTag("ruqyah_section_healing"))
        composeTestRule.onNodeWithTag("ruqyah_section_healing").assertIsDisplayed()
    }

    @Test
    fun mainTabSwipePolicy_disablesOuterSwipeOnlyOnHorizontallyScrollableScreens() {
        assertTrue(isMainTabSwipeEnabled(NoorTab.HOME, isImsakiyahOpen = false, isAdhkarReaderOpen = false))
        assertTrue(isMainTabSwipeEnabled(NoorTab.MORE, isImsakiyahOpen = false, isAdhkarReaderOpen = false))
        assertTrue(isMainTabSwipeEnabled(NoorTab.PRAYER, isImsakiyahOpen = false, isAdhkarReaderOpen = false))
        assertTrue(isMainTabSwipeEnabled(NoorTab.ADHKAR, isImsakiyahOpen = false, isAdhkarReaderOpen = false))

        // Disabled on Mushaf, Imsakiyah table, and Hisn Al-Muslim reader
        assertFalse(isMainTabSwipeEnabled(NoorTab.QURAN, isImsakiyahOpen = false, isAdhkarReaderOpen = false))
        assertFalse(isMainTabSwipeEnabled(NoorTab.PRAYER, isImsakiyahOpen = true, isAdhkarReaderOpen = false))
        assertFalse(isMainTabSwipeEnabled(NoorTab.ADHKAR, isImsakiyahOpen = false, isAdhkarReaderOpen = true))

        // Opening Imsakiyah or Adhkar reader must not break swiping on other tabs
        assertTrue(isMainTabSwipeEnabled(NoorTab.HOME, isImsakiyahOpen = true, isAdhkarReaderOpen = true))
        assertTrue(isMainTabSwipeEnabled(NoorTab.MORE, isImsakiyahOpen = true, isAdhkarReaderOpen = true))
    }
}
