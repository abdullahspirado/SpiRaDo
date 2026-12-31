package com.example

import com.example.domain.recitations.RecitationFormatters
import com.example.domain.recitations.RecitationTier
import com.example.domain.recitations.ReciterEntry
import com.example.domain.recitations.ReciterSurahEntry
import com.example.domain.tafsir.TafsirWordAligner
import org.junit.Assert.assertEquals
import org.junit.Test

class TafsirAndRecitationsTest {

    @Test
    fun alignAyah15_7MergesLawMaOntoSingleMeaning() {
        val mushafText = "لَّوْ مَا تَأْتِينَا بِالْمَلَائِكَةِ إِن كُنتَ مِنَ الصَّادِقِينَ"
        val jsonWords = listOf(
            "لوما" to "حرف تحضيض",
            "تأتينا" to "تجيؤنا",
            "بالملائكة" to "خلق من نور",
            "إن" to "حرف شرط",
            "كنت" to "كان ناقصة",
            "من" to "حرف جر",
            "الصادقين" to "المتصفين بالصدق",
        )

        val aligned = TafsirWordAligner.align(
            surah = 15,
            ayah = 7,
            mushafAyahText = mushafText,
            rawWords = jsonWords,
        )

        assertEquals(7, aligned.size)
        assertEquals("لَّوْ مَا", aligned[0].displayWord)
        assertEquals("حرف تحضيض", aligned[0].meaning)
        assertEquals("تَأْتِينَا", aligned[1].displayWord)
        assertEquals("تجيؤنا", aligned[1].meaning)
        assertEquals("الصَّادِقِينَ", aligned[6].displayWord)
        assertEquals("المتصفين بالصدق", aligned[6].meaning)
    }

    @Test
    fun alignMatchesByPositionIgnoringDiacritics() {
        val mushafText = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
        val jsonWords = listOf(
            "بسم" to "الباء للاستعانة",
            "الله" to "علم على الرب",
            "الرحمن" to "ذو الرحمة العامة",
            "الرحيم" to "ذو الرحمة الخاصة",
        )

        val aligned = TafsirWordAligner.align(
            surah = 1,
            ayah = 1,
            mushafAyahText = mushafText,
            rawWords = jsonWords,
        )

        assertEquals(4, aligned.size)
        assertEquals("بِسْمِ", aligned[0].displayWord)
        assertEquals("اللَّهِ", aligned[1].displayWord)
        assertEquals("الرَّحْمَٰنِ", aligned[2].displayWord)
        assertEquals("الرَّحِيمِ", aligned[3].displayWord)
    }

    @Test
    fun effectiveTierFallsBackFromOpusOnApiBelow29() {
        val reciter = ReciterEntry(
            id = "test_opus",
            name = "قارئ تجريبي",
            style = "مرتل",
            styleCode = "murattal",
            rewaya = "حفص",
            smallestTier = RecitationTier.OPUS,
            surahs = listOf(
                ReciterSurahEntry(
                    surah = 1,
                    urlOriginal = "https://example.com/001.mp3",
                    bytesOriginal = 900_000L,
                    url64 = "https://example.com/001-64k.mp3",
                    bytes64 = 350_000L,
                    urlOpus = "https://example.com/001.opus",
                    bytesOpus = 250_000L,
                ),
            ),
        )

        assertEquals(RecitationTier.OPUS, reciter.effectiveTier(apiLevel = 29))
        assertEquals(RecitationTier.OPUS, reciter.effectiveTier(apiLevel = 35))
        assertEquals(RecitationTier.MP3_64, reciter.effectiveTier(apiLevel = 28))
        assertEquals(RecitationTier.MP3_64, reciter.effectiveTier(apiLevel = 24))
    }

    @Test
    fun effectiveTierKeepsOriginalWhenSmallest() {
        val reciter = ReciterEntry(
            id = "abdulbasit_murattal",
            name = "عبد الباسط عبد الصمد",
            style = "مرتل",
            styleCode = "murattal",
            rewaya = "حفص",
            smallestTier = RecitationTier.ORIGINAL,
            surahs = listOf(
                ReciterSurahEntry(
                    surah = 1,
                    urlOriginal = "https://example.com/001.mp3",
                    bytesOriginal = 188_417L,
                    url64 = "https://example.com/001-64k.mp3",
                    bytes64 = 377_609L,
                    urlOpus = "https://example.com/001.opus",
                    bytesOpus = 304_233L,
                ),
            ),
        )

        assertEquals(RecitationTier.ORIGINAL, reciter.effectiveTier(apiLevel = 24))
        assertEquals(RecitationTier.ORIGINAL, reciter.effectiveTier(apiLevel = 35))
        assertEquals(188_417L, reciter.totalBytesForEffectiveTier(apiLevel = 35))
    }

    @Test
    fun formatBytesAndDuration() {
        assertEquals("500 بايت", RecitationFormatters.formatBytes(500L))
        assertEquals("200 ك.ب", RecitationFormatters.formatBytes(204_800L))
        assertEquals("1.5 م.ب", RecitationFormatters.formatBytes(1_572_864L))
        assertEquals("449 م.ب", RecitationFormatters.formatBytes(470_810_624L))
        assertEquals("03:05", RecitationFormatters.formatDuration(185_000L))
        assertEquals("1:02:03", RecitationFormatters.formatDuration(3_723_000L))
    }
}
