package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.domain.model.MeetingModeBehavior
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives scheduled prayer time alarms, ensures CPU wakefulness during Doze, starts
 * [AdhanPlaybackService] (`mediaPlayback` foreground service), posts a high-priority notification
 * with `fullScreenIntent` and Stop button, and automatically reschedules today/tomorrow alarms.
 */
class PrayerAlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != PrayerAlertScheduler.ACTION_PRAYER_ALERT) return
        intent.getStringExtra(PrayerAlertScheduler.EXTRA_PRAYER_KEY) ?: return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val wakeLock = acquireShortWakeLock(appContext, "Hoda:PrayerAlertWakeLock")
            try {
                handlePrayerAlert(appContext, intent)
            } finally {
                releaseWakeLock(wakeLock)
                pendingResult?.finish()
            }
        }
    }

    internal suspend fun handlePrayerAlert(
        appContext: Context,
        intent: Intent,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        if (intent.action != PrayerAlertScheduler.ACTION_PRAYER_ALERT) return
        val prayerKey = intent.getStringExtra(PrayerAlertScheduler.EXTRA_PRAYER_KEY) ?: return
        val prayerNameAr = intent.getStringExtra(PrayerAlertScheduler.EXTRA_PRAYER_NAME_AR) ?: "الصلاة"
        val cityNameAr = intent.getStringExtra(PrayerAlertScheduler.EXTRA_CITY_NAME_AR).orEmpty()
        val isTestAdhan = intent.getBooleanExtra(PrayerAlertScheduler.EXTRA_IS_TEST_ADHAN, false)

        val app = appContext as? NoorApplication
        val container = app?.appContainer
        runCatching { container?.prayerRepository?.ensureDefaultAlertConfigs() }
        val prefs = container?.preferencesRepository?.preferencesFlow?.first()
        val configs = container?.prayerRepository?.alertConfigs?.first()
        val scheduler = container?.prayerAlertScheduler ?: PrayerAlertScheduler(appContext)
        scheduler.ensureNotificationChannels()

        val prayerConfig = configs?.firstOrNull { it.prayerKey == prayerKey }
        val isPrayerAlertEnabled = if (isTestAdhan) true else (prayerConfig?.enabled ?: true)
        val prayerType = PrayerType.entries.firstOrNull { it.key == prayerKey }

        val isSilentMeeting = !isTestAdhan &&
            prefs?.meetingModeEnabled == true &&
            prefs.meetingModeBehavior == MeetingModeBehavior.SILENT
        val isQuietMeeting = !isTestAdhan &&
            prefs?.meetingModeEnabled == true &&
            prefs.meetingModeBehavior == MeetingModeBehavior.LOWER_VOLUME

        if (isPrayerAlertEnabled) {
            val muezzinNameAr = if (prayerType != null && prefs != null) {
                prefs.adhanSoundPreferences.displayNameArFor(prayerType)
            } else {
                null
            }
            val shouldPlayAdhanAudio = isTestAdhan || !isSilentMeeting

            // 1. Start Foreground MediaPlayback Service BEFORE/ALONGSIDE notification so Doze wakeup holds audio path
            if (shouldPlayAdhanAudio) {
                val volumeScale = if (isQuietMeeting) 0.25f else 1.0f
                runCatching {
                    AdhanPlaybackService.startAdhan(
                        context = appContext,
                        prayerKey = prayerKey,
                        prayerNameAr = prayerNameAr,
                        cityNameAr = cityNameAr,
                        volumeScale = volumeScale,
                        isTestAdhan = isTestAdhan,
                    )
                }
            }

            // 2. Post High-Priority Notification with Full-Screen Intent & Stop Action
            val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED

            if (canNotify) {
                val channelId = when {
                    isSilentMeeting -> PrayerAlertScheduler.CHANNEL_MEETING_SILENT
                    isQuietMeeting -> PrayerAlertScheduler.CHANNEL_MEETING_QUIET
                    shouldPlayAdhanAudio -> PrayerAlertScheduler.CHANNEL_ADHAN_PLAYBACK
                    else -> PrayerAlertScheduler.CHANNEL_NORMAL
                }

                val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, true)
                }
                val contentIntent = PendingIntent.getActivity(
                    appContext,
                    prayerKey.hashCode(),
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val fullScreenIntent = AdhanAlertActivity.createIntent(
                    context = appContext,
                    prayerNameAr = prayerNameAr,
                    cityNameAr = cityNameAr,
                    muezzinNameAr = muezzinNameAr,
                    isTestAdhan = isTestAdhan,
                )
                val fullScreenPendingIntent = PendingIntent.getActivity(
                    appContext,
                    prayerKey.hashCode() + 90,
                    fullScreenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val title = if (isTestAdhan) {
                    "هدى | تجربة الأذان التلقائي"
                } else {
                    "هدى | موعد صلاة $prayerNameAr"
                }
                val bodyText = buildString {
                    if (isTestAdhan) {
                        append("يعمل الآن الأذان التجريبي في الخلفية بنجاح")
                    } else {
                        append("حان الآن موعد صلاة ")
                        append(prayerNameAr)
                    }
                    if (cityNameAr.isNotBlank()) {
                        append(" في ")
                        append(cityNameAr)
                    }
                    if (!muezzinNameAr.isNullOrBlank() && shouldPlayAdhanAudio) {
                        append(" — بصوت ")
                        append(muezzinNameAr)
                    }
                    if (!isTestAdhan && prefs?.meetingModeEnabled == true) {
                        append(" (وضع الاجتماعات مفعّل)")
                    }
                }

                val builder = NotificationCompat.Builder(appContext, channelId)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle(title)
                    .setContentText(bodyText)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                    .setContentIntent(contentIntent)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setOngoing(shouldPlayAdhanAudio)
                    .setAutoCancel(!shouldPlayAdhanAudio)
                    .setSilent(isSilentMeeting)

                if (shouldPlayAdhanAudio) {
                    builder.setFullScreenIntent(fullScreenPendingIntent, true)

                    val stopIntent = Intent(appContext, AdhanPlaybackService::class.java).apply {
                        action = AdhanPlaybackService.ACTION_STOP_ADHAN
                    }
                    val stopPendingIntent = PendingIntent.getService(
                        appContext,
                        prayerKey.hashCode() + 50,
                        stopIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    builder.addAction(
                        R.drawable.ic_launcher_foreground,
                        appContext.getString(R.string.adhan_stop_alarm_button),
                        stopPendingIntent,
                    )
                }

                val notificationId = when {
                    shouldPlayAdhanAudio -> AdhanPlaybackService.NOTIFICATION_ID
                    isTestAdhan -> TEST_ADHAN_NOTIFICATION_ID
                    else -> NOTIFICATION_BASE_ID + prayerKey.hashCode().and(0xFF)
                }

                runCatching {
                    NotificationManagerCompat.from(appContext)
                        .notify(notificationId, builder.build())
                }
            }
        }

        // 3. Always recalculate & persist today/tomorrow if missing, then reschedule upcoming prayers
        if (container != null && prefs != null) {
            val today = CalendarDate.todayIn(prefs.timeZoneId, nowEpochMs)
            val tomorrow = today.plusDays(1)
            var todaySchedule = container.prayerRepository.getPrayerTimeForDate(
                dateIso = today.toIsoString(),
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
            var tomorrowSchedule = container.prayerRepository.getPrayerTimeForDate(
                dateIso = tomorrow.toIsoString(),
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
            if (todaySchedule == null || tomorrowSchedule == null) {
                container.prayerRepository.recalculateActiveSchedule(
                    daysAhead = 14,
                    nowEpochMs = nowEpochMs,
                )
                todaySchedule = container.prayerRepository.getPrayerTimeForDate(
                    dateIso = today.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
                tomorrowSchedule = container.prayerRepository.getPrayerTimeForDate(
                    dateIso = tomorrow.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
            }
            val latestConfigs = configs ?: container.prayerRepository.alertConfigs.first()
            scheduler.scheduleUpcomingAlerts(
                today = todaySchedule,
                tomorrow = tomorrowSchedule,
                alertConfigs = latestConfigs,
                preferences = prefs,
                nowEpochMs = nowEpochMs,
                justTriggeredPrayerKey = if (isTestAdhan) null else prayerKey,
            )
        }
    }

    companion object {
        private const val NOTIFICATION_BASE_ID = 7100
        private const val TEST_ADHAN_NOTIFICATION_ID = 7399

        fun cancelAllPrayerNotifications(context: Context) {
            val manager = NotificationManagerCompat.from(context.applicationContext)
            PrayerType.entries.forEach { prayer ->
                manager.cancel(NOTIFICATION_BASE_ID + prayer.key.hashCode().and(0xFF))
            }
            manager.cancel(TEST_ADHAN_NOTIFICATION_ID)
            manager.cancel(AdhanPlaybackService.NOTIFICATION_ID)
        }

        internal fun acquireShortWakeLock(context: Context, tag: String): PowerManager.WakeLock? {
            return runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
                pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag).apply {
                    setReferenceCounted(false)
                    acquire(20_000L)
                }
            }.getOrNull()
        }

        internal fun releaseWakeLock(wakeLock: PowerManager.WakeLock?) {
            runCatching {
                if (wakeLock != null && wakeLock.isHeld) {
                    wakeLock.release()
                }
            }
        }
    }
}

/**
 * Re-schedules prayer alarms after device reboot, quick boot, app update, timezone change,
 * clock change, midnight date change, or exact-alarm permission change.
 */
class PrayerBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val wakeLock = PrayerAlertReceiver.acquireShortWakeLock(appContext, "Hoda:PrayerBootWakeLock")
            try {
                handleBootOrSystemChange(appContext, action)
            } finally {
                PrayerAlertReceiver.releaseWakeLock(wakeLock)
                pendingResult?.finish()
            }
        }
    }

    internal suspend fun handleBootOrSystemChange(
        appContext: Context,
        action: String?,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        if (action == null || action !in SUPPORTED_ACTIONS) return
        val app = appContext as? NoorApplication ?: return
        runCatching {
            val container = app.appContainer
            container.prayerRepository.ensureDefaultAlertConfigs()
            val prefs = container.preferencesRepository.preferencesFlow.first()
            container.prayerRepository.recalculateActiveSchedule(
                daysAhead = 14,
                nowEpochMs = nowEpochMs,
            )
            val today = CalendarDate.todayIn(prefs.timeZoneId, nowEpochMs)
            val tomorrow = today.plusDays(1)
            val todaySchedule = container.prayerRepository.getPrayerTimeForDate(
                dateIso = today.toIsoString(),
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
            val tomorrowSchedule = container.prayerRepository.getPrayerTimeForDate(
                dateIso = tomorrow.toIsoString(),
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
            val configs = container.prayerRepository.alertConfigs.first()
            container.prayerAlertScheduler.scheduleUpcomingAlerts(
                today = todaySchedule,
                tomorrow = tomorrowSchedule,
                alertConfigs = configs,
                preferences = prefs,
                nowEpochMs = nowEpochMs,
            )
            container.fastingReminderScheduler.syncSchedule(prefs)
            container.goodDeedsReminderScheduler.syncSchedule(
                preferences = prefs,
                todayPrayerTime = todaySchedule,
                tomorrowPrayerTime = tomorrowSchedule,
                nowEpochMs = nowEpochMs,
            )
            container.salawatReminderScheduler.syncSchedule(
                preferences = prefs,
                todayPrayerTime = todaySchedule,
                tomorrowPrayerTime = tomorrowSchedule,
                nowEpochMs = nowEpochMs,
            )
            container.sunriseReminderScheduler.syncSchedule(
                preferences = prefs,
                todayPrayerTime = todaySchedule,
                tomorrowPrayerTime = tomorrowSchedule,
                nowEpochMs = nowEpochMs,
            )
            container.iqamahAlertScheduler.syncSchedule(
                preferences = prefs,
                todayPrayerTime = todaySchedule,
                tomorrowPrayerTime = tomorrowSchedule,
                nowEpochMs = nowEpochMs,
            )
            NextPrayerForegroundService.sync(
                context = appContext,
                enabled = prefs.nextPrayerNotificationEnabled,
                preferences = prefs,
                today = todaySchedule,
                tomorrow = tomorrowSchedule,
                nowEpochMs = nowEpochMs,
            )
            runCatching {
                com.example.widget.PrayerTimesWidgetProvider.updateAllWidgetsNow(
                    context = appContext,
                    explicitPreferences = prefs,
                    nowEpochMs = nowEpochMs,
                )
            }
            PrayerKeepAliveWorker.schedulePeriodicWatchdog(appContext)
        }
    }

    companion object {
        private const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"

        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            ACTION_QUICKBOOT_POWERON,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            ACTION_EXACT_ALARM_PERMISSION_CHANGED,
        )
    }
}
