package com.example.domain.salawat

import com.example.R

enum class SalawatSoundOption(
    val id: String,
    val displayNameAr: String,
    val rawResId: Int,
) {
    SALLI_1(
        id = "salli_1",
        displayNameAr = "اللهم صل على محمد وعلى آل محمد",
        rawResId = R.raw.salli_1,
    ),
    SALLI_2(
        id = "salli_2",
        displayNameAr = "اللهم صل على محمد - تلاوة هادية",
        rawResId = R.raw.salli_2,
    ),
    SALLI_3(
        id = "salli_3",
        displayNameAr = "صلي على محمد",
        rawResId = R.raw.salli_3,
    ),
    ;

    companion object {
        val DEFAULT: SalawatSoundOption = SALLI_1

        fun fromId(id: String?): SalawatSoundOption =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class SalawatCustomUnit(
    val labelAr: String,
    val secondsMultiplier: Int,
) {
    SECONDS("ثانية", 1),
    MINUTES("دقيقة", 60),
    HOURS("ساعة", 3600),
}

data class SalawatPresetInterval(
    val seconds: Int,
    val labelAr: String,
)

data class SalawatReminderPreferences(
    val enabled: Boolean = false,
    val soundId: String = DEFAULT_SOUND_ID,
    val intervalSeconds: Int = DEFAULT_INTERVAL_SECONDS,
    val startMinuteOfDay: Int = DEFAULT_START_MINUTE_OF_DAY,
    val endMinuteOfDay: Int = DEFAULT_END_MINUTE_OF_DAY,
    val endAtFajr: Boolean = false,
) {
    val selectedSound: SalawatSoundOption
        get() = SalawatSoundOption.fromId(soundId)

    val safeIntervalSeconds: Int
        get() = intervalSeconds.coerceIn(MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS)

    val usesForegroundService: Boolean
        get() = safeIntervalSeconds < FOREGROUND_THRESHOLD_SECONDS

    val safeStartMinute: Int
        get() = startMinuteOfDay.coerceIn(0, MINUTES_IN_DAY - 1)

    val safeEndMinute: Int
        get() = endMinuteOfDay.coerceIn(0, MINUTES_IN_DAY - 1)

    companion object {
        const val DEFAULT_SOUND_ID = "salli_1"
        const val DEFAULT_INTERVAL_SECONDS = 900 // 15 دقيقة
        const val DEFAULT_START_MINUTE_OF_DAY = 8 * 60 // 8:00 ص
        const val DEFAULT_END_MINUTE_OF_DAY = 22 * 60 // 10:00 م
        const val MIN_INTERVAL_SECONDS = 5
        const val MAX_INTERVAL_SECONDS = 24 * 60 * 60
        const val FOREGROUND_THRESHOLD_SECONDS = 60
        const val MINUTES_IN_DAY = 24 * 60

        val PRESET_INTERVALS: List<SalawatPresetInterval> = listOf(
            SalawatPresetInterval(10, "10 ثواني"),
            SalawatPresetInterval(30, "30 ثانية"),
            SalawatPresetInterval(60, "دقيقة"),
            SalawatPresetInterval(300, "5 دقائق"),
            SalawatPresetInterval(600, "10 دقائق"),
            SalawatPresetInterval(900, "15 دقيقة"),
            SalawatPresetInterval(1800, "30 دقيقة"),
            SalawatPresetInterval(3600, "ساعة"),
        )

        fun normalizeSoundId(raw: String?): String = SalawatSoundOption.fromId(raw).id

        fun normalizeIntervalSeconds(seconds: Int): Int =
            seconds.coerceIn(MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS)

        fun normalizeMinuteOfDay(minuteOfDay: Int): Int =
            minuteOfDay.coerceIn(0, MINUTES_IN_DAY - 1)

        fun formatIntervalAr(intervalSeconds: Int): String {
            val safe = normalizeIntervalSeconds(intervalSeconds)
            PRESET_INTERVALS.firstOrNull { it.seconds == safe }?.let { return it.labelAr }
            return when {
                safe < 60 -> "${toArabicDigits(safe)} ثانية"
                safe % 3600 == 0 -> {
                    val hours = safe / 3600
                    when (hours) {
                        1 -> "ساعة واحدة"
                        2 -> "ساعتان"
                        in 3..10 -> "${toArabicDigits(hours)} ساعات"
                        else -> "${toArabicDigits(hours)} ساعة"
                    }
                }
                safe % 60 == 0 -> {
                    val mins = safe / 60
                    when (mins) {
                        1 -> "دقيقة واحدة"
                        2 -> "دقيقتان"
                        in 3..10 -> "${toArabicDigits(mins)} دقائق"
                        else -> "${toArabicDigits(mins)} دقيقة"
                    }
                }
                else -> {
                    val mins = safe / 60
                    val remSec = safe % 60
                    "${toArabicDigits(mins)} دقيقة و${toArabicDigits(remSec)} ثانية"
                }
            }
        }

        fun formatMinuteOfDayAr(minuteOfDay: Int): String {
            val clamped = normalizeMinuteOfDay(minuteOfDay)
            val hour24 = clamped / 60
            val minute = clamped % 60
            val isPm = hour24 >= 12
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            val period = if (isPm) "م" else "ص"
            val hourStr = toArabicDigits(hour12)
            val minStr = toArabicDigits(minute).padStart(2, '٠')
            return "$hourStr:$minStr $period"
        }

        fun toArabicDigits(number: Int): String {
            val raw = number.toString()
            val sb = StringBuilder(raw.length)
            for (ch in raw) {
                sb.append(
                    when (ch) {
                        in '0'..'9' -> ('\u0660'.code + (ch - '0')).toChar()
                        else -> ch
                    },
                )
            }
            return sb.toString()
        }
    }
}
