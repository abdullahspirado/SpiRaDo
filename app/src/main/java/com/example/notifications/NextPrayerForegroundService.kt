package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.ui.theme.hoda.HodaSafeResources
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight silent foreground service (`specialUse`) that keeps an ongoing notification titled
 * `"الصلاة القادمة"` in the system notification shade displaying the upcoming prayer name and
 * remaining time in pure Arabic, updated once every minute. Tapping opens the Prayer Times tab.
 */
class NextPrayerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        PrayerAlertScheduler(applicationContext).ensureNotificationChannels()

        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfAndClearNotification()
                return START_NOT_STICKY
            }

            ACTION_START_OR_UPDATE, null -> {
                if (!AdhanSystemStatusHelper.hasNotificationPermission(applicationContext)) {
                    stopSelfAndClearNotification()
                    return START_NOT_STICKY
                }

                val app = applicationContext as? NoorApplication
                val initialNotification = runCatching {
                    buildNotification(
                        context = applicationContext,
                        bodyAr = getString(R.string.prayer_open_full_schedule),
                    )
                }.getOrElse { err ->
                    Log.e(TAG, "Failed to build initial notification; stopping service safely", err)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val promoted = runCatching {
                    promoteToForeground(initialNotification)
                    true
                }.getOrDefault(false)
                if (!promoted) {
                    PrayerKeepAliveWorker.enqueueImmediateRecovery(applicationContext)
                    stopSelf()
                    return START_NOT_STICKY
                }
                isRunning.set(true)

                if (tickerJob?.isActive != true) {
                    tickerJob = serviceScope.launch {
                        var lastSignature = ""
                        while (isActive) {
                            val container = app?.appContainer
                            val prefs = runCatching {
                                kotlinx.coroutines.withContext(Dispatchers.IO) {
                                    container?.preferencesRepository?.preferencesFlow?.first()
                                }
                            }.getOrNull()

                            if (prefs != null && !prefs.nextPrayerNotificationEnabled) {
                                stopSelfAndClearNotification()
                                break
                            }
                            if (!AdhanSystemStatusHelper.hasNotificationPermission(applicationContext)) {
                                stopSelfAndClearNotification()
                                break
                            }

                            val nowMs = System.currentTimeMillis()
                            val content = resolveCurrentContent(container = container, prefs = prefs, nowMs = nowMs)
                            val cityNameAr = prefs?.cityNameAr.orEmpty()
                            val signature = content?.let { "${it.titleAr}|${it.bodyAr}|${it.adhanTargetPrayer.key}|$cityNameAr" }
                            if (content != null && signature != null && signature != lastSignature) {
                                lastSignature = signature
                                runCatching {
                                    val updated = buildNotification(
                                        context = applicationContext,
                                        bodyAr = content.bodyAr,
                                        titleAr = content.titleAr,
                                        adhanTargetPrayer = content.adhanTargetPrayer,
                                        cityNameAr = cityNameAr,
                                    )
                                    NotificationManagerCompat.from(applicationContext)
                                        .notify(NOTIFICATION_ID, updated)
                                }.onFailure { err ->
                                    Log.w(TAG, "Failed to update next-prayer notification", err)
                                }
                            }

                            val nextDelayMs = if (content?.isIqamahActive == true) {
                                1_000L
                            } else {
                                NextPrayerNotificationFormatter.millisUntilNextMinuteTick(System.currentTimeMillis())
                            }
                            delay(nextDelayMs)
                        }
                    }
                }
                return START_STICKY
            }

            else -> {
                stopSelfAndClearNotification()
                return START_NOT_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Schedule WorkManager watchdog to recover the ongoing service if OEM swipes kill the process.
        if (AdhanSystemStatusHelper.hasNotificationPermission(applicationContext)) {
            PrayerKeepAliveWorker.enqueueImmediateRecovery(applicationContext)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isRunning.set(false)
        tickerJob?.cancel()
        tickerJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun resolveCurrentContent(
        container: com.example.di.AppContainer?,
        prefs: UserPreferences?,
        nowMs: Long,
    ): NextPrayerNotificationContent? = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val resolvedPrefs = prefs ?: UserPreferences()
        val todayDate = CalendarDate.todayIn(resolvedPrefs.timeZoneId, nowMs)
        val tomorrowDate = todayDate.plusDays(1)
        val today = runCatching {
            container?.prayerRepository?.getPrayerTimeForDate(
                dateIso = todayDate.toIsoString(),
                cityId = resolvedPrefs.cityId,
                calculationMethod = resolvedPrefs.calculationMethod,
                asrMadhab = resolvedPrefs.asrMadhab,
            )
        }.getOrNull()
        val tomorrow = runCatching {
            container?.prayerRepository?.getPrayerTimeForDate(
                dateIso = tomorrowDate.toIsoString(),
                cityId = resolvedPrefs.cityId,
                calculationMethod = resolvedPrefs.calculationMethod,
                asrMadhab = resolvedPrefs.asrMadhab,
            )
        }.getOrNull()

        NextPrayerNotificationFormatter.formatContentForSchedule(
            today = today,
            tomorrow = tomorrow,
            preferences = resolvedPrefs,
            nowEpochMs = nowMs,
        )
    }

    private fun promoteToForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        }.onFailure {
            isRunning.set(false)
            runCatching { stopSelf() }
        }
    }

    private fun stopSelfAndClearNotification() {
        isRunning.set(false)
        tickerJob?.cancel()
        tickerJob = null
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        runCatching { NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID) }
        stopSelf()
    }

    companion object {
        private const val TAG = "NextPrayerService"
        private const val MAX_DOME_BITMAP_PX = 96

        const val ACTION_START_OR_UPDATE = "com.example.hoda.ACTION_NEXT_PRAYER_START"
        const val ACTION_STOP = "com.example.hoda.ACTION_NEXT_PRAYER_STOP"
        const val EXTRA_OPEN_PRAYER_TAB = "extra_open_prayer_tab"

        const val NOTIFICATION_ID = 7501
        private const val OPEN_PRAYER_REQUEST_CODE = 7502
        private const val PLAY_ADHAN_REQUEST_CODE = 7503

        private val isRunning = AtomicBoolean(false)

        fun isServiceRunning(): Boolean = isRunning.get()

        fun buildNotification(
            context: Context,
            bodyAr: String,
            titleAr: String? = null,
            adhanTargetPrayer: com.example.domain.prayer.PrayerType = com.example.domain.prayer.PrayerType.DHUHR,
            cityNameAr: String = "",
        ): Notification {
            val appContext = context.applicationContext
            val openPrayerIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_PRAYER_TAB, true)
            }
            val openPendingIntent = PendingIntent.getActivity(
                appContext,
                OPEN_PRAYER_REQUEST_CODE,
                openPrayerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val playAdhanIntent = Intent(appContext, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_PLAY_ADHAN
                putExtra(AdhanPlaybackService.EXTRA_PRAYER_KEY, adhanTargetPrayer.key)
                putExtra(AdhanPlaybackService.EXTRA_PRAYER_NAME_AR, adhanTargetPrayer.displayNameAr)
                putExtra(AdhanPlaybackService.EXTRA_CITY_NAME_AR, cityNameAr)
                putExtra(AdhanPlaybackService.EXTRA_VOLUME_SCALE, 1.0f)
                putExtra(AdhanPlaybackService.EXTRA_IS_TEST_ADHAN, false)
            }
            val playAdhanPendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    appContext,
                    PLAY_ADHAN_REQUEST_CODE,
                    playAdhanIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            } else {
                PendingIntent.getService(
                    appContext,
                    PLAY_ADHAN_REQUEST_CODE,
                    playAdhanIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }

            val titleText = titleAr?.takeIf { it.isNotBlank() }
                ?: appContext.getString(R.string.next_prayer_notif_title)
            val playAdhanLabel = appContext.getString(R.string.adhan_play_now_button)
            val bgColor = ContextCompat.getColor(appContext, R.color.hoda_notification_bg)
            // Downsample strictly to <= 96px (~36 KB) so the Notification Binder IPC payload stays tiny.
            val domeBitmap = HodaSafeResources.decodeSafeSampledBitmap(
                context = appContext,
                resId = R.drawable.ornament_dome_3d,
                maxDimensionPx = MAX_DOME_BITMAP_PX,
            )

            return runCatching {
                val remoteViews = RemoteViews(appContext.packageName, R.layout.notification_next_prayer).apply {
                    setTextViewText(R.id.notif_next_prayer_title, titleText)
                    setTextViewText(R.id.notif_next_prayer_body, bodyAr)
                    if (domeBitmap != null && !domeBitmap.isRecycled) {
                        setViewVisibility(R.id.notif_next_prayer_dome, View.VISIBLE)
                        setImageViewBitmap(R.id.notif_next_prayer_dome, domeBitmap)
                    } else {
                        setViewVisibility(R.id.notif_next_prayer_dome, View.GONE)
                    }
                }

                NotificationCompat.Builder(appContext, PrayerAlertScheduler.CHANNEL_NEXT_PRAYER_ONGOING)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle(titleText)
                    .setContentText(bodyAr)
                    .apply {
                        if (domeBitmap != null && !domeBitmap.isRecycled) {
                            setLargeIcon(domeBitmap)
                        }
                    }
                    .setColor(bgColor)
                    .setColorized(true)
                    .setCustomContentView(remoteViews)
                    .setCustomBigContentView(remoteViews)
                    .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                    .setContentIntent(openPendingIntent)
                    .addAction(
                        android.R.drawable.ic_media_play,
                        playAdhanLabel,
                        playAdhanPendingIntent,
                    )
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setShowWhen(false)
                    .build()
            }.getOrElse { err ->
                Log.w(TAG, "Custom RemoteViews notification failed; falling back to plain notification", err)
                NotificationCompat.Builder(appContext, PrayerAlertScheduler.CHANNEL_NEXT_PRAYER_ONGOING)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle(titleText)
                    .setContentText(bodyAr)
                    .setColor(bgColor)
                    .setContentIntent(openPendingIntent)
                    .addAction(
                        android.R.drawable.ic_media_play,
                        playAdhanLabel,
                        playAdhanPendingIntent,
                    )
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setShowWhen(false)
                    .build()
            }
        }

        fun sync(
            context: Context,
            enabled: Boolean,
            preferences: UserPreferences? = null,
            today: PrayerTime? = null,
            tomorrow: PrayerTime? = null,
            nowEpochMs: Long = System.currentTimeMillis(),
        ) {
            val appContext = context.applicationContext
            PrayerAlertScheduler(appContext).ensureNotificationChannels()

            if (!enabled) {
                isRunning.set(false)
                NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
                val stopIntent = Intent(appContext, NextPrayerForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
                runCatching { appContext.startService(stopIntent) }
                runCatching {
                    appContext.stopService(Intent(appContext, NextPrayerForegroundService::class.java))
                }
                return
            }

            if (!AdhanSystemStatusHelper.hasNotificationPermission(appContext)) {
                return
            }

            val startIntent = Intent(appContext, NextPrayerForegroundService::class.java).apply {
                action = ACTION_START_OR_UPDATE
            }
            val startedFgs = runCatching {
                ContextCompat.startForegroundService(appContext, startIntent)
                true
            }.getOrDefault(false)

            // Also ensure notification is immediately populated (and acts as safe fallback if FGS from boot is blocked)
            val content = NextPrayerNotificationFormatter.formatContentForSchedule(
                today = today,
                tomorrow = tomorrow,
                preferences = preferences,
                nowEpochMs = nowEpochMs,
            )
            if (!startedFgs) {
                PrayerKeepAliveWorker.enqueueImmediateRecovery(appContext)
            }
            if (content != null && (!startedFgs || isRunning.get())) {
                runCatching {
                    NotificationManagerCompat.from(appContext).notify(
                        NOTIFICATION_ID,
                        buildNotification(
                            context = appContext,
                            bodyAr = content.bodyAr,
                            titleAr = content.titleAr,
                            adhanTargetPrayer = content.adhanTargetPrayer,
                            cityNameAr = preferences?.cityNameAr.orEmpty(),
                        ),
                    )
                }
            }
        }

        fun restart(context: Context): Boolean {
            val appContext = context.applicationContext
            if (!AdhanSystemStatusHelper.hasNotificationPermission(appContext)) return false
            PrayerAlertScheduler(appContext).ensureNotificationChannels()
            val startIntent = Intent(appContext, NextPrayerForegroundService::class.java).apply {
                action = ACTION_START_OR_UPDATE
            }
            val started = runCatching {
                ContextCompat.startForegroundService(appContext, startIntent)
                true
            }.getOrDefault(false)
            if (!started) {
                PrayerKeepAliveWorker.enqueueImmediateRecovery(appContext)
            }
            return started
        }
    }
}
