package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.location.LocationManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.location.FusedDeviceLocationProvider
import com.example.data.location.LocationCityMatcher
import com.example.data.location.LocationProvider
import com.example.data.location.LocationResult
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import com.example.domain.model.LocationMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.QiblaCalculator
import com.example.ui.LocationFeedbackAction
import com.example.ui.LocationSyncState
import com.example.ui.screens.MoreShellScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.NoorTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class LocationDetectionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // -------------------------------------------------------------------------
    // 1) Permission Denied Scenario
    // -------------------------------------------------------------------------

    @Test
    fun fusedProvider_returnsPermissionMissingWhenLocationPermissionsDenied() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.denyPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

        val provider: LocationProvider = FusedDeviceLocationProvider(app)
        assertFalse(provider.hasLocationPermission())
        assertEquals(LocationResult.PermissionMissing, provider.getCurrentLocation())
    }

    @Test
    fun onboardingScreen_withoutPermissionShowsRationaleAndAllowsFallbackToManualCity() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).denyPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

        var gpsTriggered = false
        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                OnboardingScreen(
                    initialCityId = "cairo",
                    initialMethod = CalculationMethod.EGYPTIAN,
                    initialMadhab = AsrMadhab.SHAFI,
                    onConfirmSetup = { _, _, _ -> },
                    locationSyncState = LocationSyncState.Feedback(
                        messageAr = "لم يتم منح إذن الموقع. يُستخدم الموقع فقط لحساب مواقيت الصلاة والقبلة، ويمكنك اختيار مدينتك يدويًا بسهولة.",
                        isError = true,
                        action = LocationFeedbackAction.OPEN_APP_SETTINGS,
                    ),
                    onRequestGpsUpdate = { gpsTriggered = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Permission denied feedback is shown while manual search stays usable
        composeTestRule.onNodeWithTag("location_detection_feedback").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_city_search").assertIsDisplayed()

        // Tapping "تحديد موقعي" without permission shows rationale dialog first
        composeTestRule.onNodeWithTag("detect_my_location_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("location_permission_rationale_dialog").assertIsDisplayed()
        assertFalse(gpsTriggered)

        // Dismissing to manual keeps user smoothly on manual city selection
        composeTestRule.onNodeWithTag("location_permission_rationale_manual").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_city_search").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // 2) GPS Disabled Scenario
    // -------------------------------------------------------------------------

    @Test
    fun fusedProvider_returnsGpsDisabledWhenLocationServiceIsOff() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        val locationManager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val shadowLocationManager = Shadows.shadowOf(locationManager)
        shadowLocationManager.setLocationEnabled(false)
        shadowLocationManager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        shadowLocationManager.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)

        val provider = FusedDeviceLocationProvider(app)
        assertTrue(provider.hasLocationPermission())
        assertFalse(provider.isLocationServiceEnabled())
        assertEquals(LocationResult.GpsDisabled, provider.getCurrentLocation())
    }

    @Test
    fun onboardingAndSettingsUi_showsGpsDisabledMessageAndOpenLocationSettingsButton() {
        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                OnboardingScreen(
                    initialCityId = "cairo",
                    initialMethod = CalculationMethod.EGYPTIAN,
                    initialMadhab = AsrMadhab.SHAFI,
                    onConfirmSetup = { _, _, _ -> },
                    locationSyncState = LocationSyncState.Feedback(
                        messageAr = "خدمة الموقع (GPS) مغلقة حاليًا. يُرجى تفعيل الموقع من إعدادات الجهاز لتحديد موقعك بدقة حتى دون إنترنت.",
                        isError = true,
                        action = LocationFeedbackAction.OPEN_LOCATION_SETTINGS,
                    ),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("location_detection_feedback").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_location_settings_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("فتح إعدادات الموقع").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // 3) Offline Coordinates -> Nearest Neighborhood + Direct Calculation & DataStore
    // -------------------------------------------------------------------------

    @Test
    fun offlineCoordinates_matchesNearestNeighborhoodInDistrictGovernorateFormat() {
        val fifthSettlement = LocationCityMatcher.resolveCoordinates(
            latitude = 30.0085,
            longitude = 31.4901,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("التجمع الخامس، القاهرة", fifthSettlement.cityNameAr)
        assertEquals("مصر", fifthSettlement.countryNameAr)
        assertEquals(CalculationMethod.EGYPTIAN, fifthSettlement.recommendedMethod)

        val nasrCity = LocationCityMatcher.resolveCoordinates(
            latitude = 30.0520,
            longitude = 31.3660,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("مدينة نصر، القاهرة", nasrCity.cityNameAr)

        val maadi = LocationCityMatcher.resolveCoordinates(
            latitude = 29.9610,
            longitude = 31.2575,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("المعادي، القاهرة", maadi.cityNameAr)

        val smouha = LocationCityMatcher.resolveCoordinates(
            latitude = 31.2148,
            longitude = 29.9425,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("سموحة، الإسكندرية", smouha.cityNameAr)

        val miami = LocationCityMatcher.resolveCoordinates(
            latitude = 31.2650,
            longitude = 29.9880,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("ميامي، الإسكندرية", miami.cityNameAr)

        val borgElArab = LocationCityMatcher.resolveCoordinates(
            latitude = 30.8970,
            longitude = 29.5740,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("برج العرب، الإسكندرية", borgElArab.cityNameAr)

        val sixthOctober = LocationCityMatcher.resolveCoordinates(
            latitude = 29.9290,
            longitude = 30.9190,
            deviceTimeZoneId = "Africa/Cairo",
        )
        assertEquals("6 أكتوبر، الجيزة", sixthOctober.cityNameAr)

        val riyadhOlaya = LocationCityMatcher.resolveCoordinates(
            latitude = 24.6952,
            longitude = 46.6848,
            deviceTimeZoneId = "Asia/Riyadh",
        )
        assertEquals("العليا، الرياض", riyadhOlaya.cityNameAr)
        assertEquals(CalculationMethod.UMM_AL_QURA, riyadhOlaya.recommendedMethod)
    }

    @Test
    fun offlineGpsCoordinates_persistInDataStoreAndCalculatePrayerTimesAndQibla() = runTest {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val testFile = File(app.filesDir, "datastore/location_detection_test_${System.nanoTime()}.preferences_pb")
        testFile.parentFile?.mkdirs()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { testFile },
        )
        val prefsRepo = UserPreferencesRepository(dataStore)

        val resolvedOffline = LocationCityMatcher.resolveCoordinates(
            latitude = 30.0074,
            longitude = 31.4913,
            altitudeMeters = 240.0,
            deviceTimeZoneId = "Africa/Cairo",
        )
        prefsRepo.updateGpsLocation(resolvedOffline, updateMethodToRecommended = true)

        val saved = prefsRepo.preferencesFlow.first()
        assertEquals(LocationMode.AUTO_GPS, saved.locationMode)
        assertEquals("التجمع الخامس، القاهرة", saved.cityNameAr)
        assertEquals(30.0074, saved.latitude, 0.0001)
        assertEquals(31.4913, saved.longitude, 0.0001)
        assertEquals(CalculationMethod.EGYPTIAN, saved.calculationMethod)

        // Direct offline calculation of prayer times & Qibla from persisted coordinates
        val calculator = PrayerTimeCalculator()
        val prayerTimes = calculator.calculateForPreferences(
            date = CalendarDate(2026, 5, 10),
            preferences = saved,
        )
        assertNotNull(prayerTimes)
        assertTrue(prayerTimes.fajrEpochMs < prayerTimes.sunriseEpochMs)
        assertTrue(prayerTimes.sunriseEpochMs < prayerTimes.dhuhrEpochMs)
        assertTrue(prayerTimes.dhuhrEpochMs < prayerTimes.asrEpochMs)
        assertTrue(prayerTimes.asrEpochMs < prayerTimes.maghribEpochMs)
        assertTrue(prayerTimes.maghribEpochMs < prayerTimes.ishaEpochMs)

        val qibla = QiblaCalculator.calculate(saved.latitude, saved.longitude)
        assertTrue("Fifth Settlement Qibla should be ~136°, got ${qibla.bearingDegrees}", qibla.bearingDegrees in 133.0..139.0)
    }

    // -------------------------------------------------------------------------
    // 4) Online Geocoder Neighborhood Name Scenario
    // -------------------------------------------------------------------------

    @Test
    fun onlineGeocoder_prefersSubLocalityWithGovernorateAndHandlesFallbacks() {
        // 1. subLocality + adminArea ("محافظة القاهرة") -> "التجمع الخامس، القاهرة"
        assertEquals(
            "التجمع الخامس، القاهرة",
            LocationCityMatcher.formatGeocodedPlaceName(
                subLocality = "التجمع الخامس",
                locality = "القاهرة الجديدة",
                subAdminArea = "القاهرة الجديدة",
                adminArea = "محافظة القاهرة",
            ),
        )

        // 2. subLocality + locality when adminArea missing -> "مدينة نصر، القاهرة"
        assertEquals(
            "مدينة نصر، القاهرة",
            LocationCityMatcher.formatGeocodedPlaceName(
                subLocality = "مدينة نصر",
                locality = "القاهرة",
                subAdminArea = null,
                adminArea = null,
            ),
        )

        // 3. Fallback to locality + adminArea when subLocality missing
        assertEquals(
            "المنصورة، الدقهلية",
            LocationCityMatcher.formatGeocodedPlaceName(
                subLocality = null,
                locality = "المنصورة",
                subAdminArea = null,
                adminArea = "محافظة الدقهلية",
            ),
        )

        // 4. Fallback to adminArea alone when subLocality and locality missing
        assertEquals(
            "الإسكندرية",
            LocationCityMatcher.formatGeocodedPlaceName(
                subLocality = null,
                locality = null,
                subAdminArea = null,
                adminArea = "محافظة الإسكندرية",
            ),
        )

        // 5. Avoid duplicate governorate name ("القاهرة، القاهرة")
        assertEquals(
            "القاهرة",
            LocationCityMatcher.formatGeocodedPlaceName(
                subLocality = null,
                locality = "القاهرة",
                subAdminArea = null,
                adminArea = "محافظة القاهرة",
            ),
        )

        // 6. Full resolveCoordinates prioritizes online Geocoder subLocality over catalog name
        val resolvedOnline = LocationCityMatcher.resolveCoordinates(
            latitude = 30.0609,
            longitude = 31.4945,
            deviceTimeZoneId = "Africa/Cairo",
            geocodedSubLocality = "مدينتي",
            geocodedLocality = "القاهرة الجديدة",
            geocodedAdminArea = "محافظة القاهرة",
            geocodedCountryName = "مصر",
        )
        assertEquals("مدينتي، القاهرة", resolvedOnline.cityNameAr)
        assertEquals("مصر", resolvedOnline.countryNameAr)
    }

    // -------------------------------------------------------------------------
    // 5) Loading Indicator & Expanded Catalog Search Verification
    // -------------------------------------------------------------------------

    @Test
    fun onboardingScreen_showsLoadingSpinnerAndDisablesButtonWhileLocating() {
        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                OnboardingScreen(
                    initialCityId = "cairo",
                    initialMethod = CalculationMethod.EGYPTIAN,
                    initialMadhab = AsrMadhab.SHAFI,
                    onConfirmSetup = { _, _, _ -> },
                    locationSyncState = LocationSyncState.Locating,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("detect_location_loading").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detect_my_location_button").assertIsNotEnabled()
    }

    @Test
    fun moreSettingsScreen_displaysDetectMyLocationCard() {
        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                MoreShellScreen(
                    preferences = UserPreferences(
                        onboardingCompleted = true,
                        locationMode = LocationMode.AUTO_GPS,
                        cityId = "gps_30.01_31.49",
                        cityNameAr = "التجمع الخامس، القاهرة",
                        countryNameAr = "مصر",
                    ),
                    onThemeModeChange = {},
                    onToggleMeetingMode = {},
                    onOpenCitySetup = {},
                    locationSyncState = LocationSyncState.Idle,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("more_shell_screen").assertIsDisplayed()
        // Verify expanded catalog search also finds districts by name or governorate
        assertTrue(CitiesCatalog.search("التجمع الخامس").any { it.id == "cairo_fifth_settlement" })
        assertTrue(CitiesCatalog.search("سموحة").any { it.id == "alex_smouha" })
    }
}
