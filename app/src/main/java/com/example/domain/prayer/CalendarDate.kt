package com.example.domain.prayer

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * API-24-compatible local calendar date representation (no java.time desugaring required).
 */
data class CalendarDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
) : Comparable<CalendarDate> {

    fun toIsoString(): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun plusDays(days: Int): CalendarDate {
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day)
            add(Calendar.DAY_OF_MONTH, days)
        }
        return CalendarDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    /**
     * Integer Julian Day Number (JDN) at noon UT for this Gregorian calendar date.
     */
    fun toJulianDayNumber(): Long {
        val a = (14L - month) / 12L
        val y = year + 4800L - a
        val m = month + 12L * a - 3L
        return day + (153L * m + 2L) / 5L + 365L * y + y / 4L - y / 100L + y / 400L - 32045L
    }

    /**
     * Epoch milliseconds at 00:00:00 UTC for this calendar date.
     */
    fun utcMidnightEpochMs(): Long {
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    override fun compareTo(other: CalendarDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    companion object {
        fun todayIn(timeZoneId: String, nowEpochMs: Long = System.currentTimeMillis()): CalendarDate {
            val tz = resolveSafeTimeZone(timeZoneId)
            val cal = GregorianCalendar(tz).apply { timeInMillis = nowEpochMs }
            return CalendarDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun parseIso(iso: String): CalendarDate {
            val parts = iso.trim().split("-")
            require(parts.size == 3) { "Invalid ISO date: $iso" }
            return CalendarDate(
                year = parts[0].toInt(),
                month = parts[1].toInt(),
                day = parts[2].toInt(),
            )
        }

        fun tryParseIso(iso: String): CalendarDate? = runCatching { parseIso(iso) }.getOrNull()

        fun resolveSafeTimeZone(timeZoneId: String): TimeZone {
            val trimmed = timeZoneId.trim()
            if (trimmed.isEmpty()) return TimeZone.getDefault()
            val tz = TimeZone.getTimeZone(trimmed)
            return if (tz.id == "GMT" && !trimmed.equals("GMT", ignoreCase = true) && !trimmed.equals("UTC", ignoreCase = true)) {
                TimeZone.getDefault()
            } else {
                tz
            }
        }
    }
}

data class HijriDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..30
) {
    val isRamadan: Boolean get() = month == 9

    val monthNameAr: String
        get() = HIJRI_MONTHS_AR.getOrElse(month - 1) { "" }

    fun formatArabic(): String = "$day $monthNameAr $year هـ"

    companion object {
        private val HIJRI_MONTHS_AR = listOf(
            "محرم",
            "صفر",
            "ربيع الأول",
            "ربيع الآخر",
            "جمادى الأولى",
            "جمادى الآخرة",
            "رجب",
            "شعبان",
            "رمضان",
            "شوال",
            "ذو القعدة",
            "ذو الحجة",
        )
    }
}

/**
 * Deterministic tabular Islamic (Kuwaiti) calendar converter with optional user ±2 day sighting offset.
 */
object HijriCalendarConverter {
    fun fromGregorian(date: CalendarDate, offsetDays: Int = 0): HijriDate {
        val jdn = date.toJulianDayNumber() + offsetDays.coerceIn(-2, 2)
        var l = jdn - 1948440L + 10632L
        val n = (l - 1L) / 10631L
        l = l - 10631L * n + 354L
        val j = ((10985L - l) / 5316L) * ((50L * l) / 17719L) +
            (l / 5670L) * ((43L * l) / 15238L)
        l = l - ((30L - j) / 15L) * ((17719L * j) / 50L) -
            (j / 16L) * ((15238L * j) / 43L) + 29L
        val hijriMonth = ((24L * l) / 709L).toInt()
        val hijriDay = (l - (709L * hijriMonth) / 24L).toInt()
        val hijriYear = (30L * n + j - 30L).toInt()
        return HijriDate(
            year = hijriYear,
            month = hijriMonth.coerceIn(1, 12),
            day = hijriDay.coerceIn(1, 30),
        )
    }
}
