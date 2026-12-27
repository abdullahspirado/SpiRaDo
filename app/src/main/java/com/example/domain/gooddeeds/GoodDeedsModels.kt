package com.example.domain.gooddeeds

import com.example.domain.prayer.CalendarDate
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

/**
 * Category entry loaded verbatim from `assets/hoda_good_deeds.json`.
 */
data class GoodDeedCategory(
    val id: String,
    val nameAr: String,
)

/**
 * Single good deed entry loaded verbatim from `assets/hoda_good_deeds.json`.
 */
data class GoodDeedCatalogItem(
    val id: String,
    val categoryId: String,
    val titleAr: String,
    val howToAr: String,
    val frequencyAr: String,
)

/**
 * Complete good deeds catalog parsed from `assets/hoda_good_deeds.json`.
 */
data class GoodDeedsCatalog(
    val nameAr: String,
    val descriptionAr: String,
    val categories: List<GoodDeedCategory>,
    val items: List<GoodDeedCatalogItem>,
) {
    private val categoryNamesById: Map<String, String> = categories.associate { it.id to it.nameAr }

    fun categoryNameFor(categoryId: String): String = categoryNamesById[categoryId].orEmpty()
}

/**
 * One scheduled monthly goal selected from [GoodDeedsCatalog] and persisted in DataStore.
 */
data class MonthlyGoodDeedGoal(
    val id: String,
    val categoryId: String,
    val categoryNameAr: String,
    val titleAr: String,
    val howToAr: String,
    val frequencyAr: String,
    val originalDateIso: String,
    val assignedDateIso: String,
    val carriedOverFromDateIso: String? = null,
    val completedDateIso: String? = null,
    val completedAtEpochMs: Long? = null,
    val noteText: String = "",
) {
    val isCompleted: Boolean get() = completedDateIso != null
    val isCarriedOver: Boolean get() = carriedOverFromDateIso != null && !isCompleted
}

/**
 * Active monthly plan containing 60 unique goals distributed across the month (2 goals/day).
 */
data class MonthlyGoodDeedsPlan(
    val monthKey: String, // YYYY-MM
    val totalGoals: Int,
    val goals: List<MonthlyGoodDeedGoal>,
    val generatedAtEpochMs: Long,
) {
    val completedGoals: Int get() = goals.count { it.isCompleted }
    val completionPercent: Int
        get() = if (totalGoals <= 0) 0 else ((completedGoals * 100f) / totalGoals.toFloat()).toInt().coerceIn(0, 100)
}

/**
 * Immutable archive record for a completed goal showing when it was done and the optional reflection note.
 */
data class GoodDeedsArchiveEntry(
    val goalId: String,
    val titleAr: String,
    val categoryNameAr: String,
    val completedDateIso: String,
    val noteText: String,
)

/**
 * Archived month summary stored locally in DataStore for the Archive screen.
 */
data class ArchivedGoodDeedsMonth(
    val monthKey: String, // YYYY-MM
    val totalGoals: Int,
    val completedGoals: Int,
    val completionPercent: Int,
    val completedEntries: List<GoodDeedsArchiveEntry>,
)

/**
 * Daily UI projection derived from the persisted [MonthlyGoodDeedsPlan].
 */
data class GoodDeedsDaySnapshot(
    val monthKey: String,
    val todayDateIso: String,
    val displayedGoals: List<MonthlyGoodDeedGoal>,
    val queuedPostponedGoals: List<MonthlyGoodDeedGoal>,
    val completedTodayGoals: List<MonthlyGoodDeedGoal>,
    val monthCompletedCount: Int,
    val monthTotalCount: Int,
    val monthCompletionPercent: Int,
    val streakDays: Int,
) {
    val pendingTodayCount: Int get() = displayedGoals.count { !it.isCompleted }
    val totalUnfinishedCarriedCount: Int get() = queuedPostponedGoals.size
    val completedTodayCount: Int get() = completedTodayGoals.size
}

/**
 * Pure Arabic display formatters (Arabic-Indic digits, zero Latin characters).
 */
object GoodDeedsFormatters {
    private val ARABIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    private val GREGORIAN_MONTHS_AR = listOf(
        "يناير",
        "فبراير",
        "مارس",
        "أبريل",
        "مايو",
        "يونيو",
        "يوليو",
        "أغسطس",
        "سبتمبر",
        "أكتوبر",
        "نوفمبر",
        "ديسمبر",
    )

    fun toArabicDigits(value: Int): String = toArabicDigits(value.toString())

    fun toArabicDigits(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            if (ch in '0'..'9') {
                append(ARABIC_DIGITS[ch - '0'])
            } else {
                append(ch)
            }
        }
    }

    fun formatMonthKey(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return toArabicDigits(monthKey)
        val year = parts[0].toIntOrNull() ?: return toArabicDigits(monthKey)
        val month = parts[1].toIntOrNull() ?: return toArabicDigits(monthKey)
        val monthName = GREGORIAN_MONTHS_AR.getOrElse(month - 1) { return toArabicDigits(monthKey) }
        return "$monthName ${toArabicDigits(year)}"
    }

    fun formatDateArabic(dateIso: String): String {
        val date = CalendarDate.tryParseIso(dateIso) ?: return toArabicDigits(dateIso)
        val monthName = GREGORIAN_MONTHS_AR.getOrElse(date.month - 1) { return toArabicDigits(dateIso) }
        return "${toArabicDigits(date.day)} $monthName ${toArabicDigits(date.year)}"
    }

    fun monthKeyOf(date: CalendarDate): String =
        String.format(Locale.US, "%04d-%02d", date.year, date.month)

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}

/**
 * Pure, deterministic-when-seeded monthly goal planner, rollover engine, streak calculator, and archiver.
 */
object GoodDeedsPlanner {
    const val MONTHLY_GOAL_COUNT = 60
    const val DAILY_GOAL_COUNT = 2

    /**
     * Picks 60 unique good deeds randomly from [catalog] (without repetition) and assigns 2 per day
     * across the given calendar month. All 60 stay within the month even for 28/29-day February.
     */
    fun generateMonthlyPlan(
        catalog: GoodDeedsCatalog,
        year: Int,
        month: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        random: Random = Random.Default,
    ): MonthlyGoodDeedsPlan {
        val monthKey = String.format(Locale.US, "%04d-%02d", year, month)
        val daysInMonth = GoodDeedsFormatters.daysInMonth(year, month)
        val uniqueItems = catalog.items.distinctBy { it.id }
        val targetCount = minOf(MONTHLY_GOAL_COUNT, uniqueItems.size)
        val picked = uniqueItems.shuffled(random).take(targetCount)

        val goals = picked.mapIndexed { index, item ->
            val rawDay = (index / DAILY_GOAL_COUNT) + 1
            val safeDay = rawDay.coerceIn(1, daysInMonth)
            val dateIso = CalendarDate(year, month, safeDay).toIsoString()
            MonthlyGoodDeedGoal(
                id = item.id,
                categoryId = item.categoryId,
                categoryNameAr = catalog.categoryNameFor(item.categoryId),
                titleAr = item.titleAr,
                howToAr = item.howToAr,
                frequencyAr = item.frequencyAr,
                originalDateIso = dateIso,
                assignedDateIso = dateIso,
                carriedOverFromDateIso = null,
                completedDateIso = null,
                completedAtEpochMs = null,
                noteText = "",
            )
        }

        return MonthlyGoodDeedsPlan(
            monthKey = monthKey,
            totalGoals = goals.size,
            goals = goals,
            generatedAtEpochMs = nowEpochMs,
        )
    }

    /**
     * Carries over any unfinished goal from earlier days inside the same month to [todayDateIso]
     * so no goal is ever lost and every unfinished goal counts toward the month total.
     */
    fun rolloverUnfinishedGoals(
        plan: MonthlyGoodDeedsPlan,
        todayDateIso: String,
    ): MonthlyGoodDeedsPlan {
        var changed = false
        val updatedGoals = plan.goals.map { goal ->
            if (!goal.isCompleted && goal.assignedDateIso < todayDateIso) {
                changed = true
                goal.copy(
                    carriedOverFromDateIso = goal.carriedOverFromDateIso ?: goal.assignedDateIso,
                    assignedDateIso = todayDateIso,
                )
            } else {
                goal
            }
        }
        return if (changed) plan.copy(goals = updatedGoals) else plan
    }

    /**
     * Projects the persisted plan into the daily view:
     * - Completed goals done today stay visible as done (so the user sees progress immediately).
     * - Unfinished goals are pulled oldest-first (carried-over goals first, then today's) so the
     *   screen shows **strictly 2 primary goal cards per day** while remaining postponed goals
     *   wait safely in [GoodDeedsDaySnapshot.queuedPostponedGoals].
     */
    fun buildDaySnapshot(
        plan: MonthlyGoodDeedsPlan,
        todayDateIso: String,
        completedHistoryCounts: Map<String, Int> = emptyMap(),
    ): GoodDeedsDaySnapshot {
        val completedToday = plan.goals
            .filter { it.completedDateIso == todayDateIso }
            .sortedBy { it.completedAtEpochMs ?: 0L }

        val activeUnfinished = plan.goals
            .filter { !it.isCompleted && it.assignedDateIso <= todayDateIso }
            .sortedWith(compareBy<MonthlyGoodDeedGoal>({ it.originalDateIso }, { it.id }))

        val remainingDailySlots = (DAILY_GOAL_COUNT - completedToday.size).coerceAtLeast(0)
        val pendingDisplayed = activeUnfinished.take(remainingDailySlots)
        val queuedPostponed = activeUnfinished.drop(remainingDailySlots)

        val displayed = (completedToday + pendingDisplayed).take(
            maxOf(DAILY_GOAL_COUNT, completedToday.size),
        )

        val mergedCounts = mergeCompletedCountsByDate(plan, completedHistoryCounts)
        val streak = computeStreakDays(mergedCounts, todayDateIso)

        return GoodDeedsDaySnapshot(
            monthKey = plan.monthKey,
            todayDateIso = todayDateIso,
            displayedGoals = displayed,
            queuedPostponedGoals = queuedPostponed,
            completedTodayGoals = completedToday,
            monthCompletedCount = plan.completedGoals,
            monthTotalCount = plan.totalGoals,
            monthCompletionPercent = plan.completionPercent,
            streakDays = streak,
        )
    }

    fun mergeCompletedCountsByDate(
        plan: MonthlyGoodDeedsPlan?,
        historyCounts: Map<String, Int>,
    ): Map<String, Int> {
        if (plan == null) return historyCounts
        val result = historyCounts.toMutableMap()
        val currentPlanCounts = plan.goals
            .mapNotNull { it.completedDateIso }
            .groupingBy { it }
            .eachCount()
        // Replace dates inside this plan's month accurately (handles undo cleanly)
        val planPrefix = "${plan.monthKey}-"
        val keysToRemove = result.keys.filter { it.startsWith(planPrefix) }
        keysToRemove.forEach { result.remove(it) }
        currentPlanCounts.forEach { (dateIso, count) ->
            result[dateIso] = count
        }
        return result
    }

    /**
     * Counts consecutive days ending today (or yesterday if today isn't completed yet)
     * in which at least 2 good deeds were completed.
     */
    fun computeStreakDays(
        completedCountsByDate: Map<String, Int>,
        todayDateIso: String,
    ): Int {
        val today = CalendarDate.tryParseIso(todayDateIso) ?: return 0
        var cursor = if ((completedCountsByDate[todayDateIso] ?: 0) >= DAILY_GOAL_COUNT) {
            today
        } else {
            today.plusDays(-1)
        }
        var streak = 0
        while ((completedCountsByDate[cursor.toIsoString()] ?: 0) >= DAILY_GOAL_COUNT) {
            streak += 1
            cursor = cursor.plusDays(-1)
        }
        return streak
    }

    /**
     * Builds an immutable archive entry for a month that is finishing or being inspected.
     */
    fun archivePlan(plan: MonthlyGoodDeedsPlan): ArchivedGoodDeedsMonth {
        val completedEntries = plan.goals
            .filter { it.isCompleted && it.completedDateIso != null }
            .sortedWith(
                compareByDescending<MonthlyGoodDeedGoal> { it.completedDateIso }
                    .thenByDescending { it.completedAtEpochMs ?: 0L },
            )
            .map { goal ->
                GoodDeedsArchiveEntry(
                    goalId = goal.id,
                    titleAr = goal.titleAr,
                    categoryNameAr = goal.categoryNameAr,
                    completedDateIso = goal.completedDateIso!!,
                    noteText = goal.noteText,
                )
            }
        return ArchivedGoodDeedsMonth(
            monthKey = plan.monthKey,
            totalGoals = plan.totalGoals,
            completedGoals = completedEntries.size,
            completionPercent = if (plan.totalGoals <= 0) {
                0
            } else {
                ((completedEntries.size * 100f) / plan.totalGoals.toFloat()).toInt().coerceIn(0, 100)
            },
            completedEntries = completedEntries,
        )
    }
}
