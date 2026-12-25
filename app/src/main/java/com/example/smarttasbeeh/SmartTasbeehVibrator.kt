package com.example.smarttasbeeh

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Tactile feedback controller for Smart Tasbeeh:
 * - Very light, subtle pulse on each successful count.
 * - Longer, distinct double-pulse pattern when reaching the target (33 or 100).
 */
class SmartTasbeehVibrator(context: Context) {
    private val appContext = context.applicationContext

    private fun resolveVibrator(): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    fun vibrateLightCount() {
        if (isCallBlockingFeedback()) return
        runCatching {
            val vibrator = resolveVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(14L, 65))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(14L)
            }
        }
    }

    fun vibrateGoalReached() {
        if (isCallBlockingFeedback()) return
        runCatching {
            val vibrator = resolveVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0L, 120L, 80L, 220L)
                val amplitudes = intArrayOf(0, 210, 0, 255)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0L, 120L, 80L, 220L), -1)
            }
        }
    }

    private fun isCallBlockingFeedback(): Boolean {
        if (com.example.audio.CallAndFocusAudioCoordinator.isGlobalCallActive()) return true
        return runCatching {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                ?: return@runCatching false
            audioManager.mode == android.media.AudioManager.MODE_RINGTONE ||
                audioManager.mode == android.media.AudioManager.MODE_IN_CALL ||
                audioManager.mode == android.media.AudioManager.MODE_IN_COMMUNICATION
        }.getOrDefault(false)
    }
}
