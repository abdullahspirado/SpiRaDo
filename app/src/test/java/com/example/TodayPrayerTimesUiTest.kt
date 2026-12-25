package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerCalculatorService
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.ui.components.TodayPrayerTimesCard
import com.example.ui.theme.NoorTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TodayPrayerTimesUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun todayPrayerTimesCard_rendersAllSixPrayersLoadedFromRoomDatabase() {
        val cairo = CitiesCatalog.findById("cairo")!!
        val today = CalendarDate.todayIn(cairo.timeZoneId)
        val service = PrayerCalculatorService(database.prayerTimeDao())

        val storedFromRoom = runBlocking {
            val saved = service.calculateAndStoreForCity(
                city = cairo,
                date = today,
                method = CalculationMethod.EGYPTIAN,
                madhab = AsrMadhab.SHAFI,
            )
            database.prayerTimeDao().observePrayerTime(saved.scheduleKey).first()!!
        }

        val nowBeforeDhuhr = storedFromRoom.dhuhrEpochMs - 15 * 60_000L
        val nextPrayer = PrayerTimeCalculator.resolveNextPrayer(
            today = storedFromRoom,
            tomorrow = null,
            nowEpochMs = nowBeforeDhuhr,
        )

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                TodayPrayerTimesCard(
                    todayPrayerTime = storedFromRoom,
                    nextPrayer = nextPrayer,
                    nowEpochMs = nowBeforeDhuhr,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("today_prayer_times_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_date_subtitle")
            .assertTextContains("القاهرة", substring = true)

        val expectedFajr = PrayerTimeCalculator.formatTimeArabic12h(storedFromRoom.fajrEpochMs, cairo.timeZoneId)
        val expectedDhuhr = PrayerTimeCalculator.formatTimeArabic12h(storedFromRoom.dhuhrEpochMs, cairo.timeZoneId)
        val expectedIsha = PrayerTimeCalculator.formatTimeArabic12h(storedFromRoom.ishaEpochMs, cairo.timeZoneId)

        composeTestRule.onNodeWithTag("today_prayer_item_fajr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_time_fajr").assertTextContains(expectedFajr)
        composeTestRule.onNodeWithTag("today_prayer_item_sunrise").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_item_dhuhr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_time_dhuhr").assertTextContains(expectedDhuhr)
        composeTestRule.onNodeWithTag("today_prayer_item_asr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_item_maghrib").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_item_isha").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayer_time_isha").assertTextContains(expectedIsha)
    }

    @Test
    fun todayPrayerTimesCard_emptyState_triggersRecalculateAction() {
        var recalculated = false

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.LIGHT) {
                TodayPrayerTimesCard(
                    todayPrayerTime = null,
                    nextPrayer = null,
                    nowEpochMs = System.currentTimeMillis(),
                    onRecalculate = { recalculated = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("today_prayers_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_prayers_recalculate_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(recalculated)
    }
}
