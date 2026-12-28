package com.example.domain.quran

data class MushafSurah(
    val number: Int,
    val nameAr: String,
    val nameEn: String,
    val ayahCount: Int,
    val type: String,
    val startPage: Int,
) {
    val revelationTypeAr: String
        get() = when (type.lowercase()) {
            "meccan", "مكية" -> "مكية"
            "medinan", "مدنية" -> "مدنية"
            else -> type
        }
}

data class MushafAyah(
    val surah: Int,
    val ayah: Int,
    val text: String,
)

data class MushafPage(
    val page: Int,
    val juz: Int,
    val ayahs: List<MushafAyah>,
)

data class MushafJuzEntry(
    val juz: Int,
    val startPage: Int,
    val startSurahNumber: Int,
    val startSurahNameAr: String,
    val startAyah: Int,
)

data class MushafDocument(
    val surahs: List<MushafSurah>,
    val pages: List<MushafPage>,
) {
    private val surahsByNumber: Map<Int, MushafSurah> = surahs.associateBy { it.number }
    private val pagesByNumber: Map<Int, MushafPage> = pages.associateBy { it.page }

    val totalAyahCount: Int = pages.sumOf { it.ayahs.size }

    val juzEntries: List<MushafJuzEntry> = (1..30).mapNotNull { juzNum ->
        val firstPage = pages.firstOrNull { it.juz == juzNum } ?: return@mapNotNull null
        val firstAyah = firstPage.ayahs.firstOrNull() ?: return@mapNotNull null
        val surahName = surahsByNumber[firstAyah.surah]?.nameAr.orEmpty()
        MushafJuzEntry(
            juz = juzNum,
            startPage = firstPage.page,
            startSurahNumber = firstAyah.surah,
            startSurahNameAr = surahName,
            startAyah = firstAyah.ayah,
        )
    }

    fun surahByNumber(number: Int): MushafSurah? = surahsByNumber[number]

    fun pageByNumber(pageNumber: Int): MushafPage? = pagesByNumber[pageNumber]

    fun startPageForSurah(surahNumber: Int): Int =
        surahsByNumber[surahNumber]?.startPage ?: 1

    fun startPageForJuz(juzNumber: Int): Int =
        juzEntries.firstOrNull { it.juz == juzNumber }?.startPage ?: 1

    fun surahsOnPage(page: MushafPage): List<MushafSurah> =
        page.ayahs.map { it.surah }.distinct().mapNotNull { surahsByNumber[it] }

    fun searchSurahs(query: String): List<MushafSurah> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return surahs
        val normalizedNum = MushafFormatting.normalizeDigits(trimmed).toIntOrNull()
        return surahs.filter { surah ->
            (normalizedNum != null && surah.number == normalizedNum) ||
                surah.nameAr.contains(trimmed, ignoreCase = true) ||
                surah.nameEn.contains(trimmed, ignoreCase = true)
        }
    }
}

object MushafFormatting {
    const val TOTAL_PAGES: Int = 604
    const val STATIC_BASMALAH: String = "بِسْمِ اللَّهِ الرَّحْمَـٰنِ الرَّحِيمِ"

    private val arabicIndicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun toArabicIndicDigits(number: Int): String {
        return number.toString().map { ch ->
            if (ch in '0'..'9') arabicIndicDigits[ch - '0'] else ch
        }.joinToString("")
    }

    fun normalizeDigits(input: String): String {
        return input.map { ch ->
            when (ch) {
                in '٠'..'٩' -> ('0' + (ch - '٠'))
                in '۰'..'۹' -> ('0' + (ch - '۰'))
                else -> ch
            }
        }.joinToString("")
    }

    /** Unicode End-of-Ayah ornamental sign rendered natively by Amiri Quran around Arabic-Indic digits. */
    const val END_OF_AYAH_MARK: Char = '\u06DD'

    fun ayahEndMarker(ayahNumber: Int): String = "$END_OF_AYAH_MARK${toArabicIndicDigits(ayahNumber)}"

    /**
     * Single centralized formatter for displaying any Quran ayah across the entire app:
     * appends a space + U+06DD + Arabic-Indic ayah number (e.g. "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ \u06DD٢").
     */
    fun formatAyahForDisplay(ayahText: String, ayahNumber: Int): String =
        "${ayahText.trimEnd()} ${ayahEndMarker(ayahNumber)}"

    /**
     * Displays the static Basmalah header before ayah 1 of every Surah except:
     * - Surah 1 (Al-Fatihah), whose ayah 1 already IS the Basmalah in the JSON source
     * - Surah 9 (At-Tawbah), which has no Basmalah
     */
    fun shouldShowStaticBasmalah(surahNumber: Int, ayahNumber: Int): Boolean =
        ayahNumber == 1 && surahNumber != 1 && surahNumber != 9
}
