package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entities.PrayerTime
import com.example.data.repository.TafsirRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.UserPreferences
import com.example.domain.quran.MushafAyah
import com.example.domain.quran.MushafSurah
import com.example.domain.tafsir.AyahTafsirEntry
import com.example.ui.LocationSyncState
import com.example.ui.screens.PrayerTimesScreen
import com.example.ui.screens.TafsirBottomSheet
import com.example.ui.theme.hoda.HodaTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TafsirAndPrayerTabFixTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun tafsirRepository_streamsMultipleSurahsBeyondAlFatihah() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = TafsirRepository(context)

        val fatihah = repo.getAyahTafsir(1, 1)
        val hijr = repo.getAyahTafsir(15, 7)
        val ikhlas = repo.getAyahTafsir(112, 1)

        assertNotNull(fatihah)
        assertTrue(fatihah!!.tafsirText.isNotBlank())
        assertTrue(fatihah.words.isNotEmpty())

        assertNotNull(hijr)
        assertTrue(hijr!!.tafsirText.isNotBlank())
        assertTrue(hijr.words.isNotEmpty())

        assertNotNull(ikhlas)
        assertTrue(ikhlas!!.tafsirText.isNotBlank())
        assertTrue(ikhlas.words.isNotEmpty())
    }

    @Test
    fun tafsirBottomSheet_placesTabsAboveAyahTextAndShowsWordsTab() {
        val surah = MushafSurah(number = 112, nameAr = "الإخلاص", nameEn = "Al-Ikhlas", type = "Meccan", ayahCount = 4, startPage = 604)
        val ayah = MushafAyah(surah = 112, ayah = 1, text = "قُلْ هُوَ اللَّهُ أَحَدٌ")
        val fakeEntry = AyahTafsirEntry(
            surah = 112,
            ayah = 1,
            tafsirText = "قل يا محمد للناس: هو الله الواحد الأحد.",
            words = listOf(
                "قل" to "أخبر",
                "هو" to "الشأن",
                "الله" to "المعبود بحق",
                "أحد" to "واحد متفرد",
            ),
        )

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                TafsirBottomSheet(
                    surah = surah,
                    ayah = ayah,
                    pageNumber = 604,
                    juzNumber = 30,
                    isBookmarked = false,
                    onDismiss = {},
                    onToggleBookmark = {},
                    onAddToDailyWird = {},
                    tafsirLoader = { _, _ -> fakeEntry },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tafsir_tabs_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_tab_explanation").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_tab_words").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_explanation_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_ayah_text_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_action_bookmark_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_action_wird_button").assertIsDisplayed()

        // Tabs must be visually ABOVE the ayah text card
        val tabsTop = composeTestRule.onNodeWithTag("tafsir_tabs_row").fetchSemanticsNode().boundsInRoot.top
        val ayahTop = composeTestRule.onNodeWithTag("tafsir_ayah_text_card").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Expected tabs ($tabsTop) above ayah card ($ayahTop)", tabsTop < ayahTop)

        // Switching to «معاني الكلمات» displays the word meanings list
        composeTestRule.onNodeWithTag("tafsir_tab_words").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tafsir_words_list").assertIsDisplayed()
    }

    @Test
    fun tafsirBottomSheet_hidesBothTabsWhenTafsirUnavailable() {
        val surah = MushafSurah(number = 1, nameAr = "الفاتحة", nameEn = "Al-Fatihah", type = "Meccan", ayahCount = 7, startPage = 1)
        val ayah = MushafAyah(surah = 1, ayah = 1, text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ")

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                TafsirBottomSheet(
                    surah = surah,
                    ayah = ayah,
                    pageNumber = 1,
                    juzNumber = 1,
                    isBookmarked = false,
                    onDismiss = {},
                    onToggleBookmark = {},
                    onAddToDailyWird = {},
                    tafsirLoader = { _, _ -> null },
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithTag("tafsir_tabs_row").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("tafsir_tab_explanation").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("tafsir_tab_words").fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithTag("tafsir_ayah_text_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_action_bookmark_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_action_wird_button").assertIsDisplayed()
    }

    @Test
    fun prayerTimesScreen_respectsQiblaAndPrayerTimesTriggers() {
        val nowMs = System.currentTimeMillis()
        val prefs = UserPreferences(cityNameAr = "القاهرة")
        val today = PrayerTime(
            scheduleKey = "test-tab-reset",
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

        var openQibla by mutableStateOf(false)
        var openPrayer by mutableStateOf(false)
        var qiblaConsumed = 0
        var prayerConsumed = 0

        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                PrayerTimesScreen(
                    preferences = prefs,
                    todayPrayerTime = today,
                    tomorrowPrayerTime = null,
                    locationSyncState = LocationSyncState.Idle,
                    onRequestGpsUpdate = {},
                    onLocationPermissionDenied = {},
                    onOpenCitySetup = {},
                    openQiblaTrigger = openQibla,
                    onConsumeOpenQiblaTrigger = {
                        qiblaConsumed++
                        openQibla = false
                    },
                    openPrayerTimesTrigger = openPrayer,
                    onConsumeOpenPrayerTimesTrigger = {
                        prayerConsumed++
                        openPrayer = false
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prayer_tab_schedule").assertIsSelected()

        // Navigate to Qibla -> switches to Qibla tab
        composeTestRule.runOnUiThread { openQibla = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prayer_tab_qibla").assertIsSelected()
        assertEquals(1, qiblaConsumed)

        // Navigate back to Prayer Times -> MUST reset to Prayer Times tab instead of staying on Qibla
        composeTestRule.runOnUiThread { openPrayer = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prayer_tab_schedule").assertIsSelected()
        assertEquals(1, prayerConsumed)
    }
}
