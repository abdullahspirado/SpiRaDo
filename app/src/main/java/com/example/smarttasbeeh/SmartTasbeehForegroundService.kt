package com.example.smarttasbeeh

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.domain.smarttasbeeh.ShakeDetectorEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Optional Foreground Service for Smart Tasbeeh background counting:
 * - Displays an ongoing notification showing the live counter and active dhikr.
 * - Captures Volume Up / Down presses via a silent remote VolumeProvider on a MediaSession
 *   without altering device volume.
 * - Captures phone shakes via the accelerometer even when the screen is off.
 */
class SmartTasbeehForegroundService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateCollectJob: Job? = null

    private lateinit var controller: SmartTasbeehController
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private val shakeDetector = ShakeDetectorEngine()

    private var mediaSession: MediaSession? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        controller = (application as NoorApplication).appContainer.smartTasbeehController
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            controller.stopBackgroundModeFromNotification()
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(controller.uiState.value)
        val serviceTypes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }

        val promoted = runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initialNotification,
                serviceTypes,
            )
            true
        }.getOrDefault(false)
        if (!promoted) {
            stopSelf()
            return START_NOT_STICKY
        }

        controller.markBackgroundServiceRunning(true)
        acquirePartialWakeLock()
        setupAccelerometer()
        setupVolumeMediaSession()
        observeStateForNotificationUpdates()

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stateCollectJob?.cancel()
        serviceScope.cancel()
        teardownAccelerometer()
        teardownVolumeMediaSession()
        releasePartialWakeLock()
        if (::controller.isInitialized) {
            controller.markBackgroundServiceRunning(false)
        }
        super.onDestroy()
    }

    private fun observeStateForNotificationUpdates() {
        stateCollectJob?.cancel()
        stateCollectJob = serviceScope.launch {
            combine(
                controller.uiState,
                controller.isSmartScreenForegroundFlow,
            ) { uiState, isForeground ->
                uiState to isForeground
            }.collect { (uiState, isForeground) ->
                if (!uiState.state.settings.backgroundModeEnabled && uiState.isLoaded) {
                    stopSelf()
                    return@collect
                }
                updateMediaSessionActiveState(
                    shouldBeActive = !isForeground &&
                        uiState.state.settings.backgroundModeEnabled &&
                        uiState.state.settings.volumeButtonEnabled,
                )
                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, buildNotification(uiState))
            }
        }
    }

    private fun updateMediaSessionActiveState(shouldBeActive: Boolean) {
        runCatching {
            val session = mediaSession ?: return
            if (session.isActive != shouldBeActive) {
                session.isActive = shouldBeActive
            }
        }
    }

    private fun setupAccelerometer() {
        if (sensorManager != null) return
        val manager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensorManager = manager
        accelerometer = sensor
        shakeDetector.reset()
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    private fun teardownAccelerometer() {
        sensorManager?.unregisterListener(this)
        sensorManager = null
        accelerometer = null
    }

    private fun setupVolumeMediaSession() {
        if (mediaSession != null) return
        runCatching {
            val session = MediaSession(this, "SmartTasbeehVolumeSession")
            val playbackState = PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE)
                .setState(PlaybackState.STATE_PLAYING, 0L, 0f)
                .build()
            session.setPlaybackState(playbackState)

            // Relative VolumeProvider intercepts hardware volume keys ONLY when the Smart Tasbeeh
            // screen is NOT in the foreground (screen off / background) and volume counting is on.
            val volumeProvider = object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 100, 50) {
                override fun onAdjustVolume(direction: Int) {
                    if (direction == 0) return
                    currentVolume = 50
                    val volumeEnabled = controller.uiState.value.state.settings.volumeButtonEnabled
                    if (!controller.isSmartScreenForeground && volumeEnabled) {
                        serviceScope.launch {
                            controller.onVolumeKeyPressed()
                        }
                    }
                }
            }
            session.setPlaybackToRemote(volumeProvider)
            val uiState = controller.uiState.value
            session.isActive = !controller.isSmartScreenForeground &&
                uiState.state.settings.backgroundModeEnabled &&
                uiState.state.settings.volumeButtonEnabled
            mediaSession = session
        }
    }

    private fun teardownVolumeMediaSession() {
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
    }

    private fun acquirePartialWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Hoda:SmartTasbeehBackgroundLock",
            )
            lock.setReferenceCounted(false)
            // Safe upper-bound timeout (4 hours) to prevent runaway battery drain if forgotten
            lock.acquire(4L * 60L * 60L * 1000L)
            wakeLock = lock
        }
    }

    private fun releasePartialWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        // Avoid double-counting when the foreground SmartTasbeehScreen has its own active listener
        if (controller.isSmartScreenForeground) return
        val settings = controller.uiState.value.state.settings
        if (!settings.shakeEnabled) return

        val result = shakeDetector.onAccelerometerSample(
            x = event.values[0],
            y = event.values[1],
            z = event.values[2],
            sensitivity = settings.shakeSensitivity,
            timestampMs = System.currentTimeMillis(),
        )
        if (result.detected) {
            serviceScope.launch {
                controller.onShakeDetected()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.smart_tasbeeh_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.smart_tasbeeh_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(uiState: SmartTasbeehUiState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_SMART_TASBEEH, true)
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, SmartTasbeehForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val goalTarget = uiState.state.goal.targetCount
        val countLabel = if (goalTarget != null) {
            "${uiState.state.currentCount} / $goalTarget"
        } else {
            "${uiState.state.currentCount} (${getString(R.string.smart_tasbeeh_goal_open_short)})"
        }
        val dhikrText = uiState.currentDhikrText.ifBlank { getString(R.string.smart_tasbeeh_title) }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${getString(R.string.smart_tasbeeh_title)} • $countLabel")
            .setContentText(dhikrText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPendingIntent)
            .addAction(
                0,
                getString(R.string.smart_tasbeeh_stop_background),
                stopPendingIntent,
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "smart_tasbeeh_background_channel"
        const val NOTIFICATION_ID = 4901
        const val ACTION_START = "com.example.smarttasbeeh.ACTION_START"
        const val ACTION_STOP = "com.example.smarttasbeeh.ACTION_STOP"
        const val EXTRA_OPEN_SMART_TASBEEH = "extra_open_smart_tasbeeh"
    }
}
