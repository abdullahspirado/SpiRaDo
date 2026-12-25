package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.diagnostics.AppCrashLogger
import com.example.notifications.AdhanSystemStatusHelper
import com.example.notifications.NextPrayerForegroundService
import com.example.notifications.PrayerKeepAliveWorker

class NoorApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Keep Application.onCreate() lightweight and fully wrapped in try/catch.
        try {
            appContainer = DefaultAppContainer(this)
            runCatching { AppCrashLogger.install(this) }
            runCatching { appContainer.prayerAlertScheduler.ensureNotificationChannels() }
            runCatching { PrayerKeepAliveWorker.schedulePeriodicWatchdog(this) }
            runCatching {
                if (AdhanSystemStatusHelper.hasNotificationPermission(this)) {
                    NextPrayerForegroundService.sync(
                        context = this,
                        enabled = true,
                    )
                }
            }
        } catch (_: Throwable) {
            runCatching { AppCrashLogger.install(this) }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::appContainer.isInitialized && level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            runCatching { appContainer.quranRepository.trimMemory(level) }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (::appContainer.isInitialized) {
            runCatching { appContainer.quranRepository.trimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE) }
        }
    }
}
