package com.example

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.di.LocalAppContainer
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AdhanCallResumePolicy
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.local.AppDatabase
import com.example.data.preferences.FloatingTasbeehPersistedState
import com.example.data.preferences.SmartTasbeehStore
import com.example.data.repository.QuranRepository
import com.example.data.repository.RuqyahRepository
import com.example.domain.model.UserPreferences
import com.example.domain.ruqyah.RuqyahAudioTrack
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.domain.ruqyah.RuqyahReciter
import com.example.domain.ruqyah.RuqyahRepeatStages
import com.example.domain.ruqyah.RuqyahRepeatState
import com.example.notifications.RuqyahPlaybackService
import com.example.smarttasbeeh.FloatingTasbeehBeadsView
import com.example.smarttasbeeh.FloatingTasbeehPhrase
import com.example.smarttasbeeh.FloatingTasbeehService
import com.example.smarttasbeeh.FloatingTasbeehSession
import com.example.ui.LocationSyncState
import com.example.ui.screens.RuqyahScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NoorTheme
import com.example.ui.theme.hoda.HodaTheme
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performScrollToNode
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
class RuqyahFloatingAndCallsTest {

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
    fun manifest_declaresOverlayPhoneStateAndForegroundServices() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES,
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(Manifest.permission.SYSTEM_ALERT_WINDOW in perms)
        assertTrue(Manifest.permission.READ_PHONE_STATE in perms)
        assertTrue(Manifest.permission.USE_EXACT_ALARM in perms)

        val ruqyahService = context.packageManager.getServiceInfo(
            ComponentName(context, RuqyahPlaybackService::class.java),
            0,
        )
        val floatingService = context.packageManager.getServiceInfo(
            ComponentName(context, FloatingTasbeehService::class.java),
            0,
        )
        assertEquals(RuqyahPlaybackService::class.java.name, ruqyahService.name)
        assertEquals(FloatingTasbeehService::class.java.name, floatingService.name)
    }

    @Test
    fun ruqyahRepository_loadsBundledAfasyAndReadItems() = runTest {
        val quranRepo = QuranRepository(
            context = context,
            bookmarkDao = database.quranBookmarkDao(),
            dailyWirdDao = database.dailyWirdDao(),
        )
        val repo = RuqyahRepository(context, quranRepo)

        val catalog = repo.loadAudioCatalog()
        assertTrue("Expected playable Ruqyah tracks from assets/ruqyah", catalog.hasPlayableTracks)
        assertEquals(listOf("afasy"), catalog.reciters.map { it.id })
        assertEquals(
            listOf("مشاري العفاسي"),
            catalog.reciters.map { it.nameAr },
        )

        val readItems = repo.loadReadRuqyahItems()
        assertTrue(readItems.isNotEmpty())
        assertTrue(readItems.any { it.id == "fatihah" })
        assertTrue(readItems.any { it.id == "ayat_kursi" })
        assertTrue(readItems.any { it.id == "ikhlas" })
        assertTrue(readItems.any { it.id == "falaq" })
        assertTrue(readItems.any { it.id == "nas" })
    }

    @Test
    fun ruqyahScreen_switchesTabs_zoomsFontAndCountsRepeats() {
        val sampleRead = listOf(
            RuqyahReadItem(
                id = "fatihah",
                titleAr = "سورة الفاتحة",
                categoryAr = "القرآن الكريم",
                textAr = "نص الفاتحة للاختبار",
                defaultRepeats = 7,
                sourceAr = "الفاتحة (١–٧)",
            ),
        )
        val sampleCatalog = RuqyahCatalogState(
            isLoading = false,
            reciters = listOf(
                RuqyahReciter(
                    id = "afasy",
                    nameAr = "مشاري العفاسي",
                    tracks = listOf(
                        RuqyahAudioTrack(
                            id = "afasy_full",
                            titleAr = "الرقية الكاملة",
                            fileName = "ruqyah_afasy.m4a",
                            reciterId = "afasy",
                            reciterNameAr = "مشاري العفاسي",
                        ),
                    ),
                ),
                RuqyahReciter(
                    id = "ghamdi",
                    nameAr = "سعد الغامدي",
                    tracks = listOf(
                        RuqyahAudioTrack(
                            id = "ghamdi_full",
                            titleAr = "الرقية الكاملة",
                            fileName = "ruqyah_ghamdi.m4a",
                            reciterId = "ghamdi",
                            reciterNameAr = "سعد الغامدي",
                        ),
                    ),
                ),
                RuqyahReciter(
                    id = "qatami",
                    nameAr = "ناصر القطامي",
                    tracks = listOf(
                        RuqyahAudioTrack(
                            id = "qatami_full",
                            titleAr = "الرقية الكاملة",
                            fileName = "ruqyah_qatami.m4a",
                            reciterId = "qatami",
                            reciterNameAr = "ناصر القطامي",
                        ),
                    ),
                ),
            ),
        )

        composeTestRule.setContent {
            NoorTheme {
                var fontSize by remember { mutableIntStateOf(22) }
                RuqyahScreen(
                    readItems = sampleRead,
                    isReadLoading = false,
                    audioCatalog = sampleCatalog,
                    fontSizeSp = fontSize,
                    onChangeFontSizeSp = { fontSize = it },
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ruqyah_font_size_value").assertTextContains("22")
        composeTestRule.onNodeWithTag("ruqyah_font_increase").performClick()
        composeTestRule.onNodeWithTag("ruqyah_font_size_value").assertTextContains("24")
        composeTestRule.onNodeWithTag("ruqyah_repeat_btn_fatihah").performClick()
        composeTestRule.onNode(
            hasText("1 / 7", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_read_card_fatihah")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        composeTestRule.onNodeWithTag("ruqyah_tab_audio").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ruqyah_reciter_chip_afasy").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ruqyah_reciter_chip_ghamdi").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ruqyah_reciter_chip_qatami").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun adhanCallResumePolicy_resumesOnlyWhenMoreThanTenSecondsRemain() {
        assertTrue(AdhanCallResumePolicy.shouldResume(durationMs = 60_000, pausedPositionMs = 49_000))
        assertFalse(AdhanCallResumePolicy.shouldResume(durationMs = 60_000, pausedPositionMs = 50_000))
        assertFalse(AdhanCallResumePolicy.shouldResume(durationMs = 60_000, pausedPositionMs = 55_000))
        assertFalse(AdhanCallResumePolicy.shouldResume(durationMs = 0, pausedPositionMs = 0))
    }

    @Test
    fun smartTasbeehStore_persistsFloatingStateSizeDpClampingAndRuqyahFontSize() = runTest {
        val tempFile = File.createTempFile("smart_tasbeeh_test_", ".preferences_pb", context.cacheDir)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFile },
            )
            val store = SmartTasbeehStore(dataStore)
            store.saveFloatingState(
                enabled = true,
                count = 17,
                target = 99,
                sizeDp = 164,
                dhikrIndex = 2,
                groupCompleted = false,
            )
            store.saveRuqyahFontSizeSp(28)

            val floating = store.floatingStateFlow.first()
            assertTrue(floating.enabled)
            assertEquals(17, floating.count)
            assertEquals(99, floating.target)
            assertEquals(164, floating.sizeDp)
            assertEquals(2, floating.dhikrIndex)
            assertFalse(floating.groupCompleted)
            assertEquals(28, store.ruqyahFontSizeSpFlow.first())

            // Verify clamping bounds
            store.saveFloatingState(sizeDp = 40)
            assertEquals(FloatingTasbeehPersistedState.MIN_SIZE_DP, store.floatingStateFlow.first().sizeDp)
            store.saveFloatingState(sizeDp = 400)
            assertEquals(FloatingTasbeehPersistedState.MAX_SIZE_DP, store.floatingStateFlow.first().sizeDp)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun floatingTasbeehSession_autoAdvancesCompletesGroupAndRestartsCleanly() {
        val session = FloatingTasbeehSession(
            phrases = listOf(
                FloatingTasbeehPhrase("سبحان الله", 2),
                FloatingTasbeehPhrase("الحمد لله", 3),
            ),
        )
        assertEquals(0, session.currentIndex)
        assertEquals(0, session.currentCount)
        assertEquals(2, session.currentTarget)

        val tap1 = session.onTap()
        assertFalse(tap1.goalReached)
        assertEquals(1, session.currentCount)
        assertEquals(0, session.currentIndex)

        val tap2 = session.onTap()
        assertTrue(tap2.goalReached)
        assertTrue(tap2.advancedToNext)
        assertFalse(tap2.groupCompleted)
        assertEquals(1, session.currentIndex)
        assertEquals("الحمد لله", session.currentPhrase.titleAr)
        assertEquals(0, session.currentCount)
        assertEquals(3, session.currentTarget)

        assertFalse(session.onTap().groupCompleted)
        assertFalse(session.onTap().groupCompleted)
        val finalTap = session.onTap()
        assertTrue(finalTap.goalReached)
        assertFalse(finalTap.advancedToNext)
        assertTrue(finalTap.groupCompleted)
        assertTrue(session.isGroupCompleted)

        // Extra taps while completed stay completed
        val extraTap = session.onTap()
        assertTrue(extraTap.groupCompleted)
        assertFalse(extraTap.goalReached)

        // Restart resets to first dhikr
        session.restartGroup()
        assertFalse(session.isGroupCompleted)
        assertEquals(0, session.currentIndex)
        assertEquals(0, session.currentCount)
        assertEquals("سبحان الله", session.currentPhrase.titleAr)
    }

    @Test
    fun settingsScreen_rendersFiveConsolidatedSectionsWithSingleNextPrayerSwitch() {
        val appContainer = (context as NoorApplication).appContainer
        composeTestRule.setContent {
            HodaTheme {
                CompositionLocalProvider(LocalAppContainer provides appContainer) {
                    SettingsScreen(
                    preferences = UserPreferences(cityNameAr = "القاهرة"),
                    todayDateIso = "2026-12-27",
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

        listOf(
            "settings_section_appearance",
            "settings_section_notifications",
            "settings_section_location",
            "prayer_calc_details_card",
            "settings_section_about",
        ).forEach { tag ->
            composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        // Adhan audio settings moved to PrayerTimesScreen
        assertEquals(0, composeTestRule.onAllNodesWithTag("settings_section_adhan_audio").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("adhan_sound_section_card").fetchSemanticsNodes().size)

        // Scroll back to notifications and assert next_prayer_notif_switch exists exactly ONCE
        composeTestRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("next_prayer_notif_switch"))
        assertEquals(1, composeTestRule.onAllNodesWithTag("next_prayer_notif_switch").fetchSemanticsNodes().size)
    }

    @Test
    fun floatingTasbeehBeadsView_measuresAndDrawsWithoutCrashing() {
        val view = FloatingTasbeehBeadsView(context).apply {
            count = 12
            target = 33
        }
        val spec = View.MeasureSpec.makeMeasureSpec(180, View.MeasureSpec.EXACTLY)
        view.measure(spec, spec)
        view.layout(0, 0, 180, 180)
        val bitmap = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        assertEquals(12, view.count)
        assertEquals(33, view.target)
    }

    @Test
    fun ruqyahRepeatStages_defaultsInvalidTargetToOneAndParsesArabicMultiStageText() {
        val zeroTargetItem = RuqyahReadItem(
            id = "zero",
            titleAr = "ذكر",
            categoryAr = RuqyahRepository.SECTION_HEALING,
            textAr = "دعاء بدون عدد",
            defaultRepeats = 0,
            sourceAr = "المصدر",
        )
        assertEquals(listOf(1), RuqyahRepeatStages.resolveStages(zeroTargetItem))

        val negativeTargetItem = zeroTargetItem.copy(id = "neg", defaultRepeats = -5)
        assertEquals(listOf(1), RuqyahRepeatStages.resolveStages(negativeTargetItem))

        val multiStageFromText = RuqyahReadItem(
            id = "parsed",
            titleAr = "دعاء موضع الألم",
            categoryAr = RuqyahRepository.SECTION_HEALING,
            textAr = "تقول (بِسْمِ اللهِ) ثلاث مرات، ثم تقول سبع مرات: أَعُوذُ بِاللَّهِ وَقُدْرَتِهِ مِنْ شَرِّ مَا أَجِدُ وَأُحَاذِرُ.",
            defaultRepeats = 7,
            sourceAr = "صحيح مسلم",
        )
        assertEquals(listOf(3, 7), RuqyahRepeatStages.resolveStages(multiStageFromText))

        var state = RuqyahRepeatState()
        val stages = listOf(3, 7)
        repeat(3) { state = RuqyahRepeatStages.increment(state, stages) }
        assertEquals(1, state.stageIndex)
        assertEquals(0, state.countInStage)
        assertFalse(state.isCompleted)

        repeat(7) { state = RuqyahRepeatStages.increment(state, stages) }
        assertEquals(1, state.stageIndex)
        assertEquals(7, state.countInStage)
        assertTrue(state.isCompleted)

        // Extra increment is ignored once completed
        val extra = RuqyahRepeatStages.increment(state, stages)
        assertEquals(state, extra)

        val reset = RuqyahRepeatStages.reset()
        assertEquals(0, reset.stageIndex)
        assertEquals(0, reset.countInStage)
        assertFalse(reset.isCompleted)
    }

    @Test
    fun ruqyahRepeatCounter_stopsAtTargetShowsDoneAndResetsCleanly() {
        val item = RuqyahReadItem(
            id = "ayat_kursi",
            titleAr = "آية الكرسي",
            categoryAr = RuqyahRepository.SECTION_VERSES,
            textAr = "نص للاختبار",
            defaultRepeats = 3,
            sourceAr = "البقرة (٢٥٥)",
        )
        composeTestRule.setContent {
            HodaTheme {
                RuqyahScreen(
                    readItems = listOf(item),
                    isReadLoading = false,
                    audioCatalog = RuqyahCatalogState(),
                    fontSizeSp = 22,
                    onChangeFontSizeSp = {},
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        val repeatBtn = composeTestRule.onNodeWithTag("ruqyah_repeat_btn_ayat_kursi")
        repeatBtn.assertIsEnabled()
        repeat(3) { repeatBtn.performClick() }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(
            hasText("3 / 3", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_count_badge_ayat_kursi")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("تم") and hasAnyAncestor(hasTestTag("ruqyah_repeat_btn_ayat_kursi")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        repeatBtn.assertIsNotEnabled()

        // Extra click attempt must not exceed 3 / 3
        repeatBtn.performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasText("3 / 3", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_count_badge_ayat_kursi")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        // Reset returns to 0 / 3 and re-enables button
        composeTestRule.onNodeWithTag("ruqyah_reset_btn_ayat_kursi").performClick()
        composeTestRule.waitForIdle()
        repeatBtn.assertIsEnabled()
        composeTestRule.onNode(
            hasText("0 / 3", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_count_badge_ayat_kursi")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun ruqyahRepeatCounter_advancesAcrossMultiStageAndCapsAtCompletion() {
        val multiItem = RuqyahReadItem(
            id = "dua_alam_waja",
            titleAr = "دعاء موضع الألم",
            categoryAr = RuqyahRepository.SECTION_HEALING,
            textAr = "تقول (بِسْمِ اللهِ) ثلاث مرات، ثم تقول سبع مرات: أَعُوذُ بِاللَّهِ.",
            defaultRepeats = 7,
            sourceAr = "صحيح مسلم",
            repeatStages = listOf(3, 7),
        )
        composeTestRule.setContent {
            HodaTheme {
                RuqyahScreen(
                    readItems = listOf(multiItem),
                    isReadLoading = false,
                    audioCatalog = RuqyahCatalogState(),
                    fontSizeSp = 22,
                    onChangeFontSizeSp = {},
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Starts at Stage 1 of 2 with 0 / 3
        composeTestRule.onNodeWithTag("ruqyah_stage_badge_dua_alam_waja", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNode(
            hasText("المرحلة 1 من 2", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_stage_badge_dua_alam_waja")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("0 / 3", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_count_badge_dua_alam_waja")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        val repeatBtn = composeTestRule.onNodeWithTag("ruqyah_repeat_btn_dua_alam_waja")
        repeat(3) { repeatBtn.performClick() }
        composeTestRule.waitForIdle()

        // Automatically advances to Stage 2 of 2 with 0 / 7
        composeTestRule.onNode(
            hasText("المرحلة 2 من 2", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_stage_badge_dua_alam_waja")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("0 / 7", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_count_badge_dua_alam_waja")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        repeat(7) { repeatBtn.performClick() }
        composeTestRule.waitForIdle()

        // Completed after stage 2 finishes
        composeTestRule.onNode(
            hasText("7 / 7", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_count_badge_dua_alam_waja")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        repeatBtn.assertIsNotEnabled()

        // Reset goes back to Stage 1 of 2 with 0 / 3
        composeTestRule.onNodeWithTag("ruqyah_reset_btn_dua_alam_waja").performClick()
        composeTestRule.waitForIdle()
        repeatBtn.assertIsEnabled()
        composeTestRule.onNode(
            hasText("المرحلة 1 من 2", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_stage_badge_dua_alam_waja")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNode(
            hasText("0 / 3", substring = true) and hasAnyAncestor(hasTestTag("ruqyah_count_badge_dua_alam_waja")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }
}
