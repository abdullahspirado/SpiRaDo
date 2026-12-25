package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.NoorApplication
import com.example.audio.AdhanPlaybackTracker
import com.example.domain.prayer.CalendarDate
import com.example.domain.salawat.SalawatScheduleCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives AlarmManager triggers for "ذكر الصلاة على النبي":
 * - Skips playing if Adhan is currently active (never overlaps with Adhan).
 * - Checks operating hours window (including midnight-crossing & "حتى أذان الفجر").
 * - Starts [SalawatForegroundService] either for single playback (>= 60s) or loop (< 60s),
 *   and schedules the next alarm reliably offline even when the app is closed.
 */
class SalawatAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != SalawatReminderScheduler.ACTION_SALAWAT_TICK) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                handleSalawatTick(appContext, intent)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    internal suspend fun handleSalawatTick(
        appContext: Context,
        intent: Intent,
        nowEpochMs: Long = System.currentTimeMillis(),
        isAdhanCurrentlyPlaying: Boolean = AdhanPlaybackTracker.isAdhanActive(),
    ) {
        if (intent.action != SalawatReminderScheduler.ACTION_SALAWAT_TICK) return
        val app = appContext as? NoorApplication ?: return
        val container = app.appContainer
        val prefs = container.preferencesRepository.preferencesFlow.first()
        val salawat = prefs.salawatPreferences

        val today = CalendarDate.todayIn(prefs.timeZoneId)
        val tomorrow = today.plusDays(1)
        val todayPrayer = container.prayerRepository.getPrayerTimeForDate(
            dateIso = today.toIsoString(),
            cityId = prefs.cityId,
            calculationMethod = prefs.calculationMethod,
            asrMadhab = prefs.asrMadhab,
        )
        val tomorrowPrayer = container.prayerRepository.getPrayerTimeForDate(
            dateIso = tomorrow.toIsoString(),
            cityId = prefs.cityId,
            calculationMethod = prefs.calculationMethod,
            asrMadhab = prefs.asrMadhab,
        )

        if (!salawat.enabled) {
            container.salawatReminderScheduler.syncSchedule(
                preferences = prefs,
                todayPrayerTime = todayPrayer,
                tomorrowPrayerTime = tomorrowPrayer,
                nowEpochMs = nowEpochMs,
            )
            return
        }

        val window = SalawatScheduleCalculator.evaluateWindow(
            nowEpochMs = nowEpochMs,
            salawatPrefs = salawat,
            timeZoneId = prefs.timeZoneId,
            todayPrayerTime = todayPrayer,
            tomorrowPrayerTime = tomorrowPrayer,
            userPreferencesForFallback = prefs,
        )

        if (salawat.usesForegroundService) {
            // Sub-minute wake-up at window start
            container.salawatReminderScheduler.syncSchedule(
                preferences = prefs,
                todayPrayerTime = todayPrayer,
                tomorrowPrayerTime = tomorrowPrayer,
                nowEpochMs = nowEpochMs,
            )
            return
        }

        // >= 60s mode: schedule the next alarm BEFORE/REGARDLESS of playback
        container.salawatReminderScheduler.syncSchedule(
            preferences = prefs,
            todayPrayerTime = todayPrayer,
            tomorrowPrayerTime = tomorrowPrayer,
            nowEpochMs = nowEpochMs,
        )

        // Never overlap with active Adhan; skip this turn cleanly
        if (!window.isActiveNow || isAdhanCurrentlyPlaying) {
            return
        }

        runCatching {
            SalawatForegroundService.playSinglePrompt(
                context = appContext,
                soundId = salawat.soundId,
            )
        }.onFailure {
            // Safe fallback if background FGS restriction prevented starting service
            container.salawatAudioPlayer.playPromptOnce(salawat.soundId)
        }
    }
}
