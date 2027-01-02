package com.example.notifications

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType

data class ScheduledPrayerAlarm(
    val prayerType: PrayerType,
    val requestCode: Int,
    val triggerEpochMs: Long,
)

/**
 * Schedules and cancels local offline prayer notifications using AlarmManager.
 * Uses `setAlarmClock` as the primary mechanism for accurate, Doze-resilient Adhan timing,
 * falling back to `setExactAndAllowWhileIdle` (and then `setAndAllowWhileIdle` if exact alarms
 * are revoked on Android 12+). Never uses `setRepeating`.
 */
class PrayerAlertScheduler(
    private val context: Context,
) {
    private val appContext = context.applicationContext
    private val fallbackCalculator by lazy { PrayerTimeCalculator() }

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return

        val normalChannel = NotificationChannel(
            CHANNEL_NORMAL,
            "تنبيهات مواقيت الصلاة",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "إشعارات دخول أوقات الصلوات المفروضة"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
        }

        val adhanAlarmChannel = NotificationChannel(
            CHANNEL_ADHAN_ALARM_HIGH,
            "أذان الصلاة (أولوية قصوى)",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "إشعارات الأذان بأولوية عالية وظهور على شاشة القفل مع تشغيل صوت الأذان"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(true)
            setBypassDnd(true)
        }

        val quietChannel = NotificationChannel(
            CHANNEL_MEETING_QUIET,
            "تنبيهات الصلاة الهادئة (وضع الاجتماعات)",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "تنبيهات هادئة دون صوت مرتفع أثناء الاجتماعات"
            setSound(null, null)
            enableVibration(true)
        }

        val silentChannel = NotificationChannel(
            CHANNEL_MEETING_SILENT,
            "تنبيهات الصلاة الصامتة (وضع الاجتماعات)",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "تنبيهات صامتة بالكامل أثناء الاجتماعات"
            setSound(null, null)
            enableVibration(false)
        }

        val adhanPlaybackChannel = NotificationChannel(
            CHANNEL_ADHAN_PLAYBACK,
            "تشغيل الأذان التلقائي",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "خدمة تشغيل صوت الأذان في الخلفية وشاشة القفل مع زر الإيقاف الفوري"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
            setBypassDnd(true)
        }

        val adhanHeadsUpV3Channel = NotificationChannel(
            CHANNEL_ADHAN_HEADSUP_V3,
            "أذان الصلاة الفوري",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "قناة مخصصة لإشعار الأذان في شريط الإشعارات وفوق الشاشة مع الصوت والاهتزاز"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            val soundUri = android.media.RingtoneManager.getDefaultUri(
                android.media.RingtoneManager.TYPE_NOTIFICATION,
            )
            val audioAttrs = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(soundUri, audioAttrs)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 450L, 250L, 450L)
            enableLights(true)
            setBypassDnd(true)
        }

        val nextPrayerOngoingChannel = NotificationChannel(
            CHANNEL_NEXT_PRAYER_ONGOING,
            appContext.getString(com.example.R.string.next_prayer_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = appContext.getString(com.example.R.string.next_prayer_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val ruqyahPlaybackChannel = NotificationChannel(
            CHANNEL_RUQYAH_PLAYBACK,
            "الرقية الشرعية المسموعة",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "إشعار التحكم في تشغيل الرقية الشرعية في الخلفية"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val floatingTasbeehChannel = NotificationChannel(
            CHANNEL_FLOATING_TASBEEH,
            "المسبحة العائمة",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "إشعار بقاء المسبحة العائمة نشطة فوق التطبيقات"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val recitationDownloadChannel = NotificationChannel(
            CHANNEL_RECITATION_DOWNLOAD,
            "تنزيل التلاوات",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "إشعار تقدّم تنزيل السور القرآنية للاستماع بدون نت"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val recitationPlaybackChannel = NotificationChannel(
            CHANNEL_RECITATION_PLAYBACK,
            "تشغيل التلاوات",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "إشعار التحكم في تشغيل التلاوات القرآنية في الخلفية"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val unifiedAudioChannel = NotificationChannel(
            CHANNEL_UNIFIED_AUDIO,
            appContext.getString(com.example.R.string.unified_player_notif_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = appContext.getString(com.example.R.string.unified_player_notif_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(normalChannel)
        manager.createNotificationChannel(adhanAlarmChannel)
        manager.createNotificationChannel(adhanHeadsUpV3Channel)
        manager.createNotificationChannel(quietChannel)
        manager.createNotificationChannel(silentChannel)
        manager.createNotificationChannel(adhanPlaybackChannel)
        manager.createNotificationChannel(nextPrayerOngoingChannel)
        manager.createNotificationChannel(ruqyahPlaybackChannel)
        manager.createNotificationChannel(recitationDownloadChannel)
        manager.createNotificationChannel(recitationPlaybackChannel)
        manager.createNotificationChannel(unifiedAudioChannel)
        manager.createNotificationChannel(floatingTasbeehChannel)
        SunriseReminderScheduler(appContext).ensureNotificationChannel()
        IqamahAlertScheduler(appContext).ensureNotificationChannel()
    }

    /**
     * Pure deterministic calculation of which upcoming prayer alarms should be registered across
     * [today] and [tomorrow]. Computes today/tomorrow on the fly if either DB record is missing.
     */
    fun computeUpcomingAlarmTargets(
        today: PrayerTime?,
        tomorrow: PrayerTime?,
        alertConfigs: List<PrayerAlertConfigEntity>,
        preferences: UserPreferences,
        nowEpochMs: Long = System.currentTimeMillis(),
        justTriggeredPrayerKey: String? = null,
    ): List<ScheduledPrayerAlarm> {
        val todayDate = CalendarDate.todayIn(preferences.timeZoneId, nowEpochMs)
        val tomorrowDate = todayDate.plusDays(1)
        val resolvedToday = today ?: fallbackCalculator.calculateForPreferences(
            date = todayDate,
            preferences = preferences,
        )
        val resolvedTomorrow = tomorrow ?: fallbackCalculator.calculateForPreferences(
            date = tomorrowDate,
            preferences = preferences,
        )

        val configByKey = alertConfigs.associateBy { it.prayerKey }

        return OBLIGATORY_PRAYERS.mapIndexedNotNull { index, prayerType ->
            val requestCode = BASE_REQUEST_CODE + index
            val config = configByKey[prayerType.key]
            val enabled = config?.enabled ?: true
            if (!enabled) return@mapIndexedNotNull null

            val offsetMs = (config?.minuteOffset ?: 0) * 60_000L
            val todayEpoch = resolvedToday.epochFor(prayerType) + offsetMs
            val tomorrowEpoch = resolvedTomorrow.epochFor(prayerType) + offsetMs
            val minTodayThreshold = if (prayerType.key == justTriggeredPrayerKey) {
                nowEpochMs + JUST_TRIGGERED_SKIP_BUFFER_MS
            } else {
                nowEpochMs + FUTURE_BUFFER_MS
            }

            val targetEpoch = when {
                todayEpoch > minTodayThreshold -> todayEpoch
                tomorrowEpoch > nowEpochMs + FUTURE_BUFFER_MS -> tomorrowEpoch
                else -> null
            } ?: return@mapIndexedNotNull null

            ScheduledPrayerAlarm(
                prayerType = prayerType,
                requestCode = requestCode,
                triggerEpochMs = targetEpoch,
            )
        }
    }

    fun scheduleUpcomingAlerts(
        today: PrayerTime?,
        tomorrow: PrayerTime?,
        alertConfigs: List<PrayerAlertConfigEntity>,
        preferences: UserPreferences,
        nowEpochMs: Long = System.currentTimeMillis(),
        justTriggeredPrayerKey: String? = null,
    ) {
        ensureNotificationChannels()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val targets = computeUpcomingAlarmTargets(
            today = today,
            tomorrow = tomorrow,
            alertConfigs = alertConfigs,
            preferences = preferences,
            nowEpochMs = nowEpochMs,
            justTriggeredPrayerKey = justTriggeredPrayerKey,
        )
        val targetByPrayer = targets.associateBy { it.prayerType }

        OBLIGATORY_PRAYERS.forEachIndexed { index, prayerType ->
            val requestCode = BASE_REQUEST_CODE + index
            val scheduled = targetByPrayer[prayerType]
            if (scheduled == null) {
                cancelAlarm(alarmManager, requestCode, prayerType)
                return@forEachIndexed
            }

            val pendingIntent = buildPendingIntent(
                requestCode = scheduled.requestCode,
                prayerType = prayerType,
                prayerNameAr = prayerType.displayNameAr,
                cityNameAr = preferences.cityNameAr,
                triggerEpochMs = scheduled.triggerEpochMs,
                isTestAdhan = false,
            )

            registerAllowWhileIdleAlarm(
                alarmManager = alarmManager,
                triggerEpochMs = scheduled.triggerEpochMs,
                pendingIntent = pendingIntent,
            )
        }
    }

    /**
     * Checks whether the earliest upcoming obligatory prayer alarm is currently registered in
     * [AlarmManager] without mutating existing alarms.
     */
    fun hasNextPrayerAlarmScheduled(
        today: PrayerTime?,
        tomorrow: PrayerTime?,
        alertConfigs: List<PrayerAlertConfigEntity>,
        preferences: UserPreferences,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val targets = computeUpcomingAlarmTargets(
            today = today,
            tomorrow = tomorrow,
            alertConfigs = alertConfigs,
            preferences = preferences,
            nowEpochMs = nowEpochMs,
        )
        val earliest = targets.minByOrNull { it.triggerEpochMs } ?: return true
        val intent = Intent(appContext, PrayerAlertReceiver::class.java).apply {
            action = ACTION_PRAYER_ALERT
            putExtra(EXTRA_PRAYER_KEY, earliest.prayerType.key)
        }
        val existing = PendingIntent.getBroadcast(
            appContext,
            earliest.requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        return existing != null
    }

    /**
     * Schedules a one-shot test Adhan alarm after [delayMs] (default 60 seconds) using a
     * dedicated request code so existing obligatory prayer alarms are never overwritten.
     */
    fun scheduleTestAdhanInOneMinute(
        preferences: UserPreferences,
        delayMs: Long = TEST_ADHAN_DELAY_MS,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Long? {
        ensureNotificationChannels()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val triggerEpochMs = nowEpochMs + delayMs.coerceAtLeast(5_000L)
        val pendingIntent = buildPendingIntent(
            requestCode = TEST_ADHAN_REQUEST_CODE,
            prayerType = PrayerType.DHUHR,
            prayerNameAr = "تجربة الأذان",
            cityNameAr = preferences.cityNameAr,
            triggerEpochMs = triggerEpochMs,
            isTestAdhan = true,
        )
        registerAllowWhileIdleAlarm(
            alarmManager = alarmManager,
            triggerEpochMs = triggerEpochMs,
            pendingIntent = pendingIntent,
        )
        return triggerEpochMs
    }

    private fun registerAllowWhileIdleAlarm(
        alarmManager: AlarmManager,
        triggerEpochMs: Long,
        pendingIntent: PendingIntent,
    ) {
        if (canScheduleExactAlarms(alarmManager)) {
            val showIntent = buildShowAlarmPendingIntent()
            val alarmClockSet = runCatching {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerEpochMs, showIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
                true
            }.getOrDefault(false)
            if (alarmClockSet) return

            val exactSet = runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
                true
            }.getOrDefault(false)
            if (exactSet) return
        }

        // Fallback when exact alarm permission is denied or blocked by OEM policy.
        val fallbackExactSet = runCatching {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerEpochMs,
                pendingIntent,
            )
            true
        }.getOrDefault(false)
        if (!fallbackExactSet) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerEpochMs,
                    pendingIntent,
                )
            }
        }
    }

    private fun buildShowAlarmPendingIntent(): PendingIntent {
        val intent = Intent(appContext, com.example.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, true)
        }
        return PendingIntent.getActivity(
            appContext,
            SHOW_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canScheduleExactAlarms(alarmManager: AlarmManager): Boolean {
        return canScheduleExactAlarms(appContext, alarmManager)
    }

    private fun cancelAlarm(
        alarmManager: AlarmManager,
        requestCode: Int,
        prayerType: PrayerType,
    ) {
        val intent = Intent(appContext, PrayerAlertReceiver::class.java).apply {
            action = ACTION_PRAYER_ALERT
            putExtra(EXTRA_PRAYER_KEY, prayerType.key)
        }
        val existing = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildPendingIntent(
        requestCode: Int,
        prayerType: PrayerType,
        prayerNameAr: String,
        cityNameAr: String,
        triggerEpochMs: Long,
        isTestAdhan: Boolean,
    ): PendingIntent {
        val intent = Intent(appContext, PrayerAlertReceiver::class.java).apply {
            action = ACTION_PRAYER_ALERT
            putExtra(EXTRA_PRAYER_KEY, prayerType.key)
            putExtra(EXTRA_PRAYER_NAME_AR, prayerNameAr)
            putExtra(EXTRA_CITY_NAME_AR, cityNameAr)
            putExtra(EXTRA_TRIGGER_EPOCH_MS, triggerEpochMs)
            putExtra(EXTRA_IS_TEST_ADHAN, isTestAdhan)
        }
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun PrayerTime.epochFor(type: PrayerType): Long = when (type) {
        PrayerType.FAJR -> fajrEpochMs
        PrayerType.SUNRISE -> sunriseEpochMs
        PrayerType.DHUHR -> dhuhrEpochMs
        PrayerType.ASR -> asrEpochMs
        PrayerType.MAGHRIB -> maghribEpochMs
        PrayerType.ISHA -> ishaEpochMs
    }

    companion object {
        const val CHANNEL_NORMAL = "prayer_alerts_normal"
        const val CHANNEL_ADHAN_ALARM_HIGH = "prayer_adhan_alarm_v2"
        const val CHANNEL_ADHAN_HEADSUP_V3 = "adhan_alert_high_v3"
        const val CHANNEL_MEETING_QUIET = "prayer_alerts_meeting_quiet"
        const val CHANNEL_MEETING_SILENT = "prayer_alerts_meeting_silent"
        const val CHANNEL_ADHAN_PLAYBACK = "adhan_playback_alarm_v2"
        const val CHANNEL_NEXT_PRAYER_ONGOING = "next_prayer_ongoing_v1"
        const val CHANNEL_RUQYAH_PLAYBACK = "ruqyah_playback_v1"
        const val CHANNEL_RECITATION_DOWNLOAD = "recitation_download_v1"
        const val CHANNEL_RECITATION_PLAYBACK = "recitation_playback_v1"
        const val CHANNEL_UNIFIED_AUDIO = "unified_audio_player_v1"
        const val CHANNEL_FLOATING_TASBEEH = "floating_tasbeeh_v1"

        const val ACTION_PRAYER_ALERT = "com.example.hoda.ACTION_PRAYER_ALERT"
        const val EXTRA_PRAYER_KEY = "extra_prayer_key"
        const val EXTRA_PRAYER_NAME_AR = "extra_prayer_name_ar"
        const val EXTRA_CITY_NAME_AR = "extra_city_name_ar"
        const val EXTRA_TRIGGER_EPOCH_MS = "extra_trigger_epoch_ms"
        const val EXTRA_IS_TEST_ADHAN = "extra_is_test_adhan"

        const val TEST_ADHAN_DELAY_MS = 60_000L
        private const val FUTURE_BUFFER_MS = 1_000L
        private const val JUST_TRIGGERED_SKIP_BUFFER_MS = 120_000L
        private const val BASE_REQUEST_CODE = 4200
        private const val SHOW_ALARM_REQUEST_CODE = 4290
        const val TEST_ADHAN_REQUEST_CODE = 4299

        val OBLIGATORY_PRAYERS = listOf(
            PrayerType.FAJR,
            PrayerType.DHUHR,
            PrayerType.ASR,
            PrayerType.MAGHRIB,
            PrayerType.ISHA,
        )

        fun canScheduleExactAlarms(
            context: Context,
            alarmManager: AlarmManager? = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager,
        ): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            // USE_EXACT_ALARM is auto-granted on Android 13+ (API 33+) when declared in manifest.
            val hasUseExactAlarm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.USE_EXACT_ALARM,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasUseExactAlarm) return true
            return alarmManager?.canScheduleExactAlarms() ?: false
        }

        fun buildExactAlarmSettingsIntent(context: Context): Intent {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }
    }
}
