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
 * Receives the scheduled Iqamah countdown-finished alarm, posts a calm notification
 * ("الإقامة" / "قد قامت الصلاة") with the short gentle offline chime once per prayer+date,
 * and schedules the next upcoming prayer's Iqamah alarm.
 */
class IqamahAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != IqamahAlertScheduler.ACTION_IQAMAH_ALERT) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                handleIqamahAlert(appContext, intent)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    internal suspend fun handleIqamahAlert(
        appContext: Context,
        intent: Intent,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        val container = (appContext as? NoorApplication)?.appContainer
        val prefs = container?.preferencesRepository?.preferencesFlow?.first()
        val scheduler = container?.iqamahAlertScheduler ?: IqamahAlertScheduler(appContext)
        scheduler.ensureNotificationChannel()

        val prayerKey = intent.getStringExtra(IqamahAlertScheduler.EXTRA_PRAYER_KEY).orEmpty()
        val timeZoneId = prefs?.timeZoneId ?: java.util.TimeZone.getDefault().id
        val todayDate = CalendarDate.todayIn(timeZoneId, nowEpochMs)
        val eventKey = intent.getStringExtra(IqamahAlertScheduler.EXTRA_EVENT_KEY)
            ?.takeIf { it.isNotBlank() }
            ?: "${todayDate.toIsoString()}:$prayerKey"

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

        val shouldFire = container?.preferencesRepository?.markIqamahAlertFiredIfNew(eventKey) ?: true

        if (canNotify && shouldFire) {
            val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, true)
            }
            val contentIntent = PendingIntent.getActivity(
                appContext,
                IqamahAlertScheduler.NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val title = appContext.getString(R.string.iqamah_notif_title)
            val body = appContext.getString(R.string.iqamah_notif_body)
            val soundUri = IqamahAlertScheduler.buildIqamahChimeUri(appContext)

            val notification = NotificationCompat.Builder(
                appContext,
                IqamahAlertScheduler.CHANNEL_IQAMAH_ALERT,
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
                    .notify(IqamahAlertScheduler.NOTIFICATION_ID, notification)
            }
        }

        if (prefs != null) {
            val tomorrowDate = todayDate.plusDays(1)
            val todaySchedule = runCatching {
                container.prayerRepository.getPrayerTimeForDate(
                    dateIso = todayDate.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
            }.getOrNull()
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
                todayPrayerTime = todaySchedule,
                tomorrowPrayerTime = tomorrowSchedule,
                nowEpochMs = nowEpochMs,
            )
        }
    }
}
