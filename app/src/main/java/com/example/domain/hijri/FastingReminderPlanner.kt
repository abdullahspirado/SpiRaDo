package com.example.domain.hijri

import com.example.domain.prayer.CalendarDate
import java.time.DayOfWeek
import java.util.Calendar
import java.util.GregorianCalendar

enum class FastingReminderType(
    val id: Int,
    val titleAr: String,
    val messageAr: String,
) {
    /** Sunday evening — reminder for fasting Monday */
    MONDAY_EVE(
        id = 1,
        titleAr = "تذكير بصيام الاثنين",
        messageAr = "غدًا الاثنين، إن رغبت في الصيام فهذا تذكير لطيف بالنية",
    ),

    /** Wednesday evening — reminder for fasting Thursday */
    THURSDAY_EVE(
        id = 2,
        titleAr = "تذكير بصيام الخميس",
        messageAr = "غدًا الخميس، إن رغبت في الصيام فهذا تذكير لطيف بالنية",
    ),

    /** Evening of Hijri day 12 — reminder for White Days (13, 14, 15) */
    WHITE_DAYS_EVE(
        id = 3,
        titleAr = "تذكير بالأيام البيض",
        messageAr = "غدًا تبدأ الأيام البيض (١٣ و١٤ و١٥)، إن رغبت في صيامها والاستعداد لها",
    ),
}

data class ScheduledFastingReminder(
    val eveningDate: CalendarDate,
    val triggerEpochMs: Long,
    val types: List<FastingReminderType>,
)

/**
 * Pure planner for evening fasting reminders.
 * Strictly schedules reminders ONLY on the evening of the DAY BEFORE fasting:
 * - Sunday evening -> Monday fasting
 * - Wednesday evening -> Thursday fasting
 * - Hijri day 12 evening (Umm al-Qura + user's manual offset) -> White Days (13, 14, 15)
 * Never fires on the fasting day itself.
 */
object FastingReminderPlanner {

    const val DEFAULT_HOUR = 20
    const val DEFAULT_MINUTE = 0

    fun evaluateEvening(
        eveningDate: CalendarDate,
        hijriOffsetDays: Int = 0,
    ): List<FastingReminderType> {
        val result = mutableListOf<FastingReminderType>()
        when (UmmAlQuraCalendar.dayOfWeek(eveningDate)) {
            DayOfWeek.SUNDAY -> result.add(FastingReminderType.MONDAY_EVE)
            DayOfWeek.WEDNESDAY -> result.add(FastingReminderType.THURSDAY_EVE)
            else -> Unit
        }
        val hijri = UmmAlQuraCalendar.fromGregorian(eveningDate, hijriOffsetDays)
        if (hijri.day == 12) {
            result.add(FastingReminderType.WHITE_DAYS_EVE)
        }
        return result
    }

    /**
     * Finds the next evening reminder occurrence strictly after [nowEpochMs].
     */
    fun findNextOccurrence(
        nowEpochMs: Long,
        reminderHour: Int,
        reminderMinute: Int,
        timeZoneId: String,
        hijriOffsetDays: Int = 0,
        maxLookaheadDays: Int = 45,
    ): ScheduledFastingReminder? {
        val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
        val safeHour = reminderHour.coerceIn(0, 23)
        val safeMinute = reminderMinute.coerceIn(0, 59)
        val today = CalendarDate.todayIn(timeZoneId, nowEpochMs)

        for (dayOffset in 0..maxLookaheadDays) {
            val candidateDate = today.plusDays(dayOffset)
            val types = evaluateEvening(candidateDate, hijriOffsetDays)
            if (types.isEmpty()) continue

            val triggerCal = GregorianCalendar(tz).apply {
                clear()
                set(
                    candidateDate.year,
                    candidateDate.month - 1,
                    candidateDate.day,
                    safeHour,
                    safeMinute,
                    0,
                )
                set(Calendar.MILLISECOND, 0)
            }
            val triggerMs = triggerCal.timeInMillis
            if (triggerMs > nowEpochMs + 10_000L) {
                return ScheduledFastingReminder(
                    eveningDate = candidateDate,
                    triggerEpochMs = triggerMs,
                    types = types,
                )
            }
        }
        return null
    }

    fun formatTimeArabic12h(hour24: Int, minute: Int): String {
        val safeH = hour24.coerceIn(0, 23)
        val safeM = minute.coerceIn(0, 59)
        val period = if (safeH >= 12) "م" else "ص"
        val hour12 = when {
            safeH == 0 -> 12
            safeH > 12 -> safeH - 12
            else -> safeH
        }
        val minuteStr = safeM.toString().padStart(2, '0')
        return "$hour12:$minuteStr $period"
    }
}
