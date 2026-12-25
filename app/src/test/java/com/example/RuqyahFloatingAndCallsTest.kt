package com.example

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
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
import com.example.data.local.AppDatabase
import com.example.data.preferences.SmartTasbeehStore
import com.example.data.repository.QuranRepository
import com.example.data.repository.RuqyahRepository
import com.example.domain.ruqyah.RuqyahAudioTrack
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.domain.ruqyah.RuqyahReciter
import com.example.notifications.RuqyahPlaybackService
import com.example.smarttasbeeh.FloatingTasbeehBeadsView
import com.example.smarttasbeeh.FloatingTasbeehService
import com.example.ui.screens.RuqyahScreen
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
    fun ruqyahRepository_loadsThreeRecitersAndReadItems() = runTest {
        val quranRepo = QuranRepository(
            context = context,
            bookmarkDao = database.quranBookmarkDao(),
            dailyWirdDao = database.dailyWirdDao(),
        )
        val repo = RuqyahRepository(context, quranRepo)

        val catalog = repo.loadAudioCatalog()
        assertTrue("Expected playable Ruqyah tracks from assets/ruqyah", catalog.hasPlayableTracks)
        assertEquals(listOf("afasy", "ghamdi", "qatami"), catalog.reciters.map { it.id })
        assertEquals(
            listOf("مشاري العفاسي", "سعد الغامدي", "ناصر القطامي"),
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
                            fileName = "ruqyah_afasy.mp3",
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
                            fileName = "ruqyah_ghamdi.mp3",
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
                            fileName = "ruqyah_qatami.mp3",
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
    fun smartTasbeehStore_persistsFloatingStateAndRuqyahFontSize() = runTest {
        val tempFile = File.createTempFile("smart_tasbeeh_test_", ".preferences_pb", context.cacheDir)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { tempFile },
            )
            val store = SmartTasbeehStore(dataStore)
            store.saveFloatingState(enabled = true, count = 17, target = 99)
            store.saveRuqyahFontSizeSp(28)

            val floating = store.floatingStateFlow.first()
            assertTrue(floating.enabled)
            assertEquals(17, floating.count)
            assertEquals(99, floating.target)
            assertEquals(28, store.ruqyahFontSizeSpFlow.first())
        } finally {
            tempFile.delete()
        }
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
}
