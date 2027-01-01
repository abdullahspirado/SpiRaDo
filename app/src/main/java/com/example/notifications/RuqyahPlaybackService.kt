package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.AdhanPlaybackTracker
import com.example.audio.AudioInterruptionListener
import com.example.audio.CallAndFocusAudioCoordinator
import com.example.domain.audio.AudioSha256
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RuqyahPlaybackStatus(
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isLoading: Boolean = false,
    val activeTrackId: String? = null,
    val activeReciterId: String? = null,
    val activeTitleAr: String = "",
    val activeReciterNameAr: String = "",
    val repeatEnabled: Boolean = false,
    val errorMessageAr: String? = null,
)

/**
 * Foreground `mediaPlayback` service for offline Ruqyah audio stored in `assets/ruqyah/`.
 * Automatically stops/pauses when a phone call begins or audio focus is lost.
 */
class RuqyahPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var currentAssetPath: String? = null
    private var pausedByInterruption: Boolean = false
    private val callCoordinator by lazy { CallAndFocusAudioCoordinator(applicationContext) }
    private val interruptionListener = object : AudioInterruptionListener {
        override fun onInterrupted(permanentLoss: Boolean) {
            if (permanentLoss) {
                stopPlaybackAndSelf()
            } else {
                pausePlayback(fromInterruption = true)
            }
        }

        override fun onInterruptionEnded() {
            if (pausedByInterruption) {
                resumePlayback()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        PrayerAlertScheduler(applicationContext).ensureNotificationChannels()
        when (intent?.action) {
            ACTION_STOP -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAUSE -> {
                val player = mediaPlayer
                if (player != null) {
                    if (_status.value.isPlaying) {
                        pausePlayback(fromInterruption = false)
                    } else if (_status.value.isPaused) {
                        resumePlayback()
                    }
                }
                return START_NOT_STICKY
            }

            ACTION_SET_REPEAT -> {
                val repeat = intent.getBooleanExtra(EXTRA_REPEAT, false)
                mediaPlayer?.isLooping = repeat
                _status.value = _status.value.copy(repeatEnabled = repeat)
                return START_NOT_STICKY
            }

            ACTION_PLAY -> {
                val trackId = intent.getStringExtra(EXTRA_TRACK_ID).orEmpty()
                val reciterId = intent.getStringExtra(EXTRA_RECITER_ID).orEmpty()
                val titleAr = intent.getStringExtra(EXTRA_TITLE_AR).orEmpty().ifBlank { "الرقية الشرعية" }
                val reciterNameAr = intent.getStringExtra(EXTRA_RECITER_NAME_AR).orEmpty()
                val assetPath = intent.getStringExtra(EXTRA_ASSET_PATH).orEmpty()
                val localFilePath = intent.getStringExtra(EXTRA_LOCAL_FILE_PATH).orEmpty()
                val expectedSize = intent.getLongExtra(EXTRA_EXPECTED_SIZE, 0L)
                val expectedSha = intent.getStringExtra(EXTRA_EXPECTED_SHA256).orEmpty()
                val repeat = intent.getBooleanExtra(EXTRA_REPEAT, false)

                if (assetPath.isBlank() && localFilePath.isBlank()) {
                    _status.value = RuqyahPlaybackStatus(
                        errorMessageAr = "تعذر العثور على الملف الصوتي للرقية.",
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                if (AdhanPlaybackTracker.isAdhanActive()) {
                    _status.value = _status.value.copy(
                        isPlaying = false,
                        errorMessageAr = "تم تأجيل تشغيل الرقية أثناء رفع الأذان.",
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                _status.value = RuqyahPlaybackStatus(
                    isLoading = true,
                    activeTrackId = trackId,
                    activeReciterId = reciterId,
                    activeTitleAr = titleAr,
                    activeReciterNameAr = reciterNameAr,
                    repeatEnabled = repeat,
                )
                promoteToForeground(buildNotification(titleAr, reciterNameAr, isPlaying = true))
                if (localFilePath.isNotBlank()) {
                    startVerifiedFilePlayback(
                        localFilePath = localFilePath,
                        expectedSize = expectedSize,
                        expectedSha256 = expectedSha,
                        repeat = repeat,
                    )
                } else {
                    startAssetPlayback(assetPath = assetPath, repeat = repeat)
                }
                return START_NOT_STICKY
            }

            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startAssetPlayback(assetPath: String, repeat: Boolean) {
        releasePlayerAndFocus()
        currentAssetPath = assetPath
        callCoordinator.registerListener(interruptionListener)
        callCoordinator.requestAudioFocus(
            usage = AudioAttributes.USAGE_MEDIA,
            contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
            gainType = AudioManager.AUDIOFOCUS_GAIN,
        ) { permanentLoss, regained ->
            if (regained && pausedByInterruption) {
                resumePlayback()
            } else if (!regained) {
                if (permanentLoss) stopPlaybackAndSelf() else pausePlayback(fromInterruption = true)
            }
        }

        val started = runCatching {
            val player = MediaPlayer()
            assets.openFd(assetPath).use { afd ->
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                player.isLooping = repeat
                player.setOnPreparedListener { mp ->
                    if (mediaPlayer === mp) {
                        mp.start()
                        _status.value = _status.value.copy(
                            isLoading = false,
                            isPlaying = true,
                            isPaused = false,
                            errorMessageAr = null,
                        )
                        updateNotification(isPlaying = true)
                    }
                }
                player.setOnCompletionListener {
                    if (!_status.value.repeatEnabled) {
                        stopPlaybackAndSelf()
                    }
                }
                player.setOnErrorListener { _, _, _ ->
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isPlaying = false,
                        isPaused = false,
                        errorMessageAr = "تعذر تشغيل مقطع الرقية حاليًا.",
                    )
                    stopPlaybackAndSelf(clearError = false)
                    true
                }
                mediaPlayer = player
                player.prepareAsync()
            }
            true
        }.getOrDefault(false)

        if (!started) {
            _status.value = RuqyahPlaybackStatus(
                errorMessageAr = "ملف الرقية الصوتي غير متاح حاليًا.",
            )
            stopPlaybackAndSelf(clearError = false)
        }
    }

    private fun startVerifiedFilePlayback(
        localFilePath: String,
        expectedSize: Long,
        expectedSha256: String,
        repeat: Boolean,
    ) {
        releasePlayerAndFocus()
        val file = File(localFilePath)
        // Strict guard: never play an unverified or tampered file.
        if (!AudioSha256.verify(file, expectedSize, expectedSha256)) {
            _status.value = RuqyahPlaybackStatus(
                errorMessageAr = "ملف الرقية غير موثّق أو غير مكتمل. يُرجى إعادة التحميل.",
            )
            stopPlaybackAndSelf(clearError = false)
            return
        }

        callCoordinator.registerListener(interruptionListener)
        callCoordinator.requestAudioFocus(
            usage = AudioAttributes.USAGE_MEDIA,
            contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
            gainType = AudioManager.AUDIOFOCUS_GAIN,
        ) { permanentLoss, regained ->
            if (regained && pausedByInterruption) {
                resumePlayback()
            } else if (!regained) {
                if (permanentLoss) stopPlaybackAndSelf() else pausePlayback(fromInterruption = true)
            }
        }

        val started = runCatching {
            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            player.setDataSource(file.absolutePath)
            player.isLooping = repeat
            player.setOnPreparedListener { mp ->
                if (mediaPlayer === mp) {
                    mp.start()
                    _status.value = _status.value.copy(
                        isLoading = false,
                        isPlaying = true,
                        isPaused = false,
                        errorMessageAr = null,
                    )
                    updateNotification(isPlaying = true)
                }
            }
            player.setOnCompletionListener {
                if (!_status.value.repeatEnabled) {
                    stopPlaybackAndSelf()
                }
            }
            player.setOnErrorListener { _, _, _ ->
                _status.value = _status.value.copy(
                    isLoading = false,
                    isPlaying = false,
                    isPaused = false,
                    errorMessageAr = "تعذر تشغيل مقطع الرقية حاليًا.",
                )
                stopPlaybackAndSelf(clearError = false)
                true
            }
            mediaPlayer = player
            player.prepareAsync()
            true
        }.getOrDefault(false)

        if (!started) {
            _status.value = RuqyahPlaybackStatus(
                errorMessageAr = "ملف الرقية الصوتي غير متاح حاليًا.",
            )
            stopPlaybackAndSelf(clearError = false)
        }
    }

    private fun pausePlayback(fromInterruption: Boolean) {
        val player = mediaPlayer ?: return
        runCatching {
            if (player.isPlaying) {
                player.pause()
            }
        }
        pausedByInterruption = fromInterruption
        _status.value = _status.value.copy(isPlaying = false, isPaused = true, isLoading = false)
        updateNotification(isPlaying = false)
    }

    private fun resumePlayback() {
        val player = mediaPlayer ?: return
        pausedByInterruption = false
        callCoordinator.requestAudioFocus(
            usage = AudioAttributes.USAGE_MEDIA,
            contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
            gainType = AudioManager.AUDIOFOCUS_GAIN,
        ) { permanentLoss, regained ->
            if (regained && pausedByInterruption) {
                resumePlayback()
            } else if (!regained) {
                if (permanentLoss) stopPlaybackAndSelf() else pausePlayback(fromInterruption = true)
            }
        }
        runCatching {
            player.start()
            _status.value = _status.value.copy(isPlaying = true, isPaused = false, isLoading = false)
            updateNotification(isPlaying = true)
        }.onFailure {
            stopPlaybackAndSelf()
        }
    }

    private fun updateNotification(isPlaying: Boolean) {
        val st = _status.value
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(
                NOTIFICATION_ID,
                buildNotification(st.activeTitleAr.ifBlank { "الرقية الشرعية" }, st.activeReciterNameAr, isPlaying),
            )
        }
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

    private fun buildNotification(titleAr: String, reciterNameAr: String, isPlaying: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val togglePi = PendingIntent.getService(
            this,
            TOGGLE_REQUEST_CODE,
            Intent(this, RuqyahPlaybackService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            Intent(this, RuqyahPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val subtitle = if (reciterNameAr.isNotBlank()) "بصوت $reciterNameAr" else "تشغيل في الخلفية"
        return NotificationCompat.Builder(this, PrayerAlertScheduler.CHANNEL_RUQYAH_PLAYBACK)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(titleAr)
            .setContentText(subtitle)
            .setContentIntent(contentPi)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                R.drawable.ic_launcher_foreground,
                if (isPlaying) "إيقاف مؤقت" else "استئناف",
                togglePi,
            )
            .addAction(
                R.drawable.ic_launcher_foreground,
                "إغلاق",
                stopPi,
            )
            .build()
    }

    private fun releasePlayerAndFocus() {
        pausedByInterruption = false
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
        mediaPlayer = null
        currentAssetPath = null
        callCoordinator.abandonAudioFocus()
        callCoordinator.unregisterListener(interruptionListener)
    }

    private fun stopPlaybackAndSelf(clearError: Boolean = true) {
        releasePlayerAndFocus()
        val prevError = _status.value.errorMessageAr
        _status.value = RuqyahPlaybackStatus(
            errorMessageAr = if (clearError) null else prevError,
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        runCatching { NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID) }
        stopSelf()
    }

    override fun onDestroy() {
        releasePlayerAndFocus()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY = "com.example.hoda.ACTION_RUQYAH_PLAY"
        const val ACTION_TOGGLE_PAUSE = "com.example.hoda.ACTION_RUQYAH_TOGGLE_PAUSE"
        const val ACTION_STOP = "com.example.hoda.ACTION_RUQYAH_STOP"
        const val ACTION_SET_REPEAT = "com.example.hoda.ACTION_RUQYAH_SET_REPEAT"

        const val EXTRA_TRACK_ID = "extra_track_id"
        const val EXTRA_RECITER_ID = "extra_reciter_id"
        const val EXTRA_TITLE_AR = "extra_title_ar"
        const val EXTRA_RECITER_NAME_AR = "extra_reciter_name_ar"
        const val EXTRA_ASSET_PATH = "extra_asset_path"
        const val EXTRA_LOCAL_FILE_PATH = "extra_local_file_path"
        const val EXTRA_EXPECTED_SIZE = "extra_expected_size"
        const val EXTRA_EXPECTED_SHA256 = "extra_expected_sha256"
        const val EXTRA_REPEAT = "extra_repeat"

        const val NOTIFICATION_ID = 7701
        private const val TOGGLE_REQUEST_CODE = 7702
        private const val STOP_REQUEST_CODE = 7703

        private val _status = MutableStateFlow(RuqyahPlaybackStatus())
        val status: StateFlow<RuqyahPlaybackStatus> = _status.asStateFlow()

        fun playTrack(
            context: Context,
            trackId: String,
            reciterId: String,
            titleAr: String,
            reciterNameAr: String,
            assetPath: String,
            repeatEnabled: Boolean,
            localFilePath: String? = null,
            expectedSizeBytes: Long = 0L,
            expectedSha256: String = "",
        ) {
            val intent = Intent(context.applicationContext, RuqyahPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_TRACK_ID, trackId)
                putExtra(EXTRA_RECITER_ID, reciterId)
                putExtra(EXTRA_TITLE_AR, titleAr)
                putExtra(EXTRA_RECITER_NAME_AR, reciterNameAr)
                putExtra(EXTRA_ASSET_PATH, assetPath)
                putExtra(EXTRA_LOCAL_FILE_PATH, localFilePath.orEmpty())
                putExtra(EXTRA_EXPECTED_SIZE, expectedSizeBytes)
                putExtra(EXTRA_EXPECTED_SHA256, expectedSha256)
                putExtra(EXTRA_REPEAT, repeatEnabled)
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun togglePause(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RuqyahPlaybackService::class.java).apply {
                        action = ACTION_TOGGLE_PAUSE
                    },
                )
            }
        }

        fun setRepeat(context: Context, repeatEnabled: Boolean) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RuqyahPlaybackService::class.java).apply {
                        action = ACTION_SET_REPEAT
                        putExtra(EXTRA_REPEAT, repeatEnabled)
                    },
                )
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RuqyahPlaybackService::class.java).apply {
                        action = ACTION_STOP
                    },
                )
            }
        }
    }
}
