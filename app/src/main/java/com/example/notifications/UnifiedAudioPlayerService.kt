package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.audio.AdhanPlaybackTracker
import com.example.audio.AudioInterruptionListener
import com.example.audio.CallAndFocusAudioCoordinator
import com.example.data.repository.RecitersRepository
import com.example.domain.audio.AudioSha256
import com.example.domain.audio.UnifiedAudioItem
import com.example.domain.audio.UnifiedAudioSourceType
import com.example.domain.audio.UnifiedAudioSpeed
import com.example.domain.audio.UnifiedAudioState
import com.example.domain.audio.UnifiedRepeatMode
import com.example.domain.recitations.NetworkConnectionState
import com.example.domain.recitations.RecitationFormatters
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Single unified Foreground `mediaPlayback` service powering ALL in-app audio:
 * - Quran recitations (from Mushaf & Recitations screen, full 1..114 queue)
 * - Ruqyah audio (bundled assets & SHA-256-verified downloaded files)
 * - Adhan sound previews (built-in raw, downloaded verified files, and custom recordings)
 *
 * Features:
 * - Single `MediaPlayer` + `MediaSession` with lock-screen / notification / headset controls
 * - `AudioFocus` handling (pause on transient loss, duck to 0.25f on `CAN_DUCK`, resume on gain)
 * - Phone call handling (auto-pause on RINGING/OFFHOOK, auto-resume from exact position on IDLE)
 * - Repeat mode (`OFF`, `ONE`, `ALL`) & playback speed (`0.75x`, `1.0x`, `1.25x`, `1.5x`)
 * - Full state persistence so reopening the app returns to the exact track & position
 * - Continues playing when screen locks or app is sent to background / swiped away
 */
class UnifiedAudioPlayerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val progressHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSession? = null
    private var currentItem: UnifiedAudioItem? = null
    private var pendingSeekMs: Long = 0L
    private var lastPersistAtMs: Long = 0L
    private var isDucked: Boolean = false
    private var pausedByInterruption: Boolean = false

    private val callCoordinator by lazy { CallAndFocusAudioCoordinator(applicationContext) }

    private val repository: RecitersRepository?
        get() = (application as? NoorApplication)?.appContainer?.recitersRepository

    private val interruptionListener = object : AudioInterruptionListener {
        override fun onInterrupted(permanentLoss: Boolean) {
            if (permanentLoss && !callCoordinator.isCallActive()) {
                // Keep track & position saved so the user can resume cleanly when ready.
                pausePlayback(fromInterruption = false)
            } else {
                pausePlayback(fromInterruption = true)
            }
        }

        override fun onInterruptionEnded() {
            if (pausedByInterruption && !AdhanPlaybackTracker.isAlarmAdhanPlaying()) {
                resumePlayback()
            }
        }

        override fun onDuckChanged(ducked: Boolean) {
            applyDucking(ducked)
        }
    }

    private val progressRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && _state.value.isPlaying) {
                runCatching {
                    val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                    val dur = mp.duration.toLong().coerceAtLeast(0L)
                    _state.value = _state.value.copy(
                        positionMs = pos,
                        durationMs = if (dur > 0L) dur else _state.value.durationMs,
                    )
                    updateMediaSessionPlaybackState()
                    val now = System.currentTimeMillis()
                    if (now - lastPersistAtMs >= PERSIST_INTERVAL_MS) {
                        lastPersistAtMs = now
                        persistState(applicationContext, _state.value)
                    }
                }
                progressHandler.postDelayed(this, PROGRESS_TICK_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        PrayerAlertScheduler(applicationContext).ensureNotificationChannels()
        ensureMediaSession()
        restorePersistedStateIfEmpty(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        PrayerAlertScheduler(applicationContext).ensureNotificationChannels()
        ensureMediaSession()
        restorePersistedStateIfEmpty(applicationContext)

        when (intent?.action) {
            ACTION_STOP -> {
                stopAndClear()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAUSE -> {
                handleTogglePause()
                return START_NOT_STICKY
            }

            ACTION_SEEK -> {
                val targetMs = intent.getLongExtra(EXTRA_SEEK_POSITION_MS, 0L)
                handleSeek(targetMs)
                return START_NOT_STICKY
            }

            ACTION_NEXT -> {
                handleSkipNext()
                return START_NOT_STICKY
            }

            ACTION_PREV -> {
                handleSkipPrevious()
                return START_NOT_STICKY
            }

            ACTION_SET_REPEAT -> {
                val modeName = intent.getStringExtra(EXTRA_REPEAT_MODE)
                val mode = UnifiedRepeatMode.fromName(modeName)
                applyRepeatMode(mode)
                return START_NOT_STICKY
            }

            ACTION_CYCLE_REPEAT -> {
                applyRepeatMode(_state.value.repeatMode.next())
                return START_NOT_STICKY
            }

            ACTION_SET_SPEED -> {
                val speed = UnifiedAudioSpeed.normalize(intent.getFloatExtra(EXTRA_SPEED, 1.0f))
                applyPlaybackSpeed(speed)
                return START_NOT_STICKY
            }

            ACTION_PLAY_ITEM -> {
                val itemJson = intent.getStringExtra(EXTRA_ITEM_JSON)
                val item = runCatching { itemJson?.let { UnifiedAudioItem.fromJson(JSONObject(it)) } }.getOrNull()
                if (item == null) {
                    stopAndClear()
                    return START_NOT_STICKY
                }
                val queueRaw = intent.getStringExtra(EXTRA_QUEUE_JSON)
                val queue = UnifiedAudioItem.decodeQueue(queueRaw).ifEmpty { listOf(item) }
                val startIndex = queue.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                val initialSeek = intent.getLongExtra(EXTRA_SEEK_POSITION_MS, 0L).coerceAtLeast(0L)
                val repeatOverride = intent.getStringExtra(EXTRA_REPEAT_MODE)?.let { UnifiedRepeatMode.fromName(it) }
                if (repeatOverride != null) {
                    _state.value = _state.value.copy(repeatMode = repeatOverride)
                }
                startItem(
                    item = item,
                    queue = queue,
                    queueIndex = startIndex,
                    startPositionMs = initialSeek,
                )
                return START_NOT_STICKY
            }

            ACTION_PLAY_QURAN_SURAH -> {
                val reciterId = intent.getStringExtra(EXTRA_RECITER_ID).orEmpty()
                val surahNumber = intent.getIntExtra(EXTRA_SURAH_NUMBER, -1)
                val initialSeek = intent.getLongExtra(EXTRA_SEEK_POSITION_MS, 0L).coerceAtLeast(0L)
                if (reciterId.isBlank() || surahNumber !in 1..114) {
                    stopAndClear()
                    return START_NOT_STICKY
                }
                beginPlayQuranSurah(reciterId, surahNumber, initialSeek)
                return START_NOT_STICKY
            }

            else -> {
                if (!_state.value.isVisibleInMiniPlayer) {
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistState(applicationContext, _state.value)
        if (_state.value.isPlaying || _state.value.isLoading) {
            promoteToForeground(buildNotification(_state.value))
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        persistState(applicationContext, _state.value)
        releasePlayerAndFocus()
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureMediaSession() {
        if (mediaSession != null) return
        val session = MediaSession(applicationContext, "HodaUnifiedAudioSession").apply {
            setCallback(
                object : MediaSession.Callback() {
                    override fun onPlay() {
                        handleTogglePause(forcePlay = true)
                    }

                    override fun onPause() {
                        pausePlayback(fromInterruption = false)
                    }

                    override fun onStop() {
                        stopAndClear()
                    }

                    override fun onSkipToNext() {
                        handleSkipNext()
                    }

                    override fun onSkipToPrevious() {
                        handleSkipPrevious()
                    }

                    override fun onSeekTo(pos: Long) {
                        handleSeek(pos)
                    }
                },
            )
            isActive = true
        }
        mediaSession = session
    }

    private fun handleTogglePause(forcePlay: Boolean = false) {
        val mp = mediaPlayer
        val st = _state.value
        if (mp != null) {
            if (st.isPlaying && !forcePlay) {
                pausePlayback(fromInterruption = false)
            } else if (st.isPaused || (forcePlay && !st.isPlaying)) {
                resumePlayback()
            }
            return
        }
        // Restored item from SharedPreferences (no active MediaPlayer yet): load & seek right to saved position!
        val active = st.activeItem ?: return
        if (active.sourceType == UnifiedAudioSourceType.QURAN_RECITATION &&
            active.reciterId != null &&
            active.surahNumber != null
        ) {
            beginPlayQuranSurah(active.reciterId, active.surahNumber, st.positionMs)
        } else {
            startItem(
                item = active,
                queue = st.queue.ifEmpty { listOf(active) },
                queueIndex = st.queueIndex,
                startPositionMs = st.positionMs,
            )
        }
    }

    private fun handleSeek(targetMs: Long) {
        val safeTarget = targetMs.coerceAtLeast(0L)
        val mp = mediaPlayer
        if (mp != null) {
            runCatching {
                val maxDur = mp.duration.toLong().coerceAtLeast(0L)
                val clamped = if (maxDur > 0L) safeTarget.coerceIn(0L, maxDur) else safeTarget
                mp.seekTo(clamped.toInt())
                _state.value = _state.value.copy(positionMs = clamped)
                updateMediaSessionPlaybackState()
                persistState(applicationContext, _state.value)
            }
        } else if (_state.value.activeItem != null) {
            val maxDur = _state.value.durationMs
            val clamped = if (maxDur > 0L) safeTarget.coerceIn(0L, maxDur) else safeTarget
            _state.value = _state.value.copy(positionMs = clamped)
            updateMediaSessionPlaybackState()
            persistState(applicationContext, _state.value)
        }
    }

    private fun handleSkipNext() {
        val st = _state.value
        val active = st.activeItem ?: return
        if (active.sourceType == UnifiedAudioSourceType.QURAN_RECITATION &&
            active.reciterId != null &&
            active.surahNumber != null
        ) {
            val nextSurah = if (active.surahNumber < 114) active.surahNumber + 1 else 1
            beginPlayQuranSurah(active.reciterId, nextSurah, 0L)
            return
        }
        if (st.queue.size <= 1) {
            handleSeek(0L)
            return
        }
        val nextIndex = (st.queueIndex + 1) % st.queue.size
        startItem(st.queue[nextIndex], st.queue, nextIndex, 0L)
    }

    private fun handleSkipPrevious() {
        val st = _state.value
        val active = st.activeItem ?: return
        if (active.sourceType == UnifiedAudioSourceType.QURAN_RECITATION &&
            active.reciterId != null &&
            active.surahNumber != null
        ) {
            val prevSurah = if (active.surahNumber > 1) active.surahNumber - 1 else 114
            beginPlayQuranSurah(active.reciterId, prevSurah, 0L)
            return
        }
        if (st.queue.size <= 1) {
            handleSeek(0L)
            return
        }
        val prevIndex = if (st.queueIndex > 0) st.queueIndex - 1 else st.queue.lastIndex
        startItem(st.queue[prevIndex], st.queue, prevIndex, 0L)
    }

    private fun applyRepeatMode(mode: UnifiedRepeatMode) {
        mediaPlayer?.let { mp ->
            runCatching { mp.isLooping = (mode == UnifiedRepeatMode.ONE) }
        }
        _state.value = _state.value.copy(repeatMode = mode)
        persistState(applicationContext, _state.value)
    }

    private fun applyPlaybackSpeed(speed: Float) {
        val normalized = UnifiedAudioSpeed.normalize(speed)
        _state.value = _state.value.copy(playbackSpeed = normalized)
        val mp = mediaPlayer
        if (mp != null && _state.value.isPlaying) {
            runCatching {
                mp.playbackParams = mp.playbackParams.setSpeed(normalized)
            }
        }
        updateMediaSessionPlaybackState()
        persistState(applicationContext, _state.value)
    }

    private fun applyDucking(ducked: Boolean) {
        isDucked = ducked
        val volume = if (ducked) DUCKED_VOLUME else 1.0f
        runCatching {
            mediaPlayer?.setVolume(volume, volume)
        }
        _state.value = _state.value.copy(isDucked = ducked)
    }

    private fun beginPlayQuranSurah(
        reciterId: String,
        surahNumber: Int,
        startPositionMs: Long,
    ) {
        if (AdhanPlaybackTracker.isAlarmAdhanPlaying()) {
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                errorMessageAr = "تم تأجيل تشغيل التلاوة أثناء رفع الأذان.",
            )
            return
        }
        val repo = repository
        if (repo == null) {
            _state.value = _state.value.copy(errorMessageAr = "تعذر تشغيل التلاوة حاليًا.")
            return
        }

        // Show loading state immediately so the mini-player appears without lag.
        val surahName = RecitationFormatters.surahNameAr(surahNumber)
        val provisional = UnifiedAudioItem(
            id = "quran:$reciterId:$surahNumber",
            sourceType = UnifiedAudioSourceType.QURAN_RECITATION,
            titleAr = "سورة $surahName",
            subtitleAr = "تلاوة القرآن الكريم",
            reciterId = reciterId,
            surahNumber = surahNumber,
        )
        _state.value = _state.value.copy(
            activeItem = provisional,
            isLoading = true,
            isPlaying = false,
            isPaused = false,
            positionMs = startPositionMs,
            errorMessageAr = null,
        )
        promoteToForeground(buildNotification(_state.value))

        serviceScope.launch {
            val catalog = repo.loadCatalog()
            val reciter = catalog?.reciters?.firstOrNull { it.id == reciterId }
            if (reciter == null) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    isPlaying = false,
                    errorMessageAr = "تعذر العثور على القارئ.",
                )
                return@launch
            }
            val localFile = repo.getSurahFile(reciter, surahNumber)
            val media = reciter.resolveMedia(surahNumber)
            if (localFile == null && media == null) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    isPlaying = false,
                    errorMessageAr = "التلاوة غير متاحة حاليًا.",
                )
                return@launch
            }
            if (localFile == null && repo.checkNetworkStatus() == NetworkConnectionState.OFFLINE) {
                _state.value = _state.value.copy(
                    activeItem = provisional.copy(subtitleAr = reciter.name),
                    isLoading = false,
                    isPlaying = false,
                    isPaused = true,
                    errorMessageAr = "مفيش اتصال",
                )
                return@launch
            }

            val resolvedItem = UnifiedAudioItem(
                id = "quran:${reciter.id}:$surahNumber",
                sourceType = UnifiedAudioSourceType.QURAN_RECITATION,
                titleAr = "سورة $surahName",
                subtitleAr = reciter.name,
                dataSource = localFile?.absolutePath ?: media!!.url,
                isLocalFile = localFile != null,
                reciterId = reciter.id,
                surahNumber = surahNumber,
            )
            startItem(
                item = resolvedItem,
                queue = listOf(resolvedItem),
                queueIndex = 0,
                startPositionMs = startPositionMs,
            )
        }
    }

    private fun startItem(
        item: UnifiedAudioItem,
        queue: List<UnifiedAudioItem>,
        queueIndex: Int,
        startPositionMs: Long,
    ) {
        if (AdhanPlaybackTracker.isAlarmAdhanPlaying()) {
            _state.value = _state.value.copy(
                isPlaying = false,
                isLoading = false,
                errorMessageAr = "تم تأجيل التشغيل أثناء رفع الأذان.",
            )
            return
        }

        // Strict SHA-256 + size check for verified downloaded files (never play tampered/incomplete audio).
        if (item.isLocalFile && item.expectedSizeBytes > 0L && item.expectedSha256.isNotBlank()) {
            val file = File(item.dataSource)
            if (!AudioSha256.verify(file, item.expectedSizeBytes, item.expectedSha256)) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    isPlaying = false,
                    errorMessageAr = "الملف الصوتي غير موثّق أو غير مكتمل. يُرجى إعادة التحميل.",
                )
                return
            }
        }

        releasePlayerAndFocus()
        currentItem = item
        pendingSeekMs = startPositionMs.coerceAtLeast(0L)
        isDucked = false

        val preservedRepeat = _state.value.repeatMode
        val preservedSpeed = _state.value.playbackSpeed
        _state.value = UnifiedAudioState(
            activeItem = item,
            queue = queue,
            queueIndex = queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
            isLoading = true,
            isPlaying = false,
            isPaused = false,
            positionMs = pendingSeekMs,
            durationMs = 0L,
            repeatMode = preservedRepeat,
            playbackSpeed = preservedSpeed,
            isDucked = false,
            pausedByInterruption = false,
            errorMessageAr = null,
        )

        AdhanPlaybackTracker.setPreviewAdhanPlaying(item.sourceType == UnifiedAudioSourceType.ADHAN_PREVIEW)
        updateMediaSessionMetadata(item, 0L)
        promoteToForeground(buildNotification(_state.value))

        callCoordinator.registerListener(interruptionListener)
        callCoordinator.requestAudioFocus(
            usage = AudioAttributes.USAGE_MEDIA,
            contentType = if (item.sourceType == UnifiedAudioSourceType.ADHAN_PREVIEW) {
                AudioAttributes.CONTENT_TYPE_MUSIC
            } else {
                AudioAttributes.CONTENT_TYPE_SPEECH
            },
            gainType = AudioManager.AUDIOFOCUS_GAIN,
        ) { permanentLoss, regained ->
            if (regained) {
                applyDucking(false)
                if (pausedByInterruption && !AdhanPlaybackTracker.isAlarmAdhanPlaying()) {
                    resumePlayback()
                }
            } else if (permanentLoss && !callCoordinator.isCallActive()) {
                pausePlayback(fromInterruption = false)
            } else {
                pausePlayback(fromInterruption = true)
            }
        }

        val started = runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(
                            if (item.sourceType == UnifiedAudioSourceType.ADHAN_PREVIEW) {
                                AudioAttributes.CONTENT_TYPE_MUSIC
                            } else {
                                AudioAttributes.CONTENT_TYPE_SPEECH
                            },
                        )
                        .build(),
                )
                setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                isLooping = (_state.value.repeatMode == UnifiedRepeatMode.ONE)
                when {
                    item.isRawResource && item.rawResId != 0 -> {
                        val afd = resources.openRawResourceFd(item.rawResId)
                            ?: error("Missing raw resource")
                        afd.use { d -> setDataSource(d.fileDescriptor, d.startOffset, d.length) }
                    }
                    item.isAsset && item.assetPath.isNotBlank() -> {
                        assets.openFd(item.assetPath).use { d ->
                            setDataSource(d.fileDescriptor, d.startOffset, d.length)
                        }
                    }
                    else -> {
                        setDataSource(item.dataSource)
                    }
                }
                setOnPreparedListener { mp ->
                    if (mediaPlayer === mp) {
                        val duration = mp.duration.toLong().coerceAtLeast(0L)
                        val seekTarget = if (duration > 0L) {
                            pendingSeekMs.coerceIn(0L, duration)
                        } else {
                            0L
                        }
                        if (seekTarget > 0L) {
                            runCatching { mp.seekTo(seekTarget.toInt()) }
                        }
                        pendingSeekMs = 0L
                        val targetSpeed = _state.value.playbackSpeed
                        if (targetSpeed != 1.0f) {
                            runCatching { mp.playbackParams = mp.playbackParams.setSpeed(targetSpeed) }
                        }
                        val vol = if (isDucked) DUCKED_VOLUME else 1.0f
                        runCatching { mp.setVolume(vol, vol) }
                        mp.start()
                        _state.value = _state.value.copy(
                            isLoading = false,
                            isPlaying = true,
                            isPaused = false,
                            positionMs = seekTarget,
                            durationMs = duration,
                            errorMessageAr = null,
                        )
                        updateMediaSessionMetadata(item, duration)
                        updateMediaSessionPlaybackState()
                        updateNotification(_state.value)
                        persistState(applicationContext, _state.value)
                        progressHandler.removeCallbacks(progressRunnable)
                        progressHandler.post(progressRunnable)
                    }
                }
                setOnCompletionListener {
                    handleTrackCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    val message = if (
                        !item.isLocalFile && !item.isAsset && !item.isRawResource &&
                        repository?.checkNetworkStatus() == NetworkConnectionState.OFFLINE
                    ) {
                        "مفيش اتصال"
                    } else {
                        "تعذر تشغيل الصوت حاليًا."
                    }
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isPlaying = false,
                        isPaused = true,
                        errorMessageAr = message,
                    )
                    updateMediaSessionPlaybackState()
                    updateNotification(_state.value)
                    true
                }
            }
            mediaPlayer = player
            player.prepareAsync()
            true
        }.onFailure { err ->
            Log.e(TAG, "Failed to start UnifiedAudioPlayerService MediaPlayer", err)
        }.getOrDefault(false)

        if (!started) {
            _state.value = _state.value.copy(
                isLoading = false,
                isPlaying = false,
                isPaused = false,
                errorMessageAr = "تعذر تشغيل الصوت حاليًا.",
            )
            AdhanPlaybackTracker.setPreviewAdhanPlaying(false)
            callCoordinator.abandonAudioFocus()
            callCoordinator.unregisterListener(interruptionListener)
        }
    }

    private fun handleTrackCompleted() {
        val st = _state.value
        val active = st.activeItem ?: return
        when (st.repeatMode) {
            UnifiedRepeatMode.ONE -> {
                mediaPlayer?.let { mp ->
                    runCatching {
                        mp.seekTo(0)
                        mp.start()
                    }
                }
            }

            UnifiedRepeatMode.ALL -> {
                handleSkipNext()
            }

            UnifiedRepeatMode.OFF -> {
                val hasMoreQuran = active.sourceType == UnifiedAudioSourceType.QURAN_RECITATION &&
                    active.reciterId != null &&
                    (active.surahNumber ?: 114) < 114
                val hasMoreQueue = st.queueIndex < st.queue.lastIndex
                if (hasMoreQuran || hasMoreQueue) {
                    handleSkipNext()
                } else {
                    stopAndClear()
                }
            }
        }
    }

    private fun pausePlayback(fromInterruption: Boolean) {
        val mp = mediaPlayer ?: return
        progressHandler.removeCallbacks(progressRunnable)
        var currentPos = _state.value.positionMs
        runCatching {
            currentPos = mp.currentPosition.toLong().coerceAtLeast(0L)
            if (mp.isPlaying) {
                mp.pause()
            }
        }
        pausedByInterruption = fromInterruption
        if (_state.value.activeItem?.sourceType == UnifiedAudioSourceType.ADHAN_PREVIEW) {
            AdhanPlaybackTracker.setPreviewAdhanPlaying(false)
        }
        _state.value = _state.value.copy(
            isPlaying = false,
            isPaused = true,
            isLoading = false,
            positionMs = currentPos,
            pausedByInterruption = fromInterruption,
        )
        updateMediaSessionPlaybackState()
        updateNotification(_state.value)
        persistState(applicationContext, _state.value)
    }

    private fun resumePlayback() {
        val mp = mediaPlayer
        if (mp == null) {
            handleTogglePause(forcePlay = true)
            return
        }
        pausedByInterruption = false
        val active = _state.value.activeItem
        if (active?.sourceType == UnifiedAudioSourceType.ADHAN_PREVIEW) {
            AdhanPlaybackTracker.setPreviewAdhanPlaying(true)
        }
        callCoordinator.requestAudioFocus(
            usage = AudioAttributes.USAGE_MEDIA,
            contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
            gainType = AudioManager.AUDIOFOCUS_GAIN,
        ) { permanentLoss, regained ->
            if (regained) {
                applyDucking(false)
                if (pausedByInterruption && !AdhanPlaybackTracker.isAlarmAdhanPlaying()) {
                    resumePlayback()
                }
            } else if (permanentLoss && !callCoordinator.isCallActive()) {
                pausePlayback(fromInterruption = false)
            } else {
                pausePlayback(fromInterruption = true)
            }
        }
        runCatching {
            val targetSpeed = _state.value.playbackSpeed
            if (targetSpeed != 1.0f) {
                runCatching { mp.playbackParams = mp.playbackParams.setSpeed(targetSpeed) }
            }
            val vol = if (isDucked) DUCKED_VOLUME else 1.0f
            runCatching { mp.setVolume(vol, vol) }
            mp.start()
            _state.value = _state.value.copy(
                isPlaying = true,
                isPaused = false,
                isLoading = false,
                pausedByInterruption = false,
                errorMessageAr = null,
            )
            updateMediaSessionPlaybackState()
            promoteToForeground(buildNotification(_state.value))
            progressHandler.removeCallbacks(progressRunnable)
            progressHandler.post(progressRunnable)
        }.onFailure {
            stopAndClear()
        }
    }

    private fun updateMediaSessionMetadata(item: UnifiedAudioItem, durationMs: Long) {
        val session = mediaSession ?: return
        runCatching {
            val meta = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, item.titleAr)
                .putString(
                    MediaMetadata.METADATA_KEY_ARTIST,
                    item.subtitleAr.ifBlank { item.sourceType.labelAr },
                )
                .putString(MediaMetadata.METADATA_KEY_ALBUM, item.sourceType.labelAr)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs.coerceAtLeast(0L))
                .build()
            session.setMetadata(meta)
        }
    }

    private fun updateMediaSessionPlaybackState() {
        val session = mediaSession ?: return
        val st = _state.value
        val stateCode = when {
            st.isLoading -> PlaybackState.STATE_BUFFERING
            st.isPlaying -> PlaybackState.STATE_PLAYING
            st.isPaused -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_STOPPED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS

        runCatching {
            val ps = PlaybackState.Builder()
                .setActions(actions)
                .setState(stateCode, st.positionMs.coerceAtLeast(0L), st.playbackSpeed)
                .build()
            session.setPlaybackState(ps)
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

    private fun updateNotification(state: UnifiedAudioState) {
        if (state.activeItem == null) return
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(
                NOTIFICATION_ID,
                buildNotification(state),
            )
        }
    }

    private fun buildNotification(state: UnifiedAudioState): Notification {
        val item = state.activeItem
        val title = item?.titleAr.orEmpty().ifBlank { "المشغّل الصوتي الموحّد" }
        val subtitle = item?.subtitleAr.orEmpty().ifBlank { item?.sourceType?.labelAr.orEmpty() }

        val openPi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_UNIFIED_PLAYER, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val prevPi = serviceActionPendingIntent(ACTION_PREV, PREV_REQUEST_CODE)
        val togglePi = serviceActionPendingIntent(ACTION_TOGGLE_PAUSE, TOGGLE_REQUEST_CODE)
        val nextPi = serviceActionPendingIntent(ACTION_NEXT, NEXT_REQUEST_CODE)
        val stopPi = serviceActionPendingIntent(ACTION_STOP, STOP_REQUEST_CODE)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, PrayerAlertScheduler.CHANNEL_UNIFIED_AUDIO)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openPi)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_launcher_foreground),
                    getString(R.string.unified_player_previous),
                    prevPi,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_launcher_foreground),
                    getString(if (state.isPlaying) R.string.unified_player_pause else R.string.unified_player_play),
                    togglePi,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_launcher_foreground),
                    getString(R.string.unified_player_next),
                    nextPi,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_launcher_foreground),
                    getString(R.string.unified_player_close),
                    stopPi,
                ).build(),
            )

        mediaSession?.let { session ->
            val mediaStyle = Notification.MediaStyle()
                .setMediaSession(session.sessionToken)
                .setShowActionsInCompactView(0, 1, 2)
            builder.setStyle(mediaStyle)
        }

        return builder.build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, UnifiedAudioPlayerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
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
        currentItem = null
        callCoordinator.abandonAudioFocus()
        callCoordinator.unregisterListener(interruptionListener)
    }

    private fun stopAndClear() {
        releasePlayerAndFocus()
        AdhanPlaybackTracker.setPreviewAdhanPlaying(false)
        val preservedRepeat = _state.value.repeatMode
        val preservedSpeed = _state.value.playbackSpeed
        _state.value = UnifiedAudioState(
            repeatMode = preservedRepeat,
            playbackSpeed = preservedSpeed,
        )
        clearPersistedActiveTrack(applicationContext, preservedRepeat, preservedSpeed)
        updateMediaSessionPlaybackState()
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

    companion object {
        private const val TAG = "UnifiedAudioPlayerSvc"
        private const val PREFS_NAME = "hoda_unified_audio_state"
        private const val KEY_ACTIVE_ITEM = "active_item_json"
        private const val KEY_QUEUE = "queue_json"
        private const val KEY_QUEUE_INDEX = "queue_index"
        private const val KEY_POSITION_MS = "position_ms"
        private const val KEY_DURATION_MS = "duration_ms"
        private const val KEY_REPEAT_MODE = "repeat_mode"
        private const val KEY_SPEED = "playback_speed"

        private const val PROGRESS_TICK_MS = 500L
        private const val PERSIST_INTERVAL_MS = 2_000L
        private const val DUCKED_VOLUME = 0.25f

        const val ACTION_PLAY_ITEM = "com.example.hoda.ACTION_UNIFIED_PLAY_ITEM"
        const val ACTION_PLAY_QURAN_SURAH = "com.example.hoda.ACTION_UNIFIED_PLAY_QURAN_SURAH"
        const val ACTION_TOGGLE_PAUSE = "com.example.hoda.ACTION_UNIFIED_TOGGLE_PAUSE"
        const val ACTION_SEEK = "com.example.hoda.ACTION_UNIFIED_SEEK"
        const val ACTION_NEXT = "com.example.hoda.ACTION_UNIFIED_NEXT"
        const val ACTION_PREV = "com.example.hoda.ACTION_UNIFIED_PREV"
        const val ACTION_SET_REPEAT = "com.example.hoda.ACTION_UNIFIED_SET_REPEAT"
        const val ACTION_CYCLE_REPEAT = "com.example.hoda.ACTION_UNIFIED_CYCLE_REPEAT"
        const val ACTION_SET_SPEED = "com.example.hoda.ACTION_UNIFIED_SET_SPEED"
        const val ACTION_STOP = "com.example.hoda.ACTION_UNIFIED_STOP"

        const val EXTRA_ITEM_JSON = "extra_item_json"
        const val EXTRA_QUEUE_JSON = "extra_queue_json"
        const val EXTRA_SEEK_POSITION_MS = "extra_seek_position_ms"
        const val EXTRA_REPEAT_MODE = "extra_repeat_mode"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_RECITER_ID = "extra_reciter_id"
        const val EXTRA_SURAH_NUMBER = "extra_surah_number"
        const val EXTRA_OPEN_UNIFIED_PLAYER = "extra_open_unified_player"

        const val NOTIFICATION_ID = 7901
        private const val PREV_REQUEST_CODE = 7902
        private const val TOGGLE_REQUEST_CODE = 7903
        private const val NEXT_REQUEST_CODE = 7904
        private const val STOP_REQUEST_CODE = 7905

        private val _state = MutableStateFlow(UnifiedAudioState())
        val state: StateFlow<UnifiedAudioState> = _state.asStateFlow()

        fun playItem(
            context: Context,
            item: UnifiedAudioItem,
            queue: List<UnifiedAudioItem> = listOf(item),
            startPositionMs: Long = 0L,
            repeatMode: UnifiedRepeatMode? = null,
        ) {
            val intent = Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                action = ACTION_PLAY_ITEM
                putExtra(EXTRA_ITEM_JSON, item.toJson().toString())
                putExtra(EXTRA_QUEUE_JSON, UnifiedAudioItem.encodeQueue(queue))
                putExtra(EXTRA_SEEK_POSITION_MS, startPositionMs)
                if (repeatMode != null) {
                    putExtra(EXTRA_REPEAT_MODE, repeatMode.name)
                }
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun playQuranSurah(
            context: Context,
            reciterId: String,
            surahNumber: Int,
            startPositionMs: Long = 0L,
        ) {
            val intent = Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                action = ACTION_PLAY_QURAN_SURAH
                putExtra(EXTRA_RECITER_ID, reciterId)
                putExtra(EXTRA_SURAH_NUMBER, surahNumber)
                putExtra(EXTRA_SEEK_POSITION_MS, startPositionMs)
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun togglePause(context: Context) {
            val intent = Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }
            runCatching {
                if (_state.value.activeItem != null && !_state.value.isPlaying && !_state.value.isLoading) {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                } else {
                    context.applicationContext.startService(intent)
                }
            }
        }

        fun seekTo(context: Context, positionMs: Long) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                        action = ACTION_SEEK
                        putExtra(EXTRA_SEEK_POSITION_MS, positionMs)
                    },
                )
            }
        }

        fun playNext(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                        action = ACTION_NEXT
                    },
                )
            }
        }

        fun playPrevious(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                        action = ACTION_PREV
                    },
                )
            }
        }

        fun setRepeatMode(context: Context, mode: UnifiedRepeatMode) {
            _state.value = _state.value.copy(repeatMode = mode)
            persistState(context.applicationContext, _state.value)
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                        action = ACTION_SET_REPEAT
                        putExtra(EXTRA_REPEAT_MODE, mode.name)
                    },
                )
            }
        }

        fun cycleRepeatMode(context: Context) {
            val next = _state.value.repeatMode.next()
            setRepeatMode(context, next)
        }

        fun setPlaybackSpeed(context: Context, speed: Float) {
            val normalized = UnifiedAudioSpeed.normalize(speed)
            _state.value = _state.value.copy(playbackSpeed = normalized)
            persistState(context.applicationContext, _state.value)
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
                        action = ACTION_SET_SPEED
                        putExtra(EXTRA_SPEED, normalized)
                    },
                )
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, UnifiedAudioPlayerService::class.java).apply {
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

        fun restorePersistedStateIfEmpty(context: Context) {
            if (_state.value.activeItem != null) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val repeatMode = UnifiedRepeatMode.fromName(prefs.getString(KEY_REPEAT_MODE, null))
            val speed = UnifiedAudioSpeed.normalize(prefs.getFloat(KEY_SPEED, 1.0f))
            val itemRaw = prefs.getString(KEY_ACTIVE_ITEM, null)
            val item = runCatching { itemRaw?.let { UnifiedAudioItem.fromJson(JSONObject(it)) } }.getOrNull()
            if (item == null) {
                _state.value = _state.value.copy(repeatMode = repeatMode, playbackSpeed = speed)
                return
            }
            val queue = UnifiedAudioItem.decodeQueue(prefs.getString(KEY_QUEUE, null)).ifEmpty { listOf(item) }
            val index = prefs.getInt(KEY_QUEUE_INDEX, 0).coerceIn(0, (queue.size - 1).coerceAtLeast(0))
            val positionMs = prefs.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L)
            val durationMs = prefs.getLong(KEY_DURATION_MS, 0L).coerceAtLeast(0L)
            _state.value = UnifiedAudioState(
                activeItem = item,
                queue = queue,
                queueIndex = index,
                isPlaying = false,
                isPaused = true,
                isLoading = false,
                positionMs = positionMs,
                durationMs = durationMs,
                repeatMode = repeatMode,
                playbackSpeed = speed,
            )
        }

        internal fun persistState(context: Context, state: UnifiedAudioState) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().apply {
                putString(KEY_REPEAT_MODE, state.repeatMode.name)
                putFloat(KEY_SPEED, state.playbackSpeed)
                val item = state.activeItem
                if (item != null) {
                    putString(KEY_ACTIVE_ITEM, item.toJson().toString())
                    putString(KEY_QUEUE, UnifiedAudioItem.encodeQueue(state.queue))
                    putInt(KEY_QUEUE_INDEX, state.queueIndex)
                    putLong(KEY_POSITION_MS, state.positionMs.coerceAtLeast(0L))
                    putLong(KEY_DURATION_MS, state.durationMs.coerceAtLeast(0L))
                }
            }.apply()
        }

        private fun clearPersistedActiveTrack(
            context: Context,
            repeatMode: UnifiedRepeatMode,
            speed: Float,
        ) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .remove(KEY_ACTIVE_ITEM)
                .remove(KEY_QUEUE)
                .remove(KEY_QUEUE_INDEX)
                .remove(KEY_POSITION_MS)
                .remove(KEY_DURATION_MS)
                .putString(KEY_REPEAT_MODE, repeatMode.name)
                .putFloat(KEY_SPEED, speed)
                .apply()
        }

        internal fun setStateForTest(state: UnifiedAudioState) {
            _state.value = state
        }
    }
}
