package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.dao.AthkarDao
import com.example.data.local.dao.DailyWirdDao
import com.example.data.local.dao.FavoriteDao
import com.example.data.local.dao.HudaStepDao
import com.example.data.local.dao.PrayerTimeDao
import com.example.data.local.dao.QuranBookmarkDao
import com.example.data.local.dao.SelfReflectionDao
import com.example.data.local.dao.TasbeehDao
import com.example.data.local.dao.VideoCacheDao

/**
 * Dependency Injection provider module for Room AppDatabase and its DAOs.
 */
object DatabaseModule {
    fun provideAppDatabase(context: Context): AppDatabase = AppDatabase.getInstance(context)

    fun providePrayerTimeDao(database: AppDatabase): PrayerTimeDao = database.prayerTimeDao()

    fun provideAthkarDao(database: AppDatabase): AthkarDao = database.athkarDao()

    fun provideDailyWirdDao(database: AppDatabase): DailyWirdDao = database.dailyWirdDao()

    fun provideTasbeehDao(database: AppDatabase): TasbeehDao = database.tasbeehDao()

    fun provideFavoriteDao(database: AppDatabase): FavoriteDao = database.favoriteDao()

    fun provideQuranBookmarkDao(database: AppDatabase): QuranBookmarkDao = database.quranBookmarkDao()

    fun provideVideoCacheDao(database: AppDatabase): VideoCacheDao = database.videoCacheDao()

    fun provideHudaStepDao(database: AppDatabase): HudaStepDao = database.hudaStepDao()

    fun provideSelfReflectionDao(database: AppDatabase): SelfReflectionDao = database.selfReflectionDao()
}
