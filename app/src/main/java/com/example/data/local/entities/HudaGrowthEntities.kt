package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local Room table for «خطوة هُدى» daily practical steps & completion history.
 * Strictly isolated from prayer, Quran, and Adhkar tables.
 */
@Entity(
    tableName = "huda_daily_steps",
    indices = [
        Index(value = ["dateIso"]),
        Index(value = ["dateIso", "stepId"], unique = true),
    ],
)
data class HudaDailyStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String, // YYYY-MM-DD in user's local timezone
    val slotIndex: Int,  // 0, 1, 2
    val stepId: String,
    val category: String, // HudaStepCategory.name
    val titleAr: String,
    val descriptionAr: String,
    val status: String, // HudaStepStatus.name: PENDING / COMPLETED / POSTPONED / SKIPPED
    val completedAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

/**
 * Local-only private Room table for «وقفة مع النفس» personal daily reflections.
 * Never transmitted over the network and never surfaced on public screens.
 */
@Entity(
    tableName = "self_reflections",
    indices = [
        Index(value = ["dateIso"], unique = true),
    ],
)
data class SelfReflectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String, // YYYY-MM-DD
    val questionId: String,
    val questionTextAr: String,
    val noteText: String,
    val focusArea: String, // ReflectionFocusArea.name
    val nextWeekGoal: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
