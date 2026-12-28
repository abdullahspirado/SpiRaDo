package com.example.domain.prayer

import com.example.domain.hijri.UmmAlQuraCalendar
import com.example.domain.model.UserPreferences
import java.time.YearMonth

data class ImsakiyahDayRow(
    val date: CalendarDate,
    val dayOfWeekAr: String,
    val dayLabelAr: String,
    val hijriShortText: String,
    val hijriYear: Int,
    val hijriMonth: Int,
    val hijriDay: Int,
    val imsakEpochMs: Long,
    val fajrEpochMs: Long,
    val sunriseEpochMs: Long,
    val dhuhrEpochMs: Long,
    val asrEpochMs: Long,
    val maghribEpochMs: Long,
    val ishaEpochMs: Long,
    val imsakText: String,
    val fajrText: String,
    val sunriseText: String,
    val dhuhrText: String,
    val asrText: String,
    val maghribText: String,
    val ishaText: String,
    val isToday: Boolean,
    val isRamadan: Boolean,
)

data class ImsakiyahMonthSheet(
    val year: Int,
    val month: Int,
    val monthNameAr: String,
    val cityNameAr: String,
    val countryNameAr: String,
    val hijriSpanLabel: String,
    val rows: List<ImsakiyahDayRow>,
)

/**
 * Pure Kotlin monthly Imsakiyah builder powered by the app's single-source
 * [PrayerTimeCalculator] and [UmmAlQuraCalendar]. All numbers use Western digits.
 */
object ImsakiyahBuilder {

    const val IMSAK_MINUTES_BEFORE_FAJR = 10L
    const val MAX_FUTURE_YEARS = 5

    private val GREGORIAN_MONTHS_AR = listOf(
        "يناير",
        "فبراير",
        "مارس",
        "أبريل",
        "مايو",
        "يونيو",
        "يوليو",
        "أغسطس",
        "سبتمبر",
        "أكتوبر",
        "نوفمبر",
        "ديسمبر",
    )

    fun gregorianMonthNameAr(month: Int): String =
        GREGORIAN_MONTHS_AR.getOrElse(month - 1) { "" }

    fun allowedYears(currentYear: Int): List<Int> =
        (currentYear..(currentYear + MAX_FUTURE_YEARS)).toList()

    fun buildMonth(
        year: Int,
        month: Int,
        preferences: UserPreferences,
        use24HourFormat: Boolean,
        todayDate: CalendarDate = CalendarDate.todayIn(preferences.timeZoneId),
        calculator: PrayerTimeCalculator = PrayerTimeCalculator(),
    ): ImsakiyahMonthSheet {
        val safeMonth = month.coerceIn(1, 12)
        val yearMonth = YearMonth.of(year, safeMonth)
        val daysInMonth = yearMonth.lengthOfMonth()
        val timeZoneId = preferences.timeZoneId

        fun fmt(epochMs: Long): String = if (use24HourFormat) {
            PrayerTimeCalculator.formatTime24h(epochMs, timeZoneId)
        } else {
            PrayerTimeCalculator.formatTimeArabic12h(epochMs, timeZoneId)
        }

        val rows = ArrayList<ImsakiyahDayRow>(daysInMonth)
        for (day in 1..daysInMonth) {
            val date = CalendarDate(year = year, month = safeMonth, day = day)
            val prayer = calculator.calculateForPreferences(
                date = date,
                preferences = preferences,
                computedAtEpochMs = 0L,
            )
            val hijri = UmmAlQuraCalendar.fromGregorian(
                date = date,
                offsetDays = preferences.hijriOffsetDays,
            )
            val dayOfWeek = UmmAlQuraCalendar.dayOfWeekArabic(date)
            val imsakMs = prayer.fajrEpochMs - (IMSAK_MINUTES_BEFORE_FAJR * 60_000L)

            rows.add(
                ImsakiyahDayRow(
                    date = date,
                    dayOfWeekAr = dayOfWeek,
                    dayLabelAr = "$dayOfWeek $day",
                    hijriShortText = "${hijri.day} ${hijri.monthNameAr}",
                    hijriYear = hijri.year,
                    hijriMonth = hijri.month,
                    hijriDay = hijri.day,
                    imsakEpochMs = imsakMs,
                    fajrEpochMs = prayer.fajrEpochMs,
                    sunriseEpochMs = prayer.sunriseEpochMs,
                    dhuhrEpochMs = prayer.dhuhrEpochMs,
                    asrEpochMs = prayer.asrEpochMs,
                    maghribEpochMs = prayer.maghribEpochMs,
                    ishaEpochMs = prayer.ishaEpochMs,
                    imsakText = fmt(imsakMs),
                    fajrText = fmt(prayer.fajrEpochMs),
                    sunriseText = fmt(prayer.sunriseEpochMs),
                    dhuhrText = fmt(prayer.dhuhrEpochMs),
                    asrText = fmt(prayer.asrEpochMs),
                    maghribText = fmt(prayer.maghribEpochMs),
                    ishaText = fmt(prayer.ishaEpochMs),
                    isToday = (date == todayDate),
                    isRamadan = hijri.isRamadan,
                ),
            )
        }

        val firstRow = rows.firstOrNull()
        val lastRow = rows.lastOrNull()
        val hijriSpanLabel = when {
            firstRow == null || lastRow == null -> ""
            firstRow.hijriMonth == lastRow.hijriMonth && firstRow.hijriYear == lastRow.hijriYear -> {
                val monthName = HijriDate(firstRow.hijriYear, firstRow.hijriMonth, firstRow.hijriDay).monthNameAr
                "$monthName ${firstRow.hijriYear} هـ"
            }
            firstRow.hijriYear == lastRow.hijriYear -> {
                val m1 = HijriDate(firstRow.hijriYear, firstRow.hijriMonth, firstRow.hijriDay).monthNameAr
                val m2 = HijriDate(lastRow.hijriYear, lastRow.hijriMonth, lastRow.hijriDay).monthNameAr
                "$m1 - $m2 ${firstRow.hijriYear} هـ"
            }
            else -> {
                val m1 = HijriDate(firstRow.hijriYear, firstRow.hijriMonth, firstRow.hijriDay).monthNameAr
                val m2 = HijriDate(lastRow.hijriYear, lastRow.hijriMonth, lastRow.hijriDay).monthNameAr
                "$m1 ${firstRow.hijriYear} - $m2 ${lastRow.hijriYear} هـ"
            }
        }

        return ImsakiyahMonthSheet(
            year = year,
            month = safeMonth,
            monthNameAr = gregorianMonthNameAr(safeMonth),
            cityNameAr = preferences.cityNameAr,
            countryNameAr = preferences.countryNameAr,
            hijriSpanLabel = hijriSpanLabel,
            rows = rows,
        )
    }
}
