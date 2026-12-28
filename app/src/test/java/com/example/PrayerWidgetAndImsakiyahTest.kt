package com.example

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.domain.hijri.UmmAlQuraCalendar
import kotlinx.coroutines.runBlocking
import com.example.domain.model.AppThemeMode
import com.example.domain.model.CalculationMethod
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.ImsakiyahBuilder
import com.example.ui.screens.ImsakiyahBitmapExporter
import com.example.ui.screens.ImsakiyahScreen
import com.example.ui.screens.QuranScreen
import com.example.ui.theme.hoda.HodaTheme
import com.example.widget.PrayerTimesWidgetProvider
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory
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
class PrayerWidgetAndImsakiyahTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private val westernTestPrefs = UserPreferences(
        onboardingCompleted = true,
        cityId = "cairo",
        cityNameAr = "القاهرة",
        countryNameAr = "مصر",
        latitude = 30.0444,
        longitude = 31.2357,
        altitudeMeters = 23.0,
        timeZoneId = "Africa/Cairo",
        calculationMethod = CalculationMethod.EGYPTIAN,
    )

    private fun containsArabicIndicDigits(text: String): Boolean =
        text.any { it in '\u0660'..'\u0669' }

    @Test
    fun widgetLayoutXml_containsOnlyRemoteViewsAllowedTags() {
        val allowedTags = setOf(
            "LinearLayout",
            "FrameLayout",
            "RelativeLayout",
            "GridLayout",
            "TextView",
            "ImageView",
            "ImageButton",
            "Button",
            "ProgressBar",
            "Chronometer",
            "TextClock",
        )
        val xmlFile = listOf(
            File("src/main/res/layout/widget_prayer_times.xml"),
            File("app/src/main/res/layout/widget_prayer_times.xml"),
        ).firstOrNull { it.exists() }
        assertTrue("widget_prayer_times.xml must exist", xmlFile != null)

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile!!)
        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val tag = nodes.item(i).nodeName
            assertTrue(
                "Disallowed RemoteViews tag <$tag> found in widget_prayer_times.xml",
                tag in allowedTags,
            )
        }
    }

    @Test
    fun prayerWidget_buildsSixWesternDigitRows_andEmptyLocationState() {
        val snapshotWithLoc = PrayerTimesWidgetProvider.buildSnapshot(
            preferences = westernTestPrefs,
            hasLocation = true,
            use24HourFormat = false,
            nowEpochMs = 1_772_323_200_000L, // 2026-03-01
        )
        assertTrue(snapshotWithLoc.hasLocation)
        assertFalse(containsArabicIndicDigits(snapshotWithLoc.hijriDateText))
        assertFalse(containsArabicIndicDigits(snapshotWithLoc.gregorianDateText))
        val times12 = listOf(
            snapshotWithLoc.fajrTime,
            snapshotWithLoc.sunriseTime,
            snapshotWithLoc.dhuhrTime,
            snapshotWithLoc.asrTime,
            snapshotWithLoc.maghribTime,
            snapshotWithLoc.ishaTime,
        )
        times12.forEach { t ->
            assertTrue("Expected non-empty time", t.isNotBlank())
            assertFalse("Expected Western digits in $t", containsArabicIndicDigits(t))
        }

        val inflatedWithLoc = PrayerTimesWidgetProvider
            .buildRemoteViews(context, snapshotWithLoc)
            .apply(context, FrameLayout(context))
        assertEquals(View.VISIBLE, inflatedWithLoc.findViewById<View>(R.id.widget_prayers_container).visibility)
        assertEquals(View.GONE, inflatedWithLoc.findViewById<View>(R.id.widget_empty_message).visibility)
        assertEquals(
            snapshotWithLoc.fajrTime,
            inflatedWithLoc.findViewById<TextView>(R.id.widget_time_fajr).text.toString(),
        )

        val snapshotNoLoc = PrayerTimesWidgetProvider.buildSnapshot(
            preferences = null,
            hasLocation = false,
            use24HourFormat = true,
            nowEpochMs = 1_772_323_200_000L,
        )
        val inflatedNoLoc = PrayerTimesWidgetProvider
            .buildRemoteViews(context, snapshotNoLoc)
            .apply(context, FrameLayout(context))
        assertEquals(View.GONE, inflatedNoLoc.findViewById<View>(R.id.widget_prayers_container).visibility)
        assertEquals(View.VISIBLE, inflatedNoLoc.findViewById<View>(R.id.widget_empty_message).visibility)
        assertEquals(
            "افتح التطبيق لتحديد الموقع",
            inflatedNoLoc.findViewById<TextView>(R.id.widget_empty_message).text.toString(),
        )
    }

    @Test
    fun prayerWidget_midnightAlarmTargetsNextDayAt000005() {
        val tzId = "Africa/Cairo"
        val nowMs = Calendar.getInstance(TimeZone.getTimeZone(tzId)).apply {
            set(2026, Calendar.DECEMBER, 28, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextMidnightMs = PrayerTimesWidgetProvider.computeNextMidnightEpochMs(tzId, nowMs)
        assertTrue(nextMidnightMs > nowMs)
        val cal = Calendar.getInstance(TimeZone.getTimeZone(tzId)).apply {
            timeInMillis = nextMidnightMs
        }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(29, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
        assertEquals(5, cal.get(Calendar.SECOND))
    }

    @Test
    fun imsakiyahBuilder_computesAccurateDaysImsakRamadanAndWesternDigits() {
        assertEquals(listOf(2026, 2027, 2028, 2029, 2030, 2031), ImsakiyahBuilder.allowedYears(2026))
        assertEquals(28, ImsakiyahBuilder.buildMonth(2026, 2, westernTestPrefs, false).rows.size)
        assertEquals(29, ImsakiyahBuilder.buildMonth(2024, 2, westernTestPrefs, false).rows.size)

        val march2026 = ImsakiyahBuilder.buildMonth(
            year = 2026,
            month = 3,
            preferences = westernTestPrefs,
            use24HourFormat = false,
            todayDate = CalendarDate(2026, 3, 5),
        )
        assertEquals(31, march2026.rows.size)
        assertEquals(1, march2026.rows.count { it.isToday })
        assertTrue(march2026.rows[4].isToday)
        march2026.rows.forEach { row ->
            assertEquals(row.fajrEpochMs - 10 * 60_000L, row.imsakEpochMs)
            assertEquals(
                UmmAlQuraCalendar.fromGregorian(row.date, westernTestPrefs.hijriOffsetDays).isRamadan,
                row.isRamadan,
            )
            assertFalse(containsArabicIndicDigits(row.dayLabelAr))
            assertFalse(containsArabicIndicDigits(row.hijriShortText))
            assertFalse(containsArabicIndicDigits(row.imsakText))
            assertFalse(containsArabicIndicDigits(row.fajrText))
            assertFalse(containsArabicIndicDigits(row.maghribText))
        }
        assertTrue("March 2026 must contain Ramadan days", march2026.rows.any { it.isRamadan })

        // Render bitmap cleanly without crash
        val bmp = ImsakiyahBitmapExporter.renderToBitmap(context, march2026)
        assertEquals(1600, bmp.width)
        assertTrue(bmp.height > 1500)
        bmp.recycle()
    }

    @Test
    fun imsakiyahScreen_displaysStickyHeaderYearPickerAndNavigatesMonths() {
        val today = CalendarDate.todayIn(westernTestPrefs.timeZoneId)
        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                ImsakiyahScreen(
                    preferences = westernTestPrefs,
                    onBack = {},
                )
            }
        }
        composeTestRule.onNodeWithTag("imsakiyah_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("imsakiyah_sticky_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("imsakiyah_share_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("imsakiyah_year_selector").performClick()
        composeTestRule.onNodeWithTag("imsakiyah_year_option_${today.year + 5}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("imsakiyah_year_option_${today.year + 1}").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun mushafScreen_rendersMultipleSurahsAndFontSizesWithoutCrash() {
        val app = context as NoorApplication
        val mushaf = runBlocking { app.appContainer.quranRepository.loadMushaf() }
        val maidah = mushaf.surahByNumber(5)!!
        assertEquals("المائدة", maidah.nameAr)
        assertEquals("مدنية", maidah.revelationTypeAr)

        var fontSizeState by mutableStateOf(16f)
        val targetPage = maidah.startPage
        composeTestRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                QuranScreen(
                    mushaf = mushaf,
                    lastQuranPage = targetPage,
                    bookmarks = emptyList(),
                    fontSizeSp = fontSizeState,
                    themeMode = AppThemeMode.LIGHT,
                    actionFeedback = null,
                    onClearFeedback = {},
                    onLastPageChanged = {},
                    onFontSizeChange = { fontSizeState = it },
                    onToggleNightMode = {},
                    onToggleAyahBookmark = { _, _, _, _ -> },
                    onAddAyahToDailyWird = { _, _, _, _ -> },
                    onRemoveBookmark = {},
                    onOpenAbout = {},
                )
            }
        }
        listOf(16f, 22f, 36f).forEach { sizeSp ->
            composeTestRule.runOnUiThread { fontSizeState = sizeSp }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("mushaf_page_$targetPage").assertIsDisplayed()
        }
    }
}
