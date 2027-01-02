package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.example.domain.audio.UnifiedAudioSourceType
import com.example.domain.audio.UnifiedAudioState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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
 * Compatibility delegate forwarding all Quran recitation playback commands to
 * [UnifiedAudioPlayerService] and mirroring its state for existing UI callers.
 *
 * Kept registered in AndroidManifest.xml so existing external references remain safe.
 */
class RecitationPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val reciterId = intent.getStringExtra(EXTRA_RECITER_ID).orEmpty()
                val surahNumber = intent.getIntExtra(EXTRA_SURAH_NUMBER, -1)
                if (reciterId.isNotBlank() && surahNumber in 1..114) {
                    UnifiedAudioPlayerService.playQuranSurah(applicationContext, reciterId, surahNumber)
                }
            }
            ACTION_TOGGLE_PAUSE -> UnifiedAudioPlayerService.togglePause(applicationContext)
            ACTION_SEEK -> UnifiedAudioPlayerService.seekTo(
                applicationContext,
                intent.getLongExtra(EXTRA_SEEK_POSITION_MS, 0L),
            )
            ACTION_NEXT -> UnifiedAudioPlayerService.playNext(applicationContext)
            ACTION_PREV -> UnifiedAudioPlayerService.playPrevious(applicationContext)
            ACTION_STOP -> UnifiedAudioPlayerService.stop(applicationContext)
        }
        stopSelf()
        return START_NOT_STICKY
    }

    companion object {
        const val ACTION_PLAY = "com.example.hoda.ACTION_RECITATION_PLAY"
        const val ACTION_TOGGLE_PAUSE = "com.example.hoda.ACTION_RECITATION_TOGGLE_PAUSE"
        const val ACTION_SEEK = "com.example.hoda.ACTION_RECITATION_SEEK"
        const val ACTION_NEXT = "com.example.hoda.ACTION_RECITATION_NEXT"
        const val ACTION_PREV = "com.example.hoda.ACTION_RECITATION_PREV"
        const val ACTION_STOP = "com.example.hoda.ACTION_RECITATION_STOP"

        const val EXTRA_RECITER_ID = "extra_reciter_id"
        const val EXTRA_SURAH_NUMBER = "extra_surah_number"
        const val EXTRA_SEEK_POSITION_MS = "extra_seek_position_ms"

        private val mirrorScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        val state: StateFlow<RecitationPlaybackState> = UnifiedAudioPlayerService.state
            .map(::mapFromUnified)
            .stateIn(
                scope = mirrorScope,
                started = SharingStarted.Eagerly,
                initialValue = mapFromUnified(UnifiedAudioPlayerService.state.value),
            )

        private fun mapFromUnified(u: UnifiedAudioState): RecitationPlaybackState {
            val active = u.activeItem
            return if (active != null && active.sourceType == UnifiedAudioSourceType.QURAN_RECITATION) {
                RecitationPlaybackState(
                    isPlaying = u.isPlaying,
                    isPaused = u.isPaused,
                    isLoading = u.isLoading,
                    activeReciterId = active.reciterId,
                    activeReciterName = active.subtitleAr,
                    activeSurahNumber = active.surahNumber,
                    positionMs = u.positionMs,
                    durationMs = u.durationMs,
                    isOfflineFile = active.isLocalFile,
                    errorMessageAr = u.errorMessageAr,
                )
            } else {
                RecitationPlaybackState(
                    errorMessageAr = if (active == null) u.errorMessageAr else null,
                )
            }
        }

        fun playSurah(context: Context, reciterId: String, surahNumber: Int) {
            UnifiedAudioPlayerService.playQuranSurah(context, reciterId, surahNumber)
        }

        fun togglePause(context: Context) {
            UnifiedAudioPlayerService.togglePause(context)
        }

        fun seekTo(context: Context, positionMs: Long) {
            UnifiedAudioPlayerService.seekTo(context, positionMs)
        }

        fun playNext(context: Context) {
            UnifiedAudioPlayerService.playNext(context)
        }

        fun playPrevious(context: Context) {
            UnifiedAudioPlayerService.playPrevious(context)
        }

        fun stop(context: Context) {
            val active = UnifiedAudioPlayerService.state.value.activeItem
            if (active == null || active.sourceType == UnifiedAudioSourceType.QURAN_RECITATION) {
                UnifiedAudioPlayerService.stop(context)
            }
        }

        fun clearError() {
            UnifiedAudioPlayerService.clearError()
        }
    }
}
