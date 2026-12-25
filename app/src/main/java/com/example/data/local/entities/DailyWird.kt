package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_wird",
    indices = [
        Index(name = "idx_daily_wird_order", value = ["sort_order", "id"]),
        Index(name = "idx_daily_wird_default", value = ["is_default"]),
    ],
)
data class DailyWird(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "title_ar")
    val titleAr: String,
    @ColumnInfo(name = "source_note")
    val sourceNote: String,
    @ColumnInfo(name = "target_count")
    val targetCount: Int,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
)

@Entity(
    tableName = "wird_daily_logs",
    primaryKeys = ["date_iso", "wird_item_id"],
    indices = [
        Index(name = "idx_wird_logs_item", value = ["wird_item_id"]),
    ],
)
data class WirdDailyLogEntity(
    @ColumnInfo(name = "date_iso")
    val dateIso: String, // YYYY-MM-DD in local timezone
    @ColumnInfo(name = "wird_item_id")
    val wirdItemId: Long,
    @ColumnInfo(name = "completed_count")
    val completedCount: Int,
    @ColumnInfo(name = "target_count_snapshot")
    val targetCountSnapshot: Int,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "wird_streak_days",
    indices = [
        Index(name = "idx_wird_streak_qualified_date", value = ["qualifies_for_streak", "date_iso"]),
    ],
)
data class WirdStreakDayEntity(
    @PrimaryKey
    @ColumnInfo(name = "date_iso")
    val dateIso: String, // Unique per day — guarantees each day is counted at most once
    @ColumnInfo(name = "completed_total")
    val completedTotal: Int,
    @ColumnInfo(name = "target_total")
    val targetTotal: Int,
    @ColumnInfo(name = "completion_percent")
    val completionPercent: Int,
    @ColumnInfo(name = "qualifies_for_streak")
    val qualifiesForStreak: Boolean, // True when completionPercent >= 80
    @ColumnInfo(name = "recorded_at_epoch_ms")
    val recordedAtEpochMs: Long,
)
