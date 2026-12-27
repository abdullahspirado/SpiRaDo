package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import java.util.Calendar
import java.util.GregorianCalendar

/**
 * Schedules one calm daily reminder after Isha prayer (default: 20 minutes after Isha)
 * reminding the user about their two daily good deeds goals. Toggleable from Settings.
 */
class GoodDeedsReminderScheduler(
    context: Context,
) {
    private val appContext = context.applicationContext

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_GOOD_DEEDS,
            "تذكير أهداف الأعمال الصالحة",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "تذكير هادئ واحد يوميًا بعد صلاة العشاء بهدفَي اليوم في وقفة مع النفس"
        }
        manager.createNotificationChannel(channel)
    }

    fun syncSchedule(
        preferences: UserPreferences,
        todayPrayerTime: PrayerTime? = null,
        tomorrowPrayerTime: PrayerTime? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Long? {
        ensureNotificationChannel()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null

        if (!preferences.goodDeedsReminderEnabled) {
            cancelScheduled(alarmManager)
            return null
        }

        val triggerMs = computeNextTriggerEpochMs(
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            timeZoneId = preferences.timeZoneId,
            nowEpochMs = nowEpochMs,
        )

        val pendingIntent = buildPendingIntent()
        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMs,
                pendingIntent,
            )
        }
        return triggerMs
    }

    fun cancel() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelScheduled(alarmManager)
    }

    private fun cancelScheduled(alarmManager: AlarmManager) {
        val intent = Intent(appContext, GoodDeedsReminderReceiver::class.java).apply {
            action = ACTION_GOOD_DEEDS_REMINDER
        }
        val existing = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildPendingIntent(): PendingIntent {
        val intent = Intent(appContext, GoodDeedsReminderReceiver::class.java).apply {
            action = ACTION_GOOD_DEEDS_REMINDER
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_GOOD_DEEDS = "good_deeds_daily_reminder"
        const val ACTION_GOOD_DEEDS_REMINDER = "com.example.hoda.ACTION_GOOD_DEEDS_REMINDER"
        const val EXTRA_OPEN_SELF_REFLECTION = "extra_open_self_reflection"
        const val NOTIFICATION_ID = 7901
        const val MINUTES_AFTER_ISHA = 20L
        private const val REQUEST_CODE = 5309
        private const val FALLBACK_HOUR = 21
        private const val FALLBACK_MINUTE = 0

        /**
         * Returns the next trigger timestamp: 20 minutes after Isha prayer if available,
         * falling back to 21:00 local time if prayer schedules are not yet cached.
         */
        fun computeNextTriggerEpochMs(
            todayPrayerTime: PrayerTime?,
            tomorrowPrayerTime: PrayerTime?,
            timeZoneId: String,
            nowEpochMs: Long,
        ): Long {
            val offsetMs = MINUTES_AFTER_ISHA * 60_000L
            val todayCandidate = todayPrayerTime?.let { it.ishaEpochMs + offsetMs }
            if (todayCandidate != null && todayCandidate > nowEpochMs + 10_000L) {
                return todayCandidate
            }

            val tomorrowCandidate = tomorrowPrayerTime?.let { it.ishaEpochMs + offsetMs }
            if (tomorrowCandidate != null && tomorrowCandidate > nowEpochMs + 10_000L) {
                return tomorrowCandidate
            }

            // Fallback: 21:00 in user's local timezone today (or tomorrow if already passed)
            val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
            val cal = GregorianCalendar(tz).apply {
                timeInMillis = nowEpochMs
                set(Calendar.HOUR_OF_DAY, FALLBACK_HOUR)
                set(Calendar.MINUTE, FALLBACK_MINUTE)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= nowEpochMs + 10_000L) {
                cal.add(Calendar.DAY_OF_MONTH, 1)
            }
            return cal.timeInMillis
        }
    }
}
