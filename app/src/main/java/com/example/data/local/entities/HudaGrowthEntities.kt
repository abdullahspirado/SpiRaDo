package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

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
