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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.audio.AdhanPlaybackTracker
import com.example.audio.AudioInterruptionListener
import com.example.audio.CallAndFocusAudioCoordinator
import com.example.data.repository.RecitersRepository
import com.example.domain.recitations.NetworkConnectionState
import com.example.domain.recitations.RecitationFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RecitationPlaybackState(
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isLoading: Boolean = false,
    val activeReciterId: String? = null,
    val activeReciterName: String = "",
    val activeSurahNumber: Int? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isOfflineFile: Boolean = false,
    val errorMessageAr: String? = null,
) {
    val hasActiveTrack: Boolean
        get() = activeReciterId != null && activeSurahNumber != null && (isPlaying || isPaused || isLoading)
}

/**
 * Foreground `mediaPlayback` service for Quran recitations.
 * Plays downloaded local files first (100% offline), or streams over the network when online.
 * Supports play/pause, seek, next/previous surah, and automatic pause on phone calls / audio focus loss.
 */
class RecitationPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val progressHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var pausedByInterruption: Boolean = false

    private val repository: RecitersRepository
        get() = (application as NoorApplication).appContainer.recitersRepository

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

    private val progressRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && _state.value.isPlaying) {
                runCatching {
                    _state.value = _state.value.copy(
                        positionMs = mp.currentPosition.toLong().coerceAtLeast(0L),
                        durationMs = mp.duration.toLong().coerceAtLeast(0L),
                    )
                }
                progressHandler.postDelayed(this, 500L)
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
                val mp = mediaPlayer
                if (mp != null) {
                    if (_state.value.isPlaying) {
                        pausePlayback(fromInterruption = false)
                    } else if (_state.value.isPaused) {
                        resumePlayback()
                    }
                }
                return START_NOT_STICKY
            }

            ACTION_SEEK -> {
                val targetMs = intent.getLongExtra(EXTRA_SEEK_POSITION_MS, 0L)
                mediaPlayer?.let { mp ->
                    runCatching {
                        val safe = targetMs.toInt().coerceIn(0, mp.duration.coerceAtLeast(0))
                        mp.seekTo(safe)
                        _state.value = _state.value.copy(positionMs = safe.toLong())
                    }
                }
                return START_NOT_STICKY
            }

            ACTION_NEXT -> {
                val reciterId = _state.value.activeReciterId ?: return START_NOT_STICKY
                val currentSurah = _state.value.activeSurahNumber ?: return START_NOT_STICKY
                val nextSurah = if (currentSurah < 114) currentSurah + 1 else 1
                beginPlaySurah(reciterId, nextSurah)
                return START_NOT_STICKY
            }

            ACTION_PREV -> {
                val reciterId = _state.value.activeReciterId ?: return START_NOT_STICKY
                val currentSurah = _state.value.activeSurahNumber ?: return START_NOT_STICKY
                val prevSurah = if (currentSurah > 1) currentSurah - 1 else 114
                beginPlaySurah(reciterId, prevSurah)
                return START_NOT_STICKY
            }

            ACTION_PLAY -> {
                val reciterId = intent.getStringExtra(EXTRA_RECITER_ID).orEmpty()
                val surahNumber = intent.getIntExtra(EXTRA_SURAH_NUMBER, -1)
                if (reciterId.isBlank() || surahNumber !in 1..114) {
                    stopPlaybackAndSelf()
                    return START_NOT_STICKY
                }
                beginPlaySurah(reciterId, surahNumber)
                return START_NOT_STICKY
            }

            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun beginPlaySurah(reciterId: String, surahNumber: Int) {
        if (AdhanPlaybackTracker.isAdhanActive()) {
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                errorMessageAr = "تم تأجيل تشغيل التلاوة أثناء رفع الأذان.",
            )
            stopSelf()
            return
        }

        serviceScope.launch {
            val catalog = repository.loadCatalog()
            val reciter = catalog?.reciters?.firstOrNull { it.id == reciterId }
            if (reciter == null) {
                _state.value = RecitationPlaybackState(errorMessageAr = "تعذر العثور على القارئ.")
                stopPlaybackAndSelf(clearError = false)
                return@launch
            }

            val localFile = repository.getSurahFile(reciter, surahNumber)
            val media = reciter.resolveMedia(surahNumber)
            if (localFile == null && media == null) {
                _state.value = RecitationPlaybackState(errorMessageAr = "التلاوة غير متاحة حاليًا.")
                stopPlaybackAndSelf(clearError = false)
                return@launch
            }

            if (localFile == null && repository.checkNetworkStatus() == NetworkConnectionState.OFFLINE) {
                _state.value = RecitationPlaybackState(
                    activeReciterId = reciter.id,
                    activeReciterName = reciter.name,
                    activeSurahNumber = surahNumber,
                    errorMessageAr = "مفيش اتصال",
                )
                stopPlaybackAndSelf(clearError = false)
                return@launch
            }

            _state.value = RecitationPlaybackState(
                isLoading = true,
                activeReciterId = reciter.id,
                activeReciterName = reciter.name,
                activeSurahNumber = surahNumber,
                isOfflineFile = localFile != null,
                errorMessageAr = null,
            )

            promoteToForeground(
                buildNotification(
                    surahNumber = surahNumber,
                    reciterName = reciter.name,
                    isPlaying = true,
                ),
            )

            startPlayer(
                dataSourcePath = localFile?.absolutePath ?: media!!.url,
                isLocal = localFile != null,
                surahNumber = surahNumber,
                reciterName = reciter.name,
            )
        }
    }

    private fun startPlayer(
        dataSourcePath: String,
        isLocal: Boolean,
        surahNumber: Int,
        reciterName: String,
    ) {
        releasePlayerAndFocus()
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
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(dataSourcePath)
                setOnPreparedListener { mp ->
                    if (mediaPlayer === mp) {
                        mp.start()
                        _state.value = _state.value.copy(
                            isLoading = false,
                            isPlaying = true,
                            isPaused = false,
                            positionMs = 0L,
                            durationMs = mp.duration.toLong().coerceAtLeast(0L),
                            errorMessageAr = null,
                        )
                        updateNotification(surahNumber, reciterName, isPlaying = true)
                        progressHandler.removeCallbacks(progressRunnable)
                        progressHandler.post(progressRunnable)
                    }
                }
                setOnCompletionListener {
                    val reciterId = _state.value.activeReciterId
                    val activeSurah = _state.value.activeSurahNumber
                    if (reciterId != null && activeSurah != null && activeSurah < 114) {
                        beginPlaySurah(reciterId, activeSurah + 1)
                    } else {
                        stopPlaybackAndSelf()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    val message = if (!isLocal && repository.checkNetworkStatus() == NetworkConnectionState.OFFLINE) {
                        "مفيش اتصال"
                    } else {
                        "تعذر تشغيل التلاوة حاليًا."
                    }
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isPlaying = false,
                        isPaused = false,
                        errorMessageAr = message,
                    )
                    stopPlaybackAndSelf(clearError = false)
                    true
                }
            }
            mediaPlayer = player
            player.prepareAsync()
            true
        }.onFailure { err ->
            Log.e(TAG, "Failed to start MediaPlayer", err)
        }.getOrDefault(false)

        if (!started) {
            _state.value = _state.value.copy(
                isLoading = false,
                isPlaying = false,
                errorMessageAr = "تعذر تشغيل التلاوة حاليًا.",
            )
            stopPlaybackAndSelf(clearError = false)
        }
    }

    private fun pausePlayback(fromInterruption: Boolean) {
        val mp = mediaPlayer ?: return
        progressHandler.removeCallbacks(progressRunnable)
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
            }
        }
        pausedByInterruption = fromInterruption
        val st = _state.value
        _state.value = st.copy(isPlaying = false, isPaused = true, isLoading = false)
        st.activeSurahNumber?.let { updateNotification(it, st.activeReciterName, isPlaying = false) }
    }

    private fun resumePlayback() {
        val mp = mediaPlayer ?: return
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
            mp.start()
            val st = _state.value
            _state.value = st.copy(isPlaying = true, isPaused = false, isLoading = false)
            st.activeSurahNumber?.let { updateNotification(it, st.activeReciterName, isPlaying = true) }
            progressHandler.removeCallbacks(progressRunnable)
            progressHandler.post(progressRunnable)
        }.onFailure {
            stopPlaybackAndSelf()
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

    private fun updateNotification(surahNumber: Int, reciterName: String, isPlaying: Boolean) {
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(
                NOTIFICATION_ID,
                buildNotification(surahNumber, reciterName, isPlaying),
            )
        }
    }

    private fun buildNotification(
        surahNumber: Int,
        reciterName: String,
        isPlaying: Boolean,
    ): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val prevPi = PendingIntent.getService(
            this,
            PREV_REQUEST_CODE,
            Intent(this, RecitationPlaybackService::class.java).apply { action = ACTION_PREV },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val togglePi = PendingIntent.getService(
            this,
            TOGGLE_REQUEST_CODE,
            Intent(this, RecitationPlaybackService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nextPi = PendingIntent.getService(
            this,
            NEXT_REQUEST_CODE,
            Intent(this, RecitationPlaybackService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            Intent(this, RecitationPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val surahName = RecitationFormatters.surahNameAr(surahNumber)
        return NotificationCompat.Builder(this, PrayerAlertScheduler.CHANNEL_RECITATION_PLAYBACK)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("سورة $surahName")
            .setContentText(reciterName.ifBlank { "تلاوة القرآن الكريم" })
            .setContentIntent(openPi)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_launcher_foreground, "السابقة", prevPi)
            .addAction(R.drawable.ic_launcher_foreground, if (isPlaying) "إيقاف مؤقت" else "تشغيل", togglePi)
            .addAction(R.drawable.ic_launcher_foreground, "التالية", nextPi)
            .addAction(R.drawable.ic_launcher_foreground, "إغلاق", stopPi)
            .build()
    }

    private fun releasePlayerAndFocus() {
        pausedByInterruption = false
        progressHandler.removeCallbacks(progressRunnable)
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
        callCoordinator.abandonAudioFocus()
        callCoordinator.unregisterListener(interruptionListener)
    }

    private fun stopPlaybackAndSelf(clearError: Boolean = true) {
        val prevError = _state.value.errorMessageAr
        releasePlayerAndFocus()
        _state.value = RecitationPlaybackState(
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
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "RecitationPlaybackSvc"
        const val ACTION_PLAY = "com.example.hoda.ACTION_RECITATION_PLAY"
        const val ACTION_TOGGLE_PAUSE = "com.example.hoda.ACTION_RECITATION_TOGGLE_PAUSE"
        const val ACTION_SEEK = "com.example.hoda.ACTION_RECITATION_SEEK"
        const val ACTION_NEXT = "com.example.hoda.ACTION_RECITATION_NEXT"
        const val ACTION_PREV = "com.example.hoda.ACTION_RECITATION_PREV"
        const val ACTION_STOP = "com.example.hoda.ACTION_RECITATION_STOP"

        const val EXTRA_RECITER_ID = "extra_reciter_id"
        const val EXTRA_SURAH_NUMBER = "extra_surah_number"
        const val EXTRA_SEEK_POSITION_MS = "extra_seek_position_ms"

        private const val NOTIFICATION_ID = 7811
        private const val PREV_REQUEST_CODE = 7812
        private const val TOGGLE_REQUEST_CODE = 7813
        private const val NEXT_REQUEST_CODE = 7814
        private const val STOP_REQUEST_CODE = 7815

        private val _state = MutableStateFlow(RecitationPlaybackState())
        val state: StateFlow<RecitationPlaybackState> = _state.asStateFlow()

        fun playSurah(context: Context, reciterId: String, surahNumber: Int) {
            val intent = Intent(context.applicationContext, RecitationPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_RECITER_ID, reciterId)
                putExtra(EXTRA_SURAH_NUMBER, surahNumber)
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun togglePause(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RecitationPlaybackService::class.java).apply {
                        action = ACTION_TOGGLE_PAUSE
                    },
                )
            }
        }

        fun seekTo(context: Context, positionMs: Long) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RecitationPlaybackService::class.java).apply {
                        action = ACTION_SEEK
                        putExtra(EXTRA_SEEK_POSITION_MS, positionMs)
                    },
                )
            }
        }

        fun playNext(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RecitationPlaybackService::class.java).apply {
                        action = ACTION_NEXT
                    },
                )
            }
        }

        fun playPrevious(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RecitationPlaybackService::class.java).apply {
                        action = ACTION_PREV
                    },
                )
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, RecitationPlaybackService::class.java).apply {
                        action = ACTION_STOP
                    },
                )
            }
        }

        fun clearError() {
            if (_state.value.errorMessageAr != null) {
                _state.value = _state.value.copy(errorMessageAr = null)
            }
        }
    }
}
