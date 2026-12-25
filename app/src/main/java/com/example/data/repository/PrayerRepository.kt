package com.example.data.repository

import com.example.data.local.dao.PrayerTimeDao
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.PrayerTime
import com.example.data.local.seed.NoorDefaultSeeder
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityInfo
import com.example.domain.model.PrayerMinuteAdjustments
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerCalculatorService
import com.example.domain.prayer.PrayerTimeCalculator
import java.util.TimeZone
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

interface PrayerRepository {
    val allPrayerTimes: Flow<List<PrayerTime>>
    val alertConfigs: Flow<List<PrayerAlertConfigEntity>>

    fun observePrayerTimeForDate(
        dateIso: String,
        cityId: String,
        calculationMethod: CalculationMethod,
        asrMadhab: AsrMadhab,
    ): Flow<PrayerTime?>

    fun observeActivePrayerTimeForDate(dateIso: String): Flow<PrayerTime?>

    fun observeActivePrayerTimesInRange(
        startDateIso: String,
        endDateIso: String,
    ): Flow<List<PrayerTime>>

    /**
     * Observes today's and tomorrow's [PrayerTime] records resolved in the active city's IANA timezone.
     */
    fun observeActiveTodayAndTomorrow(
        dateRefreshTrigger: Flow<Long> = flowOf(0L),
        nowEpochMsProvider: () -> Long = { System.currentTimeMillis() },
    ): Flow<Pair<PrayerTime?, PrayerTime?>>

    suspend fun getPrayerTimeForDate(
        dateIso: String,
        cityId: String,
        calculationMethod: CalculationMethod,
        asrMadhab: AsrMadhab,
    ): PrayerTime?

    suspend fun calculateAndStoreForDate(
        date: CalendarDate,
        preferences: UserPreferences,
    ): PrayerTime

    suspend fun calculateAndStoreForCity(
        date: CalendarDate,
        city: CityInfo,
        method: CalculationMethod = city.recommendedMethod,
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        hijriOffsetDays: Int = 0,
    ): PrayerTime

    suspend fun calculateAndStoreForCoordinates(
        date: CalendarDate,
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double = 0.0,
        timeZoneId: String = TimeZone.getDefault().id,
        locationNameAr: String? = null,
        method: CalculationMethod? = null,
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        hijriOffsetDays: Int = 0,
    ): PrayerTime

    /**
     * Calculates and stores a rolling offline window of prayer times (today + [daysAhead] days)
     * in Room based on the active [UserPreferences], pruning stale schedules older than 7 days.
     */
    suspend fun recalculateActiveSchedule(
        daysAhead: Int = 30,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<PrayerTime>

    suspend fun savePrayerTime(prayerTime: PrayerTime)

    suspend fun savePrayerTimes(prayerTimes: List<PrayerTime>)

    suspend fun updatePrayerTime(prayerTime: PrayerTime)

    suspend fun deletePrayerTime(prayerTime: PrayerTime)

    suspend fun pruneSchedulesOlderThan(cutoffDateIso: String)

    suspend fun setPrayerAlertEnabled(prayerKey: String, enabled: Boolean)

    suspend fun setPrayerMinuteOffset(prayerKey: String, minuteOffset: Int)

    suspend fun updateAlertConfig(config: PrayerAlertConfigEntity)

    suspend fun ensureDefaultAlertConfigs()

    companion object {
        fun buildScheduleKey(
            dateIso: String,
            cityId: String,
            calculationMethod: CalculationMethod,
            asrMadhab: AsrMadhab,
        ): String = "$dateIso|$cityId|${calculationMethod.name}|${asrMadhab.name}"
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultPrayerRepository(
    private val prayerTimeDao: PrayerTimeDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val calculator: PrayerTimeCalculator = PrayerTimeCalculator(),
    private val calculatorService: PrayerCalculatorService = PrayerCalculatorService(
        prayerTimeDao = prayerTimeDao,
        calculator = calculator,
    ),
) : PrayerRepository {

    override val allPrayerTimes: Flow<List<PrayerTime>> =
        prayerTimeDao.observeAllPrayerTimes()

    override val alertConfigs: Flow<List<PrayerAlertConfigEntity>> =
        prayerTimeDao.observeAlertConfigs()

    override fun observePrayerTimeForDate(
        dateIso: String,
        cityId: String,
        calculationMethod: CalculationMethod,
        asrMadhab: AsrMadhab,
    ): Flow<PrayerTime?> {
        val key = PrayerRepository.buildScheduleKey(
            dateIso = dateIso,
            cityId = cityId,
            calculationMethod = calculationMethod,
            asrMadhab = asrMadhab,
        )
        return prayerTimeDao.observePrayerTime(key)
    }

    override fun observeActivePrayerTimeForDate(dateIso: String): Flow<PrayerTime?> {
        return preferencesRepository.preferencesFlow.flatMapLatest { prefs ->
            observePrayerTimeForDate(
                dateIso = dateIso,
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
        }
    }

    override fun observeActivePrayerTimesInRange(
        startDateIso: String,
        endDateIso: String,
    ): Flow<List<PrayerTime>> {
        return preferencesRepository.preferencesFlow.flatMapLatest { prefs ->
            prayerTimeDao.observePrayerTimesInRange(
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod.name,
                asrMadhab = prefs.asrMadhab.name,
                startDateIso = startDateIso,
                endDateIso = endDateIso,
            )
        }
    }

    override fun observeActiveTodayAndTomorrow(
        dateRefreshTrigger: Flow<Long>,
        nowEpochMsProvider: () -> Long,
    ): Flow<Pair<PrayerTime?, PrayerTime?>> {
        return combine(preferencesRepository.preferencesFlow, dateRefreshTrigger) { prefs, _ ->
            prefs
        }.flatMapLatest { prefs ->
            val today = CalendarDate.todayIn(prefs.timeZoneId, nowEpochMsProvider())
            val tomorrow = today.plusDays(1)
            combine(
                observePrayerTimeForDate(
                    dateIso = today.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                ),
                observePrayerTimeForDate(
                    dateIso = tomorrow.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                ),
            ) { todaySchedule, tomorrowSchedule ->
                todaySchedule to tomorrowSchedule
            }
        }
    }

    override suspend fun getPrayerTimeForDate(
        dateIso: String,
        cityId: String,
        calculationMethod: CalculationMethod,
        asrMadhab: AsrMadhab,
    ): PrayerTime? {
        val key = PrayerRepository.buildScheduleKey(
            dateIso = dateIso,
            cityId = cityId,
            calculationMethod = calculationMethod,
            asrMadhab = asrMadhab,
        )
        return prayerTimeDao.getPrayerTime(key)
    }

    override suspend fun calculateAndStoreForDate(
        date: CalendarDate,
        preferences: UserPreferences,
    ): PrayerTime {
        return calculatorService.calculateAndStore(
            latitude = preferences.latitude,
            longitude = preferences.longitude,
            date = date,
            altitudeMeters = preferences.altitudeMeters,
            timeZoneId = preferences.timeZoneId,
            method = preferences.calculationMethod,
            madhab = preferences.asrMadhab,
            adjustments = preferences.adjustments,
            cityId = preferences.cityId,
            cityNameAr = preferences.cityNameAr,
            hijriOffsetDays = preferences.hijriOffsetDays,
            applyElevationDip = preferences.applyElevationDip,
        )
    }

    override suspend fun calculateAndStoreForCity(
        date: CalendarDate,
        city: CityInfo,
        method: CalculationMethod,
        madhab: AsrMadhab,
        adjustments: PrayerMinuteAdjustments,
        hijriOffsetDays: Int,
    ): PrayerTime = calculatorService.calculateAndStoreForCity(
        city = city,
        date = date,
        method = method,
        madhab = madhab,
        adjustments = adjustments,
        hijriOffsetDays = hijriOffsetDays,
    )

    override suspend fun calculateAndStoreForCoordinates(
        date: CalendarDate,
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double,
        timeZoneId: String,
        locationNameAr: String?,
        method: CalculationMethod?,
        madhab: AsrMadhab,
        adjustments: PrayerMinuteAdjustments,
        hijriOffsetDays: Int,
    ): PrayerTime = calculatorService.calculateAndStore(
        latitude = latitude,
        longitude = longitude,
        date = date,
        altitudeMeters = altitudeMeters,
        timeZoneId = timeZoneId,
        method = method,
        madhab = madhab,
        adjustments = adjustments,
        cityNameAr = locationNameAr,
        hijriOffsetDays = hijriOffsetDays,
    )

    override suspend fun recalculateActiveSchedule(
        daysAhead: Int,
        nowEpochMs: Long,
    ): List<PrayerTime> {
        val prefs = preferencesRepository.preferencesFlow.first()
        return calculatorService.calculateAndStoreForPreferences(
            preferences = prefs,
            daysAhead = daysAhead,
            nowEpochMs = nowEpochMs,
        )
    }

    override suspend fun savePrayerTime(prayerTime: PrayerTime) {
        prayerTimeDao.upsertPrayerTime(prayerTime)
    }

    override suspend fun savePrayerTimes(prayerTimes: List<PrayerTime>) {
        prayerTimeDao.upsertPrayerTimes(prayerTimes)
    }

    override suspend fun updatePrayerTime(prayerTime: PrayerTime) {
        prayerTimeDao.updatePrayerTime(prayerTime)
    }

    override suspend fun deletePrayerTime(prayerTime: PrayerTime) {
        prayerTimeDao.deletePrayerTime(prayerTime)
    }

    override suspend fun pruneSchedulesOlderThan(cutoffDateIso: String) {
        prayerTimeDao.deletePrayerTimesOlderThan(cutoffDateIso)
    }

    override suspend fun setPrayerAlertEnabled(prayerKey: String, enabled: Boolean) {
        prayerTimeDao.setPrayerAlertEnabled(prayerKey, enabled)
    }

    override suspend fun setPrayerMinuteOffset(prayerKey: String, minuteOffset: Int) {
        prayerTimeDao.setPrayerMinuteOffset(prayerKey, minuteOffset.coerceIn(-60, 60))
    }

    override suspend fun updateAlertConfig(config: PrayerAlertConfigEntity) {
        prayerTimeDao.updateAlertConfig(config)
    }

    override suspend fun ensureDefaultAlertConfigs() {
        if (prayerTimeDao.getAlertConfigCount() == 0) {
            prayerTimeDao.upsertAlertConfigs(NoorDefaultSeeder.defaultPrayerAlertConfigs)
        }
    }
}
