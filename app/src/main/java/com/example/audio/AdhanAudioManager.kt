package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.data.adhan.CustomAdhanStorage
import com.example.domain.adhan.AdhanAudioSource
import com.example.domain.adhan.AdhanSoundResolver
import com.example.domain.adhan.CustomAdhanRecording
import com.example.domain.adhan.DownloadedMuezzin
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface AdhanPreviewState {
    data object Idle : AdhanPreviewState
    data class Playing(
        val soundId: String,
        val isFajrVariant: Boolean,
    ) : AdhanPreviewState
}

sealed interface AdhanVoiceRecordingState {
    data object Idle : AdhanVoiceRecordingState
    data class Recording(
        val elapsedSeconds: Int,
        val outputFile: File,
    ) : AdhanVoiceRecordingState

    data class ReadyToSave(
        val recordedFile: File,
        val durationMs: Long,
    ) : AdhanVoiceRecordingState
}

/**
 * Handles completely offline Adhan sound preview playback (`res/raw` and internal `custom_adhan` files)
 * and microphone recording for custom Adhan audio (`MediaRecorder` -> `.m4a`).
 */
class AdhanAudioManager(
    context: Context,
    private val customAdhanStorage: CustomAdhanStorage,
    private val downloadedAdhanDir: File? = null,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var previewPlayer: MediaPlayer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordingStartMs: Long = 0L
    private var recordingTickerJob: Job? = null
    private val callCoordinator = CallAndFocusAudioCoordinator(appContext)
    private val interruptionListener = object : AudioInterruptionListener {
        override fun onInterrupted(permanentLoss: Boolean) {
            stopPreview()
        }
    }

    private val _previewState = MutableStateFlow<AdhanPreviewState>(AdhanPreviewState.Idle)
    val previewState: StateFlow<AdhanPreviewState> = _previewState.asStateFlow()

    private val _recordingState = MutableStateFlow<AdhanVoiceRecordingState>(AdhanVoiceRecordingState.Idle)
    val recordingState: StateFlow<AdhanVoiceRecordingState> = _recordingState.asStateFlow()

    fun togglePreview(
        soundId: String,
        useFajrVariant: Boolean,
        customRecordings: List<CustomAdhanRecording>,
        downloadedMuezzins: List<DownloadedMuezzin> = emptyList(),
    ): String? {
        val current = _previewState.value
        if (current is AdhanPreviewState.Playing &&
            current.soundId == soundId &&
            current.isFajrVariant == useFajrVariant
        ) {
            stopPreview()
            return null
        }

        val resolvedDownloadedDir = downloadedAdhanDir ?: File(appContext.filesDir, "audio/adhan")
        val source = AdhanSoundResolver.resolveForPreview(
            soundId = soundId,
            useFajrVariant = useFajrVariant,
            customRecordings = customRecordings,
            customFilesDir = customAdhanStorage.getCustomAdhanDir(),
            downloadedMuezzins = downloadedMuezzins,
            downloadedAdhanDir = resolvedDownloadedDir,
        ) ?: return "تعذر العثور على الملف الصوتي للمعاينة."

        return startPreviewSource(source, useFajrVariant)
    }

    fun togglePreviewFile(
        file: File,
        previewKey: String = DRAFT_PREVIEW_KEY,
    ): String? {
        val current = _previewState.value
        if (current is AdhanPreviewState.Playing && current.soundId == previewKey) {
            stopPreview()
            return null
        }
        if (!file.exists() || file.length() <= 0L) {
            return "الملف الصوتي غير متاح للمعاينة حاليًا."
        }
        stopPreview()
        return startFilePlayer(
            file = file,
            soundId = previewKey,
            isFajrVariant = false,
        )
    }

    private fun startPreviewSource(
        source: AdhanAudioSource,
        isFajrVariant: Boolean,
    ): String? {
        stopPreview()
        return when (source) {
            is AdhanAudioSource.BuiltInRaw -> startRawPlayer(
                resId = source.rawResId,
                soundId = source.soundId,
                isFajrVariant = isFajrVariant,
            )

            is AdhanAudioSource.DownloadedFile -> startFilePlayer(
                file = source.file,
                soundId = source.soundId,
                isFajrVariant = isFajrVariant,
            )

            is AdhanAudioSource.CustomFile -> startFilePlayer(
                file = source.file,
                soundId = source.soundId,
                isFajrVariant = isFajrVariant,
            )
        }
    }

    private fun startRawPlayer(
        resId: Int,
        soundId: String,
        isFajrVariant: Boolean,
    ): String? {
        return runCatching {
            val afd = appContext.resources.openRawResourceFd(resId)
                ?: return "تعذر فتح ملف الأذان المحلي."
            callCoordinator.registerListener(interruptionListener)
            callCoordinator.requestAudioFocus(
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
            ) { _, regained ->
                if (!regained) stopPreview()
            }
            val player = MediaPlayer()
            afd.use { descriptor ->
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                player.setDataSource(
                    descriptor.fileDescriptor,
                    descriptor.startOffset,
                    descriptor.length,
                )
                player.setOnCompletionListener {
                    stopPreview()
                }
                player.setOnErrorListener { _, _, _ ->
                    stopPreview()
                    true
                }
                player.prepare()
                player.start()
            }
            previewPlayer = player
            AdhanPlaybackTracker.setPreviewAdhanPlaying(true)
            _previewState.value = AdhanPreviewState.Playing(
                soundId = soundId,
                isFajrVariant = isFajrVariant,
            )
            null
        }.getOrElse {
            stopPreview()
            "تعذر تشغيل معاينة الأذان على هذا الجهاز."
        }
    }

    private fun startFilePlayer(
        file: File,
        soundId: String,
        isFajrVariant: Boolean,
    ): String? {
        return runCatching {
            callCoordinator.registerListener(interruptionListener)
            callCoordinator.requestAudioFocus(
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
            ) { _, regained ->
                if (!regained) stopPreview()
            }
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPreview()
                }
                setOnErrorListener { _, _, _ ->
                    stopPreview()
                    true
                }
                prepare()
                start()
            }
            previewPlayer = player
            AdhanPlaybackTracker.setPreviewAdhanPlaying(true)
            _previewState.value = AdhanPreviewState.Playing(
                soundId = soundId,
                isFajrVariant = isFajrVariant,
            )
            null
        }.getOrElse {
            stopPreview()
            "تعذر تشغيل هذا الملف الصوتي. تأكد من سلامة صيغة الصوت."
        }
    }

    fun stopPreview() {
        AdhanPlaybackTracker.setPreviewAdhanPlaying(false)
        callCoordinator.abandonAudioFocus()
        callCoordinator.unregisterListener(interruptionListener)
        runCatching {
            previewPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
        previewPlayer = null
        _previewState.value = AdhanPreviewState.Idle
    }

    fun startRecording(): String? {
        stopPreview()
        discardRecordingInternal()

        val outputFile = customAdhanStorage.createRecordingOutputFile()
        return runCatching {
            val recorder = createRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(96_000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            activeRecordingFile = outputFile
            recordingStartMs = System.currentTimeMillis()
            _recordingState.value = AdhanVoiceRecordingState.Recording(
                elapsedSeconds = 0,
                outputFile = outputFile,
            )
            recordingTickerJob = scope.launch {
                while (isActive && _recordingState.value is AdhanVoiceRecordingState.Recording) {
                    delay(500L)
                    val elapsedSec = ((System.currentTimeMillis() - recordingStartMs) / 1_000L)
                        .toInt()
                        .coerceAtLeast(0)
                    val activeFile = activeRecordingFile ?: break
                    _recordingState.value = AdhanVoiceRecordingState.Recording(
                        elapsedSeconds = elapsedSec,
                        outputFile = activeFile,
                    )
                    if (elapsedSec >= MAX_RECORDING_SECONDS) {
                        stopRecording()
                        break
                    }
                }
            }
            null
        }.getOrElse {
            runCatching { outputFile.delete() }
            releaseRecorder()
            activeRecordingFile = null
            _recordingState.value = AdhanVoiceRecordingState.Idle
            "تعذر بدء التسجيل بالميكروفون. تأكد من منح الإذن وعدم استخدام الميكروفون في تطبيق آخر."
        }
    }

    fun stopRecording(): String? {
        val recorder = mediaRecorder ?: return "لا يوجد تسجيل نشط حاليًا."
        val outputFile = activeRecordingFile
        val elapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
        recordingTickerJob?.cancel()
        recordingTickerJob = null

        val stopSucceeded = runCatching {
            recorder.stop()
            true
        }.getOrDefault(false)

        releaseRecorder()
        activeRecordingFile = null

        if (!stopSucceeded || outputFile == null || !outputFile.exists() || outputFile.length() <= 0L) {
            runCatching { outputFile?.delete() }
            _recordingState.value = AdhanVoiceRecordingState.Idle
            return "لم يتم التقاط صوت كافٍ. حاول التسجيل مرة أخرى."
        }

        if (elapsedMs < MIN_RECORDING_DURATION_MS) {
            runCatching { outputFile.delete() }
            _recordingState.value = AdhanVoiceRecordingState.Idle
            return "التسجيل قصير جدًا، يُرجى تسجيل ثانية واحدة على الأقل."
        }

        _recordingState.value = AdhanVoiceRecordingState.ReadyToSave(
            recordedFile = outputFile,
            durationMs = elapsedMs,
        )
        return null
    }

    fun discardRecording() {
        stopPreview()
        discardRecordingInternal()
    }

    fun consumeReadyRecording(): AdhanVoiceRecordingState.ReadyToSave? {
        val ready = _recordingState.value as? AdhanVoiceRecordingState.ReadyToSave ?: return null
        _recordingState.value = AdhanVoiceRecordingState.Idle
        return ready
    }

    private fun discardRecordingInternal() {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
        val currentState = _recordingState.value
        runCatching { mediaRecorder?.stop() }
        releaseRecorder()
        runCatching { activeRecordingFile?.delete() }
        if (currentState is AdhanVoiceRecordingState.ReadyToSave) {
            runCatching { currentState.recordedFile.delete() }
        }
        activeRecordingFile = null
        _recordingState.value = AdhanVoiceRecordingState.Idle
    }

    @Suppress("DEPRECATION")
    private fun createRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            MediaRecorder()
        }
    }

    private fun releaseRecorder() {
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
    }

    companion object {
        const val DRAFT_PREVIEW_KEY = "__draft_recording_preview__"
        private const val MIN_RECORDING_DURATION_MS = 900L
        private const val MAX_RECORDING_SECONDS = 300
    }
}
