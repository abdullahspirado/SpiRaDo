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
import com.example.domain.salawat.SalawatScheduleCalculator

/**
 * Coordinates scheduling for "ذكر الصلاة على النبي":
 * - Intervals < 60 seconds: runs [SalawatForegroundService] with an ongoing notification while
 *   within active operating hours (and schedules wake-up via AlarmManager if currently outside window).
 * - Intervals >= 60 seconds: schedules exact/inexact AlarmManager triggers via [SalawatAlarmReceiver]
 *   so reminders continue reliably even when the app is closed, offline, and battery-friendly.
 */
class SalawatReminderScheduler(
    context: Context,
) {
    private val appContext = context.applicationContext

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_SALAWAT,
            "ذكر الصلاة على النبي",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "إشعار مستمر للخدمة الأمامية وتشغيل التذكير الصوتي بالصلاة على النبي ﷺ"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun syncSchedule(
        preferences: UserPreferences,
        todayPrayerTime: PrayerTime?,
        tomorrowPrayerTime: PrayerTime?,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Long? {
        ensureNotificationChannel()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val salawat = preferences.salawatPreferences

        if (!salawat.enabled) {
            if (alarmManager != null) cancelAlarm(alarmManager)
            SalawatForegroundService.stopService(appContext)
            return null
        }

        val window = SalawatScheduleCalculator.evaluateWindow(
            nowEpochMs = nowEpochMs,
            salawatPrefs = salawat,
            timeZoneId = preferences.timeZoneId,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = preferences,
        )

        if (salawat.usesForegroundService) {
            if (window.isActiveNow) {
                if (alarmManager != null) cancelAlarm(alarmManager)
                SalawatForegroundService.startLoopMode(appContext)
                return null
            } else {
                SalawatForegroundService.stopLoopOnly(appContext)
                val nextWake = window.nextWindowStartEpochMs
                if (nextWake != null && alarmManager != null) {
                    scheduleExactOrInexact(alarmManager, nextWake)
                }
                return nextWake
            }
        }

        // >= 60 seconds mode: battery-efficient AlarmManager
        SalawatForegroundService.stopLoopOnly(appContext)
        val nextTrigger = SalawatScheduleCalculator.computeNextTriggerEpochMs(
            nowEpochMs = nowEpochMs,
            salawatPrefs = salawat,
            timeZoneId = preferences.timeZoneId,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = preferences,
        )
        if (nextTrigger != null && alarmManager != null) {
            scheduleExactOrInexact(alarmManager, nextTrigger)
        } else if (alarmManager != null) {
            cancelAlarm(alarmManager)
        }
        return nextTrigger
    }

    private fun scheduleExactOrInexact(
        alarmManager: AlarmManager,
        triggerEpochMs: Long,
    ) {
        val pendingIntent = buildPendingIntent()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
            }
        }.onFailure {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
            }
        }
    }

    private fun cancelAlarm(alarmManager: AlarmManager) {
        val intent = Intent(appContext, SalawatAlarmReceiver::class.java).apply {
            action = ACTION_SALAWAT_TICK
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
        val intent = Intent(appContext, SalawatAlarmReceiver::class.java).apply {
            action = ACTION_SALAWAT_TICK
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_SALAWAT = "salawat_reminder_service"
        const val ACTION_SALAWAT_TICK = "com.example.hoda.ACTION_SALAWAT_TICK"
        private const val REQUEST_CODE = 6801
    }
}
