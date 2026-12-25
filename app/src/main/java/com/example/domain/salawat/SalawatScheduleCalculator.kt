package com.example.domain.salawat

import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import java.util.Calendar
import java.util.TimeZone

data class SalawatWindowEvaluation(
    val isActiveNow: Boolean,
    val crossesMidnight: Boolean,
    val effectiveEndMinuteOfDay: Int,
    val resolvedEndEpochMs: Long?,
    val nextWindowStartEpochMs: Long?,
)

/**
 * Pure, deterministic time-window and next-trigger calculator for "ذكر الصلاة على النبي".
 *
 * Handles:
 * - Standard daytime windows (e.g. 08:00 -> 22:00)
 * - Midnight-crossing windows (e.g. 20:00 -> 05:00)
 * - Dynamic "حتى أذان الفجر" end time resolved from the app's offline PrayerTime records
 * - Sub-minute foreground loop start/stop boundaries & >=60s AlarmManager next-trigger epochs
 */
object SalawatScheduleCalculator {

    private val fallbackCalculator by lazy { PrayerTimeCalculator() }

    fun evaluateWindow(
        nowEpochMs: Long,
        salawatPrefs: SalawatReminderPreferences,
        timeZoneId: String,
        todayPrayerTime: PrayerTime? = null,
        tomorrowPrayerTime: PrayerTime? = null,
        userPreferencesForFallback: UserPreferences? = null,
    ): SalawatWindowEvaluation {
        val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
        val todayDate = calendarDateAt(nowEpochMs, tz)
        val tomorrowDate = todayDate.plusDays(1)
        val startMinute = salawatPrefs.safeStartMinute

        if (!salawatPrefs.endAtFajr) {
            val endMinute = salawatPrefs.safeEndMinute
            if (startMinute == endMinute) {
                return SalawatWindowEvaluation(
                    isActiveNow = true,
                    crossesMidnight = false,
                    effectiveEndMinuteOfDay = endMinute,
                    resolvedEndEpochMs = null,
                    nextWindowStartEpochMs = null,
                )
            }

            val todayStart = epochAtLocalMinute(todayDate, startMinute, tz)
            val todayEnd = epochAtLocalMinute(todayDate, endMinute, tz)

            return if (startMinute < endMinute) {
                // Same-day range: [todayStart, todayEnd)
                when {
                    nowEpochMs in todayStart until todayEnd -> SalawatWindowEvaluation(
                        isActiveNow = true,
                        crossesMidnight = false,
                        effectiveEndMinuteOfDay = endMinute,
                        resolvedEndEpochMs = todayEnd,
                        nextWindowStartEpochMs = null,
                    )

                    nowEpochMs < todayStart -> SalawatWindowEvaluation(
                        isActiveNow = false,
                        crossesMidnight = false,
                        effectiveEndMinuteOfDay = endMinute,
                        resolvedEndEpochMs = null,
                        nextWindowStartEpochMs = todayStart,
                    )

                    else -> SalawatWindowEvaluation(
                        isActiveNow = false,
                        crossesMidnight = false,
                        effectiveEndMinuteOfDay = endMinute,
                        resolvedEndEpochMs = null,
                        nextWindowStartEpochMs = epochAtLocalMinute(tomorrowDate, startMinute, tz),
                    )
                }
            } else {
                // Midnight-crossing range (e.g. 20:00 -> 05:00)
                val tomorrowEnd = epochAtLocalMinute(tomorrowDate, endMinute, tz)
                when {
                    nowEpochMs < todayEnd -> SalawatWindowEvaluation(
                        isActiveNow = true,
                        crossesMidnight = true,
                        effectiveEndMinuteOfDay = endMinute,
                        resolvedEndEpochMs = todayEnd,
                        nextWindowStartEpochMs = null,
                    )

                    nowEpochMs >= todayStart -> SalawatWindowEvaluation(
                        isActiveNow = true,
                        crossesMidnight = true,
                        effectiveEndMinuteOfDay = endMinute,
                        resolvedEndEpochMs = tomorrowEnd,
                        nextWindowStartEpochMs = null,
                    )

                    else -> SalawatWindowEvaluation(
                        isActiveNow = false,
                        crossesMidnight = true,
                        effectiveEndMinuteOfDay = endMinute,
                        resolvedEndEpochMs = null,
                        nextWindowStartEpochMs = todayStart,
                    )
                }
            }
        }

        // Dynamic end time: "حتى أذان الفجر"
        val fajrTodayEpoch = resolveFajrEpochForDate(
            targetDate = todayDate,
            tz = tz,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = userPreferencesForFallback,
            fallbackEndMinute = salawatPrefs.safeEndMinute,
        )
        val fajrTodayMinute = minuteOfDayAt(fajrTodayEpoch, tz)
        val fajrTomorrowEpoch = resolveFajrEpochForDate(
            targetDate = tomorrowDate,
            tz = tz,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = userPreferencesForFallback,
            fallbackEndMinute = fajrTodayMinute,
        )

        val todayStart = epochAtLocalMinute(todayDate, startMinute, tz)
        val crossesMidnight = startMinute > fajrTodayMinute

        return when {
            startMinute == fajrTodayMinute -> {
                SalawatWindowEvaluation(
                    isActiveNow = false,
                    crossesMidnight = false,
                    effectiveEndMinuteOfDay = fajrTodayMinute,
                    resolvedEndEpochMs = null,
                    nextWindowStartEpochMs = if (nowEpochMs < todayStart) {
                        todayStart
                    } else {
                        epochAtLocalMinute(tomorrowDate, startMinute, tz)
                    },
                )
            }

            !crossesMidnight -> {
                when {
                    nowEpochMs in todayStart until fajrTodayEpoch -> SalawatWindowEvaluation(
                        isActiveNow = true,
                        crossesMidnight = false,
                        effectiveEndMinuteOfDay = fajrTodayMinute,
                        resolvedEndEpochMs = fajrTodayEpoch,
                        nextWindowStartEpochMs = null,
                    )

                    nowEpochMs < todayStart -> SalawatWindowEvaluation(
                        isActiveNow = false,
                        crossesMidnight = false,
                        effectiveEndMinuteOfDay = fajrTodayMinute,
                        resolvedEndEpochMs = null,
                        nextWindowStartEpochMs = todayStart,
                    )

                    else -> SalawatWindowEvaluation(
                        isActiveNow = false,
                        crossesMidnight = false,
                        effectiveEndMinuteOfDay = fajrTodayMinute,
                        resolvedEndEpochMs = null,
                        nextWindowStartEpochMs = epochAtLocalMinute(tomorrowDate, startMinute, tz),
                    )
                }
            }

            else -> {
                when {
                    nowEpochMs < fajrTodayEpoch -> SalawatWindowEvaluation(
                        isActiveNow = true,
                        crossesMidnight = true,
                        effectiveEndMinuteOfDay = fajrTodayMinute,
                        resolvedEndEpochMs = fajrTodayEpoch,
                        nextWindowStartEpochMs = null,
                    )

                    nowEpochMs >= todayStart -> SalawatWindowEvaluation(
                        isActiveNow = true,
                        crossesMidnight = true,
                        effectiveEndMinuteOfDay = minuteOfDayAt(fajrTomorrowEpoch, tz),
                        resolvedEndEpochMs = fajrTomorrowEpoch,
                        nextWindowStartEpochMs = null,
                    )

                    else -> SalawatWindowEvaluation(
                        isActiveNow = false,
                        crossesMidnight = true,
                        effectiveEndMinuteOfDay = fajrTodayMinute,
                        resolvedEndEpochMs = null,
                        nextWindowStartEpochMs = todayStart,
                    )
                }
            }
        }
    }

    /**
     * Computes the next exact epoch millisecond when the scheduler should wake up:
     * - Returns null if disabled
     * - For sub-minute foreground mode (`intervalSeconds < 60`): returns null if currently inside window
     *   (because ForegroundService runs continuously), or `nextWindowStartEpochMs` if currently outside
     * - For AlarmManager mode (`intervalSeconds >= 60`): returns `now + interval` if inside window,
     *   otherwise `nextWindowStartEpochMs`
     */
    fun computeNextTriggerEpochMs(
        nowEpochMs: Long,
        salawatPrefs: SalawatReminderPreferences,
        timeZoneId: String,
        todayPrayerTime: PrayerTime? = null,
        tomorrowPrayerTime: PrayerTime? = null,
        userPreferencesForFallback: UserPreferences? = null,
    ): Long? {
        if (!salawatPrefs.enabled) return null

        val currentWindow = evaluateWindow(
            nowEpochMs = nowEpochMs,
            salawatPrefs = salawatPrefs,
            timeZoneId = timeZoneId,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = userPreferencesForFallback,
        )

        if (salawatPrefs.usesForegroundService) {
            return if (currentWindow.isActiveNow) null else currentWindow.nextWindowStartEpochMs
        }

        if (!currentWindow.isActiveNow) {
            return currentWindow.nextWindowStartEpochMs
        }

        val candidate = nowEpochMs + salawatPrefs.safeIntervalSeconds * 1_000L
        val candidateWindow = evaluateWindow(
            nowEpochMs = candidate,
            salawatPrefs = salawatPrefs,
            timeZoneId = timeZoneId,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = userPreferencesForFallback,
        )
        return if (candidateWindow.isActiveNow) {
            candidate
        } else {
            candidateWindow.nextWindowStartEpochMs
        }
    }

    fun resolveDisplayFajrMinuteOfDay(
        nowEpochMs: Long,
        timeZoneId: String,
        todayPrayerTime: PrayerTime?,
        tomorrowPrayerTime: PrayerTime?,
        userPreferencesForFallback: UserPreferences? = null,
    ): Int? {
        val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
        val todayDate = calendarDateAt(nowEpochMs, tz)
        val iso = todayDate.toIsoString()
        val matchingEpoch = when {
            todayPrayerTime != null && todayPrayerTime.dateIso == iso -> todayPrayerTime.fajrEpochMs
            tomorrowPrayerTime != null && tomorrowPrayerTime.dateIso == iso -> tomorrowPrayerTime.fajrEpochMs
            todayPrayerTime != null -> todayPrayerTime.fajrEpochMs
            userPreferencesForFallback != null -> fallbackCalculator.calculateForPreferences(
                date = todayDate,
                preferences = userPreferencesForFallback,
            ).fajrEpochMs
            else -> null
        } ?: return null
        return minuteOfDayAt(matchingEpoch, tz)
    }

    private fun resolveFajrEpochForDate(
        targetDate: CalendarDate,
        tz: TimeZone,
        todayPrayerTime: PrayerTime?,
        tomorrowPrayerTime: PrayerTime?,
        userPreferencesForFallback: UserPreferences?,
        fallbackEndMinute: Int,
    ): Long {
        val targetIso = targetDate.toIsoString()
        todayPrayerTime?.takeIf { it.dateIso == targetIso }?.let { return it.fajrEpochMs }
        tomorrowPrayerTime?.takeIf { it.dateIso == targetIso }?.let { return it.fajrEpochMs }

        if (userPreferencesForFallback != null) {
            return fallbackCalculator.calculateForPreferences(
                date = targetDate,
                preferences = userPreferencesForFallback,
            ).fajrEpochMs
        }

        val referencePrayer = todayPrayerTime ?: tomorrowPrayerTime
        if (referencePrayer != null) {
            val minuteOfFajr = minuteOfDayAt(referencePrayer.fajrEpochMs, tz)
            return epochAtLocalMinute(targetDate, minuteOfFajr, tz)
        }

        return epochAtLocalMinute(targetDate, fallbackEndMinute, tz)
    }

    fun calendarDateAt(epochMs: Long, tz: TimeZone): CalendarDate {
        val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
        return CalendarDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun minuteOfDayAt(epochMs: Long, tz: TimeZone): Int {
        val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun epochAtLocalMinute(date: CalendarDate, minuteOfDay: Int, tz: TimeZone): Long {
        val clamped = minuteOfDay.coerceIn(0, SalawatReminderPreferences.MINUTES_IN_DAY - 1)
        return Calendar.getInstance(tz).apply {
            clear()
            set(date.year, date.month - 1, date.day, clamped / 60, clamped % 60, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
