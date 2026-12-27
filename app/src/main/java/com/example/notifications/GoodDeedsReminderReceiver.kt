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
 * Receives the daily post-Isha reminder for good deeds goals, shows a single calm Arabic
 * notification only if enabled and today's goals are still waiting, and schedules tomorrow.
 */
class GoodDeedsReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != GoodDeedsReminderScheduler.ACTION_GOOD_DEEDS_REMINDER) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as? NoorApplication)?.appContainer
                val prefs = container?.preferencesRepository?.preferencesFlow?.first()
                val scheduler = container?.goodDeedsReminderScheduler ?: GoodDeedsReminderScheduler(appContext)
                scheduler.ensureNotificationChannel()

                val isEnabled = prefs?.goodDeedsReminderEnabled ?: false
                val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        appContext,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED

                val nowMs = System.currentTimeMillis()
                val timeZoneId = prefs?.timeZoneId ?: java.util.TimeZone.getDefault().id
                val todayDate = CalendarDate.todayIn(timeZoneId, nowMs)
                val hasPending = container?.goodDeedsStore?.hasPendingGoalsForToday(todayDate) ?: true

                if (isEnabled && canNotify && hasPending) {
                    val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(GoodDeedsReminderScheduler.EXTRA_OPEN_SELF_REFLECTION, true)
                    }
                    val contentIntent = PendingIntent.getActivity(
                        appContext,
                        GoodDeedsReminderScheduler.NOTIFICATION_ID,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )

                    val title = appContext.getString(R.string.good_deeds_reminder_notif_title)
                    val body = appContext.getString(R.string.good_deeds_reminder_notif_body)

                    val notification = NotificationCompat.Builder(
                        appContext,
                        GoodDeedsReminderScheduler.CHANNEL_GOOD_DEEDS,
                    )
                        .setSmallIcon(R.drawable.ic_launcher_foreground)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                        .setContentIntent(contentIntent)
                        .setAutoCancel(true)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .build()

                    runCatching {
                        NotificationManagerCompat.from(appContext)
                            .notify(GoodDeedsReminderScheduler.NOTIFICATION_ID, notification)
                    }
                }

                // Schedule the next day's reminder after Isha
                if (prefs != null && container != null) {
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
                        nowEpochMs = nowMs + 65_000L,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
