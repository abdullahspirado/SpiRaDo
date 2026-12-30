package com.example.domain.stories

import androidx.compose.runtime.Immutable

@Immutable
data class StoryCategory(
    val id: String,
    val name: String,
    val description: String,
)

@Immutable
data class StoryVideo(
    val url: String,
    val title: String? = null,
)

@Immutable
data class StoryItem(
    val id: String,
    val category: String,
    val order: Int,
    val group: String?,
    val name: String,
    val title: String,
    val summary: String,
    val paragraphs: List<String>,
    val quranSurahs: List<String>,
    val ayahs: List<String>,
    val hadith: List<String>,
    val sira: List<String>,
    val lessons: List<String>,
    val death: String?,
    val video: StoryVideo?,
) {
    val hasQuranSection: Boolean
        get() = quranSurahs.isNotEmpty() || ayahs.isNotEmpty()

    val hasHadithSection: Boolean
        get() = hadith.isNotEmpty()

    val hasSiraSection: Boolean
        get() = sira.isNotEmpty()

    val hasLessonsSection: Boolean
        get() = lessons.isNotEmpty()

    val hasDeathSection: Boolean
        get() = !death.isNullOrBlank()

    val hasVideoUrl: Boolean
        get() = !video?.url.isNullOrBlank()
}

@Immutable
data class StoriesCatalog(
    val name: String,
    val description: String,
    val categories: List<StoryCategory>,
    val items: List<StoryItem>,
) {
    fun prophets(): List<StoryItem> =
        items
            .filter { it.category == CATEGORY_PROPHETS }
            .sortedBy { it.order }

    fun companionsByGroup(): List<Pair<String, List<StoryItem>>> {
        val companions = items
            .filter { it.category == CATEGORY_COMPANIONS }
            .sortedBy { it.order }
        val grouped = companions.groupBy { it.group?.trim().orEmpty().ifEmpty { DEFAULT_COMPANION_GROUP } }
        val orderedKeys = buildList {
            COMPANION_GROUP_ORDER.forEach { key ->
                if (grouped.containsKey(key)) add(key)
            }
            grouped.keys.forEach { key ->
                if (key !in this) add(key)
            }
        }
        return orderedKeys.map { key -> key to grouped.getValue(key) }
    }

    companion object {
        const val CATEGORY_PROPHETS = "prophets"
        const val CATEGORY_COMPANIONS = "companions"
        const val DEFAULT_COMPANION_GROUP = "من أصحابه ﷺ"

        val COMPANION_GROUP_ORDER = listOf(
            "العشرة المبشرون بالجنة",
            "السابقون الأولون",
            "أهل البيت وأمهات المؤمنين",
            "القادة",
            "فقهاء الصحابة وقرّاؤهم",
            "من أصحابه ﷺ",
        )
    }
}
