package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tasbeeh_items")
data class TasbeehItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phraseAr: String,
    val targetCount: Int = 33,
    val currentCount: Int = 0,
    val totalAllTime: Long = 0,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "tasbeeh_logs",
    indices = [Index(value = ["dateIso"])],
)
data class TasbeehLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tasbeehItemId: Long,
    val phraseAr: String,
    val countAdded: Int,
    val dateIso: String,
    val timestampEpochMs: Long,
)

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["category"])],
)
data class FavoriteEntity(
    @PrimaryKey val compositeKey: String, // e.g., "dhikr:morning_01", "dua:quran_01", "ayah:2:255"
    val category: String,
    val itemId: String,
    val titleAr: String,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "quran_bookmarks")
data class QuranBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val surahNumber: Int,
    val ayahNumber: Int,
    val pageNumber: Int,
    val juzNumber: Int,
    val note: String = "",
    val createdAtEpochMs: Long,
)

@Entity(tableName = "video_cache")
data class VideoCacheEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val publishedIso: String,
    val thumbnailUrl: String,
    val videoUrl: String,
    val fetchedAtEpochMs: Long,
    val sortOrder: Int,
)
