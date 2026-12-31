package com.example.domain.tafsir

/**
 * Single word entry from `hoda_tafsir.json` field `w`.
 */
data class TafsirWordMeaning(
    val displayWord: String,
    val meaning: String,
)

/**
 * Tafsir and word meanings for a single ayah from `hoda_tafsir.json`.
 */
data class AyahTafsirEntry(
    val surah: Int,
    val ayah: Int,
    val tafsirText: String,
    val words: List<Pair<String, String>>,
)

/**
 * Aligns Mushaf ayah words (with full diacritics) to Tafsir word-meaning entries
 * **strictly by position (index)**, never by text matching.
 *
 * Special case requested for ayah **15:7** (سورة الحجر آية 7):
 * The Mushaf writes «لَوْ مَا» as two separate words, while the meanings JSON has
 * a single entry «لوما». We merge those two Mushaf words onto that single meaning.
 */
object TafsirWordAligner {

    private val NON_WORD_MARKER_REGEX = Regex("^[\\u06D6-\\u06ED\\u0660-\\u06690-9()\\[\\]۝۞]+$")

    /**
     * Extracts clean display tokens from Mushaf ayah text, skipping standalone waqf marks
     * or ayah-number glyphs so token positions match the meanings array.
     */
    fun extractMushafWords(ayahText: String): List<String> {
        return ayahText
            .trim()
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { token ->
                token.isNotEmpty() && !NON_WORD_MARKER_REGEX.matches(token)
            }
    }

    /**
     * Pairs Mushaf words with JSON `w` entries by index.
     * Falls back to the JSON word label if the Mushaf word list is shorter.
     */
    fun align(
        surah: Int,
        ayah: Int,
        mushafAyahText: String,
        rawWords: List<Pair<String, String>>,
    ): List<TafsirWordMeaning> {
        if (rawWords.isEmpty()) return emptyList()

        val rawMushafTokens = extractMushafWords(mushafAyahText)
        val alignedMushafTokens = if (surah == 15 && ayah == 7 && rawMushafTokens.size >= 2) {
            // Merge «لَوْ» + «مَا» (first two tokens of ayah 15:7) into «لَوْ مَا»
            buildList(rawMushafTokens.size - 1) {
                add("${rawMushafTokens[0]} ${rawMushafTokens[1]}")
                for (i in 2 until rawMushafTokens.size) {
                    add(rawMushafTokens[i])
                }
            }
        } else {
            rawMushafTokens
        }

        return rawWords.mapIndexed { index, (jsonWord, meaning) ->
            val displayWord = alignedMushafTokens.getOrNull(index)?.takeIf { it.isNotBlank() }
                ?: jsonWord
            TafsirWordMeaning(
                displayWord = displayWord,
                meaning = meaning,
            )
        }
    }
}
