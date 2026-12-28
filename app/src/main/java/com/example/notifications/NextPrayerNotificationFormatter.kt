package com.example.notifications

import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.NextPrayerInfo
import com.example.domain.prayer.PrayerTimeCalculator

/**
 * Pure deterministic formatter & timing calculator for the ongoing silent "الصلاة القادمة"
 * notification body, e.g. `"متبقي على صلاة العصر: ساعة و٢٣ دقيقة"`.
 * Uses pure Arabic words and Arabic-Indic digits with zero Latin characters.
 */
object NextPrayerNotificationFormatter {

    fun formatForSchedule(
        today: PrayerTime?,
        tomorrow: PrayerTime?,
        preferences: UserPreferences? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String? {
        val resolvedToday: PrayerTime
        val resolvedTomorrow: PrayerTime?
        if (today != null) {
            resolvedToday = today
            resolvedTomorrow = tomorrow
        } else if (preferences != null) {
            val calculator = PrayerTimeCalculator()
            val todayDate = CalendarDate.todayIn(preferences.timeZoneId, nowEpochMs)
            resolvedToday = calculator.calculateForPreferences(todayDate, preferences, nowEpochMs)
            resolvedTomorrow = calculator.calculateForPreferences(todayDate.plusDays(1), preferences, nowEpochMs)
        } else {
            return null
        }

        val nextPrayer = PrayerTimeCalculator.resolveNextPrayer(
            today = resolvedToday,
            tomorrow = resolvedTomorrow,
            nowEpochMs = nowEpochMs,
            includeSunrise = false,
        ) ?: return null

        return format(nextPrayer)
    }

    fun format(nextPrayer: NextPrayerInfo): String {
        val prayerName = nextPrayer.prayerType.displayNameAr
        if (nextPrayer.remainingMs <= 0L) {
            return "حان وقت صلاة $prayerName الآن"
        }
        val durationPart = formatDurationArabic(nextPrayer.remainingMs)
        return "متبقي على صلاة $prayerName: $durationPart"
    }

    fun formatRemainingArabic(remainingMs: Long): String {
        if (remainingMs <= 0L) {
            return "حان وقتها الآن"
        }
        return "متبقي ${formatDurationArabic(remainingMs)}"
    }

    fun formatDurationArabic(remainingMs: Long): String {
        if (remainingMs < 60_000L) {
            return "أقل من دقيقة"
        }

        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = (totalMinutes % 60L).toInt()

        val hoursText = when {
            hours <= 0L -> null
            hours == 1L -> "ساعة"
            hours == 2L -> "ساعتان"
            hours in 3L..10L -> "${toArabicIndic(hours)} ساعات"
            else -> "${toArabicIndic(hours)} ساعة"
        }

        val minutesText = when {
            minutes <= 0 -> null
            minutes == 1 -> "دقيقة"
            minutes == 2 -> "دقيقتان"
            minutes in 3..10 -> "${toArabicIndic(minutes)} دقائق"
            else -> "${toArabicIndic(minutes)} دقيقة"
        }

        return when {
            hoursText != null && minutesText != null -> "$hoursText و$minutesText"
            hoursText != null -> hoursText
            minutesText != null -> minutesText
            else -> "أقل من دقيقة"
        }
    }

    fun millisUntilNextMinuteTick(nowEpochMs: Long = System.currentTimeMillis()): Long {
        val remainder = nowEpochMs % 60_000L
        return (60_000L - remainder).coerceIn(1_000L, 60_000L)
    }

    fun toArabicIndic(value: Int): String = toArabicIndic(value.toLong())

    fun toArabicIndic(value: Long): String {
        val digits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return buildString {
            for (ch in value.toString()) {
                if (ch in '0'..'9') {
                    append(digits[ch - '0'])
                } else {
                    append(ch)
                }
            }
        }
    }
}
