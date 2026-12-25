package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.dao.HudaStepDao
import com.example.data.local.entities.HudaDailyStepEntity
import com.example.domain.huda.HudaCommitmentLevel
import com.example.domain.huda.HudaProgressSummary
import com.example.domain.huda.HudaStepCatalog
import com.example.domain.huda.HudaStepCategory
import com.example.domain.huda.HudaStepDefinition
import com.example.domain.huda.HudaStepStatus
import com.example.domain.prayer.CalendarDate
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * 100% offline repository for «خطوة هُدى».
 * Manages balanced, non-repeating daily step generation, commitment level adjustments without
 * losing completed steps, step swapping, gentle postponing/skipping, and 7/30-day progress stats.
 */
class HudaStepsRepository(
    private val database: AppDatabase,
    private val hudaStepDao: HudaStepDao,
) {
    fun observeStepsForDate(dateIso: String): Flow<List<HudaDailyStepEntity>> =
        hudaStepDao.observeStepsForDate(dateIso)

    fun observeAllHistory(): Flow<List<HudaDailyStepEntity>> =
        hudaStepDao.observeAllSteps()

    fun observeHistoryUpTo(maxDateIso: String): Flow<List<HudaDailyStepEntity>> =
        hudaStepDao.observeStepsUpTo(maxDateIso)

    fun observeProgressSummary(today: CalendarDate): Flow<HudaProgressSummary> {
        val todayIso = today.toIsoString()
        val weekStartIso = today.plusDays(-6).toIsoString()
        val monthStartIso = today.plusDays(-29).toIsoString()

        return combine(
            hudaStepDao.observeTotalCompletedCount(),
            hudaStepDao.observeStepsForDate(todayIso),
            hudaStepDao.observeStepsInRange(weekStartIso, todayIso),
            hudaStepDao.observeStepsInRange(monthStartIso, todayIso),
        ) { totalCompleted, todaySteps, weekSteps, monthSteps ->
            val todayEligible = todaySteps.filter { isCountedInProgress(it.status) }
            val todayCompleted = todayEligible.count { it.status == HudaStepStatus.COMPLETED.name }

            val weekEligible = weekSteps.filter { isCountedInProgress(it.status) }
            val weekCompleted = weekEligible.count { it.status == HudaStepStatus.COMPLETED.name }
            val weekPercent = computePercent(weekCompleted, weekEligible.size)

            val monthEligible = monthSteps.filter { isCountedInProgress(it.status) }
            val monthCompleted = monthEligible.count { it.status == HudaStepStatus.COMPLETED.name }
            val monthPercent = computePercent(monthCompleted, monthEligible.size)

            val encouragement = buildGentleEncouragement(
                todayCompleted = todayCompleted,
                todayActiveTotal = todayEligible.size,
                totalCompletedAllTime = totalCompleted,
            )

            HudaProgressSummary(
                totalCompletedAllTime = totalCompleted,
                todayCompleted = todayCompleted,
                todayActiveTotal = todayEligible.size,
                weeklyCompleted = weekCompleted,
                weeklyTotal = weekEligible.size,
                weeklyPercent = weekPercent,
                monthlyCompleted = monthCompleted,
                monthlyTotal = monthEligible.size,
                monthlyPercent = monthPercent,
                encouragementAr = encouragement,
            )
        }
    }

    /**
     * Ensures the daily plan for [date] matches [level.dailyCount] without ever deleting
     * already completed, postponed, or skipped steps.
     */
    suspend fun ensureDailySteps(
        date: CalendarDate,
        level: HudaCommitmentLevel,
    ) {
        val dateIso = date.toIsoString()
        val recentCutoffIso = date.plusDays(-7).toIsoString()

        database.withTransaction {
            val existing = hudaStepDao.getStepsForDateOnce(dateIso)
            val targetCount = level.dailyCount.coerceIn(1, 3)

            if (existing.size < targetCount) {
                val recentStepIds = hudaStepDao.getRecentStepIdsSince(recentCutoffIso).toMutableSet()
                val existingStepIds = existing.map { it.stepId }.toMutableSet()
                val usedCategoriesToday = existing.mapNotNull { parseCategory(it.category) }.toMutableSet()
                var nextSlot = (existing.maxOfOrNull { it.slotIndex } ?: -1) + 1
                val needed = targetCount - existing.size

                val toInsert = ArrayList<HudaDailyStepEntity>(needed)
                repeat(needed) { offset ->
                    val chosen = pickBalancedStep(
                        date = date,
                        salt = nextSlot + offset,
                        excludeStepIds = existingStepIds,
                        avoidRecentStepIds = recentStepIds,
                        usedCategoriesToday = usedCategoriesToday,
                    )
                    existingStepIds.add(chosen.id)
                    recentStepIds.add(chosen.id)
                    usedCategoriesToday.add(chosen.category)
                    toInsert.add(
                        HudaDailyStepEntity(
                            dateIso = dateIso,
                            slotIndex = nextSlot++,
                            stepId = chosen.id,
                            category = chosen.category.name,
                            titleAr = chosen.titleAr,
                            descriptionAr = chosen.descriptionAr,
                            status = HudaStepStatus.PENDING.name,
                            completedAtEpochMs = null,
                            updatedAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                }
                if (toInsert.isNotEmpty()) {
                    hudaStepDao.insertSteps(toInsert)
                }
            } else if (existing.size > targetCount) {
                // Trim ONLY uncompleted pending steps from the end so completed progress is never lost
                val excessCount = existing.size - targetCount
                val removablePending = existing
                    .filter { it.status == HudaStepStatus.PENDING.name }
                    .sortedByDescending { it.slotIndex }
                    .take(excessCount)
                removablePending.forEach { step ->
                    hudaStepDao.deleteStepById(step.id)
                }
            }
        }
    }

    /**
     * Toggles a step between COMPLETED and PENDING (instant undo if tapped by mistake).
     */
    suspend fun toggleStepCompleted(stepRowId: Long) {
        database.withTransaction {
            val current = hudaStepDao.getById(stepRowId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            val nextIsCompleted = current.status != HudaStepStatus.COMPLETED.name
            hudaStepDao.updateStep(
                current.copy(
                    status = if (nextIsCompleted) HudaStepStatus.COMPLETED.name else HudaStepStatus.PENDING.name,
                    completedAtEpochMs = if (nextIsCompleted) now else null,
                    updatedAtEpochMs = now,
                ),
            )
        }
    }

    /**
     * Swaps a single step with another balanced, non-repeating step while preserving every other
     * step and completion record on [date].
     */
    suspend fun swapStep(stepRowId: Long, date: CalendarDate): HudaDailyStepEntity? {
        val dateIso = date.toIsoString()
        val recentCutoffIso = date.plusDays(-7).toIsoString()

        return database.withTransaction {
            val current = hudaStepDao.getById(stepRowId) ?: return@withTransaction null
            val sameDaySteps = hudaStepDao.getStepsForDateOnce(dateIso)
            val excludeToday = sameDaySteps.map { it.stepId }.toSet()
            val recentStepIds = hudaStepDao.getRecentStepIdsSince(recentCutoffIso).toSet() + current.stepId
            val otherCategoriesToday = sameDaySteps
                .filter { it.id != current.id }
                .mapNotNull { parseCategory(it.category) }
                .toSet()

            val replacement = pickBalancedStep(
                date = date,
                salt = current.slotIndex + (System.currentTimeMillis() % 997).toInt() + 17,
                excludeStepIds = excludeToday,
                avoidRecentStepIds = recentStepIds,
                usedCategoriesToday = otherCategoriesToday,
            )

            val updated = current.copy(
                stepId = replacement.id,
                category = replacement.category.name,
                titleAr = replacement.titleAr,
                descriptionAr = replacement.descriptionAr,
                status = HudaStepStatus.PENDING.name,
                completedAtEpochMs = null,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            hudaStepDao.updateStep(updated)
            updated
        }
    }

    /**
     * Gently postpones a step to tomorrow (`today + 1`) without any penalty.
     */
    suspend fun postponeStepToTomorrow(stepRowId: Long, today: CalendarDate) {
        val tomorrowIso = today.plusDays(1).toIsoString()
        val now = System.currentTimeMillis()

        database.withTransaction {
            val current = hudaStepDao.getById(stepRowId) ?: return@withTransaction
            hudaStepDao.updateStep(
                current.copy(
                    status = HudaStepStatus.POSTPONED.name,
                    completedAtEpochMs = null,
                    updatedAtEpochMs = now,
                ),
            )

            val tomorrowSteps = hudaStepDao.getStepsForDateOnce(tomorrowIso)
            val alreadyInTomorrow = tomorrowSteps.any { it.stepId == current.stepId }
            if (!alreadyInTomorrow) {
                val nextSlot = (tomorrowSteps.maxOfOrNull { it.slotIndex } ?: -1) + 1
                hudaStepDao.insertStep(
                    HudaDailyStepEntity(
                        dateIso = tomorrowIso,
                        slotIndex = nextSlot,
                        stepId = current.stepId,
                        category = current.category,
                        titleAr = current.titleAr,
                        descriptionAr = current.descriptionAr,
                        status = HudaStepStatus.PENDING.name,
                        completedAtEpochMs = null,
                        updatedAtEpochMs = now,
                    ),
                )
            }
        }
    }

    /**
     * Quietly dismisses a step for today with zero penalty.
     */
    suspend fun skipStepQuietly(stepRowId: Long) {
        database.withTransaction {
            val current = hudaStepDao.getById(stepRowId) ?: return@withTransaction
            hudaStepDao.updateStep(
                current.copy(
                    status = HudaStepStatus.SKIPPED.name,
                    completedAtEpochMs = null,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    /**
     * Restores a skipped or postponed step back to PENDING if the user decides to do it today.
     * If the step was postponed to tomorrow, cleans up tomorrow's pending duplicate automatically.
     */
    suspend fun restoreStepToPending(stepRowId: Long) {
        database.withTransaction {
            val current = hudaStepDao.getById(stepRowId) ?: return@withTransaction
            if (current.status == HudaStepStatus.POSTPONED.name) {
                val parsedDate = CalendarDate.tryParseIso(current.dateIso)
                if (parsedDate != null) {
                    val tomorrowIso = parsedDate.plusDays(1).toIsoString()
                    hudaStepDao.deletePendingStepForDateAndStepId(
                        dateIso = tomorrowIso,
                        stepId = current.stepId,
                    )
                }
            }
            hudaStepDao.updateStep(
                current.copy(
                    status = HudaStepStatus.PENDING.name,
                    completedAtEpochMs = null,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    private fun pickBalancedStep(
        date: CalendarDate,
        salt: Int,
        excludeStepIds: Set<String>,
        avoidRecentStepIds: Set<String>,
        usedCategoriesToday: Set<HudaStepCategory>,
    ): HudaStepDefinition {
        val all = HudaStepCatalog.allSteps
        val notToday = all.filterNot { it.id in excludeStepIds }.ifEmpty { all }

        // Tier 1: fresh category today AND not seen in last 7 days
        val freshCatAndNotRecent = notToday.filter {
            it.category !in usedCategoriesToday && it.id !in avoidRecentStepIds
        }
        // Tier 2: fresh category today (even if seen earlier)
        val freshCatOnly = notToday.filter { it.category !in usedCategoriesToday }
        // Tier 3: not seen in last 7 days
        val notRecentOnly = notToday.filter { it.id !in avoidRecentStepIds }

        val pool = when {
            freshCatAndNotRecent.isNotEmpty() -> freshCatAndNotRecent
            freshCatOnly.isNotEmpty() -> freshCatOnly
            notRecentOnly.isNotEmpty() -> notRecentOnly
            else -> notToday
        }

        // Rotate category order deterministically by Julian day so each day stays varied
        val daySeed = (date.toJulianDayNumber().toInt() + salt * 7) and 0x7FFFFFFF
        val categories = HudaStepCategory.entries
        val preferredCategory = categories[daySeed % categories.size]
        val preferredMatches = pool.filter { it.category == preferredCategory }
        val finalPool = preferredMatches.ifEmpty { pool }
        return finalPool[daySeed % finalPool.size]
    }

    private fun isCountedInProgress(status: String): Boolean =
        status == HudaStepStatus.COMPLETED.name || status == HudaStepStatus.PENDING.name

    private fun computePercent(completed: Int, total: Int): Int {
        if (total <= 0) return 0
        return ((completed * 100.0) / total).roundToInt().coerceIn(0, 100)
    }

    private fun parseCategory(name: String): HudaStepCategory? =
        runCatching { HudaStepCategory.valueOf(name) }.getOrNull()

    private fun buildGentleEncouragement(
        todayCompleted: Int,
        todayActiveTotal: Int,
        totalCompletedAllTime: Int,
    ): String = when {
        todayActiveTotal > 0 && todayCompleted >= todayActiveTotal ->
            "بارك الله في خطواتك اليوم؛ القليل الدائم يترك أثرًا طيبًا في القلب والحياة."
        todayCompleted > 0 ->
            "بداية موفّقة اليوم! كل خطوة صغيرة تُنجزها تُعدّ تقدمًا جميلًا."
        totalCompletedAllTime > 0 ->
            "لديك سجل طيب من الخطوات المنجزة، اختر ما يناسب يومك الآن بهدوء ودون ضغط."
        else ->
            "ابدأ بخطوة صغيرة ميسّرة تناسب وقتك اليوم، ويمكنك تبديلها أو تأجيلها في أي وقت."
    }
}
