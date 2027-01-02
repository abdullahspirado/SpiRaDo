package com.example.domain.audio

import org.json.JSONArray
import org.json.JSONObject

enum class UnifiedAudioSourceType(val labelAr: String) {
    QURAN_RECITATION("القرآن الكريم"),
    RUQYAH("الرقية الشرعية"),
    ADHAN_PREVIEW("معاينة الأذان");

    companion object {
        fun fromName(name: String?): UnifiedAudioSourceType =
            entries.firstOrNull { it.name == name } ?: QURAN_RECITATION
    }
}

enum class UnifiedRepeatMode(val labelAr: String) {
    OFF("إيقاف التكرار"),
    ONE("تكرار المقطع الحالي"),
    ALL("تكرار الكل");

    fun next(): UnifiedRepeatMode = when (this) {
        OFF -> ONE
        ONE -> ALL
        ALL -> OFF
    }

    companion object {
        fun fromName(name: String?): UnifiedRepeatMode =
            entries.firstOrNull { it.name == name } ?: OFF
    }
}

object UnifiedAudioSpeed {
    val OPTIONS: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f)

    fun normalize(speed: Float): Float =
        OPTIONS.minByOrNull { kotlin.math.abs(it - speed) } ?: 1.0f

    fun formatLabelAr(speed: Float): String = when (normalize(speed)) {
        0.75f -> "٠٫٧٥×"
        1.25f -> "١٫٢٥×"
        1.5f -> "١٫٥×"
        else -> "١×"
    }
}

object UnifiedAudioFormatters {
    fun formatArabicTime(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1_000L).toInt()
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val raw = if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else {
            "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        }
        return buildString(raw.length) {
            raw.forEach { ch ->
                if (ch in '0'..'9') {
                    append(('٠'.code + (ch - '0')).toChar())
                } else {
                    append(ch)
                }
            }
        }
    }

    fun formatArabicRemainingTime(positionMs: Long, durationMs: Long): String {
        if (durationMs <= 0L) return "٠٠:٠٠"
        val remaining = (durationMs - positionMs).coerceAtLeast(0L)
        return "-${formatArabicTime(remaining)}"
    }
}

/**
 * Single playable media item descriptor shared across Quran recitations, Ruqyah audio,
 * and Adhan sound previews inside [com.example.notifications.UnifiedAudioPlayerService].
 */
data class UnifiedAudioItem(
    val id: String,
    val sourceType: UnifiedAudioSourceType,
    val titleAr: String,
    val subtitleAr: String,
    val dataSource: String = "",
    val isRawResource: Boolean = false,
    val rawResId: Int = 0,
    val isAsset: Boolean = false,
    val assetPath: String = "",
    val isLocalFile: Boolean = false,
    val expectedSizeBytes: Long = 0L,
    val expectedSha256: String = "",
    val reciterId: String? = null,
    val surahNumber: Int? = null,
    val soundId: String? = null,
    val isFajrVariant: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("sourceType", sourceType.name)
        put("titleAr", titleAr)
        put("subtitleAr", subtitleAr)
        put("dataSource", dataSource)
        put("isRawResource", isRawResource)
        put("rawResId", rawResId)
        put("isAsset", isAsset)
        put("assetPath", assetPath)
        put("isLocalFile", isLocalFile)
        put("expectedSizeBytes", expectedSizeBytes)
        put("expectedSha256", expectedSha256)
        put("reciterId", reciterId.orEmpty())
        put("surahNumber", surahNumber ?: -1)
        put("soundId", soundId.orEmpty())
        put("isFajrVariant", isFajrVariant)
    }

    companion object {
        fun fromJson(obj: JSONObject?): UnifiedAudioItem? {
            if (obj == null) return null
            val id = obj.optString("id").trim()
            if (id.isEmpty()) return null
            val surah = obj.optInt("surahNumber", -1)
            val reciterId = obj.optString("reciterId").trim().ifEmpty { null }
            val soundId = obj.optString("soundId").trim().ifEmpty { null }
            return UnifiedAudioItem(
                id = id,
                sourceType = UnifiedAudioSourceType.fromName(obj.optString("sourceType")),
                titleAr = obj.optString("titleAr").trim(),
                subtitleAr = obj.optString("subtitleAr").trim(),
                dataSource = obj.optString("dataSource"),
                isRawResource = obj.optBoolean("isRawResource", false),
                rawResId = obj.optInt("rawResId", 0),
                isAsset = obj.optBoolean("isAsset", false),
                assetPath = obj.optString("assetPath"),
                isLocalFile = obj.optBoolean("isLocalFile", false),
                expectedSizeBytes = obj.optLong("expectedSizeBytes", 0L),
                expectedSha256 = obj.optString("expectedSha256"),
                reciterId = reciterId,
                surahNumber = surah.takeIf { it in 1..114 },
                soundId = soundId,
                isFajrVariant = obj.optBoolean("isFajrVariant", false),
            )
        }

        fun encodeQueue(queue: List<UnifiedAudioItem>): String {
            val arr = JSONArray()
            queue.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun decodeQueue(raw: String?): List<UnifiedAudioItem> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        fromJson(arr.optJSONObject(i))?.let { add(it) }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

data class UnifiedAudioState(
    val activeItem: UnifiedAudioItem? = null,
    val queue: List<UnifiedAudioItem> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: UnifiedRepeatMode = UnifiedRepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val isDucked: Boolean = false,
    val pausedByInterruption: Boolean = false,
    val errorMessageAr: String? = null,
) {
    val hasActiveItem: Boolean
        get() = activeItem != null

    val isVisibleInMiniPlayer: Boolean
        get() = activeItem != null && (isPlaying || isPaused || isLoading)

    val remainingMs: Long
        get() = (durationMs - positionMs).coerceAtLeast(0L)

    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val canGoNext: Boolean
        get() = when {
            activeItem == null -> false
            activeItem.sourceType == UnifiedAudioSourceType.QURAN_RECITATION && activeItem.reciterId != null -> true
            queue.size > 1 -> true
            else -> false
        }

    val canGoPrevious: Boolean
        get() = canGoNext
}
