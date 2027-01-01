package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.adhkar.DailyMorningEveningWirdSummary
import com.example.domain.model.AppFontSize
import com.example.domain.model.UserPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.domain.model.AppThemeMode
import com.example.domain.quran.MushafAyah
import com.example.domain.quran.MushafDocument
import com.example.domain.quran.MushafPage
import com.example.domain.quran.MushafSurah
import com.example.di.LocalAppContainer
import com.example.ui.LocationSyncState
import com.example.ui.components.HodaBottomNavigationBar
import com.example.ui.navigation.NoorTab
import com.example.ui.screens.AdhkarAndWirdScreen
import com.example.ui.screens.MoreShellScreen
import com.example.ui.screens.PrayerTimesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TafsirBottomSheet
import com.example.ui.theme.hoda.HODA_MAX_CONSTRAINED_FONT_SCALE
import com.example.ui.theme.hoda.HodaCappedFontScale
import com.example.ui.theme.hoda.HodaTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase5FontScalingAndLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun appFontSize_persistsRoundTripInDataStore() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File.createTempFile("app_font_size_test_", ".preferences_pb", context.cacheDir)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFile },
            )
            val repo = UserPreferencesRepository(dataStore)

            assertEquals(AppFontSize.NORMAL, repo.preferencesFlow.first().appFontSize)

            repo.setAppFontSize(AppFontSize.SMALL)
            assertEquals(AppFontSize.SMALL, repo.preferencesFlow.first().appFontSize)

            repo.setAppFontSize(AppFontSize.LARGE)
            assertEquals(AppFontSize.LARGE, repo.preferencesFlow.first().appFontSize)

            repo.setAppFontSize(AppFontSize.NORMAL)
            assertEquals(AppFontSize.NORMAL, repo.preferencesFlow.first().appFontSize)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun hodaTheme_scalesFontSizeWithoutCapping() {
        var observedScale = 0f
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
            ) {
                HodaTheme(appFontSize = AppFontSize.LARGE) {
                    observedScale = LocalDensity.current.fontScale
                }
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(1.3f * AppFontSize.LARGE.scaleFactor, observedScale, 0.001f)
    }

    @Test
    fun hodaCappedFontScale_passesNormalAnd130AndCapsAbove130() {
        var scaleAt100 = 0f
        var scaleAt130 = 0f
        var scaleAt160 = 0f
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.0f)) {
                HodaCappedFontScale(maxFontScale = HODA_MAX_CONSTRAINED_FONT_SCALE) {
                    scaleAt100 = LocalDensity.current.fontScale
                }
            }
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.3f)) {
                HodaCappedFontScale(maxFontScale = HODA_MAX_CONSTRAINED_FONT_SCALE) {
                    scaleAt130 = LocalDensity.current.fontScale
                }
            }
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.6f)) {
                HodaCappedFontScale(maxFontScale = HODA_MAX_CONSTRAINED_FONT_SCALE) {
                    scaleAt160 = LocalDensity.current.fontScale
                }
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(1.0f, scaleAt100, 0.001f)
        assertEquals(1.3f, scaleAt130, 0.001f)
        assertEquals(1.3f, scaleAt160, 0.001f)
    }

    @Test
    fun moreScreen_displaysFontSizeCardAndInvokesCallback() {
        var selectedSize: AppFontSize? = null
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
            ) {
                HodaTheme {
                    MoreShellScreen(
                        wirdCount = 3,
                        adhkarCount = 6,
                        appFontSize = AppFontSize.NORMAL,
                        onAppFontSizeChange = { selectedSize = it },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("more_font_size_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("صغير").assertIsDisplayed()
        composeTestRule.onNodeWithText("عادي").assertIsDisplayed()
        composeTestRule.onNodeWithText("كبير").assertIsDisplayed()

        composeTestRule.onNodeWithTag("more_font_size_LARGE").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppFontSize.LARGE, selectedSize)
    }

    @Test
    fun bottomNavigationBar_rendersCleanlyAt130PercentFontScale() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
            ) {
                HodaTheme {
                    HodaBottomNavigationBar(
                        isTabSelected = { it == NoorTab.HOME },
                        onSelectTab = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hoda_bottom_nav_bar").assertIsDisplayed()
        NoorTab.entries.forEach { tab ->
            composeTestRule.onNodeWithTag(tab.testTag).assertIsDisplayed()
        }
    }

    @Test
    fun prayerTimesScreen_rendersCleanlyAt130And160PercentFontScale() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.6f),
            ) {
                HodaTheme {
                    PrayerTimesScreen(
                        preferences = UserPreferences(cityNameAr = "القاهرة"),
                        todayPrayerTime = null,
                        tomorrowPrayerTime = null,
                        locationSyncState = LocationSyncState.Idle,
                        onRequestGpsUpdate = {},
                        onLocationPermissionDenied = {},
                        onOpenCitySetup = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prayer_times_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prayer_qibla_segmented_row").assertIsDisplayed()
    }

    @Test
    fun adhkarAndWirdScreen_rendersCleanlyAt130PercentFontScale() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
            ) {
                HodaTheme {
                    AdhkarAndWirdScreen(
                        hisnDocument = null,
                        hisnLoadError = null,
                        todayAthkarProgress = emptyList(),
                        hisnFavoriteIds = emptySet(),
                        morningEveningWirdSummary = DailyMorningEveningWirdSummary.EMPTY,
                        todayDateIso = "2027-01-01",
                        dailyWirdItems = emptyList(),
                        todayWirdLogs = emptyList(),
                        wirdStreakCount = 0,
                        todayWirdCompletionPercent = 0,
                        tasbeehItems = emptyList(),
                        todayTasbeehTotal = 0,
                        tasbeehRecentLogs = emptyList(),
                        hapticEnabled = true,
                        onToggleHaptic = {},
                        onSaveHisnDhikrProgress = { _, _ -> },
                        onToggleHisnFavorite = { _, _, _ -> },
                        onResetHisnCategory = {},
                        onRetryLoadHisn = {},
                        onUpdateWirdProgress = { _, _ -> },
                        onAddDailyWird = { _, _, _ -> },
                        onDeleteDailyWird = {},
                        onIncrementTasbeeh = { _, _ -> },
                        onResetTasbeeh = {},
                        onUpdateTasbeehTarget = { _, _ -> },
                        onAddCustomTasbeeh = { _, _ -> },
                        onDeleteCustomTasbeeh = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("adhkar_wird_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhkar_segment_athkar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhkar_segment_wird").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhkar_segment_tasbeeh").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_rendersCleanlyAt130PercentFontScale() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appContainer = (context as NoorApplication).appContainer
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
                LocalAppContainer provides appContainer,
            ) {
                HodaTheme {
                    SettingsScreen(
                        preferences = UserPreferences(cityNameAr = "القاهرة"),
                        todayDateIso = "2027-01-01",
                        locationSyncState = LocationSyncState.Idle,
                        adhanPreviewState = AdhanPreviewState.Idle,
                        adhanRecordingState = AdhanVoiceRecordingState.Idle,
                        adhanFeedback = null,
                        onBack = {},
                        onThemeModeChange = {},
                        onToggleMeetingMode = {},
                        onOpenCitySetup = {},
                        onOpenPrayerSettings = {},
                        onRequestGpsUpdate = {},
                        onLocationPermissionDenied = {},
                        onSetGlobalAdhanSound = {},
                        onSetPrayerAdhanSound = { _, _ -> },
                        onToggleAdhanPreview = { _, _ -> },
                        onStopAdhanPreview = {},
                        onStartAdhanVoiceRecording = {},
                        onStopAdhanVoiceRecording = {},
                        onDiscardAdhanVoiceRecording = {},
                        onToggleDraftAdhanPreview = {},
                        onSaveRecordedAdhan = { _, _ -> },
                        onImportCustomAdhanFile = { _, _, _ -> },
                        onDeleteCustomAdhanRecording = {},
                        onReportAdhanMessage = {},
                        onClearAdhanFeedback = {},
                        onScheduleTestAdhan = {},
                        onToggleNextPrayerNotification = {},
                        onNotificationPermissionGranted = {},
                        onUpdateHijriOffset = {},
                        onToggleFastingReminder = {},
                        onUpdateFastingReminderTime = { _, _ -> },
                        onOpenSalawatSettings = {},
                        onOpenAppHealth = {},
                        onOpenAbout = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
    }

    @Test
    fun tafsirBottomSheet_rendersBookmarkOutsidePageFrameAt130PercentFontScale() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
            ) {
                HodaTheme {
                    TafsirBottomSheet(
                        surah = MushafSurah(
                            number = 1,
                            nameAr = "الفاتحة",
                            nameEn = "Al-Fatihah",
                            ayahCount = 7,
                            type = "meccan",
                            startPage = 1,
                        ),
                        ayah = MushafAyah(
                            surah = 1,
                            ayah = 1,
                            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                        ),
                        pageNumber = 1,
                        juzNumber = 1,
                        isBookmarked = false,
                        onDismiss = {},
                        onToggleBookmark = {},
                        onAddToDailyWird = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_tafsir_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_action_bookmark_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tafsir_action_wird_button").assertIsDisplayed()
    }

    @Test
    fun quranScreen_zoomsWholePrintedPageAndResetsAt130PercentFontScale() {
        val sampleSurah = MushafSurah(
            number = 1,
            nameAr = "الفاتحة",
            nameEn = "Al-Fatihah",
            ayahCount = 7,
            type = "meccan",
            startPage = 1,
        )
        val sampleMushaf = MushafDocument(
            surahs = listOf(sampleSurah),
            pages = listOf(
                MushafPage(
                    page = 1,
                    juz = 1,
                    ayahs = listOf(
                        MushafAyah(1, 1, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"),
                        MushafAyah(1, 2, "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ"),
                    ),
                ),
            ),
        )

        composeTestRule.setContent {
            var fontSize by remember { mutableFloatStateOf(22f) }
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
            ) {
                HodaTheme {
                    com.example.ui.screens.QuranScreen(
                        mushaf = sampleMushaf,
                        lastQuranPage = 1,
                        bookmarks = emptyList(),
                        fontSizeSp = fontSize,
                        themeMode = AppThemeMode.LIGHT,
                        actionFeedback = null,
                        onClearFeedback = {},
                        onLastPageChanged = {},
                        onFontSizeChange = { fontSize = it },
                        onToggleNightMode = {},
                        onToggleAyahBookmark = { _, _, _, _ -> },
                        onAddAyahToDailyWird = { _, _, _, _ -> },
                        onRemoveBookmark = {},
                        onOpenAbout = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_page_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_zoom_reset_button").assertDoesNotExist()

        composeTestRule.onNodeWithTag("mushaf_font_increase").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_zoom_reset_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("mushaf_zoom_reset_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_zoom_reset_button").assertDoesNotExist()
    }

    @Test
    fun mushafIndexSheet_showsArabicOnlyMetadataAt130PercentFontScale() {
        val sampleSurah = MushafSurah(
            number = 1,
            nameAr = "الفاتحة",
            nameEn = "Al-Fatihah",
            ayahCount = 7,
            type = "meccan",
            startPage = 1,
        )
        val sampleMushaf = MushafDocument(
            surahs = listOf(sampleSurah),
            pages = listOf(
                MushafPage(
                    page = 1,
                    juz = 1,
                    ayahs = listOf(MushafAyah(1, 1, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ")),
                ),
            ),
        )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 2f, fontScale = 1.3f),
            ) {
                HodaTheme {
                    com.example.ui.screens.MushafIndexSheet(
                        mushaf = sampleMushaf,
                        currentPage = 1,
                        bookmarks = emptyList(),
                        onDismiss = {},
                        onJumpToPage = {},
                        onRemoveBookmark = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_index_surah_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Al-Fatihah", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }
}
