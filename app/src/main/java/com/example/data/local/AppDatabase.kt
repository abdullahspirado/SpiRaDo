package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AthkarDao
import com.example.data.local.dao.DailyWirdDao
import com.example.data.local.dao.FavoriteDao
import com.example.data.local.dao.PrayerTimeDao
import com.example.data.local.dao.QuranBookmarkDao
import com.example.data.local.dao.SelfReflectionDao
import com.example.data.local.dao.TasbeehDao
import com.example.data.local.dao.VideoCacheDao
import com.example.data.local.entities.Athkar
import com.example.data.local.entities.AthkarProgressEntity
import com.example.data.local.entities.AthkarReadingPositionEntity
import com.example.data.local.entities.DailyWird
import com.example.data.local.entities.FavoriteEntity
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.PrayerTime
import com.example.data.local.entities.QuranBookmarkEntity
import com.example.data.local.entities.SelfReflectionEntity
import com.example.data.local.entities.TasbeehItemEntity
import com.example.data.local.entities.TasbeehLogEntity
import com.example.data.local.entities.VideoCacheEntity
import com.example.data.local.entities.WirdDailyLogEntity
import com.example.data.local.entities.WirdStreakDayEntity

@Database(
    entities = [
        PrayerTime::class,
        PrayerAlertConfigEntity::class,
        Athkar::class,
        AthkarProgressEntity::class,
        AthkarReadingPositionEntity::class,
        DailyWird::class,
        WirdDailyLogEntity::class,
        WirdStreakDayEntity::class,
        TasbeehItemEntity::class,
        TasbeehLogEntity::class,
        FavoriteEntity::class,
        QuranBookmarkEntity::class,
        VideoCacheEntity::class,
        SelfReflectionEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun prayerTimeDao(): PrayerTimeDao
    abstract fun athkarDao(): AthkarDao
    abstract fun dailyWirdDao(): DailyWirdDao
    abstract fun tasbeehDao(): TasbeehDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun quranBookmarkDao(): QuranBookmarkDao
    abstract fun videoCacheDao(): VideoCacheDao
    abstract fun selfReflectionDao(): SelfReflectionDao

    companion object {
        private const val DB_NAME = "noor_app_database.db"

        /**
         * Safe non-destructive migration from v5 to v6:
         * creates the two new isolated tables (`huda_daily_steps` and `self_reflections`)
         * while preserving 100% of existing Prayer, Quran, Adhkar, Daily Wird, and Tasbih data.
         */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `huda_daily_steps` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `slotIndex` INTEGER NOT NULL,
                        `stepId` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `titleAr` TEXT NOT NULL,
                        `descriptionAr` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `completedAtEpochMs` INTEGER,
                        `updatedAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_huda_daily_steps_dateIso` ON `huda_daily_steps` (`dateIso`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_huda_daily_steps_dateIso_stepId` ON `huda_daily_steps` (`dateIso`, `stepId`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `self_reflections` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `questionId` TEXT NOT NULL,
                        `questionTextAr` TEXT NOT NULL,
                        `noteText` TEXT NOT NULL,
                        `focusArea` TEXT NOT NULL,
                        `nextWeekGoal` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_self_reflections_dateIso` ON `self_reflections` (`dateIso`)",
                )
            }
        }

        /**
         * Safe non-destructive migration from v6 to v7:
         * removes the retired `huda_daily_steps` table while preserving all user data.
         */
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `huda_daily_steps`")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2, 3, 4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
