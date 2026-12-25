package com.example.data.repository

import com.example.data.local.dao.SelfReflectionDao
import com.example.data.local.entities.SelfReflectionEntity
import com.example.domain.prayer.CalendarDate
import com.example.domain.reflection.ReflectionFocusArea
import com.example.domain.reflection.WeeklyReflectionSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Strictly local, offline-only private repository for «وقفة مع النفس».
 * Zero network access; personal notes stay exclusively in Room on the user's device.
 */
class SelfReflectionRepository(
    private val selfReflectionDao: SelfReflectionDao,
) {
    val allReflections: Flow<List<SelfReflectionEntity>> =
        selfReflectionDao.observeAllReflections()

    fun observeReflectionForDate(dateIso: String): Flow<SelfReflectionEntity?> =
        selfReflectionDao.observeReflectionForDate(dateIso)

    fun observeWeeklySummary(today: CalendarDate): Flow<WeeklyReflectionSummary> {
        val weekStartIso = today.plusDays(-6).toIsoString()
        val todayIso = today.toIsoString()
        return selfReflectionDao.observeReflectionsInRange(weekStartIso, todayIso).map { entries ->
            val areaCounts = entries
                .mapNotNull { parseFocusAreaOrNull(it.focusArea) }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key to it.value }

            val goals = entries
                .mapNotNull { entry ->
                    val cleaned = entry.nextWeekGoal.trim()
                    if (cleaned.isNotEmpty()) entry.dateIso to cleaned else null
                }

            WeeklyReflectionSummary(
                daysUsedInWeek = entries.size,
                topFocusAreas = areaCounts,
                nextWeekGoals = goals,
            )
        }
    }

    suspend fun saveOrUpdateForDate(
        dateIso: String,
        questionId: String,
        questionTextAr: String,
        noteText: String,
        focusArea: ReflectionFocusArea?,
        nextWeekGoal: String,
    ): Long {
        val now = System.currentTimeMillis()
        val encodedFocusArea = focusArea?.name.orEmpty()
        val existing = selfReflectionDao.getReflectionForDateOnce(dateIso)
        return if (existing != null) {
            val updated = existing.copy(
                questionId = questionId,
                questionTextAr = questionTextAr,
                noteText = noteText.trim(),
                focusArea = encodedFocusArea,
                nextWeekGoal = nextWeekGoal.trim(),
                updatedAtEpochMs = now,
            )
            selfReflectionDao.updateReflection(updated)
            updated.id
        } else {
            selfReflectionDao.upsertReflection(
                SelfReflectionEntity(
                    dateIso = dateIso,
                    questionId = questionId,
                    questionTextAr = questionTextAr,
                    noteText = noteText.trim(),
                    focusArea = encodedFocusArea,
                    nextWeekGoal = nextWeekGoal.trim(),
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                ),
            )
        }
    }

    suspend fun updateExisting(
        reflectionId: Long,
        noteText: String,
        focusArea: ReflectionFocusArea?,
        nextWeekGoal: String,
    ) {
        val existing = selfReflectionDao.getById(reflectionId) ?: return
        selfReflectionDao.updateReflection(
            existing.copy(
                noteText = noteText.trim(),
                focusArea = focusArea?.name.orEmpty(),
                nextWeekGoal = nextWeekGoal.trim(),
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteReflection(reflectionId: Long) {
        selfReflectionDao.deleteReflectionById(reflectionId)
    }

    private fun parseFocusAreaOrNull(name: String): ReflectionFocusArea? {
        if (name.isBlank()) return null
        return runCatching { ReflectionFocusArea.valueOf(name) }.getOrNull()
    }
}
