package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import com.example.domain.salawat.SalawatSoundOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed interface SalawatPreviewState {
    data object Idle : SalawatPreviewState
    data class Playing(val soundId: String) : SalawatPreviewState
}

/**
 * Handles completely offline audio playback for "ذكر الصلاة على النبي" (`salli_1..3` in `res/raw`),
 * both for settings preview buttons and for scheduled/foreground reminder playback.
 * Never overlaps with active Adhan playback.
 */
class SalawatAudioPlayer(
    context: Context,
) {
    private val appContext = context.applicationContext

    private var previewPlayer: MediaPlayer? = null
    private var reminderPlayer: MediaPlayer? = null
    private var reminderFocusRequest: AudioFocusRequest? = null
    private val callCoordinator = CallAndFocusAudioCoordinator(appContext)
    private val interruptionListener = object : AudioInterruptionListener {
        override fun onInterrupted(permanentLoss: Boolean) {
            stopPreview()
            stopReminderPlayback()
        }
    }

    private val _previewState = MutableStateFlow<SalawatPreviewState>(SalawatPreviewState.Idle)
    val previewState: StateFlow<SalawatPreviewState> = _previewState.asStateFlow()

    fun togglePreview(soundId: String): String? {
        val option = SalawatSoundOption.fromId(soundId)
        val current = _previewState.value
        if (current is SalawatPreviewState.Playing && current.soundId == option.id) {
            stopPreview()
            return null
        }

        stopPreview()
        return runCatching {
            val afd = appContext.resources.openRawResourceFd(option.rawResId)
                ?: return "تعذر فتح ملف الصوت المحلي."
            callCoordinator.registerListener(interruptionListener)
            callCoordinator.requestAudioFocus(
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
            ) { _, regained ->
                if (!regained) stopPreview()
            }
            val player = MediaPlayer()
            afd.use { descriptor ->
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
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
            _previewState.value = SalawatPreviewState.Playing(option.id)
            null
        }.getOrElse {
            stopPreview()
            "تعذر تشغيل معاينة الذكر على هذا الجهاز."
        }
    }

    fun stopPreview() {
        if (reminderPlayer == null) {
            callCoordinator.unregisterListener(interruptionListener)
        }
        callCoordinator.abandonAudioFocus()
        runCatching {
            previewPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
        previewPlayer = null
        _previewState.value = SalawatPreviewState.Idle
    }

    /**
     * Plays the selected Salawat sound once and suspends until playback finishes, is cancelled,
     * or an Adhan starts playing. Returns `true` if playback completed without error/Adhan skip.
     */
    suspend fun playPromptOnce(soundId: String): Boolean {
        if (AdhanPlaybackTracker.isAdhanActive()) return false

        val option = SalawatSoundOption.fromId(soundId)
        stopReminderPlayback()

        return suspendCancellableCoroutine { continuation ->
            fun finish(success: Boolean) {
                stopReminderPlayback()
                if (continuation.isActive) {
                    continuation.resume(success)
                }
            }

            continuation.invokeOnCancellation {
                stopReminderPlayback()
            }

            val setupSuccess = runCatching {
                requestTransientFocus {
                    finish(false)
                }
                val afd = appContext.resources.openRawResourceFd(option.rawResId)
                    ?: throw IllegalStateException("Missing raw Salawat resource")
                val player = MediaPlayer()
                afd.use { descriptor ->
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    player.setDataSource(
                        descriptor.fileDescriptor,
                        descriptor.startOffset,
                        descriptor.length,
                    )
                    player.setOnCompletionListener { finish(true) }
                    player.setOnErrorListener { _, _, _ ->
                        finish(false)
                        true
                    }
                    player.prepare()
                    if (AdhanPlaybackTracker.isAdhanActive()) {
                        player.release()
                        finish(false)
                        return@runCatching false
                    }
                    player.start()
                }
                reminderPlayer = player
                true
            }.getOrDefault(false)

            if (!setupSuccess) {
                finish(false)
            }
        }
    }

    fun stopReminderPlayback() {
        runCatching {
            reminderPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        }
        reminderPlayer = null
        abandonTransientFocus()
    }

    private fun requestTransientFocus(onFocusLost: () -> Unit) {
        callCoordinator.registerListener(interruptionListener)
        callCoordinator.requestAudioFocus(
            usage = AudioAttributes.USAGE_NOTIFICATION,
            contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
            gainType = AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        ) { _, regained ->
            if (!regained) onFocusLost()
        }
    }

    private fun abandonTransientFocus() {
        callCoordinator.abandonAudioFocus()
        if (previewPlayer == null) {
            callCoordinator.unregisterListener(interruptionListener)
        }
    }
}
