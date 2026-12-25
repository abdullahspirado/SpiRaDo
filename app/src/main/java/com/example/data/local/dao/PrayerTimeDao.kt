package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.PrayerTime
import kotlinx.coroutines.flow.Flow

@Dao
interface PrayerTimeDao {
    // --- Basic CRUD for PrayerTime ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayerTime(prayerTime: PrayerTime)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayerTimes(prayerTimes: List<PrayerTime>)

    @Query("SELECT * FROM prayer_times ORDER BY date_iso ASC")
    fun observeAllPrayerTimes(): Flow<List<PrayerTime>>

    @Query("SELECT * FROM prayer_times WHERE schedule_key = :scheduleKey LIMIT 1")
    fun observePrayerTime(scheduleKey: String): Flow<PrayerTime?>

    @Query("SELECT * FROM prayer_times WHERE schedule_key = :scheduleKey LIMIT 1")
    suspend fun getPrayerTime(scheduleKey: String): PrayerTime?

    @Query(
        "SELECT * FROM prayer_times " +
            "WHERE city_id = :cityId AND calculation_method = :calculationMethod AND asr_madhab = :asrMadhab " +
            "AND date_iso BETWEEN :startDateIso AND :endDateIso " +
            "ORDER BY date_iso ASC",
    )
    fun observePrayerTimesInRange(
        cityId: String,
        calculationMethod: String,
        asrMadhab: String,
        startDateIso: String,
        endDateIso: String,
    ): Flow<List<PrayerTime>>

    @Query("SELECT COUNT(*) FROM prayer_times")
    suspend fun getPrayerTimeCount(): Int

    @Update
    suspend fun updatePrayerTime(prayerTime: PrayerTime)

    @Delete
    suspend fun deletePrayerTime(prayerTime: PrayerTime)

    @Query("DELETE FROM prayer_times WHERE schedule_key = :scheduleKey")
    suspend fun deletePrayerTimeByKey(scheduleKey: String)

    @Query("DELETE FROM prayer_times WHERE date_iso < :cutoffDateIso")
    suspend fun deletePrayerTimesOlderThan(cutoffDateIso: String)

    // --- Per-Prayer Alert Configs ---
    @Query("SELECT * FROM prayer_alert_configs ORDER BY sort_order ASC")
    fun observeAlertConfigs(): Flow<List<PrayerAlertConfigEntity>>

    @Query("SELECT * FROM prayer_alert_configs ORDER BY sort_order ASC")
    suspend fun getAlertConfigsOnce(): List<PrayerAlertConfigEntity>

    @Query("SELECT COUNT(*) FROM prayer_alert_configs")
    suspend fun getAlertConfigCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlertConfigs(configs: List<PrayerAlertConfigEntity>)

    @Update
    suspend fun updateAlertConfig(config: PrayerAlertConfigEntity)

    @Query("UPDATE prayer_alert_configs SET enabled = :enabled WHERE prayer_key = :prayerKey")
    suspend fun setPrayerAlertEnabled(prayerKey: String, enabled: Boolean)

    @Query("UPDATE prayer_alert_configs SET minute_offset = :minuteOffset WHERE prayer_key = :prayerKey")
    suspend fun setPrayerMinuteOffset(prayerKey: String, minuteOffset: Int)
}
