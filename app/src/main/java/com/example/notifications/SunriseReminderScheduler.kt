package com.example.notifications

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.example.R
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator

/**
 * Schedules a single gentle once-per-day notification at Sunrise ("الشروق" / "وقت صلاة الضحى")
 * using the offline bundled [R.raw.sunrise_chime] tone. Toggleable from Settings.
 */
class SunriseReminderScheduler(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val fallbackCalculator by lazy { PrayerTimeCalculator() }

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val soundUri = buildSunriseSoundUri(appContext)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            CHANNEL_SUNRISE_ALERT,
            appContext.getString(R.string.settings_sunrise_alert_title),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = appContext.getString(R.string.settings_sunrise_alert_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(soundUri, audioAttributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 180L, 120L, 180L)
        }
        manager.createNotificationChannel(channel)
    }

    fun syncSchedule(
        preferences: UserPreferences,
        todayPrayerTime: PrayerTime? = null,
        tomorrowPrayerTime: PrayerTime? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
        skipToday: Boolean = false,
    ): Long? {
        ensureNotificationChannel()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null

        if (!preferences.sunriseAlertEnabled) {
            cancelScheduled(alarmManager)
            return null
        }

        val todayDate = CalendarDate.todayIn(preferences.timeZoneId, nowEpochMs)
        val resolvedToday = todayPrayerTime ?: runCatching {
            fallbackCalculator.calculateForPreferences(todayDate, preferences, nowEpochMs)
        }.getOrNull()
        val resolvedTomorrow = tomorrowPrayerTime ?: runCatching {
            fallbackCalculator.calculateForPreferences(todayDate.plusDays(1), preferences, nowEpochMs)
        }.getOrNull()

        val triggerMs = computeNextTriggerEpochMs(
            todayPrayerTime = resolvedToday,
            tomorrowPrayerTime = resolvedTomorrow,
            nowEpochMs = nowEpochMs,
            skipToday = skipToday,
        ) ?: return null

        val pendingIntent = buildPendingIntent()
        runCatching {
            if (PrayerAlertScheduler.canScheduleExactAlarms(appContext)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMs,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMs,
                    pendingIntent,
                )
            }
        }.onFailure {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMs,
                    pendingIntent,
                )
            }
        }
        return triggerMs
    }

    fun cancel() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelScheduled(alarmManager)
    }

    private fun cancelScheduled(alarmManager: AlarmManager) {
        val intent = Intent(appContext, SunriseReminderReceiver::class.java).apply {
            action = ACTION_SUNRISE_ALERT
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
        val intent = Intent(appContext, SunriseReminderReceiver::class.java).apply {
            action = ACTION_SUNRISE_ALERT
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_SUNRISE_ALERT = "sunrise_duha_alert_v1"
        const val ACTION_SUNRISE_ALERT = "com.example.hoda.ACTION_SUNRISE_ALERT"
        const val NOTIFICATION_ID = 7601
        private const val REQUEST_CODE = 5401
        private const val FUTURE_BUFFER_MS = 5_000L

        fun buildSunriseSoundUri(context: Context): Uri {
            return Uri.parse("android.resource://${context.packageName}/${R.raw.sunrise_chime}")
        }

        fun computeNextTriggerEpochMs(
            todayPrayerTime: PrayerTime?,
            tomorrowPrayerTime: PrayerTime?,
            nowEpochMs: Long,
            skipToday: Boolean = false,
        ): Long? {
            if (!skipToday) {
                val todaySunrise = todayPrayerTime?.sunriseEpochMs
                if (todaySunrise != null && todaySunrise > nowEpochMs + FUTURE_BUFFER_MS) {
                    return todaySunrise
                }
            }
            val tomorrowSunrise = tomorrowPrayerTime?.sunriseEpochMs
            if (tomorrowSunrise != null && tomorrowSunrise > nowEpochMs + FUTURE_BUFFER_MS) {
                return tomorrowSunrise
            }
            return null
        }
    }
}
