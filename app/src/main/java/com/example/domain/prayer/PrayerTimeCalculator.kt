package com.example.domain.prayer

import com.batoulapps.adhan2.CalculationMethod as AdhanMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.HighLatitudeRule
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerAdjustments
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import com.example.data.local.entities.PrayerTime
import com.example.data.repository.PrayerRepository
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityInfo
import com.example.domain.model.PrayerMinuteAdjustments
import com.example.domain.model.UserPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sqrt

enum class PrayerType(
    val key: String,
    val displayNameAr: String,
    val isObligatoryPrayer: Boolean = true,
) {
    FAJR("FAJR", "الفجر"),
    SUNRISE("SUNRISE", "الشروق", isObligatoryPrayer = false),
    DHUHR("DHUHR", "الظهر"),
    ASR("ASR", "العصر"),
    MAGHRIB("MAGHRIB", "المغرب"),
    ISHA("ISHA", "العشاء"),
}

data class NextPrayerInfo(
    val prayerType: PrayerType,
    val epochMs: Long,
    val remainingMs: Long,
    val isTomorrow: Boolean,
)

data class PrayerCalculationRequest(
    val date: CalendarDate,
    val cityId: String,
    val cityNameAr: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double = 0.0,
    val timeZoneId: String,
    val calculationMethod: CalculationMethod,
    val asrMadhab: AsrMadhab = AsrMadhab.SHAFI,
    val adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
    val hijriOffsetDays: Int = 0,
    val applyElevationDip: Boolean = false,
    val computedAtEpochMs: Long = System.currentTimeMillis(),
)

/**
 * Offline astronomical Prayer Times calculator powered by Batoul Apps' Adhan2 Kotlin library
 * (`com.batoulapps.adhan:adhan2`), implementing Jean Meeus' Astronomical Algorithms.
 *
 * Supports:
 * - Geographic coordinates (latitude, longitude) and optional elevation dip adjustment
 * - All 10 standard calculation methods (including Umm Al-Qura 90 min / 120 min Ramadan Isha)
 * - Shafi'i (1x shadow) and Hanafi (2x shadow) Asr juristic madhabs
 * - High-latitude twilight rule via Adhan2 [HighLatitudeRule]
 * - Per-prayer manual minute offsets via [PrayerAdjustments]
 * - Exact UTC epoch millisecond outputs immune to DST boundary ambiguity
 */
class PrayerTimeCalculator {

    fun calculate(request: PrayerCalculationRequest): PrayerTime {
        val lat = request.latitude.coerceIn(-65.0, 65.0)
        val lon = request.longitude.coerceIn(-180.0, 180.0)
        val alt = request.altitudeMeters.coerceIn(0.0, 9_000.0)

        val hijri = com.example.domain.hijri.UmmAlQuraCalendar.fromGregorian(
            date = request.date,
            offsetDays = request.hijriOffsetDays,
        )

        val coordinates = Coordinates(latitude = lat, longitude = lon)
        val dateComponents = DateComponents(
            year = request.date.year,
            month = request.date.month,
            day = request.date.day,
        )

        val baseParams = request.calculationMethod.toAdhanMethod().parameters
        val effectiveIshaInterval = when {
            request.calculationMethod == CalculationMethod.UMM_AL_QURA && hijri.isRamadan -> 120
            else -> baseParams.ishaInterval
        }

        val adj = request.adjustments
        val highLatRule = if (kotlin.math.abs(lat) > 48.0) {
            HighLatitudeRule.SEVENTH_OF_THE_NIGHT
        } else {
            HighLatitudeRule.MIDDLE_OF_THE_NIGHT
        }
        val parameters = baseParams.copy(
            madhab = request.asrMadhab.toAdhanMadhab(),
            ishaInterval = effectiveIshaInterval,
            highLatitudeRule = highLatRule,
            prayerAdjustments = PrayerAdjustments(
                fajr = adj.fajr,
                sunrise = adj.sunrise,
                dhuhr = adj.dhuhr,
                asr = adj.asr,
                maghrib = adj.maghrib,
                isha = adj.isha,
            ),
        )

        val adhanTimes = PrayerTimes(
            coordinates = coordinates,
            dateComponents = dateComponents,
            calculationParameters = parameters,
        )

        // Optional geometric horizon dip correction (opt-in only; disabled by default for inland plateau cities)
        val elevationShiftMs = if (request.applyElevationDip) {
            computeHorizonDipShiftMs(latitude = lat, altitudeMeters = alt)
        } else {
            0L
        }

        val fajrEpochMs = adhanTimes.fajr.toEpochMilliseconds()
        val sunriseEpochMs = adhanTimes.sunrise.toEpochMilliseconds() - elevationShiftMs
        val dhuhrEpochMs = adhanTimes.dhuhr.toEpochMilliseconds()
        val asrEpochMs = adhanTimes.asr.toEpochMilliseconds()
        val maghribEpochMs = adhanTimes.maghrib.toEpochMilliseconds() + elevationShiftMs
        val ishaEpochMs = if (effectiveIshaInterval > 0) {
            // Preserve exact fixed interval after elevation-adjusted Maghrib (e.g., Umm Al-Qura / Qatar)
            maghribEpochMs + effectiveIshaInterval * 60_000L + (adj.isha - adj.maghrib) * 60_000L
        } else {
            adhanTimes.isha.toEpochMilliseconds()
        }

        val dateIso = request.date.toIsoString()
        val scheduleKey = PrayerRepository.buildScheduleKey(
            dateIso = dateIso,
            cityId = request.cityId,
            calculationMethod = request.calculationMethod,
            asrMadhab = request.asrMadhab,
        )

        return PrayerTime(
            scheduleKey = scheduleKey,
            dateIso = dateIso,
            cityId = request.cityId,
            cityNameAr = request.cityNameAr,
            timeZoneId = request.timeZoneId,
            latitude = request.latitude,
            longitude = request.longitude,
            altitudeMeters = request.altitudeMeters,
            calculationMethod = request.calculationMethod.name,
            asrMadhab = request.asrMadhab.name,
            fajrEpochMs = fajrEpochMs,
            sunriseEpochMs = sunriseEpochMs,
            dhuhrEpochMs = dhuhrEpochMs,
            asrEpochMs = asrEpochMs,
            maghribEpochMs = maghribEpochMs,
            ishaEpochMs = ishaEpochMs,
            hijriYear = hijri.year,
            hijriMonth = hijri.month,
            hijriDay = hijri.day,
            computedAtEpochMs = request.computedAtEpochMs,
        )
    }

    fun calculateForPreferences(
        date: CalendarDate,
        preferences: UserPreferences,
        computedAtEpochMs: Long = System.currentTimeMillis(),
    ): PrayerTime = calculate(
        PrayerCalculationRequest(
            date = date,
            cityId = preferences.cityId,
            cityNameAr = preferences.cityNameAr,
            latitude = preferences.latitude,
            longitude = preferences.longitude,
            altitudeMeters = preferences.altitudeMeters,
            timeZoneId = preferences.timeZoneId,
            calculationMethod = preferences.calculationMethod,
            asrMadhab = preferences.asrMadhab,
            adjustments = preferences.adjustments,
            hijriOffsetDays = preferences.hijriOffsetDays,
            applyElevationDip = preferences.applyElevationDip,
            computedAtEpochMs = computedAtEpochMs,
        ),
    )

    fun calculateForCity(
        date: CalendarDate,
        city: CityInfo,
        method: CalculationMethod = city.recommendedMethod,
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        hijriOffsetDays: Int = 0,
        applyElevationDip: Boolean = false,
        computedAtEpochMs: Long = System.currentTimeMillis(),
    ): PrayerTime = calculate(
        PrayerCalculationRequest(
            date = date,
            cityId = city.id,
            cityNameAr = city.nameAr,
            latitude = city.latitude,
            longitude = city.longitude,
            altitudeMeters = city.altitudeMeters,
            timeZoneId = city.timeZoneId,
            calculationMethod = method,
            asrMadhab = madhab,
            adjustments = adjustments,
            hijriOffsetDays = hijriOffsetDays,
            applyElevationDip = applyElevationDip,
            computedAtEpochMs = computedAtEpochMs,
        ),
    )

    private fun computeHorizonDipShiftMs(latitude: Double, altitudeMeters: Double): Long {
        if (altitudeMeters <= 0.0) return 0L
        val dipDegrees = 0.0347 * sqrt(max(0.0, altitudeMeters))
        val cosLat = cos(latitude * PI / 180.0).coerceAtLeast(0.25)
        val shiftMinutes = (dipDegrees * 4.0) / cosLat
        return (shiftMinutes * 60_000.0).roundToLong()
    }

    private fun CalculationMethod.toAdhanMethod(): AdhanMethod = when (this) {
        CalculationMethod.EGYPTIAN -> AdhanMethod.EGYPTIAN
        CalculationMethod.UMM_AL_QURA -> AdhanMethod.UMM_AL_QURA
        CalculationMethod.MUSLIM_WORLD_LEAGUE -> AdhanMethod.MUSLIM_WORLD_LEAGUE
        CalculationMethod.KARACHI -> AdhanMethod.KARACHI
        CalculationMethod.ISNA -> AdhanMethod.NORTH_AMERICA
        CalculationMethod.DUBAI -> AdhanMethod.DUBAI
        CalculationMethod.KUWAIT -> AdhanMethod.KUWAIT
        CalculationMethod.QATAR -> AdhanMethod.QATAR
        CalculationMethod.TURKEY -> AdhanMethod.TURKEY
        CalculationMethod.SINGAPORE -> AdhanMethod.SINGAPORE
    }

    private fun AsrMadhab.toAdhanMadhab(): Madhab = when (this) {
        AsrMadhab.SHAFI -> Madhab.SHAFI
        AsrMadhab.HANAFI -> Madhab.HANAFI
    }

    companion object {
        fun resolveNextPrayer(
            today: PrayerTime?,
            tomorrow: PrayerTime?,
            nowEpochMs: Long = System.currentTimeMillis(),
            includeSunrise: Boolean = false,
        ): NextPrayerInfo? {
            if (today == null) return null

            val todayEntries = buildList {
                add(PrayerType.FAJR to today.fajrEpochMs)
                if (includeSunrise) add(PrayerType.SUNRISE to today.sunriseEpochMs)
                add(PrayerType.DHUHR to today.dhuhrEpochMs)
                add(PrayerType.ASR to today.asrEpochMs)
                add(PrayerType.MAGHRIB to today.maghribEpochMs)
                add(PrayerType.ISHA to today.ishaEpochMs)
            }

            val upcomingToday = todayEntries.firstOrNull { (_, epoch) -> epoch > nowEpochMs }
            if (upcomingToday != null) {
                return NextPrayerInfo(
                    prayerType = upcomingToday.first,
                    epochMs = upcomingToday.second,
                    remainingMs = (upcomingToday.second - nowEpochMs).coerceAtLeast(0L),
                    isTomorrow = false,
                )
            }

            val tomorrowFajr = tomorrow?.fajrEpochMs ?: (today.fajrEpochMs + 86_400_000L)
            return NextPrayerInfo(
                prayerType = PrayerType.FAJR,
                epochMs = tomorrowFajr,
                remainingMs = (tomorrowFajr - nowEpochMs).coerceAtLeast(0L),
                isTomorrow = true,
            )
        }

        fun formatTimeArabic12h(epochMs: Long, timeZoneId: String): String {
            val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
            val formatter = SimpleDateFormat("hh:mm a", Locale.US).apply {
                timeZone = tz
            }
            val raw = formatter.format(Date(epochMs))
            return raw.replace("AM", "ص").replace("PM", "م")
        }

        fun formatTime24h(epochMs: Long, timeZoneId: String): String {
            val tz = CalendarDate.resolveSafeTimeZone(timeZoneId)
            val formatter = SimpleDateFormat("HH:mm", Locale.US).apply {
                timeZone = tz
            }
            return formatter.format(Date(epochMs))
        }

        fun formatCountdown(remainingMs: Long): String {
            val totalSeconds = (remainingMs.coerceAtLeast(0L)) / 1_000L
            val hours = totalSeconds / 3_600L
            val minutes = (totalSeconds % 3_600L) / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }
}
