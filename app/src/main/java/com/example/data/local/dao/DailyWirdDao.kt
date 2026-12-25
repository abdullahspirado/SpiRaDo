package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.WirdDailyLogEntity
import com.example.data.local.entities.WirdStreakDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyWirdDao {
    // --- Basic CRUD for DailyWird ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWirdItem(item: DailyWird): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWirdItems(items: List<DailyWird>)

    @Query("SELECT * FROM daily_wird ORDER BY sort_order ASC, id ASC")
    fun observeWirdItems(): Flow<List<DailyWird>>

    @Query("SELECT * FROM daily_wird ORDER BY sort_order ASC, id ASC")
    suspend fun getWirdItemsOnce(): List<DailyWird>

    @Query("SELECT * FROM daily_wird WHERE id = :id LIMIT 1")
    suspend fun getWirdItemById(id: Long): DailyWird?

    @Query("SELECT COUNT(*) FROM daily_wird")
    suspend fun getWirdItemCount(): Int

    @Update
    suspend fun updateWirdItem(item: DailyWird)

    @Delete
    suspend fun deleteWirdItem(item: DailyWird)

    @Query("DELETE FROM daily_wird WHERE id = :id")
    suspend fun deleteWirdItem(id: Long)

    // --- Daily Logs & 80% Streak Tracking ---
    @Query("SELECT * FROM wird_daily_logs WHERE date_iso = :dateIso")
    fun observeDailyLogs(dateIso: String): Flow<List<WirdDailyLogEntity>>

    @Query("SELECT * FROM wird_daily_logs WHERE date_iso = :dateIso")
    suspend fun getDailyLogsOnce(dateIso: String): List<WirdDailyLogEntity>

    @Query("SELECT * FROM wird_daily_logs WHERE date_iso = :dateIso AND wird_item_id = :wirdItemId LIMIT 1")
    suspend fun getDailyLogForItem(dateIso: String, wirdItemId: Long): WirdDailyLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyLog(log: WirdDailyLogEntity)

    @Query("DELETE FROM wird_daily_logs WHERE wird_item_id = :wirdItemId")
    suspend fun deleteLogsForItem(wirdItemId: Long)

    @Query("SELECT * FROM wird_streak_days ORDER BY date_iso DESC")
    fun observeStreakDays(): Flow<List<WirdStreakDayEntity>>

    @Query("SELECT * FROM wird_streak_days WHERE qualifies_for_streak = 1 ORDER BY date_iso DESC")
    suspend fun getQualifiedStreakDaysOnce(): List<WirdStreakDayEntity>

    @Query("SELECT * FROM wird_streak_days WHERE date_iso = :dateIso LIMIT 1")
    suspend fun getStreakDay(dateIso: String): WirdStreakDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreakDay(day: WirdStreakDayEntity)
}
