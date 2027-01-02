package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure decision helper for whether Adhan playback should resume after a phone call interruption.
 * Rule: resume from [pausedPositionMs] ONLY if more than [MIN_RESUME_REMAINING_MS] (10 seconds) remain.
 */
object AdhanCallResumePolicy {
    const val MIN_RESUME_REMAINING_MS = 10_000L

    fun shouldResume(durationMs: Int, pausedPositionMs: Int): Boolean {
        if (durationMs <= 0 || pausedPositionMs < 0) return false
        val remainingMs = durationMs - pausedPositionMs
        return remainingMs > MIN_RESUME_REMAINING_MS
    }
}

/**
 * Listener notified when a phone call begins/ends or audio focus changes affect active playback.
 */
interface AudioInterruptionListener {
    /** Called immediately when a call enters RINGING/OFFHOOK or focus is lost. */
    fun onInterrupted(permanentLoss: Boolean)

    /** Called when the call returns to IDLE or transient focus is regained. */
    fun onInterruptionEnded() {}

    /** Called when another app requests transient audio ducking (true = lower volume, false = restore). */
    fun onDuckChanged(ducked: Boolean) {}
}

/**
 * Centralized coordinator combining:
 * 1. [AudioManager.requestAudioFocus] with `OnAudioFocusChangeListener` (`LOSS` & `LOSS_TRANSIENT`).
 * 2. Phone call state monitoring via [TelephonyCallback.CallStateListener] (API 31+) or
 *    [PhoneStateListener] (API < 31) when `READ_PHONE_STATE` is granted.
 * 3. Shared [isCallActive] flag so Floating Tasbeeh suppresses vibration/sound during calls.
 */
class CallAndFocusAudioCoordinator(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val listeners = CopyOnWriteArraySet<AudioInterruptionListener>()
    private val audioManager by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    private val telephonyManager by lazy {
        appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    }

    private var activeFocusRequest: AudioFocusRequest? = null
    private var legacyFocusListener: AudioManager.OnAudioFocusChangeListener? = null
    private var telephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyPhoneStateListener: PhoneStateListener? = null
    private val listeningToTelephony = AtomicBoolean(false)

    @Volatile
    private var focusHeld: Boolean = false

    fun isCallActive(): Boolean {
        if (globalCallActive.get()) return true
        // Best-effort live read only when permission is granted (safe in try/catch).
        return runCatching {
            val tm = telephonyManager ?: return@runCatching false
            val mode = audioManager?.mode
            if (mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION) {
                return@runCatching true
            }
            if (hasReadPhoneState()) {
                @Suppress("DEPRECATION")
                val state = tm.callState
                state == TelephonyManager.CALL_STATE_RINGING || state == TelephonyManager.CALL_STATE_OFFHOOK
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun registerListener(listener: AudioInterruptionListener) {
        listeners.add(listener)
        ensureTelephonyListening()
    }

    fun unregisterListener(listener: AudioInterruptionListener) {
        listeners.remove(listener)
        if (listeners.isEmpty()) {
            stopTelephonyListening()
        }
    }

    fun requestAudioFocus(
        usage: Int = AudioAttributes.USAGE_MEDIA,
        contentType: Int = AudioAttributes.CONTENT_TYPE_SPEECH,
        gainType: Int = AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
        onFocusChange: (permanentLoss: Boolean, regained: Boolean) -> Unit,
    ): Boolean {
        abandonAudioFocus()
        val manager = audioManager ?: return true

        val changeListener = AudioManager.OnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    focusHeld = false
                    onFocusChange(true, false)
                    notifyInterrupted(permanentLoss = true)
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    focusHeld = false
                    onFocusChange(false, false)
                    notifyInterrupted(permanentLoss = false)
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    notifyDuckChanged(ducked = true)
                }

                AudioManager.AUDIOFOCUS_GAIN -> {
                    focusHeld = true
                    notifyDuckChanged(ducked = false)
                    onFocusChange(false, true)
                    if (!globalCallActive.get()) {
                        notifyInterruptionEnded()
                    }
                }
            }
        }

        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(contentType)
                .build()
            val req = AudioFocusRequest.Builder(gainType)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(true)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(changeListener)
                .build()
            activeFocusRequest = req
            runCatching { manager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED }
                .getOrDefault(false)
        } else {
            legacyFocusListener = changeListener
            val stream = when (usage) {
                AudioAttributes.USAGE_ALARM -> AudioManager.STREAM_ALARM
                AudioAttributes.USAGE_NOTIFICATION -> AudioManager.STREAM_NOTIFICATION
                else -> AudioManager.STREAM_MUSIC
            }
            @Suppress("DEPRECATION")
            runCatching {
                manager.requestAudioFocus(changeListener, stream, gainType) ==
                    AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }.getOrDefault(false)
        }
        focusHeld = granted
        ensureTelephonyListening()
        return granted
    }

    fun abandonAudioFocus() {
        val manager = audioManager
        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { req ->
                    runCatching { manager.abandonAudioFocusRequest(req) }
                }
                activeFocusRequest = null
            } else {
                legacyFocusListener?.let { listener ->
                    @Suppress("DEPRECATION")
                    runCatching { manager.abandonAudioFocus(listener) }
                }
                legacyFocusListener = null
            }
        }
        focusHeld = false
    }

    fun onCallStateChanged(state: Int) {
        when (state) {
            TelephonyManager.CALL_STATE_RINGING,
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                globalCallActive.set(true)
                notifyInterrupted(permanentLoss = false)
            }

            TelephonyManager.CALL_STATE_IDLE -> {
                val wasActive = globalCallActive.getAndSet(false)
                if (wasActive) {
                    notifyInterruptionEnded()
                }
            }
        }
    }

    private fun ensureTelephonyListening() {
        if (listeningToTelephony.get()) return
        if (!hasReadPhoneState()) return
        val tm = telephonyManager ?: return

        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        this@CallAndFocusAudioCoordinator.onCallStateChanged(state)
                    }
                }
                telephonyCallback = callback
                tm.registerTelephonyCallback(ContextCompat.getMainExecutor(appContext), callback)
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        this@CallAndFocusAudioCoordinator.onCallStateChanged(state)
                    }
                }
                legacyPhoneStateListener = listener
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            }
            true
        }.getOrDefault(false)
        listeningToTelephony.set(started)
    }

    private fun stopTelephonyListening() {
        if (!listeningToTelephony.getAndSet(false)) return
        val tm = telephonyManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let { cb ->
                    tm.unregisterTelephonyCallback(cb)
                }
                telephonyCallback = null
            } else {
                legacyPhoneStateListener?.let { listener ->
                    @Suppress("DEPRECATION")
                    tm.listen(listener, PhoneStateListener.LISTEN_NONE)
                }
                legacyPhoneStateListener = null
            }
        }
    }

    private fun notifyInterrupted(permanentLoss: Boolean) {
        listeners.forEach { listener ->
            runCatching { listener.onInterrupted(permanentLoss) }
        }
    }

    private fun notifyInterruptionEnded() {
        listeners.forEach { listener ->
            runCatching { listener.onInterruptionEnded() }
        }
    }

    private fun notifyDuckChanged(ducked: Boolean) {
        listeners.forEach { listener ->
            runCatching { listener.onDuckChanged(ducked) }
        }
    }

    private fun hasReadPhoneState(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private val globalCallActive = AtomicBoolean(false)

        fun isGlobalCallActive(): Boolean = globalCallActive.get()

        internal fun setGlobalCallActiveForTest(active: Boolean) {
            globalCallActive.set(active)
        }
    }
}
