package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.Athkar
import com.example.data.local.entities.AthkarProgressEntity
import com.example.data.local.entities.AthkarReadingPositionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AthkarDao {
    // --- Basic CRUD for Athkar ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAthkar(item: Athkar)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAthkarIfAbsent(items: List<Athkar>)

    @Query("SELECT * FROM athkar ORDER BY category ASC, sort_order ASC")
    fun observeAllAthkar(): Flow<List<Athkar>>

    @Query("SELECT * FROM athkar WHERE id = :id LIMIT 1")
    suspend fun getAthkarById(id: String): Athkar?

    @Query("SELECT * FROM athkar WHERE category = :category ORDER BY sort_order ASC")
    fun observeAthkarByCategory(category: String): Flow<List<Athkar>>

    @Query("SELECT * FROM athkar WHERE is_favorite = 1 ORDER BY category ASC, sort_order ASC")
    fun observeFavoriteAthkar(): Flow<List<Athkar>>

    @Query(
        "SELECT * FROM athkar " +
            "WHERE text_ar LIKE '%' || :query || '%' OR source_and_grade_ar LIKE '%' || :query || '%' " +
            "ORDER BY category ASC, sort_order ASC",
    )
    fun searchAthkar(query: String): Flow<List<Athkar>>

    @Query("SELECT COUNT(*) FROM athkar")
    suspend fun getAthkarCount(): Int

    @Update
    suspend fun updateAthkar(item: Athkar)

    @Query("UPDATE athkar SET is_favorite = :isFavorite WHERE id = :id")
    suspend fun setAthkarFavorite(id: String, isFavorite: Boolean)

    @Delete
    suspend fun deleteAthkar(item: Athkar)

    @Query("DELETE FROM athkar WHERE id = :id")
    suspend fun deleteAthkarById(id: String)

    // --- Daily Progress & Reading Position ---
    @Query("SELECT * FROM athkar_progress WHERE date_iso = :dateIso AND category = :category")
    fun observeProgressForCategory(dateIso: String, category: String): Flow<List<AthkarProgressEntity>>

    @Query("SELECT * FROM athkar_progress WHERE date_iso = :dateIso")
    fun observeProgressForDate(dateIso: String): Flow<List<AthkarProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: AthkarProgressEntity)

    @Query("DELETE FROM athkar_progress WHERE date_iso = :dateIso AND category = :category")
    suspend fun resetCategoryProgressForDate(dateIso: String, category: String)

    @Query("SELECT * FROM athkar_reading_positions WHERE category = :category LIMIT 1")
    fun observeReadingPosition(category: String): Flow<AthkarReadingPositionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingPosition(position: AthkarReadingPositionEntity)
}
