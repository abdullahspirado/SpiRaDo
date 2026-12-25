package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.AthkarCategories
import com.example.data.local.entities.PrayerTime
import com.example.data.repository.NoorLocalRepository
import com.example.di.DatabaseModule
import com.example.di.DefaultAppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoorDatabaseRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: NoorLocalRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = NoorLocalRepository(
            database = database,
            prayerTimeDao = database.prayerTimeDao(),
            athkarDao = database.athkarDao(),
            dailyWirdDao = database.dailyWirdDao(),
            tasbeehDao = database.tasbeehDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun dependencyInjection_providesSingletonAppDatabaseAndAllDaos() {
        val container = DefaultAppContainer(context)
        val dbFromModule = DatabaseModule.provideAppDatabase(context)

        assertSame(container.appDatabase, dbFromModule)
        assertNotNull(container.prayerTimeDao)
        assertNotNull(container.athkarDao)
        assertNotNull(container.dailyWirdDao)
        assertNotNull(container.localRepository)
    }

    @Test
    fun sqliteSchema_createsAllPerformanceIndicesForPrayerAthkarAndWird() {
        val indexNames = mutableSetOf<String>()
        database.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'index'",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                indexNames.add(cursor.getString(0))
            }
        }

        val expectedIndices = listOf(
            "idx_prayer_times_lookup",
            "idx_prayer_times_date",
            "idx_prayer_times_hijri",
            "idx_prayer_alerts_sort",
            "idx_athkar_category_order",
            "idx_athkar_favorites_order",
            "idx_athkar_progress_date_category",
            "idx_daily_wird_order",
            "idx_daily_wird_default",
            "idx_wird_logs_item",
            "idx_wird_streak_qualified_date",
        )
        expectedIndices.forEach { expected ->
            assertTrue("Expected SQLite index '$expected' to exist", expected in indexNames)
        }
    }

    @Test
    fun sqliteSchema_appliesSnakeCaseColumnInfoNames() {
        fun columnsOf(table: String): Set<String> {
            val cols = mutableSetOf<String>()
            database.openHelper.readableDatabase.query("PRAGMA table_info($table)").use { cursor ->
                val nameCol = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    cols.add(cursor.getString(nameCol))
                }
            }
            return cols
        }

        val prayerCols = columnsOf("prayer_times")
        assertTrue(setOf("schedule_key", "date_iso", "city_id", "calculation_method", "fajr_epoch_ms").all { it in prayerCols })

        val athkarCols = columnsOf("athkar")
        assertTrue(setOf("id", "category", "text_ar", "repeat_count", "repeat_label_words_ar", "is_favorite").all { it in athkarCols })

        val wirdCols = columnsOf("daily_wird")
        assertTrue(setOf("id", "title_ar", "source_note", "target_count", "sort_order", "is_default").all { it in wirdCols })
    }

    @Test
    fun prayerTimeDao_savesOfflineSchedulesAndUpdatesPerPrayerAlerts() = runTest {
        repository.initializeDefaults()

        val alerts = repository.prayerAlertConfigs.first()
        assertEquals(6, alerts.size)
        assertTrue(alerts.first { it.prayerKey == "FAJR" }.enabled)
        assertFalse(alerts.first { it.prayerKey == "SUNRISE" }.enabled)

        repository.setPrayerAlertEnabled("FAJR", false)
        val updatedAlerts = repository.prayerAlertConfigs.first()
        assertFalse(updatedAlerts.first { it.prayerKey == "FAJR" }.enabled)

        val day1 = PrayerTime(
            scheduleKey = "2026-11-29|cairo|EGYPTIAN|SHAFI",
            dateIso = "2026-11-29",
            cityId = "cairo",
            cityNameAr = "القاهرة",
            timeZoneId = "Africa/Cairo",
            latitude = 30.0444,
            longitude = 31.2357,
            altitudeMeters = 23.0,
            calculationMethod = "EGYPTIAN",
            asrMadhab = "SHAFI",
            fajrEpochMs = 1795920000000L,
            sunriseEpochMs = 1795925400000L,
            dhuhrEpochMs = 1795946400000L,
            asrEpochMs = 1795957200000L,
            maghribEpochMs = 1795965600000L,
            ishaEpochMs = 1795971000000L,
            hijriYear = 1448,
            hijriMonth = 6,
            hijriDay = 19,
            computedAtEpochMs = 1795910000000L,
        )
        val day2 = day1.copy(
            scheduleKey = "2026-11-30|cairo|EGYPTIAN|SHAFI",
            dateIso = "2026-11-30",
            hijriDay = 20,
        )
        repository.savePrayerTimes(listOf(day1, day2))

        val loaded = repository.observePrayerTime("2026-11-29|cairo|EGYPTIAN|SHAFI").first()
        assertNotNull(loaded)
        assertEquals("القاهرة", loaded?.cityNameAr)

        val range = repository.observePrayerTimesInRange(
            cityId = "cairo",
            calculationMethod = "EGYPTIAN",
            asrMadhab = "SHAFI",
            startDateIso = "2026-11-29",
            endDateIso = "2026-11-30",
        ).first()
        assertEquals(2, range.size)
    }

    @Test
    fun athkarDao_loadsOfflineHisnAlMuslimAndPersistsFavoritesProgressAndLastPosition() = runTest {
        repository.initializeDefaults()
        val hisnRepo = com.example.data.repository.HisnAlMuslimRepository(
            context = context,
            athkarDao = database.athkarDao(),
            favoriteDao = database.favoriteDao(),
        )

        val document = hisnRepo.loadDocument()
        val morning = document.morningCategory
        val evening = document.eveningCategory

        assertNotNull(morning)
        assertNotNull(evening)
        assertTrue(morning!!.adhkar.isNotEmpty())
        assertTrue(evening!!.adhkar.isNotEmpty())
        assertEquals(133, document.categories.size)

        val firstMorning = morning.adhkar.first()
        hisnRepo.toggleFavorite(firstMorning, morning.nameAr, true)
        val favorites = hisnRepo.observeFavoriteDhikrIds().first()
        assertEquals(1, favorites.size)
        assertTrue(firstMorning.uniqueId in favorites)

        hisnRepo.saveDhikrProgress(
            dateIso = "2026-11-29",
            dhikr = firstMorning,
            completedCount = 1,
        )
        val progress = hisnRepo.observeProgressForCategory(
            dateIso = "2026-11-29",
            categoryKey = morning.key,
        ).first()
        assertEquals(1, progress.size)
        assertEquals(1, progress.first().completedCount)
        assertEquals(firstMorning.uniqueId, progress.first().athkarId)

        hisnRepo.saveReadingPosition(
            categoryKey = morning.key,
            lastDhikrId = firstMorning.uniqueId,
            lastIndex = 2,
        )
        val position = hisnRepo.observeReadingPosition(morning.key).first()
        assertNotNull(position)
        assertEquals(2, position?.lastIndex)
    }

    @Test
    fun dailyWirdDao_enforces80PercentStreakRuleAndNeverDoubleCountsDay() = runTest {
        repository.initializeDefaults()
        val items = repository.dailyWirdItems.first()
        assertEquals(7, items.size)

        val date = "2026-11-29"
        items.take(5).forEach { item ->
            repository.recordWirdProgress(date, item.id, 100)
        }
        val belowThreshold = repository.recordWirdProgress(date, items[5].id, 59) // 79%
        assertEquals(79, belowThreshold.completionPercent)
        assertFalse(belowThreshold.qualifiesForStreak)

        val atThreshold = repository.recordWirdProgress(date, items[5].id, 60) // 80%
        assertEquals(80, atThreshold.completionPercent)
        assertTrue(atThreshold.qualifiesForStreak)

        repository.recordWirdProgress(date, items[6].id, 250) // capped to target 100
        val streakRows = repository.wirdStreakDays.first()
        assertEquals(1, streakRows.size)
        assertEquals(date, streakRows.first().dateIso)
        assertEquals(94, streakRows.first().completionPercent)
        assertEquals(1, NoorLocalRepository.computeConsecutiveStreak(date, streakRows))

        val yesterday = "2026-11-28"
        items.take(6).forEach { item ->
            repository.recordWirdProgress(yesterday, item.id, 100)
        }
        val twoDays = repository.wirdStreakDays.first()
        assertEquals(2, NoorLocalRepository.computeConsecutiveStreak(date, twoDays))
    }

    @Test
    fun dailyWirdDao_supportsAddEditAndDeleteItemsLocally() = runTest {
        repository.initializeDefaults()
        val newId = repository.addDailyWird(
            titleAr = "حسبي الله لا إله إلا هو عليه توكلت",
            sourceNote = "ذكر مضاف بواسطة المستخدم",
            targetCount = 7,
        )
        val afterAdd = repository.dailyWirdItems.first()
        assertEquals(8, afterAdd.size)

        val added = afterAdd.first { it.id == newId }
        repository.updateDailyWird(added.copy(targetCount = 10))
        assertEquals(10, repository.dailyWirdItems.first().first { it.id == newId }.targetCount)

        repository.deleteDailyWird(newId)
        assertEquals(7, repository.dailyWirdItems.first().size)
    }

    @Test
    fun allThreeCoreDaos_supportFullCrudOperations() = runTest {
        // 1. PrayerTime CRUD
        val prayerDao = database.prayerTimeDao()
        val prayer = PrayerTime(
            scheduleKey = "2026-12-01|makkah|UMM_AL_QURA|SHAFI",
            dateIso = "2026-12-01",
            cityId = "makkah",
            cityNameAr = "مكة المكرمة",
            timeZoneId = "Asia/Riyadh",
            latitude = 21.4225,
            longitude = 39.8262,
            altitudeMeters = 277.0,
            calculationMethod = "UMM_AL_QURA",
            asrMadhab = "SHAFI",
            fajrEpochMs = 1L,
            sunriseEpochMs = 2L,
            dhuhrEpochMs = 3L,
            asrEpochMs = 4L,
            maghribEpochMs = 5L,
            ishaEpochMs = 6L,
            computedAtEpochMs = 10L,
        )
        prayerDao.upsertPrayerTime(prayer)
        assertEquals("مكة المكرمة", prayerDao.getPrayerTime(prayer.scheduleKey)?.cityNameAr)
        prayerDao.updatePrayerTime(prayer.copy(cityNameAr = "مكة"))
        assertEquals("مكة", prayerDao.getPrayerTime(prayer.scheduleKey)?.cityNameAr)
        prayerDao.deletePrayerTime(prayer.copy(cityNameAr = "مكة"))
        assertEquals(null, prayerDao.getPrayerTime(prayer.scheduleKey))

        // 2. Athkar CRUD
        val athkarDao = database.athkarDao()
        val dhikr = com.example.data.local.entities.Athkar(
            id = "custom_01",
            category = AthkarCategories.MORNING,
            textAr = "سبحان الله",
            repeatCount = 3,
            repeatLabelWordsAr = "ثلاث مرات",
            sourceAndGradeAr = "صحيح مسلم",
            sortOrder = 99,
        )
        athkarDao.insertAthkar(dhikr)
        assertEquals(3, athkarDao.getAthkarById("custom_01")?.repeatCount)
        athkarDao.updateAthkar(dhikr.copy(repeatCount = 7, repeatLabelWordsAr = "سبع مرات"))
        assertEquals(7, athkarDao.getAthkarById("custom_01")?.repeatCount)
        athkarDao.deleteAthkar(dhikr.copy(repeatCount = 7, repeatLabelWordsAr = "سبع مرات"))
        assertEquals(null, athkarDao.getAthkarById("custom_01"))

        // 3. DailyWird CRUD
        val wirdDao = database.dailyWirdDao()
        val id = wirdDao.insertWirdItem(
            com.example.data.local.entities.DailyWird(
                titleAr = "سبحان الله",
                sourceNote = "صحيح مسلم",
                targetCount = 33,
                sortOrder = 1,
            ),
        )
        val created = wirdDao.getWirdItemById(id)!!
        wirdDao.updateWirdItem(created.copy(targetCount = 100))
        assertEquals(100, wirdDao.getWirdItemById(id)?.targetCount)
        wirdDao.deleteWirdItem(created.copy(targetCount = 100))
        assertEquals(null, wirdDao.getWirdItemById(id))
    }

    @Test
    fun tasbeeh_aggregatesSameDayLogsAndStreakHandlesMalformedDateSafely() = runTest {
        repository.initializeDefaults()
        val firstItem = repository.tasbeehItems.first().first()
        val dateIso = "2026-12-01"

        repeat(5) {
            repository.incrementTasbeeh(firstItem, dateIso)
        }

        val logs = repository.tasbeehRecentLogs.first()
        val matchingLogs = logs.filter { it.dateIso == dateIso && it.tasbeehItemId == firstItem.id }
        assertEquals(1, matchingLogs.size)
        assertEquals(5, matchingLogs.first().countAdded)
        assertEquals(5, repository.observeTodayTasbeehTotal(dateIso).first())

        assertEquals(0, NoorLocalRepository.computeConsecutiveStreak("not-a-valid-date", emptyList()))
    }
}
