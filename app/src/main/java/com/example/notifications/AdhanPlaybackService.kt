package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.audio.AdhanCallResumePolicy
import com.example.audio.AdhanPlaybackTracker
import com.example.audio.AudioInterruptionListener
import com.example.audio.CallAndFocusAudioCoordinator
import com.example.data.adhan.CustomAdhanStorage
import com.example.domain.adhan.AdhanAudioSource
import com.example.domain.adhan.AdhanSoundPreferences
import com.example.domain.adhan.AdhanSoundResolver
import com.example.domain.prayer.PrayerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground media-playback service that plays the user's selected offline Adhan MP3 (or custom
 * internal recording) while holding a partial wake lock so Adhan works reliably even when the screen
 * is locked or the device was in Doze mode.
 */
class AdhanPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var playbackJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var activePrayerNameAr: String = "الصلاة"
    private var activeCityNameAr: String = ""
    private var activeMuezzinNameAr: String? = null
    private var activeIsTestAdhan: Boolean = false
    private var pausedByInterruption: Boolean = false
    private var pausedPositionMs: Int = 0
    private var activeDurationMs: Int = 0
    private val callCoordinator by lazy { CallAndFocusAudioCoordinator(applicationContext) }
    private val interruptionListener = object : AudioInterruptionListener {
        override fun onInterrupted(permanentLoss: Boolean) {
            handleAudioInterrupted(permanentLoss)
        }

        override fun onInterruptionEnded() {
            handleInterruptionEnded()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ADHAN -> {
                PrayerAlertReceiver.cancelAllPrayerNotifications(applicationContext)
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }

            ACTION_LOWER_VOLUME -> {
                runCatching {
                    mediaPlayer?.setVolume(LOWERED_VOLUME_SCALE, LOWERED_VOLUME_SCALE)
                }
                return START_NOT_STICKY
            }

            ACTION_PLAY_ADHAN, null -> {
                val prayerKey = intent?.getStringExtra(EXTRA_PRAYER_KEY) ?: PrayerType.DHUHR.key
                val prayerNameAr = intent?.getStringExtra(EXTRA_PRAYER_NAME_AR) ?: "الصلاة"
                val cityNameAr = intent?.getStringExtra(EXTRA_CITY_NAME_AR).orEmpty()
                val volumeScale = (intent?.getFloatExtra(EXTRA_VOLUME_SCALE, 1.0f) ?: 1.0f)
                    .coerceIn(0.05f, 1.0f)
                val isTestAdhan = intent?.getBooleanExtra(EXTRA_IS_TEST_ADHAN, false) ?: false

                PrayerAlertScheduler(applicationContext).ensureNotificationChannels()
                acquirePlaybackWakeLock()
                AdhanPlaybackTracker.setAlarmAdhanPlaying(true)
                (applicationContext as? NoorApplication)?.appContainer?.salawatAudioPlayer?.stopReminderPlayback()

                activePrayerNameAr = prayerNameAr
                activeCityNameAr = cityNameAr
                activeMuezzinNameAr = null
                activeIsTestAdhan = isTestAdhan

                val initialNotification = buildPlaybackNotification(
                    prayerNameAr = prayerNameAr,
                    cityNameAr = cityNameAr,
                    muezzinNameAr = null,
                    isTestAdhan = isTestAdhan,
                    ongoing = true,
                )
                promoteToForeground(initialNotification)

                playbackJob?.cancel()
                playbackJob = serviceScope.launch {
                    val app = applicationContext as? NoorApplication
                    val container = app?.appContainer
                    val adhanPrefs = runCatching {
                        container?.preferencesRepository?.preferencesFlow?.first()?.adhanSoundPreferences
                    }.getOrNull() ?: AdhanSoundPreferences()
                    val customDir = container?.customAdhanStorage?.getCustomAdhanDir()
                        ?: CustomAdhanStorage(applicationContext).getCustomAdhanDir()

                    val downloadedDir = container?.audioDownloadsManager?.adhanDir
                        ?: java.io.File(applicationContext.filesDir, "audio/adhan")
                    val audioSource = AdhanSoundResolver.resolveForPrayerKey(
                        prayerKey = prayerKey,
                        preferences = adhanPrefs,
                        customFilesDir = customDir,
                        downloadedAdhanDir = downloadedDir,
                    )

                    activeMuezzinNameAr = audioSource.displayNameAr
                    promoteToForeground(
                        buildPlaybackNotification(
                            prayerNameAr = prayerNameAr,
                            cityNameAr = cityNameAr,
                            muezzinNameAr = audioSource.displayNameAr,
                            isTestAdhan = isTestAdhan,
                            ongoing = true,
                        ),
                    )

                    container?.adhanAudioManager?.stopPreview()
                    val started = startPlayback(audioSource = audioSource, volumeScale = volumeScale)
                    if (!started) {
                        stopPlaybackAndSelf()
                    }
                }
                return START_NOT_STICKY
            }

            else -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep active Adhan audio playing even when the user swipes the app away from recents.
        val isActive = playbackJob?.isActive == true || runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)
        if (isActive) {
            acquirePlaybackWakeLock()
            val ongoingNotification = buildPlaybackNotification(
                prayerNameAr = activePrayerNameAr,
                cityNameAr = activeCityNameAr,
                muezzinNameAr = activeMuezzinNameAr,
                isTestAdhan = activeIsTestAdhan,
                ongoing = true,
            )
            promoteToForeground(ongoingNotification)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        callCoordinator.unregisterListener(interruptionListener)
        AdhanPlaybackTracker.setAlarmAdhanPlaying(false)
        releasePlayerAndFocus()
        releasePlaybackWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun acquirePlaybackWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val existing = wakeLock
            if (existing != null && existing.isHeld) return
            val wl = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Hoda:AdhanPlaybackWakeLock",
            ).apply {
                setReferenceCounted(false)
                acquire(MAX_WAKE_LOCK_MS)
            }
            wakeLock = wl
        }
    }

    private fun releasePlaybackWakeLock() {
        runCatching {
            wakeLock?.let { wl ->
                if (wl.isHeld) {
                    wl.release()
                }
            }
        }
        wakeLock = null
    }

    private fun promoteToForeground(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            runCatching { stopSelf() }
        }
    }

    private fun startPlayback(
        audioSource: AdhanAudioSource,
        volumeScale: Float,
    ): Boolean {
        releasePlayerAndFocus()
        requestTransientAudioFocus()

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setVolume(volumeScale, volumeScale)
                setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                setOnCompletionListener {
                    stopPlaybackAndSelf(removeNotification = false)
                }
                setOnErrorListener { _, _, _ ->
                    stopPlaybackAndSelf()
                    true
                }
                when (audioSource) {
                    is AdhanAudioSource.BuiltInRaw -> {
                        val afd = resources.openRawResourceFd(audioSource.rawResId)
                            ?: error("Missing raw Adhan resource")
                        afd.use { descriptor ->
                            setDataSource(
                                descriptor.fileDescriptor,
                                descriptor.startOffset,
                                descriptor.length,
                            )
                        }
                    }

                    is AdhanAudioSource.DownloadedFile -> {
                        setDataSource(audioSource.file.absolutePath)
                    }

                    is AdhanAudioSource.CustomFile -> {
                        setDataSource(audioSource.file.absolutePath)
                    }
                }
                prepare()
                start()
            }
            mediaPlayer = player
            true
        }.getOrElse {
            releasePlayerAndFocus()
            false
        }
    }

    private fun requestTransientAudioFocus() {
        callCoordinator.registerListener(interruptionListener)
        callCoordinator.requestAudioFocus(
            usage = AudioAttributes.USAGE_ALARM,
            contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
            gainType = AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
        ) { permanentLoss, regained ->
            if (regained) {
                handleInterruptionEnded()
            } else {
                handleAudioInterrupted(permanentLoss)
            }
        }
    }

    private fun handleAudioInterrupted(permanentLoss: Boolean) {
        if (permanentLoss && !callCoordinator.isCallActive()) {
            stopPlaybackAndSelf()
            return
        }
        val player = mediaPlayer ?: return
        runCatching {
            if (player.isPlaying) {
                pausedPositionMs = player.currentPosition.coerceAtLeast(0)
                activeDurationMs = player.duration.coerceAtLeast(0)
                player.pause()
                pausedByInterruption = true
            }
        }
    }

    private fun handleInterruptionEnded() {
        if (!pausedByInterruption) return
        val player = mediaPlayer
        if (player == null) {
            pausedByInterruption = false
            return
        }
        if (AdhanCallResumePolicy.shouldResume(activeDurationMs, pausedPositionMs)) {
            pausedByInterruption = false
            runCatching {
                player.seekTo(pausedPositionMs)
                player.start()
            }.onFailure {
                stopPlaybackAndSelf()
            }
        } else {
            pausedByInterruption = false
            stopPlaybackAndSelf()
        }
    }

    private fun releasePlayerAndFocus() {
        pausedByInterruption = false
        pausedPositionMs = 0
        activeDurationMs = 0
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
        mediaPlayer = null
        callCoordinator.abandonAudioFocus()
    }

    private fun stopPlaybackAndSelf(removeNotification: Boolean = true) {
        callCoordinator.unregisterListener(interruptionListener)
        AdhanPlaybackTracker.setAlarmAdhanPlaying(false)
        playbackJob?.cancel()
        playbackJob = null
        releasePlayerAndFocus()
        releasePlaybackWakeLock()
        if (removeNotification) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            runCatching {
                NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID)
            }
        } else {
            val completedNotification = buildPlaybackNotification(
                prayerNameAr = activePrayerNameAr,
                cityNameAr = activeCityNameAr,
                muezzinNameAr = activeMuezzinNameAr,
                isTestAdhan = activeIsTestAdhan,
                ongoing = false,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(false)
            }
            runCatching {
                NotificationManagerCompat.from(applicationContext)
                    .notify(NOTIFICATION_ID, completedNotification)
            }
        }
        stopSelf()
    }

    private fun buildPlaybackNotification(
        prayerNameAr: String,
        cityNameAr: String,
        muezzinNameAr: String?,
        isTestAdhan: Boolean,
        ongoing: Boolean = true,
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val fullScreenIntent = AdhanAlertActivity.createIntent(
            context = this,
            prayerNameAr = prayerNameAr,
            cityNameAr = cityNameAr,
            muezzinNameAr = muezzinNameAr,
            isTestAdhan = isTestAdhan,
        )
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            FULLSCREEN_REQUEST_CODE,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = ACTION_STOP_ADHAN
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isTestAdhan) {
            "هدى | تجربة الأذان"
        } else {
            "هدى | أذان $prayerNameAr"
        }
        val contentText = buildString {
            if (isTestAdhan) {
                append("يعمل الآن الأذان التجريبي")
            } else {
                append("يُرفع الآن أذان ")
                append(prayerNameAr)
            }
            if (!muezzinNameAr.isNullOrBlank()) {
                append(" بصوت ")
                append(muezzinNameAr)
            }
            if (cityNameAr.isNotBlank()) {
                append(" — ")
                append(cityNameAr)
            }
        }

        val builder = NotificationCompat.Builder(this, PrayerAlertScheduler.CHANNEL_ADHAN_PLAYBACK)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setContentIntent(contentPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)

        if (ongoing) {
            builder.addAction(
                R.drawable.ic_launcher_foreground,
                getString(R.string.adhan_stop_alarm_button),
                stopPendingIntent,
            )
        }
        return builder.build()
    }

    companion object {
        const val ACTION_PLAY_ADHAN = "com.example.hoda.ACTION_PLAY_ADHAN"
        const val ACTION_STOP_ADHAN = "com.example.hoda.ACTION_STOP_ADHAN"
        const val ACTION_LOWER_VOLUME = "com.example.hoda.ACTION_LOWER_VOLUME"
        const val EXTRA_PRAYER_KEY = "extra_prayer_key"
        const val EXTRA_PRAYER_NAME_AR = "extra_prayer_name_ar"
        const val EXTRA_CITY_NAME_AR = "extra_city_name_ar"
        const val EXTRA_VOLUME_SCALE = "extra_volume_scale"
        const val EXTRA_IS_TEST_ADHAN = "extra_is_test_adhan"

        const val NOTIFICATION_ID = 7401
        private const val STOP_REQUEST_CODE = 7402
        private const val FULLSCREEN_REQUEST_CODE = 7403
        private const val MAX_WAKE_LOCK_MS = 6 * 60_000L
        private const val LOWERED_VOLUME_SCALE = 0.2f

        fun startAdhan(
            context: Context,
            prayerKey: String,
            prayerNameAr: String,
            cityNameAr: String,
            volumeScale: Float,
            isTestAdhan: Boolean = false,
        ) {
            val intent = Intent(context.applicationContext, AdhanPlaybackService::class.java).apply {
                action = ACTION_PLAY_ADHAN
                putExtra(EXTRA_PRAYER_KEY, prayerKey)
                putExtra(EXTRA_PRAYER_NAME_AR, prayerNameAr)
                putExtra(EXTRA_CITY_NAME_AR, cityNameAr)
                putExtra(EXTRA_VOLUME_SCALE, volumeScale)
                putExtra(EXTRA_IS_TEST_ADHAN, isTestAdhan)
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun lowerVolume(context: Context) {
            val intent = Intent(context.applicationContext, AdhanPlaybackService::class.java).apply {
                action = ACTION_LOWER_VOLUME
            }
            runCatching {
                context.applicationContext.startService(intent)
            }
        }

        fun stopAdhan(context: Context) {
            val intent = Intent(context.applicationContext, AdhanPlaybackService::class.java).apply {
                action = ACTION_STOP_ADHAN
            }
            runCatching {
                context.applicationContext.startService(intent)
            }
        }
    }
}
