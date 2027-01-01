package com.example.domain.ruqyah

data class RuqyahReadSpec(
    val id: String,
    val titleAr: String,
    val categoryAr: String,
    val sourceAr: String,
    val defaultRepeats: Int,
    val surahNumber: Int? = null,
    val ayahStart: Int? = null,
    val ayahEnd: Int? = null,
    val fallbackTextAr: String = "",
    val repeatStages: List<Int> = emptyList(),
)

data class RuqyahReadItem(
    val id: String,
    val titleAr: String,
    val categoryAr: String,
    val textAr: String,
    val defaultRepeats: Int,
    val sourceAr: String,
    val repeatStages: List<Int> = emptyList(),
)

data class RuqyahRepeatState(
    val stageIndex: Int = 0,
    val countInStage: Int = 0,
    val isCompleted: Boolean = false,
)

/**
 * Pure state machine for capped single-stage and multi-stage Ruqyah repetition counting.
 * Guarantees counts never exceed the target, automatically advances across stages
 * (e.g. "ثلاث مرات ثم سبع مرات" -> [3, 7]), and falls back to 1 if target data is missing or <= 0.
 */
object RuqyahRepeatStages {
    private val stageSeparatorRegex = Regex("\\s*(?:،|,)?\\s*ثم\\s+")
    private val countPhraseRegex = Regex(
        "(مرة\\s*واحدة|مرتين|مرتان|ثلاث\\s*مرات|أربع\\s*مرات|اربع\\s*مرات|خمس\\s*مرات|ست\\s*مرات|سبع\\s*مرات|ثمان(?:ي)?\\s*مرات|تسع\\s*مرات|عشر\\s*مرات|\\d+\\s*(?:مرة|مرات)|[٠-٩]+\\s*(?:مرة|مرات))",
    )

    fun resolveStages(item: RuqyahReadItem): List<Int> {
        val explicit = item.repeatStages.filter { it > 0 }
        if (explicit.isNotEmpty()) return explicit

        val parsedFromText = parseStagesFromText(item.textAr)
        if (parsedFromText.size > 1) return parsedFromText

        val fallback = item.defaultRepeats.takeIf { it > 0 } ?: 1
        return listOf(fallback)
    }

    internal fun parseStagesFromText(textAr: String): List<Int> {
        if (!textAr.contains("ثم")) return emptyList()
        val parts = textAr.split(stageSeparatorRegex)
        if (parts.size < 2) return emptyList()
        val extracted = parts.mapNotNull { part ->
            val match = countPhraseRegex.find(part)?.value ?: return@mapNotNull null
            phraseToCount(match)
        }.filter { it > 0 }
        return if (extracted.size >= 2) extracted else emptyList()
    }

    private fun phraseToCount(phrase: String): Int? {
        val normalized = phrase.replace(Regex("\\s+"), " ").trim()
        return when {
            normalized.startsWith("مرة واحدة") -> 1
            normalized.startsWith("مرتين") || normalized.startsWith("مرتان") -> 2
            normalized.startsWith("ثلاث") -> 3
            normalized.startsWith("أربع") || normalized.startsWith("اربع") -> 4
            normalized.startsWith("خمس") -> 5
            normalized.startsWith("ست") -> 6
            normalized.startsWith("سبع") -> 7
            normalized.startsWith("ثمان") -> 8
            normalized.startsWith("تسع") -> 9
            normalized.startsWith("عشر") -> 10
            else -> {
                val digits = normalized.takeWhile { it.isDigit() || it in '٠'..'٩' }
                    .map { ch -> if (ch in '٠'..'٩') '0' + (ch - '٠') else ch }
                    .joinToString("")
                digits.toIntOrNull()?.takeIf { it > 0 }
            }
        }
    }

    fun currentStageIndex(state: RuqyahRepeatState, stages: List<Int>): Int {
        val safeStages = sanitizeStages(stages)
        return state.stageIndex.coerceIn(0, safeStages.lastIndex)
    }

    fun currentTarget(state: RuqyahRepeatState, stages: List<Int>): Int {
        val safeStages = sanitizeStages(stages)
        return safeStages[currentStageIndex(state, safeStages)]
    }

    fun currentCount(state: RuqyahRepeatState, stages: List<Int>): Int {
        val target = currentTarget(state, stages)
        return if (state.isCompleted) target else state.countInStage.coerceIn(0, target)
    }

    fun increment(state: RuqyahRepeatState, stages: List<Int>): RuqyahRepeatState {
        if (state.isCompleted) return state
        val safeStages = sanitizeStages(stages)
        val stageIdx = state.stageIndex.coerceIn(0, safeStages.lastIndex)
        val target = safeStages[stageIdx]
        val nextCount = state.countInStage + 1
        return if (nextCount >= target) {
            if (stageIdx < safeStages.lastIndex) {
                RuqyahRepeatState(
                    stageIndex = stageIdx + 1,
                    countInStage = 0,
                    isCompleted = false,
                )
            } else {
                RuqyahRepeatState(
                    stageIndex = stageIdx,
                    countInStage = target,
                    isCompleted = true,
                )
            }
        } else {
            RuqyahRepeatState(
                stageIndex = stageIdx,
                countInStage = nextCount,
                isCompleted = false,
            )
        }
    }

    fun reset(): RuqyahRepeatState = RuqyahRepeatState()

    private fun sanitizeStages(stages: List<Int>): List<Int> =
        stages.filter { it > 0 }.ifEmpty { listOf(1) }
}

data class RuqyahAudioTrack(
    val id: String,
    val titleAr: String,
    val fileName: String,
    val reciterId: String,
    val reciterNameAr: String,
    val localFilePath: String? = null,
    val expectedSizeBytes: Long = 0L,
    val expectedSha256: String = "",
) {
    val assetPath: String
        get() = "ruqyah/$fileName"

    val isDownloadedLocal: Boolean
        get() = !localFilePath.isNullOrBlank()
}

data class RuqyahReciter(
    val id: String,
    val nameAr: String,
    val tracks: List<RuqyahAudioTrack>,
)

data class RuqyahCatalogState(
    val isLoading: Boolean = false,
    val reciters: List<RuqyahReciter> = emptyList(),
    val missingFilesMessageAr: String? = null,
) {
    val hasPlayableTracks: Boolean
        get() = reciters.any { it.tracks.isNotEmpty() }
}
