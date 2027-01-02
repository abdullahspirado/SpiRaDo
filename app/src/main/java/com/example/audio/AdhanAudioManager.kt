package com.example.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.example.data.adhan.CustomAdhanStorage
import com.example.domain.adhan.AdhanAudioSource
import com.example.domain.adhan.AdhanSoundResolver
import com.example.domain.adhan.BuiltInMuezzin
import com.example.domain.adhan.CustomAdhanRecording
import com.example.domain.adhan.DownloadedMuezzin
import com.example.domain.audio.UnifiedAudioItem
import com.example.domain.audio.UnifiedAudioSourceType
import com.example.domain.audio.UnifiedAudioState
import com.example.notifications.UnifiedAudioPlayerService
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
 * Handles Adhan sound preview playback routed through [UnifiedAudioPlayerService]
 * (single unified player + notification + mini-player + call/focus handling),
 * and microphone recording for custom Adhan audio (`MediaRecorder` -> `.m4a`).
 */
class AdhanAudioManager(
    context: Context,
    private val customAdhanStorage: CustomAdhanStorage,
    private val downloadedAdhanDir: File? = null,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mirrorScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private var mediaRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordingStartMs: Long = 0L
    private var recordingTickerJob: Job? = null

    val previewState: StateFlow<AdhanPreviewState> = UnifiedAudioPlayerService.state
        .map(::mapPreviewState)
        .stateIn(
            scope = mirrorScope,
            started = SharingStarted.Eagerly,
            initialValue = mapPreviewState(UnifiedAudioPlayerService.state.value),
        )

    private val _recordingState = MutableStateFlow<AdhanVoiceRecordingState>(AdhanVoiceRecordingState.Idle)
    val recordingState: StateFlow<AdhanVoiceRecordingState> = _recordingState.asStateFlow()

    fun togglePreview(
        soundId: String,
        useFajrVariant: Boolean,
        customRecordings: List<CustomAdhanRecording>,
        downloadedMuezzins: List<DownloadedMuezzin> = emptyList(),
    ): String? {
        val current = previewState.value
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

        val targetItem = source.toUnifiedItem(
            useFajrVariant = useFajrVariant,
            downloadedMuezzins = downloadedMuezzins,
        )
        val queue = buildAvailableAdhanQueue(
            useFajrVariant = useFajrVariant,
            customRecordings = customRecordings,
            downloadedMuezzins = downloadedMuezzins,
            downloadedDir = resolvedDownloadedDir,
        ).ifEmpty { listOf(targetItem) }

        val finalQueue = if (queue.any { it.id == targetItem.id }) queue else listOf(targetItem) + queue
        UnifiedAudioPlayerService.playItem(
            context = appContext,
            item = targetItem,
            queue = finalQueue,
            startPositionMs = 0L,
        )
        return null
    }

    fun togglePreviewFile(
        file: File,
        previewKey: String = DRAFT_PREVIEW_KEY,
    ): String? {
        val current = previewState.value
        if (current is AdhanPreviewState.Playing && current.soundId == previewKey) {
            stopPreview()
            return null
        }
        if (!file.exists() || file.length() <= 0L) {
            return "الملف الصوتي غير متاح للمعاينة حاليًا."
        }
        val item = UnifiedAudioItem(
            id = "adhan_draft:$previewKey",
            sourceType = UnifiedAudioSourceType.ADHAN_PREVIEW,
            titleAr = "معاينة تسجيل الأذان",
            subtitleAr = "تسجيل صوتي مخصص",
            dataSource = file.absolutePath,
            isLocalFile = true,
            soundId = previewKey,
            isFajrVariant = false,
        )
        UnifiedAudioPlayerService.playItem(
            context = appContext,
            item = item,
            queue = listOf(item),
            startPositionMs = 0L,
        )
        return null
    }

    fun stopPreview() {
        val active = UnifiedAudioPlayerService.state.value.activeItem
        if (active?.sourceType == UnifiedAudioSourceType.ADHAN_PREVIEW) {
            UnifiedAudioPlayerService.stop(appContext)
        }
    }

    private fun buildAvailableAdhanQueue(
        useFajrVariant: Boolean,
        customRecordings: List<CustomAdhanRecording>,
        downloadedMuezzins: List<DownloadedMuezzin>,
        downloadedDir: File,
    ): List<UnifiedAudioItem> {
        val customDir = customAdhanStorage.getCustomAdhanDir()
        val ids = buildList {
            BuiltInMuezzin.entries.forEach { add(it.id) }
            downloadedMuezzins.forEach { add(it.id) }
            customRecordings.forEach { add(it.id) }
        }.distinct()

        return ids.mapNotNull { id ->
            AdhanSoundResolver.resolveForPreview(
                soundId = id,
                useFajrVariant = useFajrVariant,
                customRecordings = customRecordings,
                customFilesDir = customDir,
                downloadedMuezzins = downloadedMuezzins,
                downloadedAdhanDir = downloadedDir,
            )?.toUnifiedItem(
                useFajrVariant = useFajrVariant,
                downloadedMuezzins = downloadedMuezzins,
            )
        }
    }

    private fun AdhanAudioSource.toUnifiedItem(
        useFajrVariant: Boolean,
        downloadedMuezzins: List<DownloadedMuezzin>,
    ): UnifiedAudioItem {
        val variantLabel = if (useFajrVariant) "أذان الفجر" else "أذان الصلوات"
        val itemId = "adhan:$soundId:${if (useFajrVariant) "fajr" else "normal"}"
        return when (this) {
            is AdhanAudioSource.BuiltInRaw -> UnifiedAudioItem(
                id = itemId,
                sourceType = UnifiedAudioSourceType.ADHAN_PREVIEW,
                titleAr = displayNameAr,
                subtitleAr = variantLabel,
                isRawResource = true,
                rawResId = rawResId,
                soundId = soundId,
                isFajrVariant = useFajrVariant,
            )

            is AdhanAudioSource.DownloadedFile -> {
                val meta = downloadedMuezzins.firstOrNull { it.id == soundId }
                UnifiedAudioItem(
                    id = itemId,
                    sourceType = UnifiedAudioSourceType.ADHAN_PREVIEW,
                    titleAr = displayNameAr,
                    subtitleAr = variantLabel,
                    dataSource = file.absolutePath,
                    isLocalFile = true,
                    expectedSizeBytes = meta?.sizeFor(useFajrVariant) ?: 0L,
                    expectedSha256 = meta?.sha256For(useFajrVariant).orEmpty(),
                    soundId = soundId,
                    isFajrVariant = useFajrVariant,
                )
            }

            is AdhanAudioSource.CustomFile -> UnifiedAudioItem(
                id = itemId,
                sourceType = UnifiedAudioSourceType.ADHAN_PREVIEW,
                titleAr = displayNameAr,
                subtitleAr = "صوت مخصص",
                dataSource = file.absolutePath,
                isLocalFile = true,
                soundId = soundId,
                isFajrVariant = useFajrVariant,
            )
        }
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

        private fun mapPreviewState(u: UnifiedAudioState): AdhanPreviewState {
            val active = u.activeItem
            return if (
                active != null &&
                active.sourceType == UnifiedAudioSourceType.ADHAN_PREVIEW &&
                (u.isPlaying || u.isLoading)
            ) {
                AdhanPreviewState.Playing(
                    soundId = active.soundId ?: active.id,
                    isFajrVariant = active.isFajrVariant,
                )
            } else {
                AdhanPreviewState.Idle
            }
        }
    }
}
