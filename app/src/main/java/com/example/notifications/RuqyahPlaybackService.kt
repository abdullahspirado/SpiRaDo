package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.example.domain.audio.UnifiedAudioItem
import com.example.domain.audio.UnifiedAudioSourceType
import com.example.domain.audio.UnifiedAudioState
import com.example.domain.audio.UnifiedRepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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
 * Compatibility delegate forwarding all Ruqyah playback commands to
 * [UnifiedAudioPlayerService] and mirroring its state for existing UI callers.
 *
 * Kept registered in AndroidManifest.xml to preserve compatibility with existing checks.
 */
class RuqyahPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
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
                playTrack(
                    context = applicationContext,
                    trackId = trackId,
                    reciterId = reciterId,
                    titleAr = titleAr,
                    reciterNameAr = reciterNameAr,
                    assetPath = assetPath,
                    repeatEnabled = repeat,
                    localFilePath = localFilePath.ifBlank { null },
                    expectedSizeBytes = expectedSize,
                    expectedSha256 = expectedSha,
                )
            }
            ACTION_TOGGLE_PAUSE -> UnifiedAudioPlayerService.togglePause(applicationContext)
            ACTION_SET_REPEAT -> {
                val repeat = intent.getBooleanExtra(EXTRA_REPEAT, false)
                setRepeat(applicationContext, repeat)
            }
            ACTION_STOP -> stop(applicationContext)
        }
        stopSelf()
        return START_NOT_STICKY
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

        private val mirrorScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        val status: StateFlow<RuqyahPlaybackStatus> = UnifiedAudioPlayerService.state
            .map(::mapFromUnified)
            .stateIn(
                scope = mirrorScope,
                started = SharingStarted.Eagerly,
                initialValue = mapFromUnified(UnifiedAudioPlayerService.state.value),
            )

        private fun mapFromUnified(u: UnifiedAudioState): RuqyahPlaybackStatus {
            val active = u.activeItem
            return if (active != null && active.sourceType == UnifiedAudioSourceType.RUQYAH) {
                RuqyahPlaybackStatus(
                    isPlaying = u.isPlaying,
                    isPaused = u.isPaused,
                    isLoading = u.isLoading,
                    activeTrackId = active.id,
                    activeReciterId = active.reciterId,
                    activeTitleAr = active.titleAr,
                    activeReciterNameAr = active.subtitleAr,
                    repeatEnabled = u.repeatMode == UnifiedRepeatMode.ONE,
                    errorMessageAr = u.errorMessageAr,
                )
            } else {
                RuqyahPlaybackStatus(
                    errorMessageAr = if (active == null) u.errorMessageAr else null,
                )
            }
        }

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
            val cleanLocalPath = localFilePath?.takeIf { it.isNotBlank() }
            val isLocal = cleanLocalPath != null
            val item = UnifiedAudioItem(
                id = trackId.ifBlank { "ruqyah:$reciterId:$titleAr" },
                sourceType = UnifiedAudioSourceType.RUQYAH,
                titleAr = titleAr.ifBlank { "الرقية الشرعية" },
                subtitleAr = reciterNameAr.ifBlank { "الرقية الشرعية" },
                dataSource = cleanLocalPath.orEmpty(),
                isAsset = !isLocal && assetPath.isNotBlank(),
                assetPath = if (!isLocal) assetPath else "",
                isLocalFile = isLocal,
                expectedSizeBytes = if (isLocal) expectedSizeBytes else 0L,
                expectedSha256 = if (isLocal) expectedSha256 else "",
                reciterId = reciterId.ifBlank { null },
            )
            val desiredRepeat = if (repeatEnabled) UnifiedRepeatMode.ONE else UnifiedRepeatMode.OFF
            UnifiedAudioPlayerService.playItem(
                context = context,
                item = item,
                queue = listOf(item),
                startPositionMs = 0L,
                repeatMode = desiredRepeat,
            )
        }

        fun togglePause(context: Context) {
            UnifiedAudioPlayerService.togglePause(context)
        }

        fun setRepeat(context: Context, repeatEnabled: Boolean) {
            UnifiedAudioPlayerService.setRepeatMode(
                context = context,
                mode = if (repeatEnabled) UnifiedRepeatMode.ONE else UnifiedRepeatMode.OFF,
            )
        }

        fun stop(context: Context) {
            val active = UnifiedAudioPlayerService.state.value.activeItem
            if (active == null || active.sourceType == UnifiedAudioSourceType.RUQYAH) {
                UnifiedAudioPlayerService.stop(context)
            }
        }
    }
}
