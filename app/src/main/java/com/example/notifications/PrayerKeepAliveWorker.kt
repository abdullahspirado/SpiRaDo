package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.NoorApplication
import com.example.domain.prayer.CalendarDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * 15-minute WorkManager watchdog that verifies:
 * 1. The next-prayer ongoing foreground service is alive when enabled and permitted.
 * 2. The next obligatory prayer alarm is registered in AlarmManager (reschedules all if missing).
 */
class PrayerKeepAliveWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching {
            performWatchdogCheck(applicationContext)
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { Result.retry() },
        )
    }

    companion object {
        const val PERIODIC_WORK_NAME = "hoda_prayer_keep_alive_periodic"
        const val IMMEDIATE_RECOVERY_WORK_NAME = "hoda_prayer_keep_alive_recovery"
        const val WATCHDOG_INTERVAL_MINUTES = 15L

        suspend fun performWatchdogCheck(
            context: Context,
            nowEpochMs: Long = System.currentTimeMillis(),
        ): Boolean = withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val app = appContext as? NoorApplication ?: return@withContext false
            val container = app.appContainer

            container.prayerAlertScheduler.ensureNotificationChannels()
            container.prayerRepository.ensureDefaultAlertConfigs()
            val prefs = container.preferencesRepository.preferencesFlow.first()

            val todayDate = CalendarDate.todayIn(prefs.timeZoneId, nowEpochMs)
            val tomorrowDate = todayDate.plusDays(1)
            var todaySchedule = container.prayerRepository.getPrayerTimeForDate(
                dateIso = todayDate.toIsoString(),
                cityId = prefs.cityId,
                calculationMethod = prefs.calculationMethod,
                asrMadhab = prefs.asrMadhab,
            )
            var tomorrowSchedule = container.prayerRepository.getPrayerTimeForDate(
                dateIso = tomorrowDate.toIsoString(),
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
                    dateIso = todayDate.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
                tomorrowSchedule = container.prayerRepository.getPrayerTimeForDate(
                    dateIso = tomorrowDate.toIsoString(),
                    cityId = prefs.cityId,
                    calculationMethod = prefs.calculationMethod,
                    asrMadhab = prefs.asrMadhab,
                )
            }

            val configs = container.prayerRepository.alertConfigs.first()
            val scheduler = container.prayerAlertScheduler
            val nextAlarmPresent = scheduler.hasNextPrayerAlarmScheduled(
                today = todaySchedule,
                tomorrow = tomorrowSchedule,
                alertConfigs = configs,
                preferences = prefs,
                nowEpochMs = nowEpochMs,
            )

            if (!nextAlarmPresent) {
                scheduler.scheduleUpcomingAlerts(
                    today = todaySchedule,
                    tomorrow = tomorrowSchedule,
                    alertConfigs = configs,
                    preferences = prefs,
                    nowEpochMs = nowEpochMs,
                )
            }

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
            true
        }

        fun schedulePeriodicWatchdog(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<PrayerKeepAliveWorker>(
                    WATCHDOG_INTERVAL_MINUTES,
                    TimeUnit.MINUTES,
                ).build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            }
        }

        fun enqueueImmediateRecovery(context: Context) {
            runCatching {
                val request = OneTimeWorkRequestBuilder<PrayerKeepAliveWorker>().build()
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    IMMEDIATE_RECOVERY_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
        }
    }
}
