package com.example.domain.smarttasbeeh

import kotlin.math.sqrt

/**
 * Target mode chosen by the user for Smart Tasbeeh.
 */
enum class SmartTasbeehGoal(val targetCount: Int?) {
    THIRTY_THREE(33),
    ONE_HUNDRED(100),
    OPEN(null),
}

/**
 * Three-step shake sensitivity levels controlling how strong a shake must be to count.
 * LIGHT = gentle flick is enough; STRONG = clear, firm shake required.
 */
enum class ShakeSensitivity(
    val stepIndex: Int,
    val thresholdMps2: Float,
) {
    LIGHT(stepIndex = 0, thresholdMps2 = 6.0f),
    MEDIUM(stepIndex = 1, thresholdMps2 = 11.5f),
    STRONG(stepIndex = 2, thresholdMps2 = 17.5f),
    ;

    companion object {
        fun fromStepIndex(index: Int): ShakeSensitivity = when (index.coerceIn(0, 2)) {
            0 -> LIGHT
            2 -> STRONG
            else -> MEDIUM
        }
    }
}

enum class CountInputSource {
    SCREEN_TAP,
    VOLUME_KEY,
    SHAKE,
}

data class SmartTasbeehSettings(
    val volumeButtonEnabled: Boolean = true,
    val shakeEnabled: Boolean = true,
    val shakeSensitivity: ShakeSensitivity = ShakeSensitivity.MEDIUM,
    val vibrationEnabled: Boolean = true,
    val autoAdvanceEnabled: Boolean = false,
    val backgroundModeEnabled: Boolean = false,
)

data class SmartTasbeehState(
    val currentCount: Int = 0,
    val currentDhikrIndex: Int = 0,
    val goal: SmartTasbeehGoal = SmartTasbeehGoal.THIRTY_THREE,
    val settings: SmartTasbeehSettings = SmartTasbeehSettings(),
    val lastGoalReachedDhikrIndex: Int? = null,
) {
    val isGoalReached: Boolean
        get() = goal.targetCount != null && currentCount >= goal.targetCount
}

data class CountOutcome(
    val accepted: Boolean,
    val state: SmartTasbeehState,
    val reachedGoal: Boolean = false,
    val autoAdvanced: Boolean = false,
)

/**
 * Pure, deterministic state machine for Smart Tasbeeh counting, goal handling,
 * debounce windows (250 ms for volume buttons, 300 ms for shake), and auto-advance.
 */
class SmartTasbeehEngine(
    private val volumeDebounceMs: Long = VOLUME_DEBOUNCE_MS,
    private val shakeDebounceMs: Long = SHAKE_DEBOUNCE_MS,
) {
    private var lastVolumeTimestampMs: Long = Long.MIN_VALUE / 2
    private var lastShakeTimestampMs: Long = Long.MIN_VALUE / 2

    fun resetDebounceTimers() {
        lastVolumeTimestampMs = Long.MIN_VALUE / 2
        lastShakeTimestampMs = Long.MIN_VALUE / 2
    }

    fun increment(
        currentState: SmartTasbeehState,
        dhikrCount: Int,
        source: CountInputSource,
        nowMs: Long,
    ): CountOutcome {
        when (source) {
            CountInputSource.VOLUME_KEY -> {
                if (!currentState.settings.volumeButtonEnabled) {
                    return CountOutcome(accepted = false, state = currentState)
                }
                if (nowMs - lastVolumeTimestampMs < volumeDebounceMs) {
                    return CountOutcome(accepted = false, state = currentState)
                }
                lastVolumeTimestampMs = nowMs
            }

            CountInputSource.SHAKE -> {
                if (!currentState.settings.shakeEnabled) {
                    return CountOutcome(accepted = false, state = currentState)
                }
                if (nowMs - lastShakeTimestampMs < shakeDebounceMs) {
                    return CountOutcome(accepted = false, state = currentState)
                }
                lastShakeTimestampMs = nowMs
            }

            CountInputSource.SCREEN_TAP -> Unit
        }

        val target = currentState.goal.targetCount
        if (target != null && currentState.currentCount >= target) {
            return CountOutcome(
                accepted = false,
                state = currentState,
                reachedGoal = false,
                autoAdvanced = false,
            )
        }

        val safeDhikrCount = dhikrCount.coerceAtLeast(1)
        val safeIndex = currentState.currentDhikrIndex.coerceIn(0, safeDhikrCount - 1)
        val nextCount = currentState.currentCount + 1

        val reachedGoal = target != null && nextCount == target
        if (reachedGoal && currentState.settings.autoAdvanceEnabled) {
            val nextIndex = if (safeDhikrCount > 1) (safeIndex + 1) % safeDhikrCount else 0
            return CountOutcome(
                accepted = true,
                state = currentState.copy(
                    currentCount = 0,
                    currentDhikrIndex = nextIndex,
                    lastGoalReachedDhikrIndex = safeIndex,
                ),
                reachedGoal = true,
                autoAdvanced = true,
            )
        }

        return CountOutcome(
            accepted = true,
            state = currentState.copy(
                currentCount = nextCount,
                currentDhikrIndex = safeIndex,
                lastGoalReachedDhikrIndex = if (reachedGoal) safeIndex else currentState.lastGoalReachedDhikrIndex,
            ),
            reachedGoal = reachedGoal,
            autoAdvanced = false,
        )
    }

    fun selectGoal(
        currentState: SmartTasbeehState,
        newGoal: SmartTasbeehGoal,
    ): SmartTasbeehState {
        return currentState.copy(
            goal = newGoal,
            lastGoalReachedDhikrIndex = null,
        )
    }

    fun resetCount(currentState: SmartTasbeehState): SmartTasbeehState {
        return currentState.copy(
            currentCount = 0,
            lastGoalReachedDhikrIndex = null,
        )
    }

    fun moveToNextDhikr(
        currentState: SmartTasbeehState,
        dhikrCount: Int,
        resetCounter: Boolean = true,
    ): SmartTasbeehState {
        if (dhikrCount <= 0) return currentState
        val safeCurrent = currentState.currentDhikrIndex.coerceIn(0, dhikrCount - 1)
        val nextIndex = (safeCurrent + 1) % dhikrCount
        return currentState.copy(
            currentDhikrIndex = nextIndex,
            currentCount = if (resetCounter) 0 else currentState.currentCount,
            lastGoalReachedDhikrIndex = null,
        )
    }

    fun moveToPreviousDhikr(
        currentState: SmartTasbeehState,
        dhikrCount: Int,
        resetCounter: Boolean = true,
    ): SmartTasbeehState {
        if (dhikrCount <= 0) return currentState
        val safeCurrent = currentState.currentDhikrIndex.coerceIn(0, dhikrCount - 1)
        val prevIndex = if (safeCurrent - 1 < 0) dhikrCount - 1 else safeCurrent - 1
        return currentState.copy(
            currentDhikrIndex = prevIndex,
            currentCount = if (resetCounter) 0 else currentState.currentCount,
            lastGoalReachedDhikrIndex = null,
        )
    }

    fun selectDhikrIndex(
        currentState: SmartTasbeehState,
        index: Int,
        dhikrCount: Int,
        resetCounter: Boolean = true,
    ): SmartTasbeehState {
        if (dhikrCount <= 0) return currentState
        val clamped = index.coerceIn(0, dhikrCount - 1)
        return currentState.copy(
            currentDhikrIndex = clamped,
            currentCount = if (resetCounter) 0 else currentState.currentCount,
            lastGoalReachedDhikrIndex = null,
        )
    }

    companion object {
        const val VOLUME_DEBOUNCE_MS: Long = 250L
        const val SHAKE_DEBOUNCE_MS: Long = 300L
    }
}

data class ShakeSampleResult(
    val detected: Boolean,
    val linearAccelerationMps2: Float,
)

/**
 * Pure accelerometer shake detector using a low-pass gravity filter so resting orientation
 * never triggers false counts, with configurable 3-step sensitivity and 300 ms debounce.
 */
class ShakeDetectorEngine(
    private val debounceMs: Long = SmartTasbeehEngine.SHAKE_DEBOUNCE_MS,
) {
    private var initialized = false
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f
    private var lastShakeTimestampMs: Long = Long.MIN_VALUE / 2

    fun reset() {
        initialized = false
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
        lastShakeTimestampMs = Long.MIN_VALUE / 2
    }

    fun onAccelerometerSample(
        x: Float,
        y: Float,
        z: Float,
        sensitivity: ShakeSensitivity,
        timestampMs: Long,
    ): ShakeSampleResult {
        if (!initialized) {
            gravityX = x
            gravityY = y
            gravityZ = z
            initialized = true
            return ShakeSampleResult(detected = false, linearAccelerationMps2 = 0f)
        }

        // Standard Android low-pass filter to isolate gravity from linear acceleration
        val alpha = 0.8f
        gravityX = alpha * gravityX + (1f - alpha) * x
        gravityY = alpha * gravityY + (1f - alpha) * y
        gravityZ = alpha * gravityZ + (1f - alpha) * z

        val linearX = x - gravityX
        val linearY = y - gravityY
        val linearZ = z - gravityZ
        val magnitude = sqrt(linearX * linearX + linearY * linearY + linearZ * linearZ)

        val aboveThreshold = magnitude >= sensitivity.thresholdMps2
        val outsideDebounce = (timestampMs - lastShakeTimestampMs) >= debounceMs
        if (aboveThreshold && outsideDebounce) {
            lastShakeTimestampMs = timestampMs
            return ShakeSampleResult(detected = true, linearAccelerationMps2 = magnitude)
        }
        return ShakeSampleResult(detected = false, linearAccelerationMps2 = magnitude)
    }
}
