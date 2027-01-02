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

            val coordinator = com.example.audio.CallAndFocusAudioCoordinator(appContext)
            val inActiveCall = coordinator.isCallActive()

            val builder = NotificationCompat.Builder(
                appContext,
                IqamahAlertScheduler.CHANNEL_IQAMAH_ALERT,
            )
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

            if (inActiveCall) {
                builder.setSilent(true)
                scheduleDeferredIqamahChimeAfterCall(appContext, soundUri, coordinator)
            } else {
                builder.setSound(soundUri)
            }

            runCatching {
                NotificationManagerCompat.from(appContext)
                    .notify(IqamahAlertScheduler.NOTIFICATION_ID, builder.build())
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

    private fun scheduleDeferredIqamahChimeAfterCall(
        appContext: Context,
        soundUri: android.net.Uri,
        coordinator: com.example.audio.CallAndFocusAudioCoordinator,
    ) {
        // Cancel any previously queued deferred chime so only the latest prayer chime fires after the call.
        activeDeferredChimeListener?.let { prev ->
            runCatching { coordinator.unregisterListener(prev) }
        }
        val deferredListener = object : com.example.audio.AudioInterruptionListener {
            override fun onInterrupted(permanentLoss: Boolean) = Unit

            override fun onInterruptionEnded() {
                if (coordinator.isCallActive()) return
                coordinator.unregisterListener(this)
                if (activeDeferredChimeListener === this) {
                    activeDeferredChimeListener = null
                }
                playGentleIqamahChime(appContext, soundUri)
            }
        }
        activeDeferredChimeListener = deferredListener
        coordinator.registerListener(deferredListener)
    }

    private fun playGentleIqamahChime(
        appContext: Context,
        soundUri: android.net.Uri,
    ) {
        runCatching {
            val player = android.media.MediaPlayer().apply {
                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(appContext, soundUri)
                setOnPreparedListener { mp -> runCatching { mp.start() } }
                setOnCompletionListener { mp -> runCatching { mp.release() } }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    true
                }
                prepareAsync()
            }
            // Ensure reference is held until playback completes or errors.
            activeChimePlayer = player
        }.onFailure {
            runCatching {
                android.media.RingtoneManager.getRingtone(appContext, soundUri)?.play()
            }
        }
    }

    companion object {
        @Volatile
        private var activeDeferredChimeListener: com.example.audio.AudioInterruptionListener? = null

        @Volatile
        private var activeChimePlayer: android.media.MediaPlayer? = null
    }
}
