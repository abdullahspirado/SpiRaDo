package com.example.data.repository

import android.content.Context
import com.example.data.local.dao.AthkarDao
import com.example.data.local.dao.FavoriteDao
import com.example.data.local.entities.AthkarProgressEntity
import com.example.data.local.entities.AthkarReadingPositionEntity
import com.example.data.local.entities.FavoriteEntity
import com.example.domain.adhkar.HisnAlMuslimConstants
import com.example.domain.adhkar.HisnAlMuslimDocument
import com.example.domain.adhkar.HisnAlMuslimParser
import com.example.domain.adhkar.HisnDhikr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 100% offline Hisn Al-Muslim repository.
 * Reads all Adhkar exclusively from the bundled `assets/adhkar_hisn_almuslim.json` file
 * without any network access or text modification, and persists daily countdown progress,
 * reading positions, and favorites locally in Room.
 */
class HisnAlMuslimRepository(
    context: Context,
    private val athkarDao: AthkarDao,
    private val favoriteDao: FavoriteDao,
) {
    private val appContext = context.applicationContext
    private val loadMutex = Mutex()

    @Volatile
    private var cachedDocument: HisnAlMuslimDocument? = null

    suspend fun loadDocument(): HisnAlMuslimDocument {
        cachedDocument?.let { return it }
        return loadMutex.withLock {
            cachedDocument?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val rawJson = appContext.assets
                    .open(HisnAlMuslimConstants.ASSET_FILE)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                HisnAlMuslimParser.parseJson(rawJson).also { cachedDocument = it }
            }
        }
    }

    fun observeProgressForDate(dateIso: String): Flow<List<AthkarProgressEntity>> =
        athkarDao.observeProgressForDate(dateIso)

    fun observeProgressForCategory(
        dateIso: String,
        categoryKey: String,
    ): Flow<List<AthkarProgressEntity>> = athkarDao.observeProgressForCategory(dateIso, categoryKey)

    suspend fun saveDhikrProgress(
        dateIso: String,
        dhikr: HisnDhikr,
        completedCount: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        athkarDao.upsertProgress(
            AthkarProgressEntity(
                dateIso = dateIso,
                athkarId = dhikr.uniqueId,
                category = dhikr.categoryKey,
                completedCount = completedCount.coerceIn(0, dhikr.count.coerceAtLeast(1)),
                targetCount = dhikr.count.coerceAtLeast(1),
                updatedAtEpochMs = nowEpochMs,
            ),
        )
    }

    suspend fun resetCategoryProgress(dateIso: String, categoryKey: String) {
        athkarDao.resetCategoryProgressForDate(dateIso, categoryKey)
    }

    fun observeReadingPosition(categoryKey: String): Flow<AthkarReadingPositionEntity?> =
        athkarDao.observeReadingPosition(categoryKey)

    suspend fun saveReadingPosition(
        categoryKey: String,
        lastDhikrId: String,
        lastIndex: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        athkarDao.upsertReadingPosition(
            AthkarReadingPositionEntity(
                category = categoryKey,
                lastAthkarId = lastDhikrId,
                lastIndex = lastIndex.coerceAtLeast(0),
                updatedAtEpochMs = nowEpochMs,
            ),
        )
    }

    fun observeFavoriteDhikrIds(): Flow<Set<String>> =
        favoriteDao.observeFavoritesByCategory(HisnAlMuslimConstants.FAVORITE_CATEGORY_KEY)
            .map { list -> list.map { it.itemId }.toSet() }

    suspend fun toggleFavorite(
        dhikr: HisnDhikr,
        categoryNameAr: String,
        isFavorite: Boolean,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        val compositeKey = "${HisnAlMuslimConstants.FAVORITE_CATEGORY_KEY}:${dhikr.uniqueId}"
        if (isFavorite) {
            favoriteDao.upsertFavorite(
                FavoriteEntity(
                    compositeKey = compositeKey,
                    category = HisnAlMuslimConstants.FAVORITE_CATEGORY_KEY,
                    itemId = dhikr.uniqueId,
                    titleAr = categoryNameAr,
                    createdAtEpochMs = nowEpochMs,
                ),
            )
        } else {
            favoriteDao.removeFavorite(compositeKey)
        }
    }
}
