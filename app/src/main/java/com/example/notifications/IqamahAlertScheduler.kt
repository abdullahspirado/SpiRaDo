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
import com.example.domain.prayer.IqamahCountdownResolver
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType

data class ScheduledIqamahAlarm(
    val prayerType: PrayerType,
    val triggerEpochMs: Long,
    val eventKey: String,
)

/**
 * Schedules a calm notification ("الإقامة" / "قد قامت الصلاة") using the short gentle offline
 * chime ([R.raw.sunrise_chime]) at `prayerEpochMs + configuredIqamahMinutes` for the next
 * obligatory prayer. Zero Iqamah audio file is bundled.
 */
class IqamahAlertScheduler(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val fallbackCalculator by lazy { PrayerTimeCalculator() }

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val soundUri = buildIqamahChimeUri(appContext)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            CHANNEL_IQAMAH_ALERT,
            appContext.getString(R.string.iqamah_notif_title),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = appContext.getString(R.string.settings_iqamah_section_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(soundUri, audioAttrs)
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
    ): ScheduledIqamahAlarm? {
        ensureNotificationChannel()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null

        val todayDate = CalendarDate.todayIn(preferences.timeZoneId, nowEpochMs)
        val tomorrowDate = todayDate.plusDays(1)
        val resolvedToday = todayPrayerTime ?: runCatching {
            fallbackCalculator.calculateForPreferences(todayDate, preferences, nowEpochMs)
        }.getOrNull()
        val resolvedTomorrow = tomorrowPrayerTime ?: runCatching {
            fallbackCalculator.calculateForPreferences(tomorrowDate, preferences, nowEpochMs)
        }.getOrNull()

        val nextTarget = computeNextIqamahAlarm(
            todayDateIso = resolvedToday?.dateIso ?: todayDate.toIsoString(),
            today = resolvedToday,
            tomorrowDateIso = resolvedTomorrow?.dateIso ?: tomorrowDate.toIsoString(),
            tomorrow = resolvedTomorrow,
            preferences = preferences,
            nowEpochMs = nowEpochMs,
        ) ?: run {
            cancelScheduled(alarmManager)
            return null
        }

        val pendingIntent = buildPendingIntent(nextTarget)
        runCatching {
            if (PrayerAlertScheduler.canScheduleExactAlarms(appContext)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextTarget.triggerEpochMs,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextTarget.triggerEpochMs,
                    pendingIntent,
                )
            }
        }.onFailure {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextTarget.triggerEpochMs,
                    pendingIntent,
                )
            }
        }
        return nextTarget
    }

    fun cancel() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelScheduled(alarmManager)
    }

    private fun cancelScheduled(alarmManager: AlarmManager) {
        val intent = Intent(appContext, IqamahAlertReceiver::class.java).apply {
            action = ACTION_IQAMAH_ALERT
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

    private fun buildPendingIntent(target: ScheduledIqamahAlarm): PendingIntent {
        val intent = Intent(appContext, IqamahAlertReceiver::class.java).apply {
            action = ACTION_IQAMAH_ALERT
            putExtra(EXTRA_PRAYER_KEY, target.prayerType.key)
            putExtra(EXTRA_EVENT_KEY, target.eventKey)
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_IQAMAH_ALERT = "iqamah_alert_v1"
        const val ACTION_IQAMAH_ALERT = "com.example.hoda.ACTION_IQAMAH_ALERT"
        const val EXTRA_PRAYER_KEY = "extra_iqamah_prayer_key"
        const val EXTRA_EVENT_KEY = "extra_iqamah_event_key"
        const val NOTIFICATION_ID = 7651
        private const val REQUEST_CODE = 5501
        private const val FUTURE_BUFFER_MS = 2_000L

        private val OBLIGATORY = listOf(
            PrayerType.FAJR,
            PrayerType.DHUHR,
            PrayerType.ASR,
            PrayerType.MAGHRIB,
            PrayerType.ISHA,
        )

        fun buildIqamahChimeUri(context: Context): Uri {
            return Uri.parse("android.resource://${context.packageName}/${R.raw.sunrise_chime}")
        }

        fun computeNextIqamahAlarm(
            todayDateIso: String,
            today: PrayerTime?,
            tomorrowDateIso: String,
            tomorrow: PrayerTime?,
            preferences: UserPreferences,
            nowEpochMs: Long,
        ): ScheduledIqamahAlarm? {
            val candidates = buildList {
                if (today != null) {
                    OBLIGATORY.forEach { prayer ->
                        val trigger = IqamahCountdownResolver.epochFor(today, prayer) +
                            preferences.iqamahDurations.minutesFor(prayer) * 60_000L
                        if (trigger > nowEpochMs + FUTURE_BUFFER_MS) {
                            add(ScheduledIqamahAlarm(prayer, trigger, "$todayDateIso:${prayer.key}"))
                        }
                    }
                }
                if (tomorrow != null) {
                    OBLIGATORY.forEach { prayer ->
                        val trigger = IqamahCountdownResolver.epochFor(tomorrow, prayer) +
                            preferences.iqamahDurations.minutesFor(prayer) * 60_000L
                        if (trigger > nowEpochMs + FUTURE_BUFFER_MS) {
                            add(ScheduledIqamahAlarm(prayer, trigger, "$tomorrowDateIso:${prayer.key}"))
                        }
                    }
                }
            }
            return candidates.minByOrNull { it.triggerEpochMs }
        }
    }
}
