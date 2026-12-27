package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.SelfReflectionEntity
import kotlinx.coroutines.flow.Flow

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
