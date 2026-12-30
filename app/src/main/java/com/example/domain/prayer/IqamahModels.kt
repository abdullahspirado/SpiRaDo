package com.example.domain.prayer

import androidx.compose.runtime.Immutable
import com.example.data.local.entities.PrayerTime

@Immutable
data class IqamahDurations(
    val fajrMinutes: Int = DEFAULT_FAJR_MINUTES,
    val dhuhrMinutes: Int = DEFAULT_DHUHR_MINUTES,
    val asrMinutes: Int = DEFAULT_ASR_MINUTES,
    val maghribMinutes: Int = DEFAULT_MAGHRIB_MINUTES,
    val ishaMinutes: Int = DEFAULT_ISHA_MINUTES,
) {
    fun minutesFor(prayerType: PrayerType): Int = when (prayerType) {
        PrayerType.FAJR -> fajrMinutes
        PrayerType.DHUHR -> dhuhrMinutes
        PrayerType.ASR -> asrMinutes
        PrayerType.MAGHRIB -> maghribMinutes
        PrayerType.ISHA -> ishaMinutes
        PrayerType.SUNRISE -> 0
    }.coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun withMinutesFor(prayerType: PrayerType, minutes: Int): IqamahDurations {
        val clamped = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)
        return when (prayerType) {
            PrayerType.FAJR -> copy(fajrMinutes = clamped)
            PrayerType.DHUHR -> copy(dhuhrMinutes = clamped)
            PrayerType.ASR -> copy(asrMinutes = clamped)
            PrayerType.MAGHRIB -> copy(maghribMinutes = clamped)
            PrayerType.ISHA -> copy(ishaMinutes = clamped)
            PrayerType.SUNRISE -> this
        }
    }

    companion object {
        const val MIN_MINUTES = 1
        const val MAX_MINUTES = 60

        const val DEFAULT_FAJR_MINUTES = 20
        const val DEFAULT_DHUHR_MINUTES = 15
        const val DEFAULT_ASR_MINUTES = 15
        const val DEFAULT_MAGHRIB_MINUTES = 10
        const val DEFAULT_ISHA_MINUTES = 15
    }
}

@Immutable
data class ActiveIqamahInfo(
    val prayerType: PrayerType,
    val prayerEpochMs: Long,
    val iqamahEpochMs: Long,
    val remainingMs: Long,
)

object IqamahCountdownResolver {
    private val OBLIGATORY_IN_ORDER = listOf(
        PrayerType.FAJR,
        PrayerType.DHUHR,
        PrayerType.ASR,
        PrayerType.MAGHRIB,
        PrayerType.ISHA,
    )

    /**
     * Returns the currently active Iqamah countdown if [nowEpochMs] is at or after an obligatory
     * prayer's entry time and strictly before `prayerEpochMs + iqamahMinutes`.
     */
    fun resolveActive(
        today: PrayerTime?,
        durations: IqamahDurations,
        nowEpochMs: Long,
    ): ActiveIqamahInfo? {
        if (today == null) return null
        return OBLIGATORY_IN_ORDER
            .mapNotNull { prayerType ->
                val startMs = epochFor(today, prayerType)
                val durationMin = durations.minutesFor(prayerType)
                val endMs = startMs + durationMin * 60_000L
                if (nowEpochMs >= startMs && nowEpochMs < endMs) {
                    ActiveIqamahInfo(
                        prayerType = prayerType,
                        prayerEpochMs = startMs,
                        iqamahEpochMs = endMs,
                        remainingMs = (endMs - nowEpochMs).coerceAtLeast(0L),
                    )
                } else {
                    null
                }
            }
            .maxByOrNull { it.prayerEpochMs }
    }

    fun epochFor(schedule: PrayerTime, prayerType: PrayerType): Long = when (prayerType) {
        PrayerType.FAJR -> schedule.fajrEpochMs
        PrayerType.SUNRISE -> schedule.sunriseEpochMs
        PrayerType.DHUHR -> schedule.dhuhrEpochMs
        PrayerType.ASR -> schedule.asrEpochMs
        PrayerType.MAGHRIB -> schedule.maghribEpochMs
        PrayerType.ISHA -> schedule.ishaEpochMs
    }

    fun formatCountdownArabicIndic(remainingMs: Long): String {
        val totalSeconds = ((remainingMs + 999L) / 1_000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val raw = "%02d:%02d".format(java.util.Locale.US, minutes, seconds)
        val digits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return buildString(raw.length) {
            for (ch in raw) {
                if (ch in '0'..'9') append(digits[ch - '0']) else append(ch)
            }
        }
    }

    fun formatLabelArabicIndic(remainingMs: Long): String {
        return "الإقامة بعد ${formatCountdownArabicIndic(remainingMs)}"
    }
}
