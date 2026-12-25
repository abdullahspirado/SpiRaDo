package com.example

import android.content.Context
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.seed.NoorDefaultSeeder
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.NoorTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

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
    fun appName_isLocalizedArabicHoda() {
        val appName = context.getString(R.string.app_name)
        val fullBrand = context.getString(R.string.app_brand_full)
        val onboardingTitle = context.getString(R.string.onboarding_welcome_title)
        val aboutTitle = context.getString(R.string.about_title)
        assertEquals("هدى", appName)
        assertEquals("هدى | Hoda", fullBrand)
        assertTrue(onboardingTitle.contains("هدى") && onboardingTitle.contains("Hoda"))
        assertEquals("حول التطبيق", aboutTitle)
    }

    @Test
    fun roomDatabase_seedsSevenVerifiedWirdItemsOnce() = runTest {
        NoorDefaultSeeder.ensureSeeded(database)
        NoorDefaultSeeder.ensureSeeded(database) // Idempotency check

        val wirdItems = database.dailyWirdDao().observeWirdItems().first()
        assertEquals(7, wirdItems.size)
        assertTrue(wirdItems.all { it.targetCount == 100 })
        assertTrue(wirdItems.any { it.titleAr == "اللهم صل وسلم على نبينا محمد" })

        val tasbeehItems = database.tasbeehDao().observeTasbeehItems().first()
        assertEquals(4, tasbeehItems.size)
    }

    @Test
    fun dataStore_persistsOnboardingThemeAndMeetingMode() = runTest {
        val tempFile = File.createTempFile("noor_test_prefs", ".preferences_pb")
        tempFile.deleteOnExit()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFile },
        )
        val repo = UserPreferencesRepository(dataStore)

        val initial = repo.preferencesFlow.first()
        assertFalse(initial.onboardingCompleted)
        assertFalse(initial.meetingModeEnabled)

        val cairo = CitiesCatalog.findById("cairo")!!
        repo.completeOnboarding(
            city = cairo,
            method = CalculationMethod.EGYPTIAN,
            madhab = AsrMadhab.HANAFI,
        )
        repo.setThemeMode(AppThemeMode.DARK)
        repo.setMeetingModeEnabled(true)

        val updated = repo.preferencesFlow.first()
        assertTrue(updated.onboardingCompleted)
        assertEquals("القاهرة", updated.cityNameAr)
        assertEquals("Africa/Cairo", updated.timeZoneId)
        assertEquals(CalculationMethod.EGYPTIAN, updated.calculationMethod)
        assertEquals(AsrMadhab.HANAFI, updated.asrMadhab)
        assertEquals(AppThemeMode.DARK, updated.themeMode)
        assertTrue(updated.meetingModeEnabled)
    }

    @Test
    fun noorTheme_enforcesRtlAndOnboardingCompletesSelection() {
        var capturedDirection: LayoutDirection? = null
        var confirmedCityId: String? = null

        composeTestRule.setContent {
            NoorTheme(themeMode = AppThemeMode.DARK) {
                capturedDirection = LocalLayoutDirection.current
                OnboardingScreen(
                    initialCityId = "makkah",
                    initialMethod = CalculationMethod.UMM_AL_QURA,
                    initialMadhab = AsrMadhab.SHAFI,
                    onConfirmSetup = { city, _, _ -> confirmedCityId = city.id },
                )
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(LayoutDirection.Rtl, capturedDirection)
        composeTestRule.onNodeWithTag("onboarding_complete_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_city_search").performTextInput("الرياض")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("city_card_riyadh").performClick()
        composeTestRule.onNodeWithTag("onboarding_complete_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("riyadh", confirmedCityId)
    }
}
