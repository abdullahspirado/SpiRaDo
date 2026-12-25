package com.example.domain.hijri

import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.HijriCalendarConverter
import com.example.domain.prayer.HijriDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahChronology
import java.time.temporal.ChronoField

/**
 * Official Saudi Umm al-Qura Hijri calendar converter (powered by Java's `HijrahChronology.INSTANCE`
 * which implements `islamic-umalqura` with coreLibraryDesugaring back to API 24),
 * supporting manual ±1 or ±2 day sighting correction and full Arabic date formatting.
 */
object UmmAlQuraCalendar {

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

    private val DAYS_OF_WEEK_AR = mapOf(
        DayOfWeek.SATURDAY to "السبت",
        DayOfWeek.SUNDAY to "الأحد",
        DayOfWeek.MONDAY to "الاثنين",
        DayOfWeek.TUESDAY to "الثلاثاء",
        DayOfWeek.WEDNESDAY to "الأربعاء",
        DayOfWeek.THURSDAY to "الخميس",
        DayOfWeek.FRIDAY to "الجمعة",
    )

    /**
     * Converts a Gregorian [CalendarDate] to an Umm al-Qura [HijriDate] with optional
     * manual sighting correction (`offsetDays` clamped to -2..+2).
     *
     * Applying `+1` advances the Hijri date by 1 day; `-1` moves it back by 1 day,
     * preserving exact Umm al-Qura month lengths (29/30 days) across month and year boundaries.
     */
    fun fromGregorian(
        date: CalendarDate,
        offsetDays: Int = 0,
    ): HijriDate {
        val clampedOffset = offsetDays.coerceIn(-2, 2)
        return runCatching {
            val shiftedGregorian = LocalDate.of(date.year, date.month, date.day)
                .plusDays(clampedOffset.toLong())
            val hijrahDate = HijrahChronology.INSTANCE.date(shiftedGregorian)
            HijriDate(
                year = hijrahDate.get(ChronoField.YEAR_OF_ERA),
                month = hijrahDate.get(ChronoField.MONTH_OF_YEAR),
                day = hijrahDate.get(ChronoField.DAY_OF_MONTH),
            )
        }.getOrElse {
            // Safe fallback only for extreme historical/future dates outside HijrahChronology bounds
            HijriCalendarConverter.fromGregorian(date = date, offsetDays = clampedOffset)
        }
    }

    fun dayOfWeek(date: CalendarDate): DayOfWeek =
        LocalDate.of(date.year, date.month, date.day).dayOfWeek

    fun dayOfWeekArabic(date: CalendarDate): String =
        DAYS_OF_WEEK_AR[dayOfWeek(date)].orEmpty()

    /**
     * Full Arabic Hijri date: e.g. "الأربعاء، 21 جمادى الآخرة 1448 هـ"
     */
    fun formatFullHijriArabic(
        date: CalendarDate,
        offsetDays: Int = 0,
        includeDayOfWeek: Boolean = true,
    ): String {
        val hijri = fromGregorian(date, offsetDays)
        return if (includeDayOfWeek) {
            "${dayOfWeekArabic(date)}، ${hijri.day} ${hijri.monthNameAr} ${hijri.year} هـ"
        } else {
            "${hijri.day} ${hijri.monthNameAr} ${hijri.year} هـ"
        }
    }

    /**
     * Full Arabic Gregorian date: e.g. "2 ديسمبر 2026 م"
     */
    fun formatGregorianArabic(date: CalendarDate): String {
        val monthName = GREGORIAN_MONTHS_AR.getOrElse(date.month - 1) { "" }
        return "${date.day} $monthName ${date.year} م"
    }
}
