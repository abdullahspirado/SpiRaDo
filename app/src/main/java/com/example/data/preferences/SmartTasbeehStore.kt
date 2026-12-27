package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.smarttasbeeh.ShakeSensitivity
import com.example.domain.smarttasbeeh.SmartTasbeehGoal
import com.example.domain.smarttasbeeh.SmartTasbeehSettings
import com.example.domain.smarttasbeeh.SmartTasbeehState
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.smartTasbeehDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smart_tasbeeh_prefs",
)

/**
 * Local DataStore persistence for Smart Tasbeeh progress and settings so the user never loses
 * their current count, selected dhikr, goal, shake sensitivity, or preferences across restarts.
 */
class SmartTasbeehStore(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.smartTasbeehDataStore)

    private object Keys {
        val CURRENT_COUNT = intPreferencesKey("smart_current_count")
        val CURRENT_DHIKR_INDEX = intPreferencesKey("smart_current_dhikr_index")
        val GOAL = stringPreferencesKey("smart_goal")
        val VOLUME_ENABLED = booleanPreferencesKey("smart_volume_enabled")
        val SHAKE_ENABLED = booleanPreferencesKey("smart_shake_enabled")
        val SHAKE_SENSITIVITY = stringPreferencesKey("smart_shake_sensitivity")
        val VIBRATION_ENABLED = booleanPreferencesKey("smart_vibration_enabled")
        val AUTO_ADVANCE_ENABLED = booleanPreferencesKey("smart_auto_advance_enabled")
        val BACKGROUND_MODE_ENABLED = booleanPreferencesKey("smart_background_mode_enabled")
        val FLOATING_ENABLED = booleanPreferencesKey("floating_tasbeeh_enabled")
        val FLOATING_COUNT = intPreferencesKey("floating_tasbeeh_count")
        val FLOATING_TARGET = intPreferencesKey("floating_tasbeeh_target")
        val FLOATING_SIZE_DP = intPreferencesKey("floating_tasbeeh_size_dp")
        val FLOATING_DHIKR_INDEX = intPreferencesKey("floating_tasbeeh_dhikr_index")
        val FLOATING_GROUP_COMPLETED = booleanPreferencesKey("floating_tasbeeh_group_completed")
        val RUQYAH_FONT_SIZE_SP = intPreferencesKey("ruqyah_font_size_sp")
    }

    val stateFlow: Flow<SmartTasbeehState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            SmartTasbeehState(
                currentCount = (prefs[Keys.CURRENT_COUNT] ?: 0).coerceAtLeast(0),
                currentDhikrIndex = (prefs[Keys.CURRENT_DHIKR_INDEX] ?: 0).coerceAtLeast(0),
                goal = prefs[Keys.GOAL].toEnumOrDefault(SmartTasbeehGoal.THIRTY_THREE),
                settings = SmartTasbeehSettings(
                    volumeButtonEnabled = prefs[Keys.VOLUME_ENABLED] ?: true,
                    shakeEnabled = prefs[Keys.SHAKE_ENABLED] ?: true,
                    shakeSensitivity = prefs[Keys.SHAKE_SENSITIVITY].toEnumOrDefault(ShakeSensitivity.MEDIUM),
                    vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
                    autoAdvanceEnabled = prefs[Keys.AUTO_ADVANCE_ENABLED] ?: false,
                    backgroundModeEnabled = prefs[Keys.BACKGROUND_MODE_ENABLED] ?: false,
                ),
            )
        }

    suspend fun saveState(state: SmartTasbeehState) {
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_COUNT] = state.currentCount.coerceAtLeast(0)
            prefs[Keys.CURRENT_DHIKR_INDEX] = state.currentDhikrIndex.coerceAtLeast(0)
            prefs[Keys.GOAL] = state.goal.name
            prefs[Keys.VOLUME_ENABLED] = state.settings.volumeButtonEnabled
            prefs[Keys.SHAKE_ENABLED] = state.settings.shakeEnabled
            prefs[Keys.SHAKE_SENSITIVITY] = state.settings.shakeSensitivity.name
            prefs[Keys.VIBRATION_ENABLED] = state.settings.vibrationEnabled
            prefs[Keys.AUTO_ADVANCE_ENABLED] = state.settings.autoAdvanceEnabled
            prefs[Keys.BACKGROUND_MODE_ENABLED] = state.settings.backgroundModeEnabled
        }
    }

    val floatingStateFlow: Flow<FloatingTasbeehPersistedState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            FloatingTasbeehPersistedState(
                enabled = prefs[Keys.FLOATING_ENABLED] ?: false,
                count = (prefs[Keys.FLOATING_COUNT] ?: 0).coerceAtLeast(0),
                target = (prefs[Keys.FLOATING_TARGET] ?: 33).coerceIn(1, 10_000),
                sizeDp = (prefs[Keys.FLOATING_SIZE_DP] ?: FloatingTasbeehPersistedState.DEFAULT_SIZE_DP)
                    .coerceIn(FloatingTasbeehPersistedState.MIN_SIZE_DP, FloatingTasbeehPersistedState.MAX_SIZE_DP),
                dhikrIndex = (prefs[Keys.FLOATING_DHIKR_INDEX] ?: 0).coerceAtLeast(0),
                groupCompleted = prefs[Keys.FLOATING_GROUP_COMPLETED] ?: false,
            )
        }

    val ruqyahFontSizeSpFlow: Flow<Int> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            (prefs[Keys.RUQYAH_FONT_SIZE_SP] ?: 22).coerceIn(16, 36)
        }

    suspend fun saveFloatingState(
        enabled: Boolean? = null,
        count: Int? = null,
        target: Int? = null,
        sizeDp: Int? = null,
        dhikrIndex: Int? = null,
        groupCompleted: Boolean? = null,
    ) {
        dataStore.edit { prefs ->
            if (enabled != null) prefs[Keys.FLOATING_ENABLED] = enabled
            if (count != null) prefs[Keys.FLOATING_COUNT] = count.coerceAtLeast(0)
            if (target != null) prefs[Keys.FLOATING_TARGET] = target.coerceIn(1, 10_000)
            if (sizeDp != null) {
                prefs[Keys.FLOATING_SIZE_DP] = sizeDp.coerceIn(
                    FloatingTasbeehPersistedState.MIN_SIZE_DP,
                    FloatingTasbeehPersistedState.MAX_SIZE_DP,
                )
            }
            if (dhikrIndex != null) prefs[Keys.FLOATING_DHIKR_INDEX] = dhikrIndex.coerceAtLeast(0)
            if (groupCompleted != null) prefs[Keys.FLOATING_GROUP_COMPLETED] = groupCompleted
        }
    }

    suspend fun saveRuqyahFontSizeSp(sizeSp: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.RUQYAH_FONT_SIZE_SP] = sizeSp.coerceIn(16, 36)
        }
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        if (this == null) return default
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }
}

data class FloatingTasbeehPersistedState(
    val enabled: Boolean = false,
    val count: Int = 0,
    val target: Int = 33,
    val sizeDp: Int = DEFAULT_SIZE_DP,
    val dhikrIndex: Int = 0,
    val groupCompleted: Boolean = false,
) {
    companion object {
        const val MIN_SIZE_DP = 96
        const val MAX_SIZE_DP = 220
        const val DEFAULT_SIZE_DP = 132
        const val SIZE_STEP_DP = 16
    }
}
