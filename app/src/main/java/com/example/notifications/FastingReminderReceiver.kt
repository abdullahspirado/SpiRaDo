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
import com.example.domain.hijri.FastingReminderType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives scheduled evening fasting reminders, displays the gentle notification(s)
 * with exact wording if permitted and enabled, and schedules the next upcoming fasting evening.
 */
class FastingReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != FastingReminderScheduler.ACTION_FASTING_REMINDER) return
        val rawTypeNames = intent.getStringArrayExtra(FastingReminderScheduler.EXTRA_REMINDER_TYPES)
            ?: return

        val types = rawTypeNames.mapNotNull { name ->
            runCatching { FastingReminderType.valueOf(name) }.getOrNull()
        }
        if (types.isEmpty()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (appContext as? NoorApplication)?.appContainer
                val prefs = container?.preferencesRepository?.preferencesFlow?.first()
                val scheduler = container?.fastingReminderScheduler ?: FastingReminderScheduler(appContext)
                scheduler.ensureNotificationChannel()

                val isEnabled = prefs?.fastingReminderEnabled ?: false
                val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        appContext,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED

                if (isEnabled && canNotify) {
                    val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val contentIntent = PendingIntent.getActivity(
                        appContext,
                        7800,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )

                    types.forEach { reminderType ->
                        val notification = NotificationCompat.Builder(
                            appContext,
                            FastingReminderScheduler.CHANNEL_FASTING,
                        )
                            .setSmallIcon(R.drawable.ic_launcher_foreground)
                            .setContentTitle("هدى | ${reminderType.titleAr}")
                            .setContentText(reminderType.messageAr)
                            .setStyle(NotificationCompat.BigTextStyle().bigText(reminderType.messageAr))
                            .setContentIntent(contentIntent)
                            .setAutoCancel(true)
                            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                            .build()

                        runCatching {
                            NotificationManagerCompat.from(appContext)
                                .notify(NOTIFICATION_BASE_ID + reminderType.id, notification)
                        }
                    }
                }

                // Schedule the next upcoming fasting reminder strictly after this evening
                if (prefs != null) {
                    scheduler.syncSchedule(
                        preferences = prefs,
                        nowEpochMs = System.currentTimeMillis() + 65_000L,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val NOTIFICATION_BASE_ID = 7800
    }
}
