package com.example

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.di.LocalAppContainer
import com.example.domain.model.AppFontSize
import com.example.domain.model.AppThemeMode
import com.example.notifications.GoodDeedsReminderScheduler
import com.example.notifications.NextPrayerForegroundService
import com.example.notifications.SalawatForegroundService
import com.example.notifications.UnifiedAudioPlayerService
import com.example.smarttasbeeh.SmartTasbeehController
import com.example.smarttasbeeh.SmartTasbeehForegroundService
import com.example.ui.NoorApp
import com.example.ui.NoorUiState
import com.example.ui.NoorViewModel
import com.example.ui.theme.hoda.HodaTheme

class MainActivity : ComponentActivity() {

    private lateinit var smartTasbeehController: SmartTasbeehController
    private var openSmartTasbeehFromNotification by mutableStateOf(false)
    private var openSalawatFromNotification by mutableStateOf(false)
    private var openPrayerTabFromNotification by mutableStateOf(false)
    private var openSelfReflectionFromNotification by mutableStateOf(false)
    private var openUnifiedPlayerFromNotification by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as NoorApplication).appContainer
        smartTasbeehController = container.smartTasbeehController
        if (intent?.getBooleanExtra(SmartTasbeehForegroundService.EXTRA_OPEN_SMART_TASBEEH, false) == true) {
            openSmartTasbeehFromNotification = true
        }
        if (intent?.getBooleanExtra(SalawatForegroundService.EXTRA_OPEN_SALAWAT_SETTINGS, false) == true) {
            openSalawatFromNotification = true
        }
        if (intent?.getBooleanExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, false) == true) {
            openPrayerTabFromNotification = true
        }
        if (intent?.getBooleanExtra(GoodDeedsReminderScheduler.EXTRA_OPEN_SELF_REFLECTION, false) == true) {
            openSelfReflectionFromNotification = true
        }
        if (intent?.getBooleanExtra(UnifiedAudioPlayerService.EXTRA_OPEN_UNIFIED_PLAYER, false) == true) {
            openUnifiedPlayerFromNotification = true
        }

        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                val viewModel: NoorViewModel = viewModel(
                    factory = NoorViewModel.factory(
                        preferencesRepository = container.preferencesRepository,
                        prayerRepository = container.prayerRepository,
                        localRepository = container.localRepository,
                        quranRepository = container.quranRepository,
                        hisnAlMuslimRepository = container.hisnAlMuslimRepository,
                        selfReflectionRepository = container.selfReflectionRepository,
                        locationProvider = container.locationProvider,
                        prayerAlertScheduler = container.prayerAlertScheduler,
                        fastingReminderScheduler = container.fastingReminderScheduler,
                        adhanAudioManager = container.adhanAudioManager,
                        customAdhanStorage = container.customAdhanStorage,
                        salawatAudioPlayer = container.salawatAudioPlayer,
                        salawatReminderScheduler = container.salawatReminderScheduler,
                        nextPrayerSyncHandler = { enabled, prefs, today, tomorrow ->
                            NextPrayerForegroundService.sync(
                                context = applicationContext,
                                enabled = enabled,
                                preferences = prefs,
                                today = today,
                                tomorrow = tomorrow,
                            )
                            com.example.widget.PrayerTimesWidgetProvider.updateAllWidgetsAsync(
                                context = applicationContext,
                                explicitPreferences = prefs,
                            )
                        },
                        goodDeedsReminderScheduler = container.goodDeedsReminderScheduler,
                        sunriseReminderScheduler = container.sunriseReminderScheduler,
                        iqamahAlertScheduler = container.iqamahAlertScheduler,
                    ),
                )

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, viewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.onAppForegrounded()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val activeTheme = when (val state = uiState) {
                    is NoorUiState.Ready -> state.preferences.themeMode
                    NoorUiState.Loading -> AppThemeMode.LIGHT
                }
                val activeFontSize = when (val state = uiState) {
                    is NoorUiState.Ready -> state.preferences.appFontSize
                    NoorUiState.Loading -> AppFontSize.NORMAL
                }

                HodaTheme(themeMode = activeTheme, appFontSize = activeFontSize) {
                    NoorApp(
                        viewModel = viewModel,
                        openSmartTasbeehTrigger = openSmartTasbeehFromNotification,
                        onConsumeOpenSmartTasbeehTrigger = { openSmartTasbeehFromNotification = false },
                        openSalawatTrigger = openSalawatFromNotification,
                        onConsumeOpenSalawatTrigger = { openSalawatFromNotification = false },
                        openPrayerTabTrigger = openPrayerTabFromNotification,
                        onConsumeOpenPrayerTabTrigger = { openPrayerTabFromNotification = false },
                        openSelfReflectionTrigger = openSelfReflectionFromNotification,
                        onConsumeOpenSelfReflectionTrigger = { openSelfReflectionFromNotification = false },
                        openUnifiedPlayerTrigger = openUnifiedPlayerFromNotification,
                        onConsumeOpenUnifiedPlayerTrigger = { openUnifiedPlayerFromNotification = false },
                        wrapWithTheme = false,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::smartTasbeehController.isInitialized) {
            smartTasbeehController.setActivityResumed(true)
        }
    }

    override fun onPause() {
        if (::smartTasbeehController.isInitialized) {
            smartTasbeehController.setActivityResumed(false)
        }
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(SmartTasbeehForegroundService.EXTRA_OPEN_SMART_TASBEEH, false)) {
            openSmartTasbeehFromNotification = true
        }
        if (intent.getBooleanExtra(SalawatForegroundService.EXTRA_OPEN_SALAWAT_SETTINGS, false)) {
            openSalawatFromNotification = true
        }
        if (intent.getBooleanExtra(NextPrayerForegroundService.EXTRA_OPEN_PRAYER_TAB, false)) {
            openPrayerTabFromNotification = true
        }
        if (intent.getBooleanExtra(GoodDeedsReminderScheduler.EXTRA_OPEN_SELF_REFLECTION, false)) {
            openSelfReflectionFromNotification = true
        }
        if (intent.getBooleanExtra(UnifiedAudioPlayerService.EXTRA_OPEN_UNIFIED_PLAYER, false)) {
            openUnifiedPlayerFromNotification = true
        }
    }

    /**
     * Intercepts hardware Volume Up / Volume Down buttons at the Activity window level while
     * Smart Tasbeeh is in the foreground and volume counting is enabled, consuming both
     * ACTION_DOWN and ACTION_UP so the system volume level never changes and the system volume
     * slider never appears.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (handleSmartTasbeehVolumeKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && handleSmartTasbeehVolumeKeyEvent(event)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && handleSmartTasbeehVolumeKeyEvent(event)) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun handleSmartTasbeehVolumeKeyEvent(event: KeyEvent): Boolean {
        if (!::smartTasbeehController.isInitialized) return false
        val isVolumeKey =
            event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (!isVolumeKey) return false
        if (!smartTasbeehController.shouldInterceptForegroundVolumeKeys()) return false

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            smartTasbeehController.onVolumeKeyPressed()
        }
        return true
    }
}
