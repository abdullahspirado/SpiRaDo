package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.dao.AthkarDao
import com.example.data.local.dao.DailyWirdDao
import com.example.data.local.dao.PrayerTimeDao
import com.example.data.local.dao.TasbeehDao
import com.example.data.local.entities.Athkar
import com.example.data.local.entities.AthkarProgressEntity
import com.example.data.local.entities.AthkarReadingPositionEntity
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.PrayerTime
import com.example.data.local.entities.TasbeehItemEntity
import com.example.data.local.entities.WirdDailyLogEntity
import com.example.data.local.entities.WirdStreakDayEntity
import com.example.data.local.seed.NoorDefaultSeeder
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class NoorLocalRepository(
    private val database: AppDatabase,
    private val prayerTimeDao: PrayerTimeDao = database.prayerTimeDao(),
    private val athkarDao: AthkarDao = database.athkarDao(),
    private val dailyWirdDao: DailyWirdDao = database.dailyWirdDao(),
    private val tasbeehDao: TasbeehDao = database.tasbeehDao(),
) {
    // --- PrayerTime Offline Schedules & Alerts ---
    val prayerAlertConfigs: Flow<List<PrayerAlertConfigEntity>> =
        prayerTimeDao.observeAlertConfigs()

    fun observePrayerTime(scheduleKey: String): Flow<PrayerTime?> =
        prayerTimeDao.observePrayerTime(scheduleKey)

    fun observePrayerTimesInRange(
        cityId: String,
        calculationMethod: String,
        asrMadhab: String,
        startDateIso: String,
        endDateIso: String,
    ): Flow<List<PrayerTime>> =
        prayerTimeDao.observePrayerTimesInRange(
            cityId = cityId,
            calculationMethod = calculationMethod,
            asrMadhab = asrMadhab,
            startDateIso = startDateIso,
            endDateIso = endDateIso,
        )

    suspend fun savePrayerTime(prayerTime: PrayerTime) {
        prayerTimeDao.upsertPrayerTime(prayerTime)
    }

    suspend fun savePrayerTimes(prayerTimes: List<PrayerTime>) {
        prayerTimeDao.upsertPrayerTimes(prayerTimes)
    }

    suspend fun setPrayerAlertEnabled(prayerKey: String, enabled: Boolean) {
        prayerTimeDao.setPrayerAlertEnabled(prayerKey, enabled)
    }

    suspend fun updatePrayerAlertConfig(config: PrayerAlertConfigEntity) {
        prayerTimeDao.updateAlertConfig(config)
    }

    // --- Athkar Offline Catalog, Counters & Reading Position ---
    val allAthkar: Flow<List<Athkar>> = athkarDao.observeAllAthkar()

    fun observeAthkarByCategory(category: String): Flow<List<Athkar>> =
        athkarDao.observeAthkarByCategory(category)

    fun observeFavoriteAthkar(): Flow<List<Athkar>> =
        athkarDao.observeFavoriteAthkar()

    fun searchAthkar(query: String): Flow<List<Athkar>> =
        athkarDao.searchAthkar(query)

    fun observeAthkarProgress(dateIso: String, category: String): Flow<List<AthkarProgressEntity>> =
        athkarDao.observeProgressForCategory(dateIso, category)

    fun observeAthkarProgressForDate(dateIso: String): Flow<List<AthkarProgressEntity>> =
        athkarDao.observeProgressForDate(dateIso)

    suspend fun resetAthkarCategoryProgress(dateIso: String, category: String) {
        athkarDao.resetCategoryProgressForDate(dateIso, category)
    }

    fun observeAthkarReadingPosition(category: String): Flow<AthkarReadingPositionEntity?> =
        athkarDao.observeReadingPosition(category)

    suspend fun setAthkarFavorite(athkarId: String, isFavorite: Boolean) {
        athkarDao.setAthkarFavorite(athkarId, isFavorite)
    }

    suspend fun saveAthkarProgress(
        dateIso: String,
        athkarId: String,
        category: String,
        completedCount: Int,
        targetCount: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        athkarDao.upsertProgress(
            AthkarProgressEntity(
                dateIso = dateIso,
                athkarId = athkarId,
                category = category,
                completedCount = completedCount.coerceAtLeast(0),
                targetCount = targetCount.coerceAtLeast(1),
                updatedAtEpochMs = nowEpochMs,
            ),
        )
    }

    suspend fun saveAthkarReadingPosition(
        category: String,
        lastAthkarId: String,
        lastIndex: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        athkarDao.upsertReadingPosition(
            AthkarReadingPositionEntity(
                category = category,
                lastAthkarId = lastAthkarId,
                lastIndex = lastIndex.coerceAtLeast(0),
                updatedAtEpochMs = nowEpochMs,
            ),
        )
    }

    // --- DailyWird & 80% Streak Persistence ---
    val dailyWirdItems: Flow<List<DailyWird>> = dailyWirdDao.observeWirdItems()
    val wirdStreakDays: Flow<List<WirdStreakDayEntity>> = dailyWirdDao.observeStreakDays()

    fun observeWirdDailyLogs(dateIso: String): Flow<List<WirdDailyLogEntity>> =
        dailyWirdDao.observeDailyLogs(dateIso)

    suspend fun addDailyWird(titleAr: String, sourceNote: String, targetCount: Int): Long {
        val currentCount = dailyWirdDao.getWirdItemCount()
        return dailyWirdDao.insertWirdItem(
            DailyWird(
                titleAr = titleAr.trim(),
                sourceNote = sourceNote.trim(),
                targetCount = targetCount.coerceAtLeast(1),
                sortOrder = currentCount + 1,
                isDefault = false,
            ),
        )
    }

    suspend fun updateDailyWird(item: DailyWird) {
        dailyWirdDao.updateWirdItem(
            item.copy(
                titleAr = item.titleAr.trim(),
                targetCount = item.targetCount.coerceAtLeast(1),
            ),
        )
    }

    suspend fun deleteDailyWird(itemId: Long, recalculateDateIso: String? = null) {
        database.withTransaction {
            dailyWirdDao.deleteLogsForItem(itemId)
            dailyWirdDao.deleteWirdItem(itemId)
            if (recalculateDateIso != null) {
                recalculateDailyStreakLocked(recalculateDateIso, System.currentTimeMillis())
            }
        }
    }

    suspend fun recordWirdProgress(
        dateIso: String,
        wirdItemId: Long,
        newCompletedCount: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): WirdStreakDayEntity {
        return database.withTransaction {
            val items = dailyWirdDao.getWirdItemsOnce()
            val targetItem = items.firstOrNull { it.id == wirdItemId }
                ?: throw IllegalArgumentException("DailyWird item $wirdItemId not found")

            dailyWirdDao.upsertDailyLog(
                WirdDailyLogEntity(
                    dateIso = dateIso,
                    wirdItemId = wirdItemId,
                    completedCount = newCompletedCount.coerceAtLeast(0),
                    targetCountSnapshot = targetItem.targetCount,
                    updatedAtEpochMs = nowEpochMs,
                ),
            )
            recalculateDailyStreakLocked(dateIso, nowEpochMs)
        }
    }

    private suspend fun recalculateDailyStreakLocked(
        dateIso: String,
        nowEpochMs: Long,
    ): WirdStreakDayEntity {
        val items = dailyWirdDao.getWirdItemsOnce()
        val logsByItemId = dailyWirdDao.getDailyLogsOnce(dateIso).associateBy { it.wirdItemId }

        val targetTotal = items.sumOf { it.targetCount.coerceAtLeast(1) }
        val completedTotal = items.sumOf { item ->
            val raw = logsByItemId[item.id]?.completedCount ?: 0
            raw.coerceIn(0, item.targetCount.coerceAtLeast(1))
        }

        val completionPercent = if (targetTotal > 0) {
            ((completedTotal * 100.0) / targetTotal).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val streakDay = WirdStreakDayEntity(
            dateIso = dateIso,
            completedTotal = completedTotal,
            targetTotal = targetTotal,
            completionPercent = completionPercent,
            qualifiesForStreak = completionPercent >= WIRD_STREAK_THRESHOLD_PERCENT,
            recordedAtEpochMs = nowEpochMs,
        )
        dailyWirdDao.upsertStreakDay(streakDay)
        return streakDay
    }

    // --- Tasbeeh ---
    val tasbeehItems: Flow<List<TasbeehItemEntity>> = tasbeehDao.observeTasbeehItems()
    val tasbeehRecentLogs: Flow<List<com.example.data.local.entities.TasbeehLogEntity>> =
        tasbeehDao.observeRecentLogs()

    fun observeTodayTasbeehTotal(dateIso: String): Flow<Int> =
        tasbeehDao.observeTodayTotalCount(dateIso)

    /**
     * Increments the selected Tasbih item, logs the Dhikr tap for [dateIso],
     * and returns true if this tap just reached the cycle's [TasbeehItemEntity.targetCount].
     */
    suspend fun incrementTasbeeh(
        item: TasbeehItemEntity,
        dateIso: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean {
        return database.withTransaction {
            val latest = tasbeehDao.getTasbeehItemById(item.id) ?: item
            if (latest.targetCount > 0 && latest.currentCount >= latest.targetCount) {
                return@withTransaction false
            }
            val nextCount = latest.currentCount + 1
            val reachedTarget = latest.targetCount > 0 && nextCount == latest.targetCount
            tasbeehDao.updateTasbeehItem(
                latest.copy(
                    currentCount = nextCount,
                    totalAllTime = latest.totalAllTime + 1L,
                ),
            )
            val existingLog = tasbeehDao.findLogForDateAndItem(dateIso, latest.id)
            if (existingLog != null) {
                tasbeehDao.updateLog(
                    existingLog.copy(
                        phraseAr = latest.phraseAr,
                        countAdded = existingLog.countAdded + 1,
                        timestampEpochMs = nowEpochMs,
                    ),
                )
            } else {
                tasbeehDao.insertLog(
                    com.example.data.local.entities.TasbeehLogEntity(
                        tasbeehItemId = latest.id,
                        phraseAr = latest.phraseAr,
                        countAdded = 1,
                        dateIso = dateIso,
                        timestampEpochMs = nowEpochMs,
                    ),
                )
            }
            reachedTarget
        }
    }

    suspend fun resetTasbeehCurrentCount(item: TasbeehItemEntity) {
        database.withTransaction {
            val latest = tasbeehDao.getTasbeehItemById(item.id) ?: item
            tasbeehDao.updateTasbeehItem(latest.copy(currentCount = 0))
        }
    }

    suspend fun updateTasbeehTarget(item: TasbeehItemEntity, newTarget: Int) {
        database.withTransaction {
            val latest = tasbeehDao.getTasbeehItemById(item.id) ?: item
            tasbeehDao.updateTasbeehItem(latest.copy(targetCount = newTarget.coerceIn(1, 10_000)))
        }
    }

    suspend fun addCustomTasbeeh(phraseAr: String, targetCount: Int): Long {
        val count = tasbeehDao.getTasbeehCount()
        return tasbeehDao.insertTasbeehItem(
            TasbeehItemEntity(
                phraseAr = phraseAr.trim(),
                targetCount = targetCount.coerceIn(1, 10_000),
                currentCount = 0,
                totalAllTime = 0L,
                sortOrder = count + 1,
            ),
        )
    }

    suspend fun deleteTasbeeh(itemId: Long) {
        tasbeehDao.deleteTasbeehItem(itemId)
    }

    suspend fun initializeDefaults() {
        NoorDefaultSeeder.ensureSeeded(database)
    }

    companion object {
        const val WIRD_STREAK_THRESHOLD_PERCENT = 80

        fun computeConsecutiveStreak(
            todayIso: String,
            streakDays: List<WirdStreakDayEntity>,
        ): Int {
            val qualifiedDates = streakDays
                .asSequence()
                .filter { it.qualifiesForStreak }
                .mapNotNull { runCatching { LocalDate.parse(it.dateIso) }.getOrNull() }
                .toSet()

            if (qualifiedDates.isEmpty()) return 0

            val today = runCatching { LocalDate.parse(todayIso) }.getOrNull() ?: return 0
            var cursor = when {
                today in qualifiedDates -> today
                today.minusDays(1) in qualifiedDates -> today.minusDays(1)
                else -> return 0
            }

            var streak = 0
            while (cursor in qualifiedDates) {
                streak++
                cursor = cursor.minusDays(1)
            }
            return streak
        }
    }
}
