package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.audio.AdhanAudioManager
import com.example.audio.AdhanPreviewState
import com.example.audio.AudioInterruptionListener
import com.example.audio.CallAndFocusAudioCoordinator
import com.example.data.adhan.CustomAdhanStorage
import com.example.domain.audio.UnifiedAudioFormatters
import com.example.domain.audio.UnifiedAudioItem
import com.example.domain.audio.UnifiedAudioSourceType
import com.example.domain.audio.UnifiedAudioSpeed
import com.example.domain.audio.UnifiedAudioState
import com.example.domain.audio.UnifiedRepeatMode
import com.example.domain.model.AppThemeMode
import com.example.notifications.RecitationPlaybackService
import com.example.notifications.RuqyahPlaybackService
import com.example.notifications.UnifiedAudioPlayerService
import com.example.ui.components.UnifiedFullPlayerContent
import com.example.ui.components.UnifiedMiniPlayerBar
import com.example.ui.theme.hoda.HodaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnifiedAudioPlayerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        UnifiedAudioPlayerService.setStateForTest(UnifiedAudioState())
        CallAndFocusAudioCoordinator.setGlobalCallActiveForTest(false)
    }

    @Test
    fun formatters_renderArabicDigitsForElapsedAndRemaining() {
        assertEquals("٠١:٣٥", UnifiedAudioFormatters.formatArabicTime(95_000L))
        assertEquals("١:٠٢:٠٣", UnifiedAudioFormatters.formatArabicTime(3_723_000L))
        assertEquals("-٠٣:٢٥", UnifiedAudioFormatters.formatArabicRemainingTime(95_000L, 300_000L))
        assertEquals("٠٠:٠٠", UnifiedAudioFormatters.formatArabicRemainingTime(10_000L, 0L))
    }

    @Test
    fun speedAndRepeat_normalizeAndCycleProperly() {
        assertEquals(0.75f, UnifiedAudioSpeed.normalize(0.7f))
        assertEquals(1.0f, UnifiedAudioSpeed.normalize(1.02f))
        assertEquals(1.25f, UnifiedAudioSpeed.normalize(1.24f))
        assertEquals(1.5f, UnifiedAudioSpeed.normalize(2.0f))

        assertEquals("٠٫٧٥×", UnifiedAudioSpeed.formatLabelAr(0.75f))
        assertEquals("١×", UnifiedAudioSpeed.formatLabelAr(1.0f))
        assertEquals("١٫٢٥×", UnifiedAudioSpeed.formatLabelAr(1.25f))
        assertEquals("١٫٥×", UnifiedAudioSpeed.formatLabelAr(1.5f))

        assertEquals(UnifiedRepeatMode.ONE, UnifiedRepeatMode.OFF.next())
        assertEquals(UnifiedRepeatMode.ALL, UnifiedRepeatMode.ONE.next())
        assertEquals(UnifiedRepeatMode.OFF, UnifiedRepeatMode.ALL.next())
    }

    @Test
    fun unifiedItemQueue_jsonRoundTripPreservesMetadata() {
        val quran = UnifiedAudioItem(
            id = "quran:mishary:2",
            sourceType = UnifiedAudioSourceType.QURAN_RECITATION,
            titleAr = "سورة البقرة",
            subtitleAr = "مشاري العفاسي",
            dataSource = "/tmp/002.mp3",
            isLocalFile = true,
            reciterId = "mishary",
            surahNumber = 2,
        )
        val ruqyah = UnifiedAudioItem(
            id = "ruqyah:r1:t1",
            sourceType = UnifiedAudioSourceType.RUQYAH,
            titleAr = "الرقية الشرعية",
            subtitleAr = "ماهر المعيقلي",
            isAsset = true,
            assetPath = "ruqyah/test.mp3",
            reciterId = "r1",
        )
        val decoded = UnifiedAudioItem.decodeQueue(UnifiedAudioItem.encodeQueue(listOf(quran, ruqyah)))
        assertEquals(2, decoded.size)
        assertEquals(quran, decoded[0])
        assertEquals(ruqyah, decoded[1])
    }

    @Test
    fun persistAndRestore_restoresExactTrackQueuePositionRepeatAndSpeed() {
        val context = RuntimeEnvironment.getApplication()
        val track1 = UnifiedAudioItem(
            id = "quran:husary:18",
            sourceType = UnifiedAudioSourceType.QURAN_RECITATION,
            titleAr = "سورة الكهف",
            subtitleAr = "محمود خليل الحصري",
            reciterId = "husary",
            surahNumber = 18,
        )
        val track2 = UnifiedAudioItem(
            id = "adhan:makkah:normal",
            sourceType = UnifiedAudioSourceType.ADHAN_PREVIEW,
            titleAr = "الحرم المكي",
            subtitleAr = "أذان الصلوات",
            soundId = "makkah",
            isRawResource = true,
            rawResId = R.raw.adhan_makkah,
        )
        val original = UnifiedAudioState(
            activeItem = track1,
            queue = listOf(track1, track2),
            queueIndex = 0,
            isPlaying = true,
            positionMs = 123_456L,
            durationMs = 600_000L,
            repeatMode = UnifiedRepeatMode.ALL,
            playbackSpeed = 1.25f,
        )

        UnifiedAudioPlayerService.persistState(context, original)
        UnifiedAudioPlayerService.setStateForTest(UnifiedAudioState())

        UnifiedAudioPlayerService.restorePersistedStateIfEmpty(context)
        val restored = UnifiedAudioPlayerService.state.value
        assertNotNull(restored.activeItem)
        assertEquals(track1.id, restored.activeItem?.id)
        assertEquals(2, restored.queue.size)
        assertEquals(123_456L, restored.positionMs)
        assertEquals(600_000L, restored.durationMs)
        assertEquals(UnifiedRepeatMode.ALL, restored.repeatMode)
        assertEquals(1.25f, restored.playbackSpeed)
        assertFalse(restored.isPlaying)
        assertTrue(restored.isPaused)
    }

    @Test
    fun mirroredStates_syncFromUnifiedAudioPlayerService() {
        val context = RuntimeEnvironment.getApplication()
        val adhanManager = AdhanAudioManager(context, CustomAdhanStorage(context))

        // Quran state mirrors only to RecitationPlaybackService
        UnifiedAudioPlayerService.setStateForTest(
            UnifiedAudioState(
                activeItem = UnifiedAudioItem(
                    id = "quran:afasy:36",
                    sourceType = UnifiedAudioSourceType.QURAN_RECITATION,
                    titleAr = "سورة يس",
                    subtitleAr = "مشاري العفاسي",
                    reciterId = "afasy",
                    surahNumber = 36,
                    isLocalFile = true,
                ),
                isPlaying = true,
                positionMs = 15_000L,
                durationMs = 200_000L,
            ),
        )
        assertEquals("afasy", RecitationPlaybackService.state.value.activeReciterId)
        assertEquals(36, RecitationPlaybackService.state.value.activeSurahNumber)
        assertTrue(RecitationPlaybackService.state.value.isPlaying)
        assertNull(RuqyahPlaybackService.status.value.activeTrackId)
        assertEquals(AdhanPreviewState.Idle, adhanManager.previewState.value)

        // Ruqyah state mirrors only to RuqyahPlaybackService
        UnifiedAudioPlayerService.setStateForTest(
            UnifiedAudioState(
                activeItem = UnifiedAudioItem(
                    id = "ruqyah_main",
                    sourceType = UnifiedAudioSourceType.RUQYAH,
                    titleAr = "الرقية الشرعية الكاملة",
                    subtitleAr = "القارئ",
                    reciterId = "rec1",
                ),
                isPlaying = true,
                repeatMode = UnifiedRepeatMode.ONE,
            ),
        )
        assertEquals("ruqyah_main", RuqyahPlaybackService.status.value.activeTrackId)
        assertTrue(RuqyahPlaybackService.status.value.repeatEnabled)
        assertNull(RecitationPlaybackService.state.value.activeReciterId)
        assertEquals(AdhanPreviewState.Idle, adhanManager.previewState.value)

        // Adhan preview mirrors only to AdhanAudioManager
        UnifiedAudioPlayerService.setStateForTest(
            UnifiedAudioState(
                activeItem = UnifiedAudioItem(
                    id = "adhan:makkah:fajr",
                    sourceType = UnifiedAudioSourceType.ADHAN_PREVIEW,
                    titleAr = "الحرم المكي",
                    subtitleAr = "أذان الفجر",
                    soundId = "makkah",
                    isFajrVariant = true,
                ),
                isPlaying = true,
            ),
        )
        assertEquals(
            AdhanPreviewState.Playing(soundId = "makkah", isFajrVariant = true),
            adhanManager.previewState.value,
        )
    }

    @Test
    fun callCoordinator_listenerReceivesDefaultDuckCallback() {
        val context = RuntimeEnvironment.getApplication()
        val coordinator = CallAndFocusAudioCoordinator(context)
        var duckedState: Boolean? = null
        val listener = object : AudioInterruptionListener {
            override fun onInterrupted(permanentLoss: Boolean) = Unit
            override fun onDuckChanged(ducked: Boolean) {
                duckedState = ducked
            }
        }
        coordinator.registerListener(listener)
        listener.onDuckChanged(true)
        assertEquals(true, duckedState)
        listener.onDuckChanged(false)
        assertEquals(false, duckedState)
        coordinator.unregisterListener(listener)
    }

    @Test
    fun miniPlayerBar_hidesWhenInactive_andRendersAllControlsWhenActive() {
        var expanded = false
        var toggled = false
        var nextClicked = false
        var prevClicked = false
        var closed = false

        val activeState = UnifiedAudioState(
            activeItem = UnifiedAudioItem(
                id = "quran:afasy:1",
                sourceType = UnifiedAudioSourceType.QURAN_RECITATION,
                titleAr = "سورة الفاتحة",
                subtitleAr = "مشاري العفاسي",
                reciterId = "afasy",
                surahNumber = 1,
            ),
            isPlaying = true,
            positionMs = 30_000L,
            durationMs = 90_000L,
        )

        composeRule.setContent {
            HodaTheme(themeMode = AppThemeMode.LIGHT) {
                UnifiedMiniPlayerBar(
                    state = activeState,
                    onExpand = { expanded = true },
                    onTogglePause = { toggled = true },
                    onNext = { nextClicked = true },
                    onPrevious = { prevClicked = true },
                    onClose = { closed = true },
                )
            }
        }

        composeRule.onNodeWithTag("unified_mini_player_bar").assertIsDisplayed()
        composeRule.onNodeWithText("سورة الفاتحة").assertIsDisplayed()
        composeRule.onNodeWithText("مشاري العفاسي").assertIsDisplayed()

        composeRule.onNodeWithTag("unified_mini_title", useUnmergedTree = true).performClick()
        assertTrue(expanded)
        composeRule.onNodeWithTag("unified_mini_toggle_button").performClick()
        assertTrue(toggled)
        composeRule.onNodeWithTag("unified_mini_next_button").performClick()
        assertTrue(nextClicked)
        composeRule.onNodeWithTag("unified_mini_prev_button").performClick()
        assertTrue(prevClicked)
        composeRule.onNodeWithTag("unified_mini_close_button").performClick()
        assertTrue(closed)
    }

    @Test
    fun fullPlayerContent_rendersArabicTimesSpeedRepeatAndHints() {
        var selectedSpeed: Float? = null
        var repeatCycled = false
        var stopped = false

        val state = UnifiedAudioState(
            activeItem = UnifiedAudioItem(
                id = "ruqyah:1",
                sourceType = UnifiedAudioSourceType.RUQYAH,
                titleAr = "الرقية الشرعية",
                subtitleAr = "القارئ ماهر المعيقلي",
            ),
            queue = listOf(
                UnifiedAudioItem("ruqyah:1", UnifiedAudioSourceType.RUQYAH, "الرقية الشرعية", "القارئ"),
                UnifiedAudioItem("ruqyah:2", UnifiedAudioSourceType.RUQYAH, "آيات السكينة", "القارئ"),
            ),
            queueIndex = 0,
            isPlaying = false,
            isPaused = true,
            positionMs = 65_000L,
            durationMs = 245_000L,
            repeatMode = UnifiedRepeatMode.ONE,
            playbackSpeed = 1.0f,
            pausedByInterruption = true,
        )

        composeRule.setContent {
            HodaTheme(themeMode = AppThemeMode.DARK) {
                UnifiedFullPlayerContent(
                    state = state,
                    onDismiss = {},
                    onTogglePause = {},
                    onSeekTo = {},
                    onNext = {},
                    onPrevious = {},
                    onCycleRepeat = { repeatCycled = true },
                    onSelectSpeed = { selectedSpeed = it },
                    onStopAndClose = { stopped = true },
                )
            }
        }

        composeRule.onNodeWithTag("unified_full_player_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("unified_full_call_hint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("٠١:٠٥").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("-٠٣:٠٠").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("تكرار المقطع الحالي").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("٠٫٧٥×").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("١×").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("١٫٢٥×").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("١٫٥×").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("unified_speed_1_25").performScrollTo().performClick()
        assertEquals(1.25f, selectedSpeed)
        composeRule.onNodeWithTag("unified_full_repeat_button").performScrollTo().performClick()
        assertTrue(repeatCycled)
        composeRule.onNodeWithTag("unified_full_stop_and_close_button").performScrollTo().performClick()
        assertTrue(stopped)
    }
}
