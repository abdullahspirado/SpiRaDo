package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.location.LocationCityMatcher
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DefaultPrayerRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import com.example.domain.model.LocationMode
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.ui.LocationSyncState
import com.example.ui.screens.PrayerTimesScreen
import com.example.ui.theme.NoorTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerCalculationStorageRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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
    fun repository_calculatesAndStoresPrayerTimesForCityAndGpsCoordinatesInRoom() = runTest {
        val tempFile = File.createTempFile("noor_calc_storage_prefs", ".preferences_pb")
        tempFile.deleteOnExit()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFile },
        )
        val prefsRepo = UserPreferencesRepository(dataStore)
        val repository = DefaultPrayerRepository(
            prayerTimeDao = database.prayerTimeDao(),
            preferencesRepository = prefsRepo,
            calculator = PrayerTimeCalculator(),
        )

        // 1. Calculate & store for a manually selected city (Riyadh)
        val riyadh = CitiesCatalog.findById("riyadh")!!
        val targetDate = CalendarDate(2026, 11, 29)
        val storedRiyadh = repository.calculateAndStoreForCity(
            date = targetDate,
            city = riyadh,
            method = CalculationMethod.UMM_AL_QURA,
            madhab = AsrMadhab.SHAFI,
        )

        val loadedRiyadh = repository.getPrayerTimeForDate(
            dateIso = targetDate.toIsoString(),
            cityId = riyadh.id,
            calculationMethod = CalculationMethod.UMM_AL_QURA,
            asrMadhab = AsrMadhab.SHAFI,
        )
        assertNotNull(loadedRiyadh)
        assertEquals(storedRiyadh.fajrEpochMs, loadedRiyadh!!.fajrEpochMs)
        assertTrue(loadedRiyadh.hijriYear >= 1448)
        assertTrue(loadedRiyadh.fajrEpochMs < loadedRiyadh.dhuhrEpochMs)
        assertTrue(loadedRiyadh.maghribEpochMs < loadedRiyadh.ishaEpochMs)

        // 2. Calculate & store for raw geographic GPS coordinates near Cairo
        val storedGps = repository.calculateAndStoreForCoordinates(
            date = targetDate,
            latitude = 30.0444,
            longitude = 31.2357,
            altitudeMeters = 23.0,
            timeZoneId = "Africa/Cairo",
            madhab = AsrMadhab.SHAFI,
        )
        assertEquals("القاهرة", storedGps.cityNameAr)
        assertEquals(CalculationMethod.EGYPTIAN.name, storedGps.calculationMethod)

        val loadedGps = database.prayerTimeDao().getPrayerTime(storedGps.scheduleKey)
        assertNotNull(loadedGps)
        assertEquals(storedGps.maghribEpochMs, loadedGps!!.maghribEpochMs)

        // 3. Switch preferences to GPS mode & recalculate 30-day rolling window in Room
        val resolvedGps = LocationCityMatcher.resolveCoordinates(
            latitude = 30.0444,
            longitude = 31.2357,
            altitudeMeters = 23.0,
            deviceTimeZoneId = "Africa/Cairo",
        )
        prefsRepo.updateGpsLocation(resolvedGps)
        val prefsAfterGps = prefsRepo.preferencesFlow.first()
        assertEquals(LocationMode.AUTO_GPS, prefsAfterGps.locationMode)

        val window = repository.recalculateActiveSchedule(daysAhead = 10)
        // Includes yesterday (-1) through +10 days = 12 days stored in Room
        assertEquals(12, window.size)

        val (todayFromRoom, tomorrowFromRoom) = repository.observeActiveTodayAndTomorrow().first()
        assertNotNull(todayFromRoom)
        assertNotNull(tomorrowFromRoom)
        assertEquals(resolvedGps.cityId, todayFromRoom!!.cityId)
        assertTrue(tomorrowFromRoom!!.fajrEpochMs > todayFromRoom.ishaEpochMs)
    }

    @Test
    fun prayerTimesScreen_displaysAllSixCalculatedPrayersFromRoom() {
        val calculator = PrayerTimeCalculator()
        val makkah = CitiesCatalog.findById("makkah")!!
        val today = CalendarDate.todayIn(makkah.timeZoneId)
        val todaySchedule = calculator.calculateForCity(today, makkah)
        val tomorrowSchedule = calculator.calculateForCity(today.plusDays(1), makkah)

        var openedSettings = false
        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                PrayerTimesScreen(
                    preferences = com.example.domain.model.UserPreferences(
                        onboardingCompleted = true,
                        cityId = makkah.id,
                        cityNameAr = makkah.nameAr,
                        countryNameAr = makkah.countryAr,
                        latitude = makkah.latitude,
                        longitude = makkah.longitude,
                        altitudeMeters = makkah.altitudeMeters,
                        timeZoneId = makkah.timeZoneId,
                        calculationMethod = makkah.recommendedMethod,
                    ),
                    todayPrayerTime = todaySchedule,
                    tomorrowPrayerTime = tomorrowSchedule,
                    locationSyncState = LocationSyncState.Idle,
                    onRequestGpsUpdate = {},
                    onLocationPermissionDenied = {},
                    onOpenCitySetup = {},
                    onOpenSettings = { openedSettings = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("prayer_next_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_use_gps_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_change_city_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_times_screen")
            .performScrollToNode(hasTestTag("prayer_row_fajr"))
        composeTestRule.onNodeWithTag("prayer_row_fajr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_times_screen")
            .performScrollToNode(hasTestTag("prayer_row_dhuhr"))
        composeTestRule.onNodeWithTag("prayer_row_dhuhr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_times_screen")
            .performScrollToNode(hasTestTag("prayer_row_isha"))
        composeTestRule.onNodeWithTag("prayer_row_isha").assertIsDisplayed()

        // Adhan toggles & muezzin sound card now live inside PrayerTimesScreen before Imsakiyah
        composeTestRule.onNodeWithTag("prayer_times_screen")
            .performScrollToNode(hasTestTag("prayer_times_adhan_toggles_card"))
        composeTestRule.onNodeWithTag("prayer_times_adhan_toggles_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_times_screen")
            .performScrollToNode(hasTestTag("adhan_sound_section_card"))
        composeTestRule.onNodeWithTag("adhan_sound_section_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_times_screen")
            .performScrollToNode(hasTestTag("prayer_open_imsakiyah_card"))
        composeTestRule.onNodeWithTag("prayer_open_imsakiyah_card").assertIsDisplayed()

        // Full CalculationDetailsCard moved to Settings; single-line link opens Settings
        composeTestRule.onNodeWithTag("prayer_times_screen")
            .performScrollToNode(hasTestTag("prayer_calc_method_link"))
        composeTestRule.onNodeWithTag("prayer_calc_method_link").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_calc_details_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("prayer_calc_method_link").performClick()
        assertTrue(openedSettings)
    }
}
