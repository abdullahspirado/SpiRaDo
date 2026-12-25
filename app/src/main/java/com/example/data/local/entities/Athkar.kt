package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object AthkarCategories {
    const val MORNING = "MORNING"
    const val EVENING = "EVENING"
    const val AFTER_PRAYER = "AFTER_PRAYER"
    const val SLEEP = "SLEEP"
    const val WAKEUP = "WAKEUP"
}

@Entity(
    tableName = "athkar",
    indices = [
        Index(name = "idx_athkar_category_order", value = ["category", "sort_order"]),
        Index(name = "idx_athkar_favorites_order", value = ["is_favorite", "category", "sort_order"]),
    ],
)
data class Athkar(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "category")
    val category: String, // MORNING, EVENING, AFTER_PRAYER, SLEEP, WAKEUP
    @ColumnInfo(name = "text_ar")
    val textAr: String,
    @ColumnInfo(name = "repeat_count")
    val repeatCount: Int,
    @ColumnInfo(name = "repeat_label_words_ar")
    val repeatLabelWordsAr: String, // e.g., "مرة واحدة", "ثلاث مرات", "سبع مرات"
    @ColumnInfo(name = "source_and_grade_ar")
    val sourceAndGradeAr: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
)

@Entity(
    tableName = "athkar_progress",
    primaryKeys = ["date_iso", "athkar_id"],
    indices = [
        Index(name = "idx_athkar_progress_date_category", value = ["date_iso", "category"]),
    ],
)
data class AthkarProgressEntity(
    @ColumnInfo(name = "date_iso")
    val dateIso: String, // YYYY-MM-DD local date
    @ColumnInfo(name = "athkar_id")
    val athkarId: String,
    @ColumnInfo(name = "category")
    val category: String,
    @ColumnInfo(name = "completed_count")
    val completedCount: Int,
    @ColumnInfo(name = "target_count")
    val targetCount: Int,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "athkar_reading_positions")
data class AthkarReadingPositionEntity(
    @PrimaryKey
    @ColumnInfo(name = "category")
    val category: String,
    @ColumnInfo(name = "last_athkar_id")
    val lastAthkarId: String,
    @ColumnInfo(name = "last_index")
    val lastIndex: Int,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)
