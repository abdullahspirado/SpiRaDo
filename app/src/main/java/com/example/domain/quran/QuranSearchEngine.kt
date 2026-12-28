package com.example.domain.quran

/**
 * Arabic text normalizer & fast offline search index over all 6,236 ayahs loaded from
 * `assets/quran_mushaf_604_pages.json`.
 */
object ArabicQuranNormalizer {

    data class NormalizedWithMapping(
        val normalized: String,
        val normToOrigIndex: IntArray,
    )

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        var lastWasSpace = true
        for (i in 0 until input.length) {
            val ch = input[i]
            if (isIgnorableArabicMark(ch)) continue
            if (ch.isWhitespace()) {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(normalizeArabicChar(ch))
                lastWasSpace = false
            }
        }
        val len = sb.length
        if (len > 0 && sb[len - 1] == ' ') {
            sb.setLength(len - 1)
        }
        return sb.toString()
    }

    fun normalizeWithMapping(original: String): NormalizedWithMapping {
        if (original.isEmpty()) {
            return NormalizedWithMapping("", IntArray(0))
        }
        val sb = StringBuilder(original.length)
        val map = IntArray(original.length)
        var outLen = 0
        var lastWasSpace = true

        for (i in 0 until original.length) {
            val ch = original[i]
            if (isIgnorableArabicMark(ch)) continue
            if (ch.isWhitespace()) {
                if (!lastWasSpace) {
                    sb.append(' ')
                    map[outLen++] = i
                    lastWasSpace = true
                }
            } else {
                sb.append(normalizeArabicChar(ch))
                map[outLen++] = i
                lastWasSpace = false
            }
        }
        if (outLen > 0 && sb[outLen - 1] == ' ') {
            outLen--
            sb.setLength(outLen)
        }
        return NormalizedWithMapping(
            normalized = sb.toString(),
            normToOrigIndex = map.copyOf(outLen),
        )
    }

    fun isIgnorableArabicMark(ch: Char): Boolean {
        val code = ch.code
        return when {
            code == 0x06DD -> true // End of Ayah ornamental mark (۝)
            code in 0x0660..0x0669 -> true // Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩)
            code in 0x06F0..0x06F9 -> true // Extended Arabic-Indic digits (۰۱۲۳۴۵۶۷۸۹)
            code == 0x0640 -> true // Tatweel / Kashida (ـ)
            code == 0x0670 -> true // Superscript / Dagger Alef (ٰ)
            code in 0x0610..0x061A -> true // Honorific & small signs
            code in 0x064B..0x065F -> true // Tashkeel (fatha, damma, kasra, shadda, sukun, tanween, etc.)
            code in 0x06D6..0x06ED -> true // Quranic pause & sajda marks (ۖ ۗ ۘ ۙ ۚ ۛ ۜ ۩)
            else -> false
        }
    }

    fun normalizeArabicChar(ch: Char): Char = when (ch) {
        '\u0622', // آ
        '\u0623', // أ
        '\u0625', // إ
        '\u0671', // ٱ (Alef Wasla)
        '\u0672', // ٲ
        '\u0673', // ٳ
        '\u0675', // ٵ
        -> '\u0627' // ا

        '\u0629', // ة (Ta Marbuta)
        -> '\u0647' // ه

        else -> ch
    }
}

data class IndexedQuranAyah(
    val surahNumber: Int,
    val surahNameAr: String,
    val ayahNumber: Int,
    val pageNumber: Int,
    val juzNumber: Int,
    val originalText: String,
    val normalizedText: String,
    val normToOrigIndex: IntArray,
)

data class HighlightRange(
    val start: Int,
    val endExclusive: Int,
)

data class QuranSearchMatch(
    val surahNumber: Int,
    val surahNameAr: String,
    val ayahNumber: Int,
    val pageNumber: Int,
    val juzNumber: Int,
    val originalText: String,
    val snippetText: String,
    val snippetHighlights: List<HighlightRange>,
)

data class QuranSearchResponse(
    val normalizedQuery: String,
    val totalMatchesCount: Int,
    val results: List<QuranSearchMatch>,
)

/**
 * Pre-indexed in-memory search engine for instant sub-5ms offline Quranic searches.
 */
class QuranSearchIndex private constructor(
    private val entries: List<IndexedQuranAyah>,
) {
    fun search(
        rawQuery: String,
        maxResults: Int = DEFAULT_MAX_RESULTS,
    ): QuranSearchResponse {
        val normalizedQuery = ArabicQuranNormalizer.normalize(rawQuery)
        if (normalizedQuery.isEmpty()) {
            return QuranSearchResponse(
                normalizedQuery = "",
                totalMatchesCount = 0,
                results = emptyList(),
            )
        }

        val queryTokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        val exactMatches = ArrayList<QuranSearchMatch>()
        val tokenMatches = ArrayList<QuranSearchMatch>()
        var totalCount = 0

        for (i in 0 until entries.size) {
            val entry = entries[i]
            val phraseIdx = entry.normalizedText.indexOf(normalizedQuery)
            if (phraseIdx >= 0) {
                totalCount++
                if (exactMatches.size < maxResults) {
                    val ranges = collectPhraseMatchRanges(entry, normalizedQuery)
                    exactMatches.add(buildMatch(entry, ranges))
                }
            } else if (queryTokens.size > 1) {
                val allTokensFound = queryTokens.all { token ->
                    entry.normalizedText.contains(token)
                }
                if (allTokensFound) {
                    totalCount++
                    if (exactMatches.size + tokenMatches.size < maxResults) {
                        val ranges = collectTokenMatchRanges(entry, queryTokens)
                        tokenMatches.add(buildMatch(entry, ranges))
                    }
                }
            }
        }

        val combined = if (exactMatches.size >= maxResults) {
            exactMatches.take(maxResults)
        } else {
            exactMatches + tokenMatches.take(maxResults - exactMatches.size)
        }

        return QuranSearchResponse(
            normalizedQuery = normalizedQuery,
            totalMatchesCount = totalCount,
            results = combined,
        )
    }

    private fun collectPhraseMatchRanges(
        entry: IndexedQuranAyah,
        normalizedQuery: String,
    ): List<HighlightRange> {
        val normLen = normalizedQuery.length
        if (normLen == 0) return emptyList()
        val ranges = ArrayList<HighlightRange>(4)
        var searchFrom = 0
        while (searchFrom < entry.normalizedText.length) {
            val hit = entry.normalizedText.indexOf(normalizedQuery, startIndex = searchFrom)
            if (hit < 0) break
            ranges.add(mapNormalizedSpanToOriginal(entry, hit, hit + normLen))
            searchFrom = hit + normLen
        }
        return ranges
    }

    private fun collectTokenMatchRanges(
        entry: IndexedQuranAyah,
        tokens: List<String>,
    ): List<HighlightRange> {
        val rawRanges = ArrayList<HighlightRange>(tokens.size * 2)
        for (token in tokens) {
            var searchFrom = 0
            while (searchFrom < entry.normalizedText.length) {
                val hit = entry.normalizedText.indexOf(token, startIndex = searchFrom)
                if (hit < 0) break
                rawRanges.add(mapNormalizedSpanToOriginal(entry, hit, hit + token.length))
                searchFrom = hit + token.length
            }
        }
        if (rawRanges.isEmpty()) return emptyList()
        rawRanges.sortBy { it.start }
        val merged = ArrayList<HighlightRange>(rawRanges.size)
        var current = rawRanges.first()
        for (idx in 1 until rawRanges.size) {
            val next = rawRanges[idx]
            if (next.start <= current.endExclusive) {
                current = HighlightRange(current.start, maxOf(current.endExclusive, next.endExclusive))
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    private fun mapNormalizedSpanToOriginal(
        entry: IndexedQuranAyah,
        normStart: Int,
        normEndExclusive: Int,
    ): HighlightRange {
        val map = entry.normToOrigIndex
        val text = entry.originalText
        val origStart = map[normStart.coerceIn(0, map.lastIndex)]
        val lastNormIdx = (normEndExclusive - 1).coerceIn(0, map.lastIndex)
        var origEnd = (map[lastNormIdx] + 1).coerceAtMost(text.length)
        while (origEnd < text.length && ArabicQuranNormalizer.isIgnorableArabicMark(text[origEnd])) {
            origEnd++
        }
        return HighlightRange(origStart, origEnd)
    }

    private fun buildMatch(
        entry: IndexedQuranAyah,
        origRanges: List<HighlightRange>,
    ): QuranSearchMatch {
        val text = entry.originalText
        if (text.length <= SNIPPET_MAX_LENGTH || origRanges.isEmpty()) {
            return QuranSearchMatch(
                surahNumber = entry.surahNumber,
                surahNameAr = entry.surahNameAr,
                ayahNumber = entry.ayahNumber,
                pageNumber = entry.pageNumber,
                juzNumber = entry.juzNumber,
                originalText = text,
                snippetText = text,
                snippetHighlights = origRanges,
            )
        }

        val firstHit = origRanges.first()
        var sliceStart = (firstHit.start - SNIPPET_BEFORE_CONTEXT).coerceAtLeast(0)
        if (sliceStart > 0) {
            val nextSpace = text.indexOf(' ', sliceStart)
            if (nextSpace in sliceStart until firstHit.start) {
                sliceStart = nextSpace + 1
            }
        }
        var sliceEnd = (sliceStart + SNIPPET_MAX_LENGTH).coerceAtMost(text.length)
        if (sliceEnd < text.length) {
            val prevSpace = text.lastIndexOf(' ', sliceEnd)
            if (prevSpace > firstHit.endExclusive && prevSpace > sliceStart) {
                sliceEnd = prevSpace
            }
        }
        sliceEnd = maxOf(sliceEnd, firstHit.endExclusive.coerceAtMost(text.length))

        val prefix = if (sliceStart > 0) "…" else ""
        val suffix = if (sliceEnd < text.length) "…" else ""
        val snippet = "$prefix${text.substring(sliceStart, sliceEnd)}$suffix"
        val prefixShift = prefix.length - sliceStart

        val adjustedHighlights = origRanges.mapNotNull { range ->
            val clippedStart = maxOf(range.start, sliceStart)
            val clippedEnd = minOf(range.endExclusive, sliceEnd)
            if (clippedEnd > clippedStart) {
                HighlightRange(clippedStart + prefixShift, clippedEnd + prefixShift)
            } else {
                null
            }
        }

        return QuranSearchMatch(
            surahNumber = entry.surahNumber,
            surahNameAr = entry.surahNameAr,
            ayahNumber = entry.ayahNumber,
            pageNumber = entry.pageNumber,
            juzNumber = entry.juzNumber,
            originalText = text,
            snippetText = snippet,
            snippetHighlights = adjustedHighlights,
        )
    }

    companion object {
        const val DEFAULT_MAX_RESULTS = 120
        private const val SNIPPET_BEFORE_CONTEXT = 45
        private const val SNIPPET_MAX_LENGTH = 155

        fun buildFrom(mushaf: MushafDocument): QuranSearchIndex {
            val list = ArrayList<IndexedQuranAyah>(mushaf.totalAyahCount.coerceAtLeast(16))
            for (page in mushaf.pages) {
                for (ayah in page.ayahs) {
                    val surahName = mushaf.surahByNumber(ayah.surah)?.nameAr ?: ""
                    val mapped = ArabicQuranNormalizer.normalizeWithMapping(ayah.text)
                    list.add(
                        IndexedQuranAyah(
                            surahNumber = ayah.surah,
                            surahNameAr = surahName,
                            ayahNumber = ayah.ayah,
                            pageNumber = page.page,
                            juzNumber = page.juz,
                            originalText = ayah.text,
                            normalizedText = mapped.normalized,
                            normToOrigIndex = mapped.normToOrigIndex,
                        ),
                    )
                }
            }
            return QuranSearchIndex(list)
        }
    }
}
