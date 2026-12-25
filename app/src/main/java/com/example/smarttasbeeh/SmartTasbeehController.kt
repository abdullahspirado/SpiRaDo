package com.example.smarttasbeeh

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.data.local.dao.TasbeehDao
import com.example.data.preferences.SmartTasbeehStore
import com.example.domain.smarttasbeeh.CountInputSource
import com.example.domain.smarttasbeeh.CountOutcome
import com.example.domain.smarttasbeeh.ShakeSensitivity
import com.example.domain.smarttasbeeh.SmartTasbeehEngine
import com.example.domain.smarttasbeeh.SmartTasbeehGoal
import com.example.domain.smarttasbeeh.SmartTasbeehState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SmartTasbeehUiState(
    val isLoaded: Boolean = false,
    val state: SmartTasbeehState = SmartTasbeehState(),
    val dhikrPhrases: List<String> = emptyList(),
    val pulseSequence: Long = 0L,
    val goalReachedSequence: Long = 0L,
    val lastAutoAdvancedFromDhikr: String? = null,
    val isBackgroundServiceRunning: Boolean = false,
) {
    val currentDhikrIndex: Int
        get() = if (dhikrPhrases.isEmpty()) 0 else state.currentDhikrIndex.coerceIn(0, dhikrPhrases.lastIndex)

    val currentDhikrText: String
        get() = dhikrPhrases.getOrNull(currentDhikrIndex).orEmpty()
}

/**
 * Application-scoped controller shared between the Compose UI, MainActivity hardware volume key
 * handler, and the optional Foreground Service.
 *
 * Uses ONLY the existing Tasbeeh phrases stored in Room — never hardcodes any religious text.
 */
class SmartTasbeehController(
    context: Context,
    private val store: SmartTasbeehStore,
    private val tasbeehDao: TasbeehDao,
    private val vibrator: SmartTasbeehVibrator = SmartTasbeehVibrator(context),
    private val engine: SmartTasbeehEngine = SmartTasbeehEngine(),
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(SmartTasbeehUiState())
    val uiState: StateFlow<SmartTasbeehUiState> = _uiState.asStateFlow()

    private val foregroundLock = Any()
    private val activeScreenTokens = LinkedHashSet<Any>()
    private val defaultScreenToken = Any()
    private var isActivityResumed: Boolean = true

    private val _isSmartScreenForegroundFlow = MutableStateFlow(false)
    val isSmartScreenForegroundFlow: StateFlow<Boolean> = _isSmartScreenForegroundFlow.asStateFlow()

    val isSmartScreenForeground: Boolean
        get() = _isSmartScreenForegroundFlow.value

    @Volatile
    var isShakeTestActive: Boolean = false
        private set

    init {
        scope.launch {
            val savedState = store.stateFlow.first()
            _uiState.update { it.copy(isLoaded = true, state = savedState) }
        }
        scope.launch {
            tasbeehDao.observeTasbeehItems().collect { entities ->
                val phrases = entities.map { it.phraseAr }
                _uiState.update { current ->
                    val clampedIndex = if (phrases.isEmpty()) {
                        0
                    } else {
                        current.state.currentDhikrIndex.coerceIn(0, phrases.lastIndex)
                    }
                    current.copy(
                        dhikrPhrases = phrases,
                        state = current.state.copy(currentDhikrIndex = clampedIndex),
                    )
                }
            }
        }
    }

    fun onSmartScreenEntered(token: Any) {
        synchronized(foregroundLock) {
            activeScreenTokens.add(token)
            recomputeForegroundStateLocked()
        }
    }

    fun onSmartScreenExited(token: Any) {
        synchronized(foregroundLock) {
            activeScreenTokens.remove(token)
            recomputeForegroundStateLocked()
        }
    }

    fun setSmartScreenForeground(active: Boolean) {
        synchronized(foregroundLock) {
            if (active) {
                activeScreenTokens.add(defaultScreenToken)
            } else {
                activeScreenTokens.clear()
            }
            recomputeForegroundStateLocked()
        }
    }

    fun setActivityResumed(resumed: Boolean) {
        synchronized(foregroundLock) {
            isActivityResumed = resumed
            recomputeForegroundStateLocked()
        }
    }

    private fun recomputeForegroundStateLocked() {
        _isSmartScreenForegroundFlow.value = isActivityResumed && activeScreenTokens.isNotEmpty()
    }

    fun setShakeTestActive(active: Boolean) {
        isShakeTestActive = active
    }

    fun markBackgroundServiceRunning(running: Boolean) {
        _uiState.update { it.copy(isBackgroundServiceRunning = running) }
    }

    fun shouldInterceptForegroundVolumeKeys(): Boolean {
        val current = _uiState.value
        return isSmartScreenForeground &&
            !isShakeTestActive &&
            current.state.settings.volumeButtonEnabled
    }

    fun onScreenTap(): CountOutcome = performIncrement(CountInputSource.SCREEN_TAP)

    fun onVolumeKeyPressed(): CountOutcome = performIncrement(CountInputSource.VOLUME_KEY)

    fun onShakeDetected(): CountOutcome {
        if (isShakeTestActive) {
            return CountOutcome(accepted = false, state = _uiState.value.state)
        }
        return performIncrement(CountInputSource.SHAKE)
    }

    fun triggerTestShakeVibration() {
        if (_uiState.value.state.settings.vibrationEnabled) {
            vibrator.vibrateLightCount()
        }
    }

    private fun performIncrement(source: CountInputSource): CountOutcome {
        val snapshot = _uiState.value
        val previousDhikr = snapshot.currentDhikrText
        val outcome = engine.increment(
            currentState = snapshot.state,
            dhikrCount = snapshot.dhikrPhrases.size,
            source = source,
            nowMs = clockMs(),
        )
        if (!outcome.accepted) return outcome

        _uiState.update { current ->
            current.copy(
                state = outcome.state,
                pulseSequence = current.pulseSequence + 1L,
                goalReachedSequence = if (outcome.reachedGoal) {
                    current.goalReachedSequence + 1L
                } else {
                    current.goalReachedSequence
                },
                lastAutoAdvancedFromDhikr = if (outcome.autoAdvanced) {
                    previousDhikr
                } else if (outcome.state.currentCount > 0) {
                    null
                } else {
                    current.lastAutoAdvancedFromDhikr
                },
            )
        }

        if (outcome.state.settings.vibrationEnabled) {
            if (outcome.reachedGoal) {
                vibrator.vibrateGoalReached()
            } else {
                vibrator.vibrateLightCount()
            }
        }

        persist(outcome.state)
        return outcome
    }

    fun selectGoal(goal: SmartTasbeehGoal) {
        val updated = engine.selectGoal(_uiState.value.state, goal)
        _uiState.update { it.copy(state = updated, lastAutoAdvancedFromDhikr = null) }
        persist(updated)
    }

    fun resetCount() {
        val updated = engine.resetCount(_uiState.value.state)
        _uiState.update { it.copy(state = updated, lastAutoAdvancedFromDhikr = null) }
        persist(updated)
    }

    fun nextDhikr() {
        val current = _uiState.value
        val updated = engine.moveToNextDhikr(current.state, current.dhikrPhrases.size, resetCounter = true)
        _uiState.update { it.copy(state = updated, lastAutoAdvancedFromDhikr = null) }
        persist(updated)
    }

    fun previousDhikr() {
        val current = _uiState.value
        val updated = engine.moveToPreviousDhikr(current.state, current.dhikrPhrases.size, resetCounter = true)
        _uiState.update { it.copy(state = updated, lastAutoAdvancedFromDhikr = null) }
        persist(updated)
    }

    fun selectDhikrIndex(index: Int) {
        val current = _uiState.value
        val updated = engine.selectDhikrIndex(current.state, index, current.dhikrPhrases.size, resetCounter = true)
        _uiState.update { it.copy(state = updated, lastAutoAdvancedFromDhikr = null) }
        persist(updated)
    }

    fun setVolumeButtonEnabled(enabled: Boolean) {
        updateSettings { it.copy(volumeButtonEnabled = enabled) }
    }

    fun setShakeEnabled(enabled: Boolean) {
        updateSettings { it.copy(shakeEnabled = enabled) }
    }

    fun setShakeSensitivity(sensitivity: ShakeSensitivity) {
        updateSettings { it.copy(shakeSensitivity = sensitivity) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        updateSettings { it.copy(vibrationEnabled = enabled) }
    }

    fun setAutoAdvanceEnabled(enabled: Boolean) {
        updateSettings { it.copy(autoAdvanceEnabled = enabled) }
    }

    fun setBackgroundModeEnabled(enabled: Boolean) {
        updateSettings { it.copy(backgroundModeEnabled = enabled) }
        if (enabled) {
            startBackgroundService()
        } else {
            stopBackgroundService()
        }
    }

    fun stopBackgroundModeFromNotification() {
        updateSettings { it.copy(backgroundModeEnabled = false) }
        stopBackgroundService()
    }

    fun startBackgroundService() {
        runCatching {
            val intent = Intent(appContext, SmartTasbeehForegroundService::class.java).apply {
                action = SmartTasbeehForegroundService.ACTION_START
            }
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    fun stopBackgroundService() {
        runCatching {
            val intent = Intent(appContext, SmartTasbeehForegroundService::class.java).apply {
                action = SmartTasbeehForegroundService.ACTION_STOP
            }
            appContext.stopService(intent)
        }
        _uiState.update { it.copy(isBackgroundServiceRunning = false) }
    }

    private fun updateSettings(transform: (com.example.domain.smarttasbeeh.SmartTasbeehSettings) -> com.example.domain.smarttasbeeh.SmartTasbeehSettings) {
        val current = _uiState.value.state
        val updated = current.copy(settings = transform(current.settings))
        _uiState.update { it.copy(state = updated) }
        persist(updated)
    }

    private fun persist(state: SmartTasbeehState) {
        scope.launch(Dispatchers.IO) {
            store.saveState(state)
        }
    }
}
