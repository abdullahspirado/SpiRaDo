package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.HudaDailyStepEntity
import com.example.data.local.entities.SelfReflectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HudaStepDao {
    @Query("SELECT * FROM huda_daily_steps WHERE dateIso = :dateIso ORDER BY slotIndex ASC, id ASC")
    fun observeStepsForDate(dateIso: String): Flow<List<HudaDailyStepEntity>>

    @Query("SELECT * FROM huda_daily_steps WHERE dateIso = :dateIso ORDER BY slotIndex ASC, id ASC")
    suspend fun getStepsForDateOnce(dateIso: String): List<HudaDailyStepEntity>

    @Query("SELECT * FROM huda_daily_steps WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HudaDailyStepEntity?

    @Query("SELECT * FROM huda_daily_steps ORDER BY dateIso DESC, slotIndex ASC, id ASC")
    fun observeAllSteps(): Flow<List<HudaDailyStepEntity>>

    @Query("SELECT * FROM huda_daily_steps WHERE dateIso <= :maxDateIso ORDER BY dateIso DESC, slotIndex ASC, id ASC")
    fun observeStepsUpTo(maxDateIso: String): Flow<List<HudaDailyStepEntity>>

    @Query("SELECT * FROM huda_daily_steps WHERE dateIso >= :fromDateIso AND dateIso <= :toDateIso ORDER BY dateIso DESC, slotIndex ASC")
    fun observeStepsInRange(fromDateIso: String, toDateIso: String): Flow<List<HudaDailyStepEntity>>

    @Query("SELECT * FROM huda_daily_steps WHERE dateIso >= :fromDateIso AND dateIso <= :toDateIso")
    suspend fun getStepsInRangeOnce(fromDateIso: String, toDateIso: String): List<HudaDailyStepEntity>

    @Query("SELECT DISTINCT stepId FROM huda_daily_steps WHERE dateIso >= :sinceDateIso")
    suspend fun getRecentStepIdsSince(sinceDateIso: String): List<String>

    @Query("SELECT COUNT(*) FROM huda_daily_steps WHERE status = 'COMPLETED'")
    fun observeTotalCompletedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStep(step: HudaDailyStepEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSteps(steps: List<HudaDailyStepEntity>)

    @Update
    suspend fun updateStep(step: HudaDailyStepEntity)

    @Query("DELETE FROM huda_daily_steps WHERE id = :id")
    suspend fun deleteStepById(id: Long)

    @Query("DELETE FROM huda_daily_steps WHERE dateIso = :dateIso AND stepId = :stepId AND status = 'PENDING'")
    suspend fun deletePendingStepForDateAndStepId(dateIso: String, stepId: String)
}

@Dao
interface SelfReflectionDao {
    @Query("SELECT * FROM self_reflections ORDER BY dateIso DESC")
    fun observeAllReflections(): Flow<List<SelfReflectionEntity>>

    @Query("SELECT * FROM self_reflections WHERE dateIso = :dateIso LIMIT 1")
    fun observeReflectionForDate(dateIso: String): Flow<SelfReflectionEntity?>

    @Query("SELECT * FROM self_reflections WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getReflectionForDateOnce(dateIso: String): SelfReflectionEntity?

    @Query("SELECT * FROM self_reflections WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SelfReflectionEntity?

    @Query("SELECT * FROM self_reflections WHERE dateIso >= :fromDateIso AND dateIso <= :toDateIso ORDER BY dateIso DESC")
    fun observeReflectionsInRange(fromDateIso: String, toDateIso: String): Flow<List<SelfReflectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReflection(reflection: SelfReflectionEntity): Long

    @Update
    suspend fun updateReflection(reflection: SelfReflectionEntity)

    @Query("DELETE FROM self_reflections WHERE id = :id")
    suspend fun deleteReflectionById(id: Long)
}
