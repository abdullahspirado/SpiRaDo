package com.example.audio

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide thread-safe tracker indicating whether the Adhan (alarm or preview)
 * is currently playing so Salawat reminders never overlap with the Adhan.
 */
object AdhanPlaybackTracker {

    private val alarmAdhanActive = AtomicBoolean(false)
    private val previewAdhanActive = AtomicBoolean(false)
    private val _isAdhanActiveFlow = MutableStateFlow(false)
    val isAdhanActiveFlow: StateFlow<Boolean> = _isAdhanActiveFlow.asStateFlow()

    fun setAlarmAdhanPlaying(playing: Boolean) {
        alarmAdhanActive.set(playing)
        publishCombinedState()
    }

    fun setPreviewAdhanPlaying(playing: Boolean) {
        previewAdhanActive.set(playing)
        publishCombinedState()
    }

    fun isAlarmAdhanPlaying(): Boolean = alarmAdhanActive.get()

    fun isAdhanActive(): Boolean = alarmAdhanActive.get() || previewAdhanActive.get()

    fun resetForTest() {
        alarmAdhanActive.set(false)
        previewAdhanActive.set(false)
        publishCombinedState()
    }

    private fun publishCombinedState() {
        _isAdhanActiveFlow.value = alarmAdhanActive.get() || previewAdhanActive.get()
    }
}
