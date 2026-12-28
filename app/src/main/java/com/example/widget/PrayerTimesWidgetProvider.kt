package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.NoorApplication
import com.example.R
import com.example.domain.hijri.UmmAlQuraCalendar
import com.example.domain.model.LocationMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.notifications.NextPrayerForegroundService
import com.example.ui.components.hasAnyLocationPermission
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Data snapshot rendered inside the 4x2 Prayer Times App Widget.
 * Pure Kotlin so unit/Robolectric tests can verify formatting and empty states deterministically.
 */
data class PrayerWidgetSnapshot(
    val hasLocation: Boolean,
    val hijriDateText: String,
    val gregorianDateText: String,
    val fajrTime: String = "",
    val sunriseTime: String = "",
    val dhuhrTime: String = "",
    val asrTime: String = "",
    val maghribTime: String = "",
    val ishaTime: String = "",
)

/**
 * 4x2 Islamic-styled home screen widget showing today's Hijri & Gregorian dates (Western digits)
 * and the 6 prayer times (Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha) with zero countdown and zero
 * row highlighting. Refreshes once per day after midnight via [AlarmManager] and immediately on
 * preference/city/timezone/date/boot changes.
 */
class PrayerTimesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgetsNow(appContext, appWidgetManager, appWidgetIds)
                scheduleNextMidnightUpdate(appContext)
            } catch (err: Exception) {
                Log.w(TAG, "Failed updating prayer times widget", err)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action in REFRESH_ACTIONS) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    updateAllWidgetsNow(appContext)
                    scheduleNextMidnightUpdate(appContext)
                } catch (err: Exception) {
                    Log.w(TAG, "Failed refreshing prayer times widget for action=$action", err)
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNextMidnightUpdate(context.applicationContext)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelMidnightUpdate(context.applicationContext)
    }

    companion object {
        private const val TAG = "PrayerTimesWidget"
        const val ACTION_MIDNIGHT_REFRESH = "com.example.hoda.ACTION_WIDGET_MIDNIGHT_REFRESH"
        private const val REQUEST_CODE_OPEN_APP = 7801
        private const val REQUEST_CODE_MIDNIGHT_ALARM = 7802

        private val REFRESH_ACTIONS = setOf(
            ACTION_MIDNIGHT_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )

        private val CLICKABLE_IDS = intArrayOf(
            R.id.widget_root,
            R.id.widget_header,
            R.id.widget_empty_message,
            R.id.widget_row_fajr,
            R.id.widget_row_sunrise,
            R.id.widget_row_dhuhr,
            R.id.widget_row_asr,
            R.id.widget_row_maghrib,
            R.id.widget_row_isha,
        )

        fun hasConfiguredLocation(
            context: Context,
            preferences: UserPreferences?,
        ): Boolean {
            if (preferences == null) return false
            if (preferences.cityId.isBlank() || preferences.cityNameAr.isBlank()) return false
            if (preferences.latitude == 0.0 && preferences.longitude == 0.0) return false
            if (!preferences.onboardingCompleted &&
                preferences.locationMode == LocationMode.AUTO_GPS &&
                !hasAnyLocationPermission(context)
            ) {
                return false
            }
            return true
        }

        fun buildSnapshot(
            preferences: UserPreferences?,
            hasLocation: Boolean,
            use24HourFormat: Boolean,
            nowEpochMs: Long = System.currentTimeMillis(),
        ): PrayerWidgetSnapshot {
            val timeZoneId = preferences?.timeZoneId?.takeIf { it.isNotBlank() }
                ?: java.util.TimeZone.getDefault().id
            val offsetDays = preferences?.hijriOffsetDays ?: 0
            val today = CalendarDate.todayIn(timeZoneId, nowEpochMs)
            val hijriText = UmmAlQuraCalendar.formatFullHijriArabic(
                date = today,
                offsetDays = offsetDays,
                includeDayOfWeek = false,
            )
            val gregorianText = UmmAlQuraCalendar.formatGregorianArabic(today)

            if (!hasLocation || preferences == null) {
                return PrayerWidgetSnapshot(
                    hasLocation = false,
                    hijriDateText = hijriText,
                    gregorianDateText = gregorianText,
                )
            }

            val schedule = PrayerTimeCalculator().calculateForPreferences(
                date = today,
                preferences = preferences,
                computedAtEpochMs = nowEpochMs,
            )

            fun fmt(epochMs: Long): String = if (use24HourFormat) {
                PrayerTimeCalculator.formatTime24h(epochMs, timeZoneId)
            } else {
                PrayerTimeCalculator.formatTimeArabic12h(epochMs, timeZoneId)
            }

            return PrayerWidgetSnapshot(
                hasLocation = true,
                hijriDateText = hijriText,
                gregorianDateText = gregorianText,
                fajrTime = fmt(schedule.fajrEpochMs),
                sunriseTime = fmt(schedule.sunriseEpochMs),
                dhuhrTime = fmt(schedule.dhuhrEpochMs),
                asrTime = fmt(schedule.asrEpochMs),
                maghribTime = fmt(schedule.maghribEpochMs),
                ishaTime = fmt(schedule.ishaEpochMs),
            )
        }

        fun buildRemoteViews(
            context: Context,
            snapshot: PrayerWidgetSnapshot,
        ): RemoteViews {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, true)
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            return RemoteViews(context.packageName, R.layout.widget_prayer_times).apply {
                setTextViewText(R.id.widget_app_title, context.getString(R.string.app_name))
                setTextViewText(R.id.widget_hijri_date, snapshot.hijriDateText)
                setTextViewText(R.id.widget_gregorian_date, snapshot.gregorianDateText)

                if (!snapshot.hasLocation) {
                    setViewVisibility(R.id.widget_empty_message, View.VISIBLE)
                    setViewVisibility(R.id.widget_prayers_container, View.GONE)
                    setTextViewText(
                        R.id.widget_empty_message,
                        context.getString(R.string.widget_prayer_open_to_set_location),
                    )
                } else {
                    setViewVisibility(R.id.widget_empty_message, View.GONE)
                    setViewVisibility(R.id.widget_prayers_container, View.VISIBLE)
                    setTextViewText(R.id.widget_time_fajr, snapshot.fajrTime)
                    setTextViewText(R.id.widget_time_sunrise, snapshot.sunriseTime)
                    setTextViewText(R.id.widget_time_dhuhr, snapshot.dhuhrTime)
                    setTextViewText(R.id.widget_time_asr, snapshot.asrTime)
                    setTextViewText(R.id.widget_time_maghrib, snapshot.maghribTime)
                    setTextViewText(R.id.widget_time_isha, snapshot.ishaTime)
                }

                for (id in CLICKABLE_IDS) {
                    setOnClickPendingIntent(id, openPendingIntent)
                }
            }
        }

        suspend fun updateAllWidgetsNow(
            context: Context,
            explicitPreferences: UserPreferences? = null,
            nowEpochMs: Long = System.currentTimeMillis(),
        ) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, PrayerTimesWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return
            updateWidgetsNow(appContext, manager, ids, explicitPreferences, nowEpochMs)
            scheduleNextMidnightUpdate(appContext, explicitPreferences?.timeZoneId, nowEpochMs)
        }

        fun updateAllWidgetsAsync(
            context: Context,
            explicitPreferences: UserPreferences? = null,
        ) {
            val appContext = context.applicationContext
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    updateAllWidgetsNow(appContext, explicitPreferences)
                }.onFailure { err ->
                    Log.w(TAG, "Async widget refresh failed safely", err)
                }
            }
        }

        private suspend fun updateWidgetsNow(
            appContext: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            explicitPreferences: UserPreferences? = null,
            nowEpochMs: Long = System.currentTimeMillis(),
        ) {
            val prefs = explicitPreferences ?: runCatching {
                (appContext as? NoorApplication)?.appContainer?.preferencesRepository?.preferencesFlow?.first()
            }.getOrNull()
            val hasLocation = hasConfiguredLocation(appContext, prefs)
            val use24Hour = DateFormat.is24HourFormat(appContext)
            val snapshot = buildSnapshot(
                preferences = prefs,
                hasLocation = hasLocation,
                use24HourFormat = use24Hour,
                nowEpochMs = nowEpochMs,
            )
            val views = buildRemoteViews(appContext, snapshot)
            for (widgetId in appWidgetIds) {
                runCatching {
                    manager.updateAppWidget(widgetId, views)
                }.onFailure { err ->
                    Log.w(TAG, "Failed updating widgetId=$widgetId", err)
                }
            }
        }

        fun computeNextMidnightEpochMs(
            timeZoneId: String?,
            nowEpochMs: Long = System.currentTimeMillis(),
        ): Long {
            val tz = CalendarDate.resolveSafeTimeZone(
                timeZoneId?.takeIf { it.isNotBlank() } ?: java.util.TimeZone.getDefault().id,
            )
            return Calendar.getInstance(tz).apply {
                timeInMillis = nowEpochMs
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 5)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun scheduleNextMidnightUpdate(
            context: Context,
            timeZoneId: String? = null,
            nowEpochMs: Long = System.currentTimeMillis(),
        ) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, PrayerTimesWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return

            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val triggerAtMs = computeNextMidnightEpochMs(timeZoneId, nowEpochMs)
            val intent = Intent(appContext, PrayerTimesWidgetProvider::class.java).apply {
                action = ACTION_MIDNIGHT_REFRESH
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                REQUEST_CODE_MIDNIGHT_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAtMs, pendingIntent)
            }.onFailure { err ->
                Log.w(TAG, "Failed scheduling midnight widget alarm", err)
            }
        }

        private fun cancelMidnightUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, PrayerTimesWidgetProvider::class.java).apply {
                action = ACTION_MIDNIGHT_REFRESH
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_MIDNIGHT_ALARM,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
            runCatching { alarmManager.cancel(pendingIntent) }
        }
    }
}
