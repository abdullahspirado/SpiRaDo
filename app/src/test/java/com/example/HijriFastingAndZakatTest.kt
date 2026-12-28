package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasTestTag
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.hijri.FastingReminderPlanner
import com.example.domain.hijri.FastingReminderType
import com.example.domain.hijri.UmmAlQuraCalendar
import com.example.domain.prayer.CalendarDate
import com.example.domain.zakat.ZakatCalculator
import com.example.domain.zakat.ZakatInput
import com.example.domain.zakat.ZakatResultStatus
import com.example.ui.components.HijriAndFastingSettingsCard
import com.example.ui.components.HomeHijriGregorianBanner
import com.example.ui.screens.ZakatCalculatorScreen
import com.example.ui.theme.NoorTheme
import java.io.File
import java.math.BigDecimal
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HijriFastingAndZakatTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun ummAlQura_computesKnownDateAndAppliesManualOffsets() {
        // 11 March 2024 corresponds to 1 Ramadan 1445 in the official Saudi Umm al-Qura calendar
        val ramadanStart = CalendarDate(2024, 3, 11)
        val base = UmmAlQuraCalendar.fromGregorian(ramadanStart, offsetDays = 0)
        assertEquals(1445, base.year)
        assertEquals(9, base.month)
        assertEquals(1, base.day)

        val plusOne = UmmAlQuraCalendar.fromGregorian(ramadanStart, offsetDays = 1)
        assertEquals(1445, plusOne.year)
        assertEquals(9, plusOne.month)
        assertEquals(2, plusOne.day)

        val plusTwo = UmmAlQuraCalendar.fromGregorian(ramadanStart, offsetDays = 2)
        assertEquals(3, plusTwo.day)

        // -1 day from 1 Ramadan 1445 moves back cleanly into Sha'ban 1445
        val minusOne = UmmAlQuraCalendar.fromGregorian(ramadanStart, offsetDays = -1)
        assertEquals(1445, minusOne.year)
        assertEquals(8, minusOne.month)
        assertTrue(minusOne.day in 29..30)

        val hijriText = UmmAlQuraCalendar.formatFullHijriArabic(ramadanStart, offsetDays = 0)
        assertTrue(hijriText.contains("الاثنين"))
        assertTrue(hijriText.contains("رمضان"))
        assertTrue(hijriText.contains("1445"))

        val gregText = UmmAlQuraCalendar.formatGregorianArabic(ramadanStart)
        assertEquals("11 مارس 2024 م", gregText)
    }

    @Test
    fun fastingPlanner_firesOnlyOnEveningBeforeMondayThursdayAndWhiteDays() {
        // 2024-03-10 is Sunday -> MONDAY_EVE
        val sunday = CalendarDate(2024, 3, 10)
        val sundayTypes = FastingReminderPlanner.evaluateEvening(sunday, hijriOffsetDays = 0)
        assertTrue(FastingReminderType.MONDAY_EVE in sundayTypes)
        assertEquals(
            "غدًا الاثنين، إن رغبت في الصيام فهذا تذكير لطيف بالنية",
            FastingReminderType.MONDAY_EVE.messageAr,
        )

        // 2024-03-11 is Monday (fasting day itself) -> must NOT contain MONDAY_EVE
        val monday = CalendarDate(2024, 3, 11)
        val mondayTypes = FastingReminderPlanner.evaluateEvening(monday, hijriOffsetDays = 0)
        assertFalse(FastingReminderType.MONDAY_EVE in mondayTypes)
        assertTrue(mondayTypes.isEmpty())

        // 2024-03-13 is Wednesday -> THURSDAY_EVE
        val wednesday = CalendarDate(2024, 3, 13)
        val wednesdayTypes = FastingReminderPlanner.evaluateEvening(wednesday, hijriOffsetDays = 0)
        assertTrue(FastingReminderType.THURSDAY_EVE in wednesdayTypes)
        assertEquals(
            "غدًا الخميس، إن رغبت في الصيام فهذا تذكير لطيف بالنية",
            FastingReminderType.THURSDAY_EVE.messageAr,
        )

        // 2024-03-14 is Thursday (fasting day itself) -> must NOT contain THURSDAY_EVE
        val thursday = CalendarDate(2024, 3, 14)
        val thursdayTypes = FastingReminderPlanner.evaluateEvening(thursday, hijriOffsetDays = 0)
        assertFalse(FastingReminderType.THURSDAY_EVE in thursdayTypes)

        // 2024-03-22 is 12 Ramadan 1445 -> WHITE_DAYS_EVE (day before 13, 14, 15)
        val hijriDay12 = CalendarDate(2024, 3, 22)
        assertEquals(12, UmmAlQuraCalendar.fromGregorian(hijriDay12, 0).day)
        val day12Types = FastingReminderPlanner.evaluateEvening(hijriDay12, hijriOffsetDays = 0)
        assertTrue(FastingReminderType.WHITE_DAYS_EVE in day12Types)
        assertEquals(
            "غدًا تبدأ الأيام البيض (١٣ و١٤ و١٥)، إن رغبت في صيامها والاستعداد لها",
            FastingReminderType.WHITE_DAYS_EVE.messageAr,
        )

        // Days 13, 14, 15 (fasting days themselves) must NEVER trigger WHITE_DAYS_EVE
        listOf(
            CalendarDate(2024, 3, 23),
            CalendarDate(2024, 3, 24),
            CalendarDate(2024, 3, 25),
        ).forEach { whiteDay ->
            val types = FastingReminderPlanner.evaluateEvening(whiteDay, hijriOffsetDays = 0)
            assertFalse(FastingReminderType.WHITE_DAYS_EVE in types)
        }

        // Manual offset +1 shifts Hijri day 12 to 2024-03-21
        val shiftedDay12 = CalendarDate(2024, 3, 21)
        assertEquals(12, UmmAlQuraCalendar.fromGregorian(shiftedDay12, offsetDays = 1).day)
        assertTrue(
            FastingReminderType.WHITE_DAYS_EVE in
                FastingReminderPlanner.evaluateEvening(shiftedDay12, hijriOffsetDays = 1),
        )
    }

    @Test
    fun fastingPlanner_findsNextOccurrenceAtDefaultAndCustomEveningTime() {
        val tzId = "Africa/Cairo"
        val tz = TimeZone.getTimeZone(tzId)
        // Sunday 2024-03-10 at 14:00 (before 20:00)
        val sundayAfternoon = GregorianCalendar(tz).apply {
            clear()
            set(2024, Calendar.MARCH, 10, 14, 0, 0)
        }.timeInMillis

        val nextDefault = FastingReminderPlanner.findNextOccurrence(
            nowEpochMs = sundayAfternoon,
            reminderHour = FastingReminderPlanner.DEFAULT_HOUR,
            reminderMinute = FastingReminderPlanner.DEFAULT_MINUTE,
            timeZoneId = tzId,
            hijriOffsetDays = 0,
        )
        assertNotNull(nextDefault)
        assertEquals(CalendarDate(2024, 3, 10), nextDefault!!.eveningDate)
        assertTrue(FastingReminderType.MONDAY_EVE in nextDefault.types)

        val triggerCal = GregorianCalendar(tz).apply { timeInMillis = nextDefault.triggerEpochMs }
        assertEquals(20, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, triggerCal.get(Calendar.MINUTE))

        // Custom time 21:30
        val nextCustom = FastingReminderPlanner.findNextOccurrence(
            nowEpochMs = sundayAfternoon,
            reminderHour = 21,
            reminderMinute = 30,
            timeZoneId = tzId,
            hijriOffsetDays = 0,
        )
        assertNotNull(nextCustom)
        val customCal = GregorianCalendar(tz).apply { timeInMillis = nextCustom!!.triggerEpochMs }
        assertEquals(21, customCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, customCal.get(Calendar.MINUTE))
    }

    @Test
    fun preferencesRepository_persistsHijriOffsetAndFastingReminderSettingsLocally() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File.createTempFile("hijri_fasting_prefs", ".preferences_pb")
        file.delete()
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
            val repo = UserPreferencesRepository(dataStore)

            val initial = repo.preferencesFlow.first()
            assertEquals(0, initial.hijriOffsetDays)
            assertFalse(initial.fastingReminderEnabled)
            assertEquals(20, initial.fastingReminderHour)
            assertEquals(0, initial.fastingReminderMinute)

            repo.setHijriOffsetDays(-2)
            repo.setFastingReminderEnabled(true)
            repo.setFastingReminderTime(21, 15)

            val updated = repo.preferencesFlow.first()
            assertEquals(-2, updated.hijriOffsetDays)
            assertTrue(updated.fastingReminderEnabled)
            assertEquals(21, updated.fastingReminderHour)
            assertEquals(15, updated.fastingReminderMinute)
        } finally {
            scope.cancel()
            file.delete()
        }
    }

    @Test
    fun zakatCalculator_computesExactNisabAndTwoPointFivePercentWithStepByStepTotals() {
        // Gold 24K = 4,000 -> Nisab = 85 * 4,000 = 340,000.00
        // Cash = 400,000 + Gold 10g (40,000) + Silver 10,000 = 450,000.00
        // Debts = 50,000 -> Net Wealth = 400,000.00 >= 340,000.00, Hawl = true
        // Exact Zakat = 400,000.00 * 0.025 = 10,000.00
        val result = ZakatCalculator.calculate(
            ZakatInput(
                goldPricePerGram24k = BigDecimal("4000"),
                cashAndSavings = BigDecimal("400000"),
                goldGrams = BigDecimal("10"),
                silverValue = BigDecimal("10000"),
                debtsDueWithinYear = BigDecimal("50000"),
                hawlCompleted = true,
            ),
        )

        assertEquals(ZakatResultStatus.ZAKAT_DUE, result.status)
        assertEquals(BigDecimal("340000.00"), result.nisabValue)
        assertEquals(BigDecimal("40000.00"), result.goldValue)
        assertEquals(BigDecimal("450000.00"), result.totalAssets)
        assertEquals(BigDecimal("50000.00"), result.debtsDeducted)
        assertEquals(BigDecimal("400000.00"), result.netWealth)
        assertEquals(BigDecimal("10000.00"), result.zakatDue)
    }

    @Test
    fun zakatCalculator_handlesExactNisabBoundaryBelowNisabHawlAndDecimals() {
        // Exact Nisab boundary: Net = 340,000 == Nisab 340,000 -> Zakat = 8,500.00
        val boundary = ZakatCalculator.calculate(
            ZakatInput(
                goldPricePerGram24k = BigDecimal("4000"),
                cashAndSavings = BigDecimal("340000"),
                hawlCompleted = true,
            ),
        )
        assertEquals(ZakatResultStatus.ZAKAT_DUE, boundary.status)
        assertEquals(BigDecimal("8500.00"), boundary.zakatDue)

        // Below Nisab after debts: 350,000 - 50,000 = 300,000 < 340,000 -> BELOW_NISAB
        val below = ZakatCalculator.calculate(
            ZakatInput(
                goldPricePerGram24k = BigDecimal("4000"),
                cashAndSavings = BigDecimal("350000"),
                debtsDueWithinYear = BigDecimal("50000"),
                hawlCompleted = true,
            ),
        )
        assertEquals(ZakatResultStatus.BELOW_NISAB, below.status)
        assertEquals(BigDecimal("300000.00"), below.netWealth)
        assertEquals(BigDecimal("0.00"), below.zakatDue)

        // Hawl not completed -> HAWL_NOT_COMPLETED even with 1,000,000
        val noHawl = ZakatCalculator.calculate(
            ZakatInput(
                goldPricePerGram24k = BigDecimal("4000"),
                cashAndSavings = BigDecimal("1000000"),
                hawlCompleted = false,
            ),
        )
        assertEquals(ZakatResultStatus.HAWL_NOT_COMPLETED, noHawl.status)
        assertEquals(BigDecimal("0.00"), noHawl.zakatDue)

        // Missing gold price -> MISSING_GOLD_PRICE
        val missingPrice = ZakatCalculator.calculate(
            ZakatInput(
                goldPricePerGram24k = BigDecimal.ZERO,
                cashAndSavings = BigDecimal("500000"),
                hawlCompleted = true,
            ),
        )
        assertEquals(ZakatResultStatus.MISSING_GOLD_PRICE, missingPrice.status)

        // Arabic-Indic decimal parsing & exact decimal Zakat:
        // Gold = 3500.50 -> Nisab = 297,542.50; Cash = 500,000.50 -> Zakat = 12,500.01
        val parsedGold = ZakatCalculator.parseAmount("٣٥٠٠٫٥٠")
        val parsedCash = ZakatCalculator.parseAmount("٥٠٠٠٠٠٫٥٠")
        assertEquals(BigDecimal("3500.50"), parsedGold)
        assertEquals(BigDecimal("500000.50"), parsedCash)
        val decimalResult = ZakatCalculator.calculate(
            ZakatInput(
                goldPricePerGram24k = parsedGold,
                cashAndSavings = parsedCash,
                hawlCompleted = true,
            ),
        )
        assertEquals(ZakatResultStatus.ZAKAT_DUE, decimalResult.status)
        assertEquals(BigDecimal("297542.50"), decimalResult.nisabValue)
        assertEquals(BigDecimal("12500.01"), decimalResult.zakatDue)
    }

    @Test
    fun homeHijriGregorianBanner_displaysBothFullDatesAndReflectsOffset() {
        val date = CalendarDate(2024, 3, 11)
        val offsetState = mutableIntStateOf(0)

        composeTestRule.setContent {
            NoorTheme {
                HomeHijriGregorianBanner(
                    date = date,
                    hijriOffsetDays = offsetState.intValue,
                )
            }
        }

        composeTestRule.onNodeWithTag("home_hijri_gregorian_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hijri_date_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("1 رمضان 1445", substring = true)
        composeTestRule.onNodeWithTag("home_gregorian_date_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("11 مارس 2024", substring = true)

        offsetState.intValue = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_hijri_date_text", useUnmergedTree = true)
            .assertTextContains("2 رمضان 1445", substring = true)
    }

    @Test
    fun hijriAndFastingSettingsCard_updatesOffsetAndCustomEveningTime() {
        val date = CalendarDate(2024, 3, 11)
        var capturedOffset = 0
        var capturedHour = 20
        var capturedMinute = 0

        composeTestRule.setContent {
            NoorTheme {
                var offset by remember { mutableIntStateOf(0) }
                var enabled by remember { mutableStateOf(false) }
                var hour by remember { mutableIntStateOf(20) }
                var minute by remember { mutableIntStateOf(0) }

                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HijriAndFastingSettingsCard(
                        todayDate = date,
                        hijriOffsetDays = offset,
                        fastingReminderEnabled = enabled,
                        fastingReminderHour = hour,
                        fastingReminderMinute = minute,
                        onUpdateHijriOffset = {
                            offset = it
                            capturedOffset = it
                        },
                        onToggleFastingReminder = { enabled = it },
                        onUpdateFastingReminderTime = { h, m ->
                            hour = h
                            minute = m
                            capturedHour = h
                            capturedMinute = m
                        },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("hijri_offset_2").performScrollTo().performClick()
        assertEquals(2, capturedOffset)
        composeTestRule.onNodeWithTag("hijri_preview_date_text")
            .assertTextContains("3 رمضان 1445", substring = true)

        // Default time displays 8:00 م
        composeTestRule.onNodeWithTag("fasting_time_button").performScrollTo()
        composeTestRule.onNodeWithTag("fasting_time_value_text", useUnmergedTree = true)
            .assertTextContains("8:00 م", substring = true)

        // Edit evening time to 9:00 PM (21:00)
        composeTestRule.onNodeWithTag("fasting_time_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fasting_preset_21").performClick()
        composeTestRule.onNodeWithTag("fasting_time_confirm_button").performClick()

        assertEquals(21, capturedHour)
        assertEquals(0, capturedMinute)
        composeTestRule.onNodeWithTag("fasting_time_button").performScrollTo()
        composeTestRule.onNodeWithTag("fasting_time_value_text", useUnmergedTree = true)
            .assertTextContains("9:00 م", substring = true)
    }

    @Test
    fun zakatScreen_calculatesLiveShowsBelowNisabHawlAndExactDisclaimer() {
        composeTestRule.setContent {
            NoorTheme {
                ZakatCalculatorScreen(onBack = {})
            }
        }

        // Enter gold price = 4000, cash = 400000, goldGrams = 10, silver = 10000, debts = 50000
        composeTestRule.onNodeWithTag("zakat_gold_price_input").performTextInput("4000")
        composeTestRule.onNodeWithTag("zakat_nisab_preview")
            .assertTextContains("340,000", substring = true)

        composeTestRule.onNodeWithTag("zakat_cash_input").performTextInput("400000")
        composeTestRule.onNodeWithTag("zakat_gold_grams_input").performTextInput("10")
        composeTestRule.onNodeWithTag("zakat_silver_input").performTextInput("10000")
        composeTestRule.onNodeWithTag("zakat_debts_input").performTextInput("50000")

        // Scroll to result card and verify exact step-by-step numbers
        composeTestRule.onNodeWithTag("zakat_screen_list")
            .performScrollToNode(hasTestTag("zakat_result_card"))
        composeTestRule.onNodeWithTag("zakat_final_amount_text")
            .assertIsDisplayed()
            .assertTextContains("10,000", substring = true)
        composeTestRule.onNodeWithTag("zakat_total_assets_text")
            .assertTextContains("450,000", substring = true)
        composeTestRule.onNodeWithTag("zakat_net_wealth_text")
            .assertTextContains("400,000", substring = true)

        // Verify exact bottom disclaimer
        composeTestRule.onNodeWithTag("zakat_screen_list")
            .performScrollToNode(hasTestTag("zakat_disclaimer_text"))
        composeTestRule.onNodeWithTag("zakat_disclaimer_text")
            .assertIsDisplayed()
            .assertTextContains("هذه الحاسبة للمساعدة فقط، راجع أهل العلم في الحالات الخاصة")

        // Toggle Hawl to No -> displays Hawl not met message
        composeTestRule.onNodeWithTag("zakat_screen_list")
            .performScrollToNode(hasTestTag("zakat_hawl_no"))
        composeTestRule.onNodeWithTag("zakat_hawl_no").performClick()
        composeTestRule.onNodeWithTag("zakat_screen_list")
            .performScrollToNode(hasTestTag("zakat_result_card"))
        composeTestRule.onNodeWithTag("zakat_hawl_not_met_text").assertIsDisplayed()

        // Toggle Hawl back to Yes, reduce cash so net < Nisab -> exact below Nisab message
        composeTestRule.onNodeWithTag("zakat_screen_list")
            .performScrollToNode(hasTestTag("zakat_hawl_yes"))
        composeTestRule.onNodeWithTag("zakat_hawl_yes").performClick()

        composeTestRule.onNodeWithTag("zakat_screen_list")
            .performScrollToNode(hasTestTag("zakat_cash_input"))
        composeTestRule.onNodeWithTag("zakat_cash_input").performTextClearance()
        composeTestRule.onNodeWithTag("zakat_cash_input").performTextInput("100000")

        composeTestRule.onNodeWithTag("zakat_screen_list")
            .performScrollToNode(hasTestTag("zakat_result_card"))
        composeTestRule.onNodeWithTag("zakat_below_nisab_text")
            .assertIsDisplayed()
            .assertTextContains("لا زكاة عليك، مالك أقل من النصاب")
    }
}
