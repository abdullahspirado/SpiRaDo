package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entities.PrayerTime
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DefaultPrayerRepository
import com.example.data.repository.PrayerRepository
import com.example.di.DefaultAppContainer
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun appContainer_providesPrayerRepositoryViaDi() {
        val container = DefaultAppContainer(context)
        assertNotNull(container.prayerRepository)
    }

    @Test
    fun prayerRepository_reactivelyFollowsActiveCityPreferencesAndSupportsCrud() = runTest {
        val tempFile = File.createTempFile("noor_prayer_repo_prefs", ".preferences_pb")
        tempFile.deleteOnExit()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFile },
        )
        val prefsRepo = UserPreferencesRepository(dataStore)
        val prayerRepo: PrayerRepository = DefaultPrayerRepository(
            prayerTimeDao = database.prayerTimeDao(),
            preferencesRepository = prefsRepo,
        )

        prayerRepo.ensureDefaultAlertConfigs()
        assertEquals(6, prayerRepo.alertConfigs.first().size)

        prayerRepo.setPrayerAlertEnabled("FAJR", false)
        prayerRepo.setPrayerMinuteOffset("FAJR", 3)
        val fajrAlert = prayerRepo.alertConfigs.first().first { it.prayerKey == "FAJR" }
        assertFalse(fajrAlert.enabled)
        assertEquals(3, fajrAlert.minuteOffset)

        val date = "2026-12-01"
        val makkah = CitiesCatalog.findById("makkah")!!
        val cairo = CitiesCatalog.findById("cairo")!!

        val makkahPrayer = PrayerTime(
            scheduleKey = PrayerRepository.buildScheduleKey(
                dateIso = date,
                cityId = makkah.id,
                calculationMethod = CalculationMethod.UMM_AL_QURA,
                asrMadhab = AsrMadhab.SHAFI,
            ),
            dateIso = date,
            cityId = makkah.id,
            cityNameAr = makkah.nameAr,
            timeZoneId = makkah.timeZoneId,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            altitudeMeters = makkah.altitudeMeters,
            calculationMethod = CalculationMethod.UMM_AL_QURA.name,
            asrMadhab = AsrMadhab.SHAFI.name,
            fajrEpochMs = 100L,
            sunriseEpochMs = 200L,
            dhuhrEpochMs = 300L,
            asrEpochMs = 400L,
            maghribEpochMs = 500L,
            ishaEpochMs = 600L,
            computedAtEpochMs = 10L,
        )
        val cairoPrayer = makkahPrayer.copy(
            scheduleKey = PrayerRepository.buildScheduleKey(
                dateIso = date,
                cityId = cairo.id,
                calculationMethod = CalculationMethod.EGYPTIAN,
                asrMadhab = AsrMadhab.SHAFI,
            ),
            cityId = cairo.id,
            cityNameAr = cairo.nameAr,
            timeZoneId = cairo.timeZoneId,
            calculationMethod = CalculationMethod.EGYPTIAN.name,
            fajrEpochMs = 150L,
        )
        prayerRepo.savePrayerTimes(listOf(makkahPrayer, cairoPrayer))

        // Default preference is Makkah + Umm Al-Qura
        val activeMakkah = prayerRepo.observeActivePrayerTimeForDate(date).first()
        assertEquals("مكة المكرمة", activeMakkah?.cityNameAr)

        // Switching user preferences to Cairo reactively emits Cairo's schedule
        prefsRepo.updateCityAndMethod(cairo, CalculationMethod.EGYPTIAN, AsrMadhab.SHAFI)
        val activeCairo = prayerRepo.observeActivePrayerTimeForDate(date).first()
        assertEquals("القاهرة", activeCairo?.cityNameAr)

        // Range observation, update, delete, and prune
        val range = prayerRepo.observeActivePrayerTimesInRange("2026-12-01", "2026-12-05").first()
        assertEquals(1, range.size)

        prayerRepo.updatePrayerTime(cairoPrayer.copy(fajrEpochMs = 175L))
        assertEquals(
            175L,
            prayerRepo.getPrayerTimeForDate(date, cairo.id, CalculationMethod.EGYPTIAN, AsrMadhab.SHAFI)?.fajrEpochMs,
        )

        prayerRepo.deletePrayerTime(cairoPrayer.copy(fajrEpochMs = 175L))
        assertNull(prayerRepo.getPrayerTimeForDate(date, cairo.id, CalculationMethod.EGYPTIAN, AsrMadhab.SHAFI))

        prayerRepo.pruneSchedulesOlderThan("2026-12-02")
        assertEquals(0, prayerRepo.allPrayerTimes.first().size)
    }
}
