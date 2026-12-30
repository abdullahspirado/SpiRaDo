package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.gooddeeds.ArchivedGoodDeedsMonth
import com.example.domain.gooddeeds.GoodDeedCatalogItem
import com.example.domain.gooddeeds.GoodDeedCategory
import com.example.domain.gooddeeds.GoodDeedsArchiveEntry
import com.example.domain.gooddeeds.GoodDeedsCatalog
import com.example.domain.gooddeeds.GoodDeedsFormatters
import com.example.domain.gooddeeds.GoodDeedsPlanner
import com.example.domain.gooddeeds.MonthlyGoodDeedGoal
import com.example.domain.gooddeeds.MonthlyGoodDeedsPlan
import com.example.domain.prayer.CalendarDate
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.goodDeedsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hoda_good_deeds_prefs",
)

/**
 * Loads the 100 good deeds catalog strictly from `assets/hoda_good_deeds.json` and persists
 * the monthly 60-goal selection, completion dates, optional notes ("اكتب حصل إيه"), streak history,
 * and monthly archives in DataStore so the plan stays fixed throughout the month.
 */
class GoodDeedsStore(
    private val context: Context,
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        dataStore = context.applicationContext.goodDeedsDataStore,
    )

    private object Keys {
        val CURRENT_PLAN_JSON = stringPreferencesKey("current_month_plan_json")
        val ARCHIVE_MONTHS_JSON = stringPreferencesKey("archive_months_json")
        val COMPLETED_HISTORY_JSON = stringPreferencesKey("completed_date_history_json")
    }

    private val mutex = Mutex()

    @Volatile
    private var cachedCatalog: GoodDeedsCatalog? = null

    val currentPlanFlow: Flow<MonthlyGoodDeedsPlan?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            prefs[Keys.CURRENT_PLAN_JSON]?.let(::decodePlan)
        }

    val archiveMonthsFlow: Flow<List<ArchivedGoodDeedsMonth>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            prefs[Keys.ARCHIVE_MONTHS_JSON]?.let(::decodeArchives).orEmpty()
                .sortedByDescending { it.monthKey }
        }

    val completedHistoryCountsFlow: Flow<Map<String, Int>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            prefs[Keys.COMPLETED_HISTORY_JSON]?.let(::decodeHistoryCounts).orEmpty()
        }

    private val catalogMutex = Mutex()

    suspend fun loadCatalog(): GoodDeedsCatalog {
        cachedCatalog?.let { return it }
        return catalogMutex.withLock {
            cachedCatalog?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val raw = context.assets.open(ASSET_FILE)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parseCatalogJson(raw).also { cachedCatalog = it }
            }
        }
    }

    /**
     * Ensures a stable 60-goal plan exists for [todayDate]'s month:
     * - Creates a fresh randomized 60-goal plan at the start of a new month.
     * - Archives the previous month's plan before replacing it.
     * - Rolls over unfinished goals from past days inside the current month to [todayDate].
     */
    suspend fun ensurePlanForDate(
        todayDate: CalendarDate,
        nowEpochMs: Long = System.currentTimeMillis(),
        random: Random = Random.Default,
    ): MonthlyGoodDeedsPlan = mutex.withLock {
        val targetMonthKey = GoodDeedsFormatters.monthKeyOf(todayDate)
        val todayIso = todayDate.toIsoString()

        var resultPlan: MonthlyGoodDeedsPlan? = null
        val catalog = loadCatalog()

        dataStore.edit { prefs ->
            val existingPlan = prefs[Keys.CURRENT_PLAN_JSON]?.let(::decodePlan)
            val existingArchives = prefs[Keys.ARCHIVE_MONTHS_JSON]?.let(::decodeArchives).orEmpty()
            val existingHistory = prefs[Keys.COMPLETED_HISTORY_JSON]?.let(::decodeHistoryCounts).orEmpty()

            if (existingPlan == null) {
                val created = GoodDeedsPlanner.generateMonthlyPlan(
                    catalog = catalog,
                    year = todayDate.year,
                    month = todayDate.month,
                    nowEpochMs = nowEpochMs,
                    random = random,
                )
                prefs[Keys.CURRENT_PLAN_JSON] = encodePlan(created)
                resultPlan = created
            } else if (existingPlan.monthKey != targetMonthKey) {
                // Archive the finished/previous month before starting the new month
                val archivedEntry = GoodDeedsPlanner.archivePlan(existingPlan)
                val updatedArchives = (existingArchives.filterNot { it.monthKey == archivedEntry.monthKey } + archivedEntry)
                    .sortedByDescending { it.monthKey }
                val updatedHistory = GoodDeedsPlanner.mergeCompletedCountsByDate(existingPlan, existingHistory)

                val created = GoodDeedsPlanner.generateMonthlyPlan(
                    catalog = catalog,
                    year = todayDate.year,
                    month = todayDate.month,
                    nowEpochMs = nowEpochMs,
                    random = random,
                )
                prefs[Keys.ARCHIVE_MONTHS_JSON] = encodeArchives(updatedArchives)
                prefs[Keys.COMPLETED_HISTORY_JSON] = encodeHistoryCounts(updatedHistory)
                prefs[Keys.CURRENT_PLAN_JSON] = encodePlan(created)
                resultPlan = created
            } else {
                val rolled = GoodDeedsPlanner.rolloverUnfinishedGoals(existingPlan, todayIso)
                if (rolled != existingPlan) {
                    prefs[Keys.CURRENT_PLAN_JSON] = encodePlan(rolled)
                }
                resultPlan = rolled
            }
        }

        resultPlan!!
    }

    /**
     * Marks a goal as completed on [todayDate], optionally updating its reflection note at the same time.
     */
    suspend fun completeGoal(
        goalId: String,
        todayDate: CalendarDate,
        noteText: String? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean = mutex.withLock {
        val todayIso = todayDate.toIsoString()
        var updated = false
        dataStore.edit { prefs ->
            val plan = prefs[Keys.CURRENT_PLAN_JSON]?.let(::decodePlan) ?: return@edit
            val existingHistory = prefs[Keys.COMPLETED_HISTORY_JSON]?.let(::decodeHistoryCounts).orEmpty()
            val newGoals = plan.goals.map { goal ->
                if (goal.id == goalId && !goal.isCompleted) {
                    updated = true
                    goal.copy(
                        completedDateIso = todayIso,
                        completedAtEpochMs = nowEpochMs,
                        noteText = noteText?.trim() ?: goal.noteText,
                    )
                } else {
                    goal
                }
            }
            if (updated) {
                val newPlan = plan.copy(goals = newGoals)
                val newHistory = GoodDeedsPlanner.mergeCompletedCountsByDate(newPlan, existingHistory)
                prefs[Keys.CURRENT_PLAN_JSON] = encodePlan(newPlan)
                prefs[Keys.COMPLETED_HISTORY_JSON] = encodeHistoryCounts(newHistory)
            }
        }
        updated
    }

    /**
     * Undoes completion of a goal inside the active month so accidental taps can be reversed.
     */
    suspend fun undoCompleteGoal(goalId: String): Boolean = mutex.withLock {
        var updated = false
        dataStore.edit { prefs ->
            val plan = prefs[Keys.CURRENT_PLAN_JSON]?.let(::decodePlan) ?: return@edit
            val existingHistory = prefs[Keys.COMPLETED_HISTORY_JSON]?.let(::decodeHistoryCounts).orEmpty()
            val newGoals = plan.goals.map { goal ->
                if (goal.id == goalId && goal.isCompleted) {
                    updated = true
                    goal.copy(
                        completedDateIso = null,
                        completedAtEpochMs = null,
                    )
                } else {
                    goal
                }
            }
            if (updated) {
                val newPlan = plan.copy(goals = newGoals)
                val newHistory = GoodDeedsPlanner.mergeCompletedCountsByDate(newPlan, existingHistory)
                prefs[Keys.CURRENT_PLAN_JSON] = encodePlan(newPlan)
                prefs[Keys.COMPLETED_HISTORY_JSON] = encodeHistoryCounts(newHistory)
            }
        }
        updated
    }

    /**
     * Saves the optional "اكتب حصل إيه" reflection note on a specific goal in DataStore.
     */
    suspend fun saveGoalNote(goalId: String, noteText: String): Boolean = mutex.withLock {
        val trimmed = noteText.trim()
        var updated = false
        dataStore.edit { prefs ->
            val plan = prefs[Keys.CURRENT_PLAN_JSON]?.let(::decodePlan) ?: return@edit
            val newGoals = plan.goals.map { goal ->
                if (goal.id == goalId) {
                    updated = true
                    goal.copy(noteText = trimmed)
                } else {
                    goal
                }
            }
            if (updated) {
                prefs[Keys.CURRENT_PLAN_JSON] = encodePlan(plan.copy(goals = newGoals))
            }
        }
        updated
    }

    /**
     * Returns whether at least one pending goal remains for [todayDate] (used by the post-Isha reminder).
     */
    suspend fun hasPendingGoalsForToday(todayDate: CalendarDate): Boolean {
        val plan = currentPlanFlow.first() ?: return true
        val history = completedHistoryCountsFlow.first()
        val snapshot = GoodDeedsPlanner.buildDaySnapshot(
            plan = GoodDeedsPlanner.rolloverUnfinishedGoals(plan, todayDate.toIsoString()),
            todayDateIso = todayDate.toIsoString(),
            completedHistoryCounts = history,
        )
        return snapshot.completedTodayCount < GoodDeedsPlanner.DAILY_GOAL_COUNT &&
            snapshot.pendingTodayCount > 0
    }

    private fun parseCatalogJson(rawJson: String): GoodDeedsCatalog {
        val root = JSONObject(rawJson)
        val categoriesArray = root.getJSONArray("categories")
        val categories = buildList(categoriesArray.length()) {
            for (i in 0 until categoriesArray.length()) {
                val obj = categoriesArray.getJSONObject(i)
                add(
                    GoodDeedCategory(
                        id = obj.getString("id"),
                        nameAr = obj.getString("name"),
                    ),
                )
            }
        }
        val itemsArray = root.getJSONArray("items")
        val items = buildList(itemsArray.length()) {
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.getJSONObject(i)
                add(
                    GoodDeedCatalogItem(
                        id = obj.getString("id"),
                        categoryId = obj.getString("category"),
                        titleAr = obj.getString("title"),
                        howToAr = obj.getString("how_to"),
                        frequencyAr = obj.optString("frequency", ""),
                    ),
                )
            }
        }
        return GoodDeedsCatalog(
            nameAr = root.optString("name", "أعمال صالحة"),
            descriptionAr = root.optString("description", ""),
            categories = categories,
            items = items,
        )
    }

    private fun encodePlan(plan: MonthlyGoodDeedsPlan): String {
        val goalsArray = JSONArray()
        plan.goals.forEach { goal ->
            goalsArray.put(
                JSONObject().apply {
                    put("id", goal.id)
                    put("categoryId", goal.categoryId)
                    put("categoryNameAr", goal.categoryNameAr)
                    put("titleAr", goal.titleAr)
                    put("howToAr", goal.howToAr)
                    put("frequencyAr", goal.frequencyAr)
                    put("originalDateIso", goal.originalDateIso)
                    put("assignedDateIso", goal.assignedDateIso)
                    if (goal.carriedOverFromDateIso != null) put("carriedOverFromDateIso", goal.carriedOverFromDateIso)
                    if (goal.completedDateIso != null) put("completedDateIso", goal.completedDateIso)
                    if (goal.completedAtEpochMs != null) put("completedAtEpochMs", goal.completedAtEpochMs)
                    put("noteText", goal.noteText)
                },
            )
        }
        return JSONObject().apply {
            put("monthKey", plan.monthKey)
            put("totalGoals", plan.totalGoals)
            put("generatedAtEpochMs", plan.generatedAtEpochMs)
            put("goals", goalsArray)
        }.toString()
    }

    private fun decodePlan(raw: String): MonthlyGoodDeedsPlan? = runCatching {
        val root = JSONObject(raw)
        val goalsArray = root.getJSONArray("goals")
        val goals = buildList(goalsArray.length()) {
            for (i in 0 until goalsArray.length()) {
                val obj = goalsArray.getJSONObject(i)
                add(
                    MonthlyGoodDeedGoal(
                        id = obj.getString("id"),
                        categoryId = obj.getString("categoryId"),
                        categoryNameAr = obj.getString("categoryNameAr"),
                        titleAr = obj.getString("titleAr"),
                        howToAr = obj.getString("howToAr"),
                        frequencyAr = obj.optString("frequencyAr", ""),
                        originalDateIso = obj.getString("originalDateIso"),
                        assignedDateIso = obj.getString("assignedDateIso"),
                        carriedOverFromDateIso = obj.optString("carriedOverFromDateIso").takeIf { it.isNotBlank() },
                        completedDateIso = obj.optString("completedDateIso").takeIf { it.isNotBlank() },
                        completedAtEpochMs = if (obj.has("completedAtEpochMs") && !obj.isNull("completedAtEpochMs")) {
                            obj.getLong("completedAtEpochMs")
                        } else {
                            null
                        },
                        noteText = obj.optString("noteText", ""),
                    ),
                )
            }
        }
        MonthlyGoodDeedsPlan(
            monthKey = root.getString("monthKey"),
            totalGoals = root.optInt("totalGoals", goals.size),
            goals = goals,
            generatedAtEpochMs = root.optLong("generatedAtEpochMs", 0L),
        )
    }.getOrNull()

    private fun encodeArchives(archives: List<ArchivedGoodDeedsMonth>): String {
        val root = JSONArray()
        archives.forEach { month ->
            val entriesArray = JSONArray()
            month.completedEntries.forEach { entry ->
                entriesArray.put(
                    JSONObject().apply {
                        put("goalId", entry.goalId)
                        put("titleAr", entry.titleAr)
                        put("categoryNameAr", entry.categoryNameAr)
                        put("completedDateIso", entry.completedDateIso)
                        put("noteText", entry.noteText)
                    },
                )
            }
            root.put(
                JSONObject().apply {
                    put("monthKey", month.monthKey)
                    put("totalGoals", month.totalGoals)
                    put("completedGoals", month.completedGoals)
                    put("completionPercent", month.completionPercent)
                    put("completedEntries", entriesArray)
                },
            )
        }
        return root.toString()
    }

    private fun decodeArchives(raw: String): List<ArchivedGoodDeedsMonth> = runCatching {
        val root = JSONArray(raw)
        buildList(root.length()) {
            for (i in 0 until root.length()) {
                val obj = root.getJSONObject(i)
                val entriesArray = obj.optJSONArray("completedEntries") ?: JSONArray()
                val entries = buildList(entriesArray.length()) {
                    for (j in 0 until entriesArray.length()) {
                        val e = entriesArray.getJSONObject(j)
                        add(
                            GoodDeedsArchiveEntry(
                                goalId = e.getString("goalId"),
                                titleAr = e.getString("titleAr"),
                                categoryNameAr = e.getString("categoryNameAr"),
                                completedDateIso = e.getString("completedDateIso"),
                                noteText = e.optString("noteText", ""),
                            ),
                        )
                    }
                }
                add(
                    ArchivedGoodDeedsMonth(
                        monthKey = obj.getString("monthKey"),
                        totalGoals = obj.getInt("totalGoals"),
                        completedGoals = obj.getInt("completedGoals"),
                        completionPercent = obj.getInt("completionPercent"),
                        completedEntries = entries,
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun encodeHistoryCounts(counts: Map<String, Int>): String {
        val obj = JSONObject()
        counts.forEach { (dateIso, count) ->
            if (count > 0) obj.put(dateIso, count)
        }
        return obj.toString()
    }

    private fun decodeHistoryCounts(raw: String): Map<String, Int> = runCatching {
        val obj = JSONObject(raw)
        buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val count = obj.optInt(key, 0)
                if (count > 0) put(key, count)
            }
        }
    }.getOrDefault(emptyMap())

    companion object {
        const val ASSET_FILE = "hoda_good_deeds.json"
    }
}
