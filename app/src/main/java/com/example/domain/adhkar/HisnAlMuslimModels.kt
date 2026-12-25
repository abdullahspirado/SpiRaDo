package com.example.domain.adhkar

import com.example.data.local.entities.AthkarProgressEntity
import org.json.JSONObject

object HisnAlMuslimConstants {
    const val ASSET_FILE = "adhkar_hisn_almuslim.json"
    const val CATEGORY_MORNING = "hisn_morning"
    const val CATEGORY_EVENING = "hisn_evening"
    const val FAVORITE_CATEGORY_KEY = "hisn_dhikr"

    fun categoryKeyForSourceId(sourceId: Int): String = "hisn_cat_$sourceId"

    fun dhikrUniqueId(categoryKey: String, itemId: Int): String = "${categoryKey}_$itemId"
}

enum class MorningEveningAudience {
    BOTH,
    MORNING_ONLY,
    EVENING_ONLY,
}

data class HisnDhikr(
    val uniqueId: String,
    val categoryKey: String,
    val sourceCategoryId: Int,
    val itemId: Int,
    /** Verbatim text loaded directly from adhkar_hisn_almuslim.json with zero modification. */
    val text: String,
    /** Exact repeat count loaded from the JSON file's `count` field. */
    val count: Int,
)

data class HisnCategory(
    val key: String,
    val sourceCategoryId: Int,
    val displayOrder: Int,
    val nameAr: String,
    val adhkar: List<HisnDhikr>,
    val isMorning: Boolean = false,
    val isEvening: Boolean = false,
)

data class HisnAlMuslimDocument(
    val source: String,
    val categories: List<HisnCategory>,
) {
    val morningCategory: HisnCategory?
        get() = categories.firstOrNull { it.key == HisnAlMuslimConstants.CATEGORY_MORNING }

    val eveningCategory: HisnCategory?
        get() = categories.firstOrNull { it.key == HisnAlMuslimConstants.CATEGORY_EVENING }

    val categoriesByKey: Map<String, HisnCategory> by lazy {
        categories.associateBy { it.key }
    }

    val allDhikrById: Map<String, HisnDhikr> by lazy {
        categories.flatMap { it.adhkar }.associateBy { it.uniqueId }
    }

    val totalDhikrCount: Int by lazy {
        categories.sumOf { it.adhkar.size }
    }
}

data class CategoryCompletionStatus(
    val categoryKey: String,
    val categoryNameAr: String,
    val completedCount: Int,
    val totalCount: Int,
    val completedDhikrIds: Set<String>,
) {
    val percent: Int
        get() = if (totalCount > 0) ((completedCount * 100.0) / totalCount).toInt().coerceIn(0, 100) else 0

    val isFullyCompleted: Boolean
        get() = totalCount > 0 && completedCount >= totalCount
}

data class DailyMorningEveningWirdSummary(
    val morning: CategoryCompletionStatus,
    val evening: CategoryCompletionStatus,
    val otherCompletedCategories: List<CategoryCompletionStatus>,
) {
    val totalMorningAndEvening: Int
        get() = morning.totalCount + evening.totalCount

    val completedMorningAndEvening: Int
        get() = morning.completedCount + evening.completedCount

    val overallPercent: Int
        get() = if (totalMorningAndEvening > 0) {
            ((completedMorningAndEvening * 100.0) / totalMorningAndEvening).toInt().coerceIn(0, 100)
        } else {
            0
        }

    companion object {
        val EMPTY = DailyMorningEveningWirdSummary(
            morning = CategoryCompletionStatus(
                categoryKey = HisnAlMuslimConstants.CATEGORY_MORNING,
                categoryNameAr = "أذكار الصباح",
                completedCount = 0,
                totalCount = 0,
                completedDhikrIds = emptySet(),
            ),
            evening = CategoryCompletionStatus(
                categoryKey = HisnAlMuslimConstants.CATEGORY_EVENING,
                categoryNameAr = "أذكار المساء",
                completedCount = 0,
                totalCount = 0,
                completedDhikrIds = emptySet(),
            ),
            otherCompletedCategories = emptyList(),
        )
    }
}

/**
 * Pure parser and Morning/Evening classifier for the bundled Hisn Al-Muslim JSON file.
 * Preserves every dhikr `text` string byte-for-byte without editing a single character.
 */
object HisnAlMuslimParser {

    private val DIACRITICS_REGEX = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
    private val WHITESPACE_REGEX = Regex("\\s+")

    /**
     * Normalizes Arabic text ONLY for search and Morning/Evening cue detection.
     * Never used to alter displayed dhikr texts.
     */
    fun normalizeArabicForMatching(text: String): String {
        val withoutDiacritics = DIACRITICS_REGEX.replace(text, "")
        val sb = StringBuilder(withoutDiacritics.length)
        for (ch in withoutDiacritics) {
            sb.append(
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ى' -> 'ي'
                    'ة' -> 'ه'
                    else -> ch
                },
            )
        }
        return WHITESPACE_REGEX.replace(sb.toString(), " ").trim()
    }

    /**
     * Classifies an item inside "أذكار الصباح والمساء" into Morning-only, Evening-only, or Both
     * based on its exact Arabic wording (أصبحنا / إذا أصبح vs أمسينا / إذا أمسى).
     */
    fun classifyMorningEvening(rawText: String): MorningEveningAudience {
        val normalized = normalizeArabicForMatching(rawText)
        val hasMorningCue = normalized.contains("اذا اصبح") ||
            normalized.contains("اصبحنا") ||
            normalized.contains("اصبحت") ||
            normalized.contains("ما اصبح") ||
            normalized.contains("في الصباح")

        val hasEveningCue = normalized.contains("اذا امسي") ||
            normalized.contains("امسينا") ||
            normalized.contains("امسيت") ||
            normalized.contains("ما امسي") ||
            normalized.contains("في المساء")

        return when {
            hasMorningCue && !hasEveningCue -> MorningEveningAudience.MORNING_ONLY
            hasEveningCue && !hasMorningCue -> MorningEveningAudience.EVENING_ONLY
            else -> MorningEveningAudience.BOTH
        }
    }

    fun parseJson(rawJson: String): HisnAlMuslimDocument {
        val root = JSONObject(rawJson)
        val source = root.optString("source", "حصن المسلم - سعيد بن علي بن وهف القحطاني")
        val categoriesArray = root.getJSONArray("categories")
        val parsedCategories = ArrayList<HisnCategory>(categoriesArray.length() + 1)

        var displayOrder = 1
        for (i in 0 until categoriesArray.length()) {
            val catObj = categoriesArray.getJSONObject(i)
            val sourceCategoryId = catObj.getInt("id")
            val rawName = catObj.getString("name")
            val adhkarArray = catObj.getJSONArray("adhkar")

            val normalizedName = normalizeArabicForMatching(rawName)
            val isCombinedMorningEvening = sourceCategoryId == 1 ||
                (normalizedName.contains("الصباح") && normalizedName.contains("المساء"))

            if (isCombinedMorningEvening) {
                val morningItems = mutableListOf<HisnDhikr>()
                val eveningItems = mutableListOf<HisnDhikr>()

                for (j in 0 until adhkarArray.length()) {
                    val dhikrObj = adhkarArray.getJSONObject(j)
                    val itemId = dhikrObj.getInt("id")
                    val verbatimText = dhikrObj.getString("text")
                    val count = dhikrObj.optInt("count", 1).coerceAtLeast(1)

                    val audience = classifyMorningEvening(verbatimText)
                    if (audience == MorningEveningAudience.BOTH || audience == MorningEveningAudience.MORNING_ONLY) {
                        morningItems.add(
                            HisnDhikr(
                                uniqueId = HisnAlMuslimConstants.dhikrUniqueId(
                                    HisnAlMuslimConstants.CATEGORY_MORNING,
                                    itemId,
                                ),
                                categoryKey = HisnAlMuslimConstants.CATEGORY_MORNING,
                                sourceCategoryId = sourceCategoryId,
                                itemId = itemId,
                                text = verbatimText,
                                count = count,
                            ),
                        )
                    }
                    if (audience == MorningEveningAudience.BOTH || audience == MorningEveningAudience.EVENING_ONLY) {
                        eveningItems.add(
                            HisnDhikr(
                                uniqueId = HisnAlMuslimConstants.dhikrUniqueId(
                                    HisnAlMuslimConstants.CATEGORY_EVENING,
                                    itemId,
                                ),
                                categoryKey = HisnAlMuslimConstants.CATEGORY_EVENING,
                                sourceCategoryId = sourceCategoryId,
                                itemId = itemId,
                                text = verbatimText,
                                count = count,
                            ),
                        )
                    }
                }

                parsedCategories.add(
                    HisnCategory(
                        key = HisnAlMuslimConstants.CATEGORY_MORNING,
                        sourceCategoryId = sourceCategoryId,
                        displayOrder = displayOrder++,
                        nameAr = "أذكار الصباح",
                        adhkar = morningItems,
                        isMorning = true,
                    ),
                )
                parsedCategories.add(
                    HisnCategory(
                        key = HisnAlMuslimConstants.CATEGORY_EVENING,
                        sourceCategoryId = sourceCategoryId,
                        displayOrder = displayOrder++,
                        nameAr = "أذكار المساء",
                        adhkar = eveningItems,
                        isEvening = true,
                    ),
                )
            } else {
                val categoryKey = HisnAlMuslimConstants.categoryKeyForSourceId(sourceCategoryId)
                val items = ArrayList<HisnDhikr>(adhkarArray.length())
                for (j in 0 until adhkarArray.length()) {
                    val dhikrObj = adhkarArray.getJSONObject(j)
                    val itemId = dhikrObj.getInt("id")
                    val verbatimText = dhikrObj.getString("text")
                    val count = dhikrObj.optInt("count", 1).coerceAtLeast(1)
                    items.add(
                        HisnDhikr(
                            uniqueId = HisnAlMuslimConstants.dhikrUniqueId(categoryKey, itemId),
                            categoryKey = categoryKey,
                            sourceCategoryId = sourceCategoryId,
                            itemId = itemId,
                            text = verbatimText,
                            count = count,
                        ),
                    )
                }
                parsedCategories.add(
                    HisnCategory(
                        key = categoryKey,
                        sourceCategoryId = sourceCategoryId,
                        displayOrder = displayOrder++,
                        nameAr = rawName,
                        adhkar = items,
                    ),
                )
            }
        }

        return HisnAlMuslimDocument(
            source = source,
            categories = parsedCategories,
        )
    }

    fun computeMorningEveningWirdSummary(
        document: HisnAlMuslimDocument?,
        todayProgress: List<AthkarProgressEntity>,
    ): DailyMorningEveningWirdSummary {
        if (document == null) return DailyMorningEveningWirdSummary.EMPTY

        val progressById = todayProgress.associateBy { it.athkarId }

        fun statusFor(category: HisnCategory?): CategoryCompletionStatus {
            if (category == null) {
                return CategoryCompletionStatus("", "", 0, 0, emptySet())
            }
            val completedIds = category.adhkar
                .filter { dhikr ->
                    val done = progressById[dhikr.uniqueId]?.completedCount ?: 0
                    done >= dhikr.count
                }
                .map { it.uniqueId }
                .toSet()
            return CategoryCompletionStatus(
                categoryKey = category.key,
                categoryNameAr = category.nameAr,
                completedCount = completedIds.size,
                totalCount = category.adhkar.size,
                completedDhikrIds = completedIds,
            )
        }

        val morningStatus = statusFor(document.morningCategory)
        val eveningStatus = statusFor(document.eveningCategory)

        val otherCategories = document.categories
            .filter { !it.isMorning && !it.isEvening }
            .mapNotNull { cat ->
                val status = statusFor(cat)
                if (status.completedCount > 0) status else null
            }

        return DailyMorningEveningWirdSummary(
            morning = morningStatus,
            evening = eveningStatus,
            otherCompletedCategories = otherCategories,
        )
    }
}
