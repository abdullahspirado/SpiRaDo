package com.example.domain.prayer

import com.example.data.local.dao.PrayerTimeDao
import com.example.data.local.entities.PrayerTime
import com.example.data.location.LocationCityMatcher
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityInfo
import com.example.domain.model.PrayerMinuteAdjustments
import com.example.domain.model.UserPreferences
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Coordinates-driven prayer times calculation and Room persistence service.
 *
 * Uses the Batoul Apps Adhan2 Kotlin library (via [PrayerTimeCalculator]) to compute
 * astronomical prayer times for any geographic coordinates or city and stores the
 * resulting [PrayerTime] rows directly in the local Room `prayer_times` table.
 */
class PrayerCalculatorService(
    private val prayerTimeDao: PrayerTimeDao,
    private val calculator: PrayerTimeCalculator = PrayerTimeCalculator(),
) {

    /**
     * Calculates prayer times for the given geographic coordinates on [date] and stores
     * the computed [PrayerTime] record in Room.
     */
    suspend fun calculateAndStore(
        latitude: Double,
        longitude: Double,
        date: CalendarDate = CalendarDate.todayIn(TimeZone.getDefault().id),
        altitudeMeters: Double = 0.0,
        timeZoneId: String = TimeZone.getDefault().id,
        method: CalculationMethod? = null,
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        cityId: String? = null,
        cityNameAr: String? = null,
        hijriOffsetDays: Int = 0,
        applyElevationDip: Boolean = false,
        computedAtEpochMs: Long = System.currentTimeMillis(),
    ): PrayerTime = withContext(Dispatchers.IO) {
        val resolved = LocationCityMatcher.resolveCoordinates(
            latitude = latitude,
            longitude = longitude,
            altitudeMeters = altitudeMeters,
            deviceTimeZoneId = timeZoneId,
            geocodedCityName = cityNameAr,
        )

        val computed = calculator.calculate(
            PrayerCalculationRequest(
                date = date,
                cityId = cityId?.takeIf { it.isNotBlank() } ?: resolved.cityId,
                cityNameAr = cityNameAr?.takeIf { it.isNotBlank() } ?: resolved.cityNameAr,
                latitude = resolved.latitude,
                longitude = resolved.longitude,
                altitudeMeters = resolved.altitudeMeters,
                timeZoneId = resolved.timeZoneId,
                calculationMethod = method ?: resolved.recommendedMethod,
                asrMadhab = madhab,
                adjustments = adjustments,
                hijriOffsetDays = hijriOffsetDays,
                applyElevationDip = applyElevationDip,
                computedAtEpochMs = computedAtEpochMs,
            ),
        )

        prayerTimeDao.upsertPrayerTime(computed)
        computed
    }

    /**
     * Calculates and stores a continuous multi-day window of prayer times for the given
     * coordinates starting at [startDate] (inclusive) into Room in a single batch upsert.
     */
    suspend fun calculateAndStoreForDays(
        latitude: Double,
        longitude: Double,
        startDate: CalendarDate = CalendarDate.todayIn(TimeZone.getDefault().id),
        daysCount: Int = 30,
        altitudeMeters: Double = 0.0,
        timeZoneId: String = TimeZone.getDefault().id,
        method: CalculationMethod? = null,
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        cityId: String? = null,
        cityNameAr: String? = null,
        hijriOffsetDays: Int = 0,
        applyElevationDip: Boolean = false,
        computedAtEpochMs: Long = System.currentTimeMillis(),
    ): List<PrayerTime> = withContext(Dispatchers.IO) {
        val safeCount = daysCount.coerceIn(1, 90)
        val resolved = LocationCityMatcher.resolveCoordinates(
            latitude = latitude,
            longitude = longitude,
            altitudeMeters = altitudeMeters,
            deviceTimeZoneId = timeZoneId,
            geocodedCityName = cityNameAr,
        )
        val resolvedCityId = cityId?.takeIf { it.isNotBlank() } ?: resolved.cityId
        val resolvedCityName = cityNameAr?.takeIf { it.isNotBlank() } ?: resolved.cityNameAr
        val resolvedMethod = method ?: resolved.recommendedMethod

        val schedules = (0 until safeCount).map { offset ->
            calculator.calculate(
                PrayerCalculationRequest(
                    date = startDate.plusDays(offset),
                    cityId = resolvedCityId,
                    cityNameAr = resolvedCityName,
                    latitude = resolved.latitude,
                    longitude = resolved.longitude,
                    altitudeMeters = resolved.altitudeMeters,
                    timeZoneId = resolved.timeZoneId,
                    calculationMethod = resolvedMethod,
                    asrMadhab = madhab,
                    adjustments = adjustments,
                    hijriOffsetDays = hijriOffsetDays,
                    applyElevationDip = applyElevationDip,
                    computedAtEpochMs = computedAtEpochMs,
                ),
            )
        }

        prayerTimeDao.upsertPrayerTimes(schedules)
        schedules
    }

    /**
     * Calculates and stores a single day's prayer times for a catalog [CityInfo] in Room.
     */
    suspend fun calculateAndStoreForCity(
        city: CityInfo,
        date: CalendarDate = CalendarDate.todayIn(city.timeZoneId),
        method: CalculationMethod = city.recommendedMethod,
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        hijriOffsetDays: Int = 0,
        computedAtEpochMs: Long = System.currentTimeMillis(),
    ): PrayerTime = withContext(Dispatchers.IO) {
        val computed = calculator.calculateForCity(
            date = date,
            city = city,
            method = method,
            madhab = madhab,
            adjustments = adjustments,
            hijriOffsetDays = hijriOffsetDays,
            computedAtEpochMs = computedAtEpochMs,
        )
        prayerTimeDao.upsertPrayerTime(computed)
        computed
    }

    /**
     * Calculates and stores a rolling offline window (yesterday through +[daysAhead] days)
     * for [preferences] in Room and prunes stale schedules older than 7 days.
     */
    suspend fun calculateAndStoreForPreferences(
        preferences: UserPreferences,
        daysAhead: Int = 30,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<PrayerTime> = withContext(Dispatchers.IO) {
        val today = CalendarDate.todayIn(preferences.timeZoneId, nowEpochMs)
        val count = daysAhead.coerceIn(1, 90)
        val schedules = (-1..count).map { offset ->
            calculator.calculateForPreferences(
                date = today.plusDays(offset),
                preferences = preferences,
                computedAtEpochMs = nowEpochMs,
            )
        }
        prayerTimeDao.upsertPrayerTimes(schedules)
        prayerTimeDao.deletePrayerTimesOlderThan(today.plusDays(-7).toIsoString())
        schedules
    }
}
