package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.di.DefaultAppContainer
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerCalculatorService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerCalculatorServiceTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var service: PrayerCalculatorService

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        service = PrayerCalculatorService(database.prayerTimeDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun appContainer_providesPrayerCalculatorServiceViaDi() {
        val container = DefaultAppContainer(context)
        assertNotNull(container.prayerCalculatorService)
    }

    @Test
    fun calculateAndStore_withCoordinates_usesAdhan2AndPersistsToRoom() = runTest {
        val date = CalendarDate(2025, 1, 15)

        // Makkah coordinates
        val storedMakkah = service.calculateAndStore(
            latitude = 21.4225,
            longitude = 39.8262,
            date = date,
            timeZoneId = "Asia/Riyadh",
            method = CalculationMethod.UMM_AL_QURA,
            madhab = AsrMadhab.SHAFI,
        )

        val fromDb = database.prayerTimeDao().getPrayerTime(storedMakkah.scheduleKey)
        assertNotNull(fromDb)
        assertEquals("مكة المكرمة", fromDb!!.cityNameAr)
        assertEquals("2025-01-15", fromDb.dateIso)
        assertTrue(fromDb.fajrEpochMs < fromDb.sunriseEpochMs)
        assertTrue(fromDb.sunriseEpochMs < fromDb.dhuhrEpochMs)
        assertTrue(fromDb.dhuhrEpochMs < fromDb.asrEpochMs)
        assertTrue(fromDb.asrEpochMs < fromDb.maghribEpochMs)
        assertTrue(fromDb.maghribEpochMs < fromDb.ishaEpochMs)
        assertEquals(90L, (fromDb.ishaEpochMs - fromDb.maghribEpochMs) / 60_000L)
    }

    @Test
    fun calculateAndStoreForDays_persistsMultiDayRangeInRoom() = runTest {
        val startDate = CalendarDate(2025, 7, 1)

        val saved = service.calculateAndStoreForDays(
            latitude = 30.0444,
            longitude = 31.2357,
            startDate = startDate,
            daysCount = 7,
            timeZoneId = "Africa/Cairo",
            method = CalculationMethod.EGYPTIAN,
            madhab = AsrMadhab.HANAFI,
        )

        assertEquals(7, saved.size)
        val allRows = database.prayerTimeDao().observeAllPrayerTimes().first()
        assertEquals(7, allRows.size)
        assertEquals("2025-07-01", allRows.first().dateIso)
        assertEquals("2025-07-07", allRows.last().dateIso)
        assertEquals("القاهرة", allRows.first().cityNameAr)
        assertEquals(AsrMadhab.HANAFI.name, allRows.first().asrMadhab)
    }
}
