package com.example

import android.content.Context
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.seed.NoorDefaultSeeder
import com.example.data.preferences.SmartTasbeehStore
import com.example.domain.smarttasbeeh.CountInputSource
import com.example.domain.smarttasbeeh.ShakeDetectorEngine
import com.example.domain.smarttasbeeh.ShakeSensitivity
import com.example.domain.smarttasbeeh.SmartTasbeehEngine
import com.example.domain.smarttasbeeh.SmartTasbeehGoal
import com.example.domain.smarttasbeeh.SmartTasbeehSettings
import com.example.domain.smarttasbeeh.SmartTasbeehState
import com.example.smarttasbeeh.SmartTasbeehUiState
import com.example.ui.screens.ShakeTestDialog
import com.example.ui.screens.SmartTasbeehScreenContent
import com.example.ui.screens.SmartTasbeehSettingsSheet
import com.example.ui.theme.NoorTheme
import java.io.File
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartTasbeehTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun engine_incrementsResetsAndNavigatesDhikrManuallyWithWrapAround() {
        val engine = SmartTasbeehEngine()
        val dhikrCount = NoorDefaultSeeder.defaultTasbeehItems.size
        var state = SmartTasbeehState(goal = SmartTasbeehGoal.THIRTY_THREE)

        repeat(5) { step ->
            val outcome = engine.increment(state, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = step * 100L)
            assertTrue(outcome.accepted)
            assertFalse(outcome.reachedGoal)
            state = outcome.state
        }
        assertEquals(5, state.currentCount)

        state = engine.moveToNextDhikr(state, dhikrCount)
        assertEquals(1, state.currentDhikrIndex)
        assertEquals(0, state.currentCount)

        state = engine.moveToPreviousDhikr(state, dhikrCount)
        assertEquals(0, state.currentDhikrIndex)

        // Wrap around backwards from 0 -> last index
        state = engine.moveToPreviousDhikr(state, dhikrCount)
        assertEquals(dhikrCount - 1, state.currentDhikrIndex)

        // Wrap around forwards from last -> 0
        state = engine.moveToNextDhikr(state, dhikrCount)
        assertEquals(0, state.currentDhikrIndex)

        state = engine.increment(state, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = 999L).state
        assertEquals(1, state.currentCount)
        state = engine.resetCount(state)
        assertEquals(0, state.currentCount)
    }

    @Test
    fun engine_supportsGoals33And100AndOpenWithoutGoal() {
        val engine = SmartTasbeehEngine()
        val dhikrCount = 4

        // Goal 33
        var state33 = SmartTasbeehState(goal = SmartTasbeehGoal.THIRTY_THREE)
        var reached33 = false
        for (i in 1..33) {
            val res = engine.increment(state33, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = i * 10L)
            state33 = res.state
            if (i < 33) assertFalse(res.reachedGoal) else reached33 = res.reachedGoal
        }
        assertTrue(reached33)
        assertEquals(33, state33.currentCount)
        assertTrue(state33.isGoalReached)

        // Goal 100
        var state100 = SmartTasbeehState(goal = SmartTasbeehGoal.ONE_HUNDRED)
        var reached100 = false
        for (i in 1..100) {
            val res = engine.increment(state100, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = i * 10L)
            state100 = res.state
            if (i < 100) assertFalse(res.reachedGoal) else reached100 = res.reachedGoal
        }
        assertTrue(reached100)
        assertEquals(100, state100.currentCount)

        // Open goal (never reaches goal)
        var stateOpen = SmartTasbeehState(
            goal = SmartTasbeehGoal.OPEN,
            settings = SmartTasbeehSettings(autoAdvanceEnabled = true),
        )
        for (i in 1..150) {
            val res = engine.increment(stateOpen, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = i * 10L)
            assertFalse(res.reachedGoal)
            assertFalse(res.autoAdvanced)
            stateOpen = res.state
        }
        assertEquals(150, stateOpen.currentCount)
        assertEquals(0, stateOpen.currentDhikrIndex)
        assertFalse(stateOpen.isGoalReached)
    }

    @Test
    fun engine_debouncesVolumePressesWithin250MsAndShakesWithin300Ms() {
        val engine = SmartTasbeehEngine()
        var state = SmartTasbeehState(
            goal = SmartTasbeehGoal.THIRTY_THREE,
            settings = SmartTasbeehSettings(volumeButtonEnabled = true, shakeEnabled = true),
        )

        // Volume key debounce = 250 ms
        val v1 = engine.increment(state, 4, CountInputSource.VOLUME_KEY, nowMs = 1_000L)
        assertTrue(v1.accepted)
        state = v1.state

        val vTooSoon1 = engine.increment(state, 4, CountInputSource.VOLUME_KEY, nowMs = 1_100L)
        assertFalse(vTooSoon1.accepted)
        assertEquals(1, vTooSoon1.state.currentCount)

        val vTooSoon2 = engine.increment(state, 4, CountInputSource.VOLUME_KEY, nowMs = 1_249L)
        assertFalse(vTooSoon2.accepted)
        assertEquals(1, vTooSoon2.state.currentCount)

        val vAccepted = engine.increment(state, 4, CountInputSource.VOLUME_KEY, nowMs = 1_250L)
        assertTrue(vAccepted.accepted)
        state = vAccepted.state
        assertEquals(2, state.currentCount)

        // Shake debounce = 300 ms
        val s1 = engine.increment(state, 4, CountInputSource.SHAKE, nowMs = 2_000L)
        assertTrue(s1.accepted)
        state = s1.state
        assertEquals(3, state.currentCount)

        val sTooSoon = engine.increment(state, 4, CountInputSource.SHAKE, nowMs = 2_299L)
        assertFalse(sTooSoon.accepted)
        assertEquals(3, sTooSoon.state.currentCount)

        val sAccepted = engine.increment(state, 4, CountInputSource.SHAKE, nowMs = 2_300L)
        assertTrue(sAccepted.accepted)
        assertEquals(4, sAccepted.state.currentCount)
    }

    @Test
    fun shakeDetector_respectsThreeSensitivityLevelsAnd300MsDebounce() {
        // Light sensitivity triggers on a gentle shake (~8 m/s^2 linear accel), while Strong does not
        val lightDetector = ShakeDetectorEngine()
        val strongDetector = ShakeDetectorEngine()

        // First sample initializes gravity baseline (resting on table: z = 9.81)
        assertFalse(lightDetector.onAccelerometerSample(0f, 0f, 9.81f, ShakeSensitivity.LIGHT, 1_000L).detected)
        assertFalse(strongDetector.onAccelerometerSample(0f, 0f, 9.81f, ShakeSensitivity.STRONG, 1_000L).detected)

        // Gentle flick: x spikes to +10 m/s^2 => linear accel = 0.8 * 10 = 8.0 m/s^2
        // 8.0 >= 6.0 (LIGHT), < 11.5 (MEDIUM), < 17.5 (STRONG)
        val lightRes = lightDetector.onAccelerometerSample(10f, 0f, 9.81f, ShakeSensitivity.LIGHT, 1_100L)
        val strongRes = strongDetector.onAccelerometerSample(10f, 0f, 9.81f, ShakeSensitivity.STRONG, 1_100L)
        assertTrue(lightRes.detected)
        assertFalse(strongRes.detected)

        // Repeated shake within 300 ms (at 1_350 ms) must be ignored by debounce
        val debouncedRes = lightDetector.onAccelerometerSample(25f, 0f, 9.81f, ShakeSensitivity.LIGHT, 1_350L)
        assertFalse(debouncedRes.detected)

        // Firm shake after >= 300 ms triggers STRONG as well (x = 28 -> linear >= 17.5)
        val firmRes = strongDetector.onAccelerometerSample(28f, 0f, 9.81f, ShakeSensitivity.STRONG, 1_500L)
        assertTrue(firmRes.detected)
    }

    @Test
    fun engine_autoAdvancesToNextDhikrAndResetsCountWhenGoalReached() {
        val engine = SmartTasbeehEngine()
        val dhikrCount = 3

        // Auto-advance ON
        var state = SmartTasbeehState(
            currentCount = 32,
            currentDhikrIndex = 0,
            goal = SmartTasbeehGoal.THIRTY_THREE,
            settings = SmartTasbeehSettings(autoAdvanceEnabled = true),
        )
        val outcome1 = engine.increment(state, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = 500L)
        assertTrue(outcome1.accepted)
        assertTrue(outcome1.reachedGoal)
        assertTrue(outcome1.autoAdvanced)
        assertEquals(0, outcome1.state.currentCount)
        assertEquals(1, outcome1.state.currentDhikrIndex)

        // Wrap around from last dhikr (index 2) back to index 0
        state = outcome1.state.copy(currentCount = 32, currentDhikrIndex = 2)
        val outcomeWrap = engine.increment(state, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = 900L)
        assertTrue(outcomeWrap.reachedGoal)
        assertTrue(outcomeWrap.autoAdvanced)
        assertEquals(0, outcomeWrap.state.currentCount)
        assertEquals(0, outcomeWrap.state.currentDhikrIndex)

        // Auto-advance OFF keeps dhikr index and count at 33
        val stateNoAuto = SmartTasbeehState(
            currentCount = 32,
            currentDhikrIndex = 1,
            goal = SmartTasbeehGoal.THIRTY_THREE,
            settings = SmartTasbeehSettings(autoAdvanceEnabled = false),
        )
        val outcomeNoAuto = engine.increment(stateNoAuto, dhikrCount, CountInputSource.SCREEN_TAP, nowMs = 1_200L)
        assertTrue(outcomeNoAuto.reachedGoal)
        assertFalse(outcomeNoAuto.autoAdvanced)
        assertEquals(33, outcomeNoAuto.state.currentCount)
        assertEquals(1, outcomeNoAuto.state.currentDhikrIndex)
    }

    @Test
    fun localStore_persistsCountDhikrGoalSensitivityAndAllSettings() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testFile = File(context.cacheDir, "smart_tasbeeh_test_${System.nanoTime()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) { testFile }
            val store = SmartTasbeehStore(dataStore)

            val saved = SmartTasbeehState(
                currentCount = 27,
                currentDhikrIndex = 2,
                goal = SmartTasbeehGoal.ONE_HUNDRED,
                settings = SmartTasbeehSettings(
                    volumeButtonEnabled = false,
                    shakeEnabled = true,
                    shakeSensitivity = ShakeSensitivity.STRONG,
                    vibrationEnabled = false,
                    autoAdvanceEnabled = true,
                    backgroundModeEnabled = true,
                ),
            )
            store.saveState(saved)

            val loaded = store.stateFlow.first()
            assertEquals(27, loaded.currentCount)
            assertEquals(2, loaded.currentDhikrIndex)
            assertEquals(SmartTasbeehGoal.ONE_HUNDRED, loaded.goal)
            assertFalse(loaded.settings.volumeButtonEnabled)
            assertTrue(loaded.settings.shakeEnabled)
            assertEquals(ShakeSensitivity.STRONG, loaded.settings.shakeSensitivity)
            assertFalse(loaded.settings.vibrationEnabled)
            assertTrue(loaded.settings.autoAdvanceEnabled)
            assertTrue(loaded.settings.backgroundModeEnabled)
        } finally {
            scope.cancel()
            testFile.delete()
        }
    }

    @Test
    fun smartTasbeehScreen_tapAnywhereCountsSwitchesGoalsNavigatesDhikrAndOpensShakeTest() {
        val phrases = NoorDefaultSeeder.defaultTasbeehItems.map { it.phraseAr }
        val engine = SmartTasbeehEngine()

        composeTestRule.setContent {
            var state by remember { mutableStateOf(SmartTasbeehState()) }
            var showSettings by remember { mutableStateOf(false) }
            var showShakeTest by remember { mutableStateOf(false) }

            NoorTheme {
                SmartTasbeehScreenContent(
                    uiState = SmartTasbeehUiState(
                        isLoaded = true,
                        state = state,
                        dhikrPhrases = phrases,
                    ),
                    onBack = {},
                    onTapAnywhere = {
                        state = engine.increment(state, phrases.size, CountInputSource.SCREEN_TAP, 1L).state
                    },
                    onSelectGoal = { goal -> state = engine.selectGoal(state, goal) },
                    onNextDhikr = { state = engine.moveToNextDhikr(state, phrases.size) },
                    onPreviousDhikr = { state = engine.moveToPreviousDhikr(state, phrases.size) },
                    onResetCount = { state = engine.resetCount(state) },
                    onOpenSettings = { showSettings = true },
                )

                if (showSettings) {
                    SmartTasbeehSettingsSheet(
                        settings = state.settings,
                        onDismiss = { showSettings = false },
                        onToggleVolumeButton = { state = state.copy(settings = state.settings.copy(volumeButtonEnabled = it)) },
                        onToggleShake = { state = state.copy(settings = state.settings.copy(shakeEnabled = it)) },
                        onChangeSensitivity = { state = state.copy(settings = state.settings.copy(shakeSensitivity = it)) },
                        onOpenShakeTest = { showShakeTest = true },
                        onToggleVibration = { state = state.copy(settings = state.settings.copy(vibrationEnabled = it)) },
                        onToggleAutoAdvance = { state = state.copy(settings = state.settings.copy(autoAdvanceEnabled = it)) },
                        onToggleBackgroundMode = { state = state.copy(settings = state.settings.copy(backgroundModeEnabled = it)) },
                    )
                }

                if (showShakeTest) {
                    ShakeTestDialog(
                        sensitivity = state.settings.shakeSensitivity,
                        onChangeSensitivity = { state = state.copy(settings = state.settings.copy(shakeSensitivity = it)) },
                        onShakeDetectedInTest = {},
                        onDismiss = { showShakeTest = false },
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        // Initial dhikr and count
        composeTestRule.onNodeWithTag("smart_tasbeeh_current_dhikr", useUnmergedTree = true)
            .assertTextContains(phrases[0])
        composeTestRule.onNodeWithTag("smart_tasbeeh_count_text", useUnmergedTree = true)
            .assertTextContains("0")

        // Tap anywhere on screen increments counter
        composeTestRule.onNodeWithTag("smart_tasbeeh_tap_surface").performClick()
        composeTestRule.onNodeWithTag("smart_tasbeeh_tap_surface").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_tasbeeh_count_text", useUnmergedTree = true)
            .assertTextContains("2")

        // Switch goals: 100 and Open
        composeTestRule.onNodeWithTag("smart_tasbeeh_goal_100").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_tasbeeh_goal_label", useUnmergedTree = true)
            .assertTextContains("100", substring = true)

        composeTestRule.onNodeWithTag("smart_tasbeeh_goal_open").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_tasbeeh_goal_label", useUnmergedTree = true)
            .assertTextContains("مفتوح", substring = true)

        // Manual next dhikr navigation
        composeTestRule.onNodeWithTag("smart_tasbeeh_next_dhikr").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_tasbeeh_current_dhikr", useUnmergedTree = true)
            .assertTextContains(phrases[1])
        composeTestRule.onNodeWithTag("smart_tasbeeh_count_text", useUnmergedTree = true)
            .assertTextContains("0")

        // Open Settings Sheet -> verify sensitivity slider, battery warning, and "جرب الهزة" button
        composeTestRule.onNodeWithTag("smart_tasbeeh_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_settings_sensitivity_slider")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_settings_battery_warning")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_settings_test_shake_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        // Shake Test Dialog is shown with live count and sensitivity selector
        composeTestRule.onNodeWithTag("smart_shake_test_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_shake_test_count").assertTextContains("0")
    }

    @Test
    fun mainActivity_interceptsVolumeKeysOnlyWhenSmartTasbeehForegroundAndEnabled() {
        val activityController = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = activityController.get()
        val controller = (activity.application as NoorApplication).appContainer.smartTasbeehController

        try {
            // Reset state cleanly before assertions
            controller.resetCount()
            controller.setVolumeButtonEnabled(true)
            controller.setSmartScreenForeground(false)

            // 1. On any other screen (Smart Tasbeeh NOT in foreground): volume keys pass through untouched
            assertFalse(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP)),
            )
            assertFalse(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_UP)),
            )
            assertEquals(0, controller.uiState.value.state.currentCount)

            // 2. Smart Tasbeeh enters foreground with volume counting enabled
            val tokenA = Any()
            controller.onSmartScreenEntered(tokenA)
            assertTrue(controller.isSmartScreenForeground)

            // Volume Up DOWN + UP -> consumed (returns true for both) & counts +1
            ShadowSystemClock.advanceBy(Duration.ofMillis(300))
            assertTrue(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP)),
            )
            assertTrue(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_UP)),
            )
            assertEquals(1, controller.uiState.value.state.currentCount)

            // 3. Rapid repeated press within 250ms -> still consumed (no volume slider!), count unchanged
            ShadowSystemClock.advanceBy(Duration.ofMillis(100))
            assertTrue(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN)),
            )
            assertTrue(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN)),
            )
            assertEquals(1, controller.uiState.value.state.currentCount)

            // 4. Volume Down after >= 250ms -> consumed & counts +1
            ShadowSystemClock.advanceBy(Duration.ofMillis(200))
            assertTrue(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN)),
            )
            assertTrue(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN)),
            )
            assertEquals(2, controller.uiState.value.state.currentCount)

            // 5. Long-press repeat (repeatCount > 0) -> consumed (no volume change), does NOT recount
            ShadowSystemClock.advanceBy(Duration.ofMillis(300))
            val repeatDown = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP, 1)
            assertTrue(activity.dispatchKeyEvent(repeatDown))
            assertEquals(2, controller.uiState.value.state.currentCount)

            // 6. Direct onKeyDown / onKeyUp also intercept cleanly
            assertTrue(
                activity.onKeyDown(
                    KeyEvent.KEYCODE_VOLUME_UP,
                    KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP),
                ),
            )
            assertTrue(
                activity.onKeyUp(
                    KeyEvent.KEYCODE_VOLUME_UP,
                    KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_UP),
                ),
            )
            assertEquals(3, controller.uiState.value.state.currentCount)

            // 7. Overlapping transition token B enters before token A exits -> stays foreground!
            val tokenB = Any()
            controller.onSmartScreenEntered(tokenB)
            controller.onSmartScreenExited(tokenA)
            assertTrue(controller.isSmartScreenForeground)
            ShadowSystemClock.advanceBy(Duration.ofMillis(300))
            assertTrue(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN)),
            )
            assertEquals(4, controller.uiState.value.state.currentCount)

            // 8. When "العد بأزرار الصوت" is disabled -> volume keys work normally (pass through)
            controller.setVolumeButtonEnabled(false)
            ShadowSystemClock.advanceBy(Duration.ofMillis(300))
            assertFalse(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP)),
            )
            assertFalse(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_UP)),
            )
            assertEquals(4, controller.uiState.value.state.currentCount)

            // 9. Re-enable setting, then leave Smart Tasbeeh screen -> volume keys pass through again
            controller.setVolumeButtonEnabled(true)
            controller.onSmartScreenExited(tokenB)
            assertFalse(controller.isSmartScreenForeground)
            ShadowSystemClock.advanceBy(Duration.ofMillis(300))
            assertFalse(
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN)),
            )
            assertEquals(4, controller.uiState.value.state.currentCount)
        } finally {
            controller.setSmartScreenForeground(false)
            controller.setVolumeButtonEnabled(true)
            controller.resetCount()
            activityController.pause().stop().destroy()
        }
    }

    @Test
    fun engine_stopsAtTargetAndIgnoresAllInputsUntilReset() {
        val engine = SmartTasbeehEngine()
        var state = SmartTasbeehState(
            currentCount = 32,
            goal = SmartTasbeehGoal.THIRTY_THREE,
            settings = SmartTasbeehSettings(
                volumeButtonEnabled = true,
                shakeEnabled = true,
                autoAdvanceEnabled = false,
            ),
        )

        val reached = engine.increment(state, 4, CountInputSource.SCREEN_TAP, nowMs = 1_000L)
        assertTrue(reached.accepted)
        assertTrue(reached.reachedGoal)
        assertEquals(33, reached.state.currentCount)
        assertTrue(reached.state.isGoalReached)
        state = reached.state

        // Tap, volume key, and shake are all ignored once target is reached
        val extraTap = engine.increment(state, 4, CountInputSource.SCREEN_TAP, nowMs = 2_000L)
        assertFalse(extraTap.accepted)
        assertFalse(extraTap.reachedGoal)
        assertEquals(33, extraTap.state.currentCount)

        val extraVolume = engine.increment(state, 4, CountInputSource.VOLUME_KEY, nowMs = 3_000L)
        assertFalse(extraVolume.accepted)
        assertFalse(extraVolume.reachedGoal)
        assertEquals(33, extraVolume.state.currentCount)

        val extraShake = engine.increment(state, 4, CountInputSource.SHAKE, nowMs = 4_000L)
        assertFalse(extraShake.accepted)
        assertFalse(extraShake.reachedGoal)
        assertEquals(33, extraShake.state.currentCount)

        // Reset clears completion and lets counting resume
        state = engine.resetCount(state)
        assertEquals(0, state.currentCount)
        assertFalse(state.isGoalReached)

        val afterReset = engine.increment(state, 4, CountInputSource.SCREEN_TAP, nowMs = 5_000L)
        assertTrue(afterReset.accepted)
        assertEquals(1, afterReset.state.currentCount)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun smartTasbeehScreen_showsDoneBadgeAndStopsCountingAtTargetUntilReset() {
        val phrases = listOf("سبحان الله", "الحمد لله")
        val engine = SmartTasbeehEngine()

        composeTestRule.setContent {
            var state by remember {
                mutableStateOf(
                    SmartTasbeehState(
                        currentCount = 32,
                        goal = SmartTasbeehGoal.THIRTY_THREE,
                    ),
                )
            }
            NoorTheme {
                SmartTasbeehScreenContent(
                    uiState = SmartTasbeehUiState(
                        isLoaded = true,
                        state = state,
                        dhikrPhrases = phrases,
                    ),
                    onBack = {},
                    onTapAnywhere = {
                        state = engine.increment(state, phrases.size, CountInputSource.SCREEN_TAP, 1L).state
                    },
                    onSelectGoal = { goal -> state = engine.selectGoal(state, goal) },
                    onNextDhikr = { state = engine.moveToNextDhikr(state, phrases.size) },
                    onPreviousDhikr = { state = engine.moveToPreviousDhikr(state, phrases.size) },
                    onResetCount = { state = engine.resetCount(state) },
                    onOpenSettings = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Hit target 33
        composeTestRule.onNodeWithTag("smart_tasbeeh_tap_surface").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_tasbeeh_count_text", useUnmergedTree = true)
            .assertTextContains("33")
        composeTestRule.onNodeWithTag("smart_tasbeeh_goal_reached_badge", useUnmergedTree = true)
            .assertIsDisplayed()

        // Extra tap must stay at 33
        composeTestRule.onNodeWithTag("smart_tasbeeh_tap_surface").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_tasbeeh_count_text", useUnmergedTree = true)
            .assertTextContains("33")

        // Reset returns to 0 and hides completion badge
        composeTestRule.onNodeWithTag("smart_tasbeeh_reset_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_tasbeeh_count_text", useUnmergedTree = true)
            .assertTextContains("0")
    }
}
