package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.domain.hijri.FastingReminderPlanner
import com.example.domain.hijri.ScheduledFastingReminder
import com.example.domain.model.UserPreferences

/**
 * Schedules and cancels optional evening fasting reminders via AlarmManager (`setAndAllowWhileIdle`).
 * Reminders ONLY fire on the evening BEFORE fasting:
 * - Sunday evening (Monday fast)
 * - Wednesday evening (Thursday fast)
 * - Hijri day 12 evening (White Days 13, 14, 15)
 */
class FastingReminderScheduler(
    context: Context,
) {
    private val appContext = context.applicationContext

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_FASTING,
            "تذكير الصيام التطوعي",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "تذكير مسائي لطيف لصيام الاثنين والخميس والأيام البيض في اليوم السابق للصيام"
        }
        manager.createNotificationChannel(channel)
    }

    fun syncSchedule(
        preferences: UserPreferences,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ScheduledFastingReminder? {
        ensureNotificationChannel()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null

        if (!preferences.fastingReminderEnabled) {
            cancelScheduled(alarmManager)
            return null
        }

        val next = FastingReminderPlanner.findNextOccurrence(
            nowEpochMs = nowEpochMs,
            reminderHour = preferences.fastingReminderHour,
            reminderMinute = preferences.fastingReminderMinute,
            timeZoneId = preferences.timeZoneId,
            hijriOffsetDays = preferences.hijriOffsetDays,
        )

        if (next == null) {
            cancelScheduled(alarmManager)
            return null
        }

        val pendingIntent = buildPendingIntent(
            typeNames = next.types.map { it.name }.toTypedArray(),
            eveningDateIso = next.eveningDate.toIsoString(),
        )

        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                next.triggerEpochMs,
                pendingIntent,
            )
        }
        return next
    }

    fun cancel() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelScheduled(alarmManager)
    }

    private fun cancelScheduled(alarmManager: AlarmManager) {
        val intent = Intent(appContext, FastingReminderReceiver::class.java).apply {
            action = ACTION_FASTING_REMINDER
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

    private fun buildPendingIntent(
        typeNames: Array<String>,
        eveningDateIso: String,
    ): PendingIntent {
        val intent = Intent(appContext, FastingReminderReceiver::class.java).apply {
            action = ACTION_FASTING_REMINDER
            putExtra(EXTRA_REMINDER_TYPES, typeNames)
            putExtra(EXTRA_EVENING_DATE_ISO, eveningDateIso)
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_FASTING = "fasting_reminders_gentle"
        const val ACTION_FASTING_REMINDER = "com.example.hoda.ACTION_FASTING_REMINDER"
        const val EXTRA_REMINDER_TYPES = "extra_fasting_reminder_types"
        const val EXTRA_EVENING_DATE_ISO = "extra_fasting_evening_date_iso"
        private const val REQUEST_CODE = 5301
    }
}
