package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.domain.prayer.CalendarDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives the daily Sunrise alarm, posts a single gentle notification ("الشروق" / "وقت صلاة الضحى")
 * with the offline chime tone once per day (never repeats on the same date), and schedules tomorrow.
 */
class SunriseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != SunriseReminderScheduler.ACTION_SUNRISE_ALERT) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                handleSunriseAlert(appContext)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    internal suspend fun handleSunriseAlert(
        appContext: Context,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        val container = (appContext as? NoorApplication)?.appContainer
        val prefs = container?.preferencesRepository?.preferencesFlow?.first()
        val scheduler = container?.sunriseReminderScheduler ?: SunriseReminderScheduler(appContext)
        scheduler.ensureNotificationChannel()

        val isEnabled = prefs?.sunriseAlertEnabled ?: true
        val timeZoneId = prefs?.timeZoneId ?: java.util.TimeZone.getDefault().id
        val todayDate = CalendarDate.todayIn(timeZoneId, nowEpochMs)
        val todayIso = todayDate.toIsoString()

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

        val notFiredYetToday = container?.preferencesRepository?.markSunriseAlertFiredIfNotToday(todayIso) ?: true

        if (isEnabled && canNotify && notFiredYetToday) {
            val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, true)
            }
            val contentIntent = PendingIntent.getActivity(
                appContext,
                SunriseReminderScheduler.NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val title = appContext.getString(R.string.sunrise_notif_title)
            val body = appContext.getString(R.string.sunrise_notif_body)
            val soundUri = SunriseReminderScheduler.buildSunriseSoundUri(appContext)

            val notification = NotificationCompat.Builder(
                appContext,
                SunriseReminderScheduler.CHANNEL_SUNRISE_ALERT,
            )
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setSound(soundUri)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()

            runCatching {
                NotificationManagerCompat.from(appContext)
                    .notify(SunriseReminderScheduler.NOTIFICATION_ID, notification)
            }
        }

        // Schedule strictly tomorrow's sunrise so it never repeats on the same day.
        if (prefs != null) {
            val tomorrowDate = todayDate.plusDays(1)
            val tomorrowSchedule = runCatching {
                container.prayerRepository.getPrayerTimeForDate(
                    dateIso = tomorrowDate.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
            }.getOrNull()
            scheduler.syncSchedule(
                preferences = prefs,
                todayPrayerTime = null,
                tomorrowPrayerTime = tomorrowSchedule,
                nowEpochMs = nowEpochMs,
                skipToday = true,
            )
        }
    }
}
