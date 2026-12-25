package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.FavoriteEntity
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.data.local.entities.TasbeehItemEntity
import com.example.data.local.entities.TasbeehLogEntity
import com.example.data.local.entities.VideoCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TasbeehDao {
    @Query("SELECT * FROM tasbeeh_items ORDER BY sortOrder ASC, id ASC")
    fun observeTasbeehItems(): Flow<List<TasbeehItemEntity>>

    @Query("SELECT * FROM tasbeeh_items WHERE id = :id LIMIT 1")
    suspend fun getTasbeehItemById(id: Long): TasbeehItemEntity?

    @Query("SELECT COUNT(*) FROM tasbeeh_items")
    suspend fun getTasbeehCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasbeehItem(item: TasbeehItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasbeehItems(items: List<TasbeehItemEntity>)

    @Update
    suspend fun updateTasbeehItem(item: TasbeehItemEntity)

    @Query("DELETE FROM tasbeeh_items WHERE id = :id")
    suspend fun deleteTasbeehItem(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: TasbeehLogEntity)

    @Update
    suspend fun updateLog(log: TasbeehLogEntity)

    @Query(
        "SELECT * FROM tasbeeh_logs WHERE dateIso = :dateIso AND tasbeehItemId = :tasbeehItemId " +
            "ORDER BY timestampEpochMs DESC LIMIT 1",
    )
    suspend fun findLogForDateAndItem(dateIso: String, tasbeehItemId: Long): TasbeehLogEntity?

    @Query("SELECT * FROM tasbeeh_logs ORDER BY timestampEpochMs DESC LIMIT 100")
    fun observeRecentLogs(): Flow<List<TasbeehLogEntity>>

    @Query("SELECT COALESCE(SUM(countAdded), 0) FROM tasbeeh_logs WHERE dateIso = :dateIso")
    fun observeTodayTotalCount(dateIso: String): Flow<Int>
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY createdAtEpochMs DESC")
    fun observeAllFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE category = :category ORDER BY createdAtEpochMs DESC")
    fun observeFavoritesByCategory(category: String): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE compositeKey = :compositeKey")
    suspend fun removeFavorite(compositeKey: String)
}

@Dao
interface QuranBookmarkDao {
    @Query("SELECT * FROM quran_bookmarks ORDER BY createdAtEpochMs DESC")
    fun observeBookmarks(): Flow<List<QuranBookmarkEntity>>

    @Query("SELECT * FROM quran_bookmarks WHERE surahNumber = :surahNumber AND ayahNumber = :ayahNumber LIMIT 1")
    suspend fun findBookmark(surahNumber: Int, ayahNumber: Int): QuranBookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: QuranBookmarkEntity): Long

    @Query("DELETE FROM quran_bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("DELETE FROM quran_bookmarks WHERE surahNumber = :surahNumber AND ayahNumber = :ayahNumber")
    suspend fun deleteBookmarkByVerse(surahNumber: Int, ayahNumber: Int)
}

@Dao
interface VideoCacheDao {
    @Query("SELECT * FROM video_cache ORDER BY sortOrder ASC")
    fun observeCachedVideos(): Flow<List<VideoCacheEntity>>

    @Query("SELECT MAX(fetchedAtEpochMs) FROM video_cache")
    suspend fun getLastFetchTimestamp(): Long?

    @Query("DELETE FROM video_cache")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(videos: List<VideoCacheEntity>)
}
