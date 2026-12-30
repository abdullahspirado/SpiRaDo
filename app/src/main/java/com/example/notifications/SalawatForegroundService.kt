package com.example.notifications

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.audio.AdhanPlaybackTracker
import com.example.audio.SalawatAudioPlayer
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.salawat.SalawatReminderPreferences
import com.example.domain.salawat.SalawatScheduleCalculator
import com.example.domain.salawat.SalawatSoundOption
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground MediaPlayback service for "ذكر الصلاة على النبي":
 * 1. Continuous ongoing-notification loop when selected interval is < 60 seconds.
 * 2. Transient playback wrapper when AlarmManager fires in >= 60 seconds mode while app is closed.
 * Guarantees Adhan playback never overlaps with Salawat.
 */
class SalawatForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loopJob: Job? = null
    private var singlePlayJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var fallbackAudioPlayer: SalawatAudioPlayer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        SalawatReminderScheduler(applicationContext).ensureNotificationChannel()

        when (intent?.action) {
            ACTION_STOP_DISABLE -> {
                val app = applicationContext as? NoorApplication
                serviceScope.launch {
                    runCatching {
                        app?.appContainer?.preferencesRepository?.setSalawatEnabled(false)
                    }
                    stopAndCleanUp()
                }
                return START_NOT_STICKY
            }

            ACTION_STOP_LOOP_ONLY -> {
                if (loopJob != null || singlePlayJob == null) {
                    stopAndCleanUp()
                }
                return START_NOT_STICKY
            }

            ACTION_PLAY_SINGLE_ALARM -> {
                val soundId = intent.getStringExtra(EXTRA_SOUND_ID)
                    ?: SalawatReminderPreferences.DEFAULT_SOUND_ID
                val option = SalawatSoundOption.fromId(soundId)
                promoteToForeground(
                    buildServiceNotification(
                        titleAr = "ذكر الصلاة على النبي",
                        bodyAr = option.displayNameAr,
                        includeStopAction = false,
                    ),
                )
                isRunning.set(true)
                loopJob?.cancel()
                loopJob = null
                singlePlayJob?.cancel()
                singlePlayJob = serviceScope.launch {
                    if (!AdhanPlaybackTracker.isAdhanActive()) {
                        audioPlayer().playPromptOnce(option.id)
                    }
                    stopAndCleanUp()
                }
                return START_NOT_STICKY
            }

            ACTION_START_LOOP, null -> {
                val initialSound = SalawatSoundOption.DEFAULT
                promoteToForeground(
                    buildServiceNotification(
                        titleAr = "ذكر الصلاة على النبي",
                        bodyAr = "${initialSound.displayNameAr} • خدمة مستمرة",
                        includeStopAction = true,
                    ),
                )
                isRunning.set(true)
                singlePlayJob?.cancel()
                singlePlayJob = null
                startForegroundIntervalLoop()
                return START_STICKY
            }

            else -> {
                stopAndCleanUp()
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        isRunning.set(false)
        loopJob?.cancel()
        singlePlayJob?.cancel()
        audioPlayerOrNull()?.stopReminderPlayback()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundIntervalLoop() {
        if (loopJob?.isActive == true) return
        acquirePartialWakeLock()

        loopJob = serviceScope.launch {
            val app = applicationContext as? NoorApplication
            val container = app?.appContainer

            var lastSignature = ""
            while (isActive) {
                val prefs: UserPreferences? = runCatching {
                    container?.preferencesRepository?.preferencesFlow?.first()
                }.getOrNull()

                if (prefs == null ||
                    !prefs.salawatPreferences.enabled ||
                    !prefs.salawatPreferences.usesForegroundService
                ) {
                    stopAndCleanUp()
                    break
                }

                val salawat = prefs.salawatPreferences
                val today = CalendarDate.todayIn(prefs.timeZoneId)
                val tomorrow = today.plusDays(1)
                val todayPrayer = runCatching {
                    container?.prayerRepository?.getPrayerTimeForDate(
                        dateIso = today.toIsoString(),
                        cityId = prefs.cityId,
                        calculationMethod = prefs.calculationMethod,
                        asrMadhab = prefs.asrMadhab,
                    )
                }.getOrNull()
                val tomorrowPrayer = runCatching {
                    container?.prayerRepository?.getPrayerTimeForDate(
                        dateIso = tomorrow.toIsoString(),
                        cityId = prefs.cityId,
                        calculationMethod = prefs.calculationMethod,
                        asrMadhab = prefs.asrMadhab,
                    )
                }.getOrNull()

                val now = System.currentTimeMillis()
                val window = SalawatScheduleCalculator.evaluateWindow(
                    nowEpochMs = now,
                    salawatPrefs = salawat,
                    timeZoneId = prefs.timeZoneId,
                    todayPrayerTime = todayPrayer,
                    tomorrowPrayerTime = tomorrowPrayer,
                    userPreferencesForFallback = prefs,
                )

                if (!window.isActiveNow) {
                    container?.salawatReminderScheduler?.syncSchedule(
                        preferences = prefs,
                        todayPrayerTime = todayPrayer,
                        tomorrowPrayerTime = tomorrowPrayer,
                        nowEpochMs = now,
                    )
                    stopAndCleanUp()
                    break
                }

                val intervalLabel = SalawatReminderPreferences.formatIntervalAr(salawat.safeIntervalSeconds)
                val signature = "${salawat.soundId}|$intervalLabel|${salawat.startMinuteOfDay}|${window.effectiveEndMinuteOfDay}|${salawat.endAtFajr}"
                if (signature != lastSignature) {
                    lastSignature = signature
                    val soundLabel = salawat.selectedSound.displayNameAr
                    val startLabel = SalawatReminderPreferences.formatMinuteOfDayAr(salawat.safeStartMinute)
                    val endLabel = SalawatReminderPreferences.formatMinuteOfDayAr(window.effectiveEndMinuteOfDay)
                    val body = "$soundLabel • كل $intervalLabel (من $startLabel إلى $endLabel)"
                    val notification = buildServiceNotification(
                        titleAr = "ذكر الصلاة على النبي",
                        bodyAr = body,
                        includeStopAction = true,
                    )
                    runCatching {
                        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
                    }
                }

                if (!AdhanPlaybackTracker.isAdhanActive()) {
                    audioPlayer().playPromptOnce(salawat.soundId)
                }

                delay(salawat.safeIntervalSeconds * 1_000L)
            }
        }
    }

    private fun promoteToForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        }.onFailure {
            stopAndCleanUp()
        }
    }

    private fun stopAndCleanUp() {
        isRunning.set(false)
        loopJob?.cancel()
        loopJob = null
        singlePlayJob?.cancel()
        singlePlayJob = null
        audioPlayerOrNull()?.stopReminderPlayback()
        releaseWakeLock()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    private fun audioPlayer(): SalawatAudioPlayer {
        val container = (applicationContext as? NoorApplication)?.appContainer
        if (container != null) return container.salawatAudioPlayer
        return fallbackAudioPlayer ?: SalawatAudioPlayer(applicationContext).also {
            fallbackAudioPlayer = it
        }
    }

    private fun audioPlayerOrNull(): SalawatAudioPlayer? {
        return (applicationContext as? NoorApplication)?.appContainer?.salawatAudioPlayer
            ?: fallbackAudioPlayer
    }

    private fun acquirePartialWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Hoda:SalawatForegroundLock",
            )
            lock.setReferenceCounted(false)
            lock.acquire(8L * 60L * 60L * 1000L)
            wakeLock = lock
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun buildServiceNotification(
        titleAr: String,
        bodyAr: String,
        includeStopAction: Boolean,
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_SALAWAT_SETTINGS, true)
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            OPEN_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, SalawatReminderScheduler.CHANNEL_SALAWAT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(titleAr)
            .setContentText(bodyAr)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyAr))
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

        if (includeStopAction) {
            val stopIntent = Intent(this, SalawatForegroundService::class.java).apply {
                action = ACTION_STOP_DISABLE
            }
            val stopPendingIntent = PendingIntent.getService(
                this,
                STOP_REQUEST_CODE,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                R.drawable.ic_launcher_foreground,
                getString(R.string.salawat_service_stop_action),
                stopPendingIntent,
            )
        }

        return builder.build()
    }

    companion object {
        const val ACTION_START_LOOP = "com.example.hoda.SALAWAT_START_LOOP"
        const val ACTION_PLAY_SINGLE_ALARM = "com.example.hoda.SALAWAT_PLAY_SINGLE"
        const val ACTION_STOP_DISABLE = "com.example.hoda.SALAWAT_STOP_DISABLE"
        const val ACTION_STOP_LOOP_ONLY = "com.example.hoda.SALAWAT_STOP_LOOP_ONLY"
        const val EXTRA_SOUND_ID = "extra_salawat_sound_id"
        const val EXTRA_OPEN_SALAWAT_SETTINGS = "extra_open_salawat_settings"

        private const val NOTIFICATION_ID = 7801
        private const val OPEN_REQUEST_CODE = 7802
        private const val STOP_REQUEST_CODE = 7803

        private val isRunning = AtomicBoolean(false)

        fun isServiceRunning(): Boolean = isRunning.get()

        fun startLoopMode(context: Context) {
            val intent = Intent(context.applicationContext, SalawatForegroundService::class.java).apply {
                action = ACTION_START_LOOP
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun playSinglePrompt(context: Context, soundId: String) {
            val intent = Intent(context.applicationContext, SalawatForegroundService::class.java).apply {
                action = ACTION_PLAY_SINGLE_ALARM
                putExtra(EXTRA_SOUND_ID, soundId)
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun stopLoopOnly(context: Context) {
            if (!isRunning.get()) return
            val intent = Intent(context.applicationContext, SalawatForegroundService::class.java).apply {
                action = ACTION_STOP_LOOP_ONLY
            }
            runCatching { context.applicationContext.startService(intent) }
        }

        fun stopService(context: Context) {
            val intent = Intent(context.applicationContext, SalawatForegroundService::class.java)
            runCatching { context.applicationContext.stopService(intent) }
        }
    }
}
