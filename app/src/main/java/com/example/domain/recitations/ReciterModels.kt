package com.example.domain.recitations

import android.os.Build
import java.util.Locale

enum class RecitationTier(val key: String, val extension: String) {
    ORIGINAL("original", "mp3"),
    MP3_64("mp3_64", "mp3"),
    OPUS("opus", "opus");

    companion object {
        fun fromKey(key: String?): RecitationTier = when (key?.lowercase(Locale.US)) {
            "original" -> ORIGINAL
            "mp3_64" -> MP3_64
            "opus" -> OPUS
            else -> MP3_64
        }
    }
}

data class ReciterSurahEntry(
    val surah: Int,
    val urlOriginal: String,
    val bytesOriginal: Long,
    val url64: String,
    val bytes64: Long,
    val urlOpus: String,
    val bytesOpus: Long,
) {
    fun urlFor(tier: RecitationTier): String = when (tier) {
        RecitationTier.ORIGINAL -> urlOriginal
        RecitationTier.MP3_64 -> url64
        RecitationTier.OPUS -> urlOpus
    }

    fun bytesFor(tier: RecitationTier): Long = when (tier) {
        RecitationTier.ORIGINAL -> bytesOriginal
        RecitationTier.MP3_64 -> bytes64
        RecitationTier.OPUS -> bytesOpus
    }
}

data class ResolvedSurahMedia(
    val surah: Int,
    val url: String,
    val bytes: Long,
    val tier: RecitationTier,
    val fileName: String,
)

data class ReciterEntry(
    val id: String,
    val name: String,
    val style: String,
    val styleCode: String,
    val rewaya: String,
    val smallestTier: RecitationTier,
    val surahs: List<ReciterSurahEntry>,
) {
    /**
     * Resolves the smallest playable tier on the current Android version.
     * Android's platform `MediaPlayer` reliably supports Ogg/Opus starting at API 29 (Android 10).
     * On API 24–28, fall back automatically from `opus` to the smaller of `mp3_64` or `original`.
     */
    fun effectiveTier(apiLevel: Int = Build.VERSION.SDK_INT): RecitationTier {
        if (smallestTier != RecitationTier.OPUS || apiLevel >= Build.VERSION_CODES.Q) {
            return smallestTier
        }
        val first = surahs.firstOrNull() ?: return RecitationTier.MP3_64
        val origValid = first.urlOriginal.isNotBlank() && first.bytesOriginal > 0L
        val mp364Valid = first.url64.isNotBlank() && first.bytes64 > 0L
        return when {
            origValid && mp364Valid -> {
                if (first.bytesOriginal <= first.bytes64) RecitationTier.ORIGINAL else RecitationTier.MP3_64
            }
            mp364Valid -> RecitationTier.MP3_64
            origValid -> RecitationTier.ORIGINAL
            else -> RecitationTier.MP3_64
        }
    }

    fun resolveMedia(
        surahNumber: Int,
        apiLevel: Int = Build.VERSION.SDK_INT,
    ): ResolvedSurahMedia? {
        val entry = surahs.firstOrNull { it.surah == surahNumber } ?: return null
        val preferred = effectiveTier(apiLevel)
        val fallbackOrder = listOf(preferred, RecitationTier.MP3_64, RecitationTier.ORIGINAL, RecitationTier.OPUS)
        val chosenTier = fallbackOrder.firstOrNull { tier ->
            entry.urlFor(tier).isNotBlank() &&
                (tier != RecitationTier.OPUS || apiLevel >= Build.VERSION_CODES.Q)
        } ?: return null
        val url = entry.urlFor(chosenTier)
        val bytes = entry.bytesFor(chosenTier).coerceAtLeast(0L)
        val padded = surahNumber.toString().padStart(3, '0')
        return ResolvedSurahMedia(
            surah = surahNumber,
            url = url,
            bytes = bytes,
            tier = chosenTier,
            fileName = "$padded.${chosenTier.extension}",
        )
    }

    fun totalBytesForEffectiveTier(apiLevel: Int = Build.VERSION.SDK_INT): Long {
        val tier = effectiveTier(apiLevel)
        return surahs.sumOf { it.bytesFor(tier).coerceAtLeast(0L) }
    }
}

data class RecitersCatalog(
    val reciters: List<ReciterEntry>,
)

enum class NetworkConnectionState {
    WIFI,
    METERED,
    OFFLINE,
}

object RecitationFormatters {
    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1_073_741_824L -> {
                val gb = safe / 1_073_741_824.0
                String.format(Locale.US, "%.2f ج.ب", gb)
            }
            safe >= 1_048_576L -> {
                val mb = safe / 1_048_576.0
                if (mb >= 100.0) {
                    String.format(Locale.US, "%.0f م.ب", mb)
                } else {
                    String.format(Locale.US, "%.1f م.ب", mb)
                }
            }
            safe >= 1_024L -> {
                val kb = safe / 1_024.0
                String.format(Locale.US, "%.0f ك.ب", kb)
            }
            else -> "$safe بايت"
        }
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    val SURAH_NAMES_AR: List<String> = listOf(
        "الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف", "الأنفال",
        "التوبة", "يونس", "هود", "يوسف", "الرعد", "إبراهيم", "الحجر", "النحل",
        "الإسراء", "الكهف", "مريم", "طه", "الأنبياء", "الحج", "المؤمنون", "النور",
        "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم", "لقمان", "السجدة",
        "الأحزاب", "سبأ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر",
        "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح",
        "الحجرات", "ق", "الذاريات", "الطور", "النجم", "القمر", "الرحمن", "الواقعة",
        "الحديد", "المجادلة", "الحشر", "الممتحنة", "الصف", "الجمعة", "المنافقون", "التغابن",
        "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج", "نوح", "الجن",
        "المزمل", "المدثر", "القيامة", "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس",
        "التكوير", "الانفطار", "المطففين", "الانشقاق", "البروج", "الطارق", "الأعلى", "الغاشية",
        "الفجر", "البلد", "الشمس", "الليل", "الضحى", "الشرح", "التين", "العلق",
        "القدر", "البينة", "الزلزلة", "العاديات", "القارعة", "التكاثر", "العصر", "الهمزة",
        "الفيل", "قريش", "الماعون", "الكوثر", "الكافرون", "النصر", "المسد", "الإخلاص",
        "الفلق", "الناس",
    )

    fun surahNameAr(surahNumber: Int): String =
        SURAH_NAMES_AR.getOrNull(surahNumber - 1) ?: "سورة $surahNumber"
}
