package com.example.ui

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.example.notifications.AdhanSystemStatusHelper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.R
import com.example.notifications.PrayerAlertScheduler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.audio.AudioDownloadsManager
import com.example.data.preferences.FloatingTasbeehPersistedState
import com.example.di.LocalAppContainer
import com.example.domain.audio.AudioDownloadCategory
import com.example.domain.audio.DownloadableAudioItem
import com.example.domain.model.AppFontSize
import com.example.domain.model.AppThemeMode
import com.example.domain.model.LocationMode
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.smarttasbeeh.FloatingTasbeehService
import com.example.ui.components.AdhanSoundSettingsSheet
import com.example.ui.components.HodaBottomNavigationBar
import com.example.ui.components.PrayerSettingsSheet
import com.example.ui.components.UnifiedFullPlayerSheet
import com.example.ui.components.UnifiedMiniPlayerBar
import com.example.notifications.UnifiedAudioPlayerService
import com.example.ui.navigation.NoorRoutes
import com.example.ui.navigation.NoorTab
import com.example.diagnostics.AppCrashLogger
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AdhanReliabilityScreen
import com.example.ui.screens.AdhkarAndWirdScreen
import com.example.ui.screens.AppErrorLogsScreen
import com.example.ui.screens.AppHealthScreen
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.AudioDownloadsScreen
import com.example.ui.screens.HomeFoundationScreen
import com.example.domain.gooddeeds.GoodDeedsPlanner
import com.example.domain.prayer.CalendarDate
import com.example.ui.screens.GoodDeedsArchiveScreen
import com.example.ui.screens.GoodDeedsScreen
import com.example.ui.screens.MoreShellScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PrayerTimesScreen
import com.example.ui.screens.QuranScreen
import com.example.ui.screens.RuqyahScreen
import com.example.ui.screens.SalawatSettingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.domain.recitations.RecitersCatalog
import com.example.notifications.RecitationPlaybackService
import com.example.ui.screens.RecitationsScreen
import com.example.domain.stories.StoriesCatalog
import com.example.ui.screens.SmartTasbeehRoute
import com.example.ui.screens.StoriesScreen
import com.example.ui.screens.TasbeehScreen
import com.example.ui.screens.ZakatCalculatorScreen
import com.example.ui.theme.NoorGold
import com.example.ui.theme.hoda.HodaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun NoorApp(
    viewModel: NoorViewModel,
    openSmartTasbeehTrigger: Boolean = false,
    onConsumeOpenSmartTasbeehTrigger: () -> Unit = {},
    openSalawatTrigger: Boolean = false,
    onConsumeOpenSalawatTrigger: () -> Unit = {},
    openPrayerTabTrigger: Boolean = false,
    onConsumeOpenPrayerTabTrigger: () -> Unit = {},
    openSelfReflectionTrigger: Boolean = false,
    onConsumeOpenSelfReflectionTrigger: () -> Unit = {},
    openUnifiedPlayerTrigger: Boolean = false,
    onConsumeOpenUnifiedPlayerTrigger: () -> Unit = {},
    wrapWithTheme: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val activeTheme = when (val state = uiState) {
        is NoorUiState.Ready -> state.preferences.themeMode
        NoorUiState.Loading -> AppThemeMode.LIGHT
    }
    val activeFontSize = when (val state = uiState) {
        is NoorUiState.Ready -> state.preferences.appFontSize
        NoorUiState.Loading -> AppFontSize.NORMAL
    }

    val isDark = when (activeTheme) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        else -> activeTheme.isDarkPalette
    }

    val context = LocalContext.current
    SideEffect {
        val activity = context.findComponentActivity()
        if (activity != null) {
            val barStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                )
            }
            runCatching {
                activity.enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }.onFailure { err ->
                Log.w("NoorApp", "enableEdgeToEdge failed safely", err)
            }
        }
    }

    val appContent: @Composable () -> Unit = {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            when (val state = uiState) {
                NoorUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("noor_loading_state"),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = NoorGold)
                    }
                }

                is NoorUiState.Ready -> {
                    var editingLocationSetup by rememberSaveable { mutableStateOf(false) }

                    if (!state.preferences.onboardingCompleted || editingLocationSetup) {
                        OnboardingScreen(
                            initialCityId = state.preferences.cityId,
                            initialMethod = state.preferences.calculationMethod,
                            initialMadhab = state.preferences.asrMadhab,
                            isEditMode = state.preferences.onboardingCompleted,
                            onDismissEdit = { editingLocationSetup = false },
                            onConfirmSetup = { city, method, madhab ->
                                if (state.preferences.onboardingCompleted) {
                                    viewModel.updateCityAndMethod(city, method, madhab)
                                    editingLocationSetup = false
                                } else {
                                    viewModel.completeOnboarding(city, method, madhab)
                                }
                            },
                            isAutoGps = state.preferences.locationMode == LocationMode.AUTO_GPS,
                            currentCityNameAr = state.preferences.cityNameAr,
                            currentLat = state.preferences.latitude,
                            currentLon = state.preferences.longitude,
                            locationSyncState = state.locationSyncState,
                            onRequestGpsUpdate = viewModel::refreshPrayerTimesFromGps,
                            onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                            onConfirmGpsSetup = { method, madhab ->
                                if (state.preferences.onboardingCompleted) {
                                    viewModel.updateCalculationPreferencesKeepingGps(method, madhab)
                                    editingLocationSetup = false
                                } else {
                                    viewModel.completeOnboardingKeepingGps(method, madhab)
                                }
                            },
                        )
                    } else {
                        NoorMainShell(
                            state = state,
                            viewModel = viewModel,
                            onOpenCitySetup = { editingLocationSetup = true },
                            openSmartTasbeehTrigger = openSmartTasbeehTrigger,
                            onConsumeOpenSmartTasbeehTrigger = onConsumeOpenSmartTasbeehTrigger,
                            openSalawatTrigger = openSalawatTrigger,
                            onConsumeOpenSalawatTrigger = onConsumeOpenSalawatTrigger,
                            openPrayerTabTrigger = openPrayerTabTrigger,
                            onConsumeOpenPrayerTabTrigger = onConsumeOpenPrayerTabTrigger,
                            openSelfReflectionTrigger = openSelfReflectionTrigger,
                            onConsumeOpenSelfReflectionTrigger = onConsumeOpenSelfReflectionTrigger,
                            openUnifiedPlayerTrigger = openUnifiedPlayerTrigger,
                            onConsumeOpenUnifiedPlayerTrigger = onConsumeOpenUnifiedPlayerTrigger,
                        )
                    }
                }
            }
        }
    }

    if (wrapWithTheme) {
        HodaTheme(themeMode = activeTheme, appFontSize = activeFontSize) {
            appContent()
        }
    } else {
        appContent()
    }
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

/**
 * Disables tab-level HorizontalPager swiping on screens that already handle horizontal gestures
 * (Mushaf pages, Imsakiyah table, and Hisn Al-Muslim category reader).
 */
internal fun isMainTabSwipeEnabled(
    activeTab: NoorTab,
    isImsakiyahOpen: Boolean,
    isAdhkarReaderOpen: Boolean,
): Boolean = when (activeTab) {
    NoorTab.QURAN -> false
    NoorTab.PRAYER -> !isImsakiyahOpen
    NoorTab.ADHKAR -> !isAdhkarReaderOpen
    NoorTab.HOME, NoorTab.MORE -> true
}

@Composable
private fun NoorMainShell(
    state: NoorUiState.Ready,
    viewModel: NoorViewModel,
    onOpenCitySetup: () -> Unit,
    openSmartTasbeehTrigger: Boolean = false,
    onConsumeOpenSmartTasbeehTrigger: () -> Unit = {},
    openSalawatTrigger: Boolean = false,
    onConsumeOpenSalawatTrigger: () -> Unit = {},
    openPrayerTabTrigger: Boolean = false,
    onConsumeOpenPrayerTabTrigger: () -> Unit = {},
    openSelfReflectionTrigger: Boolean = false,
    onConsumeOpenSelfReflectionTrigger: () -> Unit = {},
    openUnifiedPlayerTrigger: Boolean = false,
    onConsumeOpenUnifiedPlayerTrigger: () -> Unit = {},
) {
    val shellContext = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NoorRoutes.HOME
    var showPrayerSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showAdhanSoundSheet by rememberSaveable { mutableStateOf(false) }
    var showUnifiedFullPlayer by rememberSaveable { mutableStateOf(false) }
    var hasRequestedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var showPermanentlyDeniedDialog by rememberSaveable { mutableStateOf(false) }
    var showCrashRecoveryDialog by rememberSaveable { mutableStateOf(false) }
    var openQiblaFromHome by rememberSaveable { mutableStateOf(false) }
    var openPrayerTimesFromHome by rememberSaveable { mutableStateOf(false) }
    var isImsakiyahOpen by rememberSaveable { mutableStateOf(false) }
    var isAdhkarReaderOpen by rememberSaveable { mutableStateOf(false) }
    val unifiedAudioState by UnifiedAudioPlayerService.state.collectAsStateWithLifecycle()
    LaunchedEffect(shellContext) {
        UnifiedAudioPlayerService.restorePersistedStateIfEmpty(shellContext)
    }
    LaunchedEffect(unifiedAudioState.errorMessageAr) {
        val msg = unifiedAudioState.errorMessageAr
        if (msg != null) {
            android.widget.Toast.makeText(shellContext, msg, android.widget.Toast.LENGTH_SHORT).show()
            UnifiedAudioPlayerService.clearError()
        }
    }
    LaunchedEffect(openUnifiedPlayerTrigger, unifiedAudioState.hasActiveItem) {
        if (openUnifiedPlayerTrigger) {
            if (unifiedAudioState.hasActiveItem) {
                showUnifiedFullPlayer = true
            }
            onConsumeOpenUnifiedPlayerTrigger()
        }
    }
    LaunchedEffect(unifiedAudioState.hasActiveItem) {
        if (!unifiedAudioState.hasActiveItem && showUnifiedFullPlayer) {
            showUnifiedFullPlayer = false
        }
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { NoorTab.entries.size })
    val shellScope = rememberCoroutineScope()
    val isOnRootTabs = currentRoute == NoorRoutes.HOME
    val activeTab = NoorTab.entries[pagerState.currentPage.coerceIn(0, NoorTab.entries.lastIndex)]
    val isTabSwipeEnabled = isMainTabSwipeEnabled(
        activeTab = activeTab,
        isImsakiyahOpen = isImsakiyahOpen,
        isAdhkarReaderOpen = isAdhkarReaderOpen,
    )

    val startupNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            showPermanentlyDeniedDialog = false
            viewModel.onNotificationPermissionGranted()
        } else if (
            AdhanSystemStatusHelper.isNotificationPermissionPermanentlyDenied(
                context = shellContext,
                activity = shellContext.findComponentActivity(),
            )
        ) {
            showPermanentlyDeniedDialog = true
        }
    }

    LaunchedEffect(currentRoute, activeTab, isImsakiyahOpen, isAdhkarReaderOpen) {
        val screenLabel = when {
            currentRoute != NoorRoutes.HOME -> currentRoute
            activeTab == NoorTab.PRAYER && isImsakiyahOpen -> "imsakiyah"
            activeTab == NoorTab.ADHKAR && isAdhkarReaderOpen -> "adhkar_reader"
            else -> activeTab.route
        }
        AppCrashLogger.setLastScreen(screenLabel)
    }

    LaunchedEffect(Unit) {
        if (runCatching { AppCrashLogger.consumeRecoveryNoticePending(shellContext) }.getOrDefault(false)) {
            showCrashRecoveryDialog = true
        }
        runCatching {
            PrayerAlertScheduler(shellContext).ensureNotificationChannels()
        }.onFailure { err ->
            Log.w("NoorApp", "ensureNotificationChannels failed safely", err)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPausedOnce by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> hasPausedOnce = true
                Lifecycle.Event.ON_RESUME -> {
                    if (hasPausedOnce) {
                        hasPausedOnce = false
                        viewModel.rescheduleUpcomingPrayerAlarms()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(openSmartTasbeehTrigger) {
        if (openSmartTasbeehTrigger) {
            navController.navigate(NoorRoutes.SMART_TASBEEH) {
                launchSingleTop = true
            }
            onConsumeOpenSmartTasbeehTrigger()
        }
    }

    LaunchedEffect(openSalawatTrigger) {
        if (openSalawatTrigger) {
            navController.navigate(NoorRoutes.SALAWAT_SETTINGS) {
                launchSingleTop = true
            }
            onConsumeOpenSalawatTrigger()
        }
    }

    LaunchedEffect(openSelfReflectionTrigger) {
        if (openSelfReflectionTrigger) {
            navController.navigate(NoorRoutes.SELF_REFLECTION) {
                launchSingleTop = true
            }
            onConsumeOpenSelfReflectionTrigger()
        }
    }

    fun isTabSelected(tab: NoorTab): Boolean = when {
        isOnRootTabs -> activeTab == tab
        tab == NoorTab.HOME -> currentRoute == NoorRoutes.SELF_REFLECTION ||
            currentRoute == NoorRoutes.GOOD_DEEDS_ARCHIVE ||
            currentRoute == NoorRoutes.RUQYAH ||
            currentRoute == NoorRoutes.STORIES ||
            currentRoute == NoorRoutes.RECITATIONS
        tab == NoorTab.ADHKAR -> currentRoute == NoorRoutes.TASBEEH ||
            currentRoute == NoorRoutes.SMART_TASBEEH
        tab == NoorTab.MORE -> currentRoute == NoorRoutes.SETTINGS ||
            currentRoute == NoorRoutes.APPEARANCE ||
            currentRoute == NoorRoutes.ABOUT ||
            currentRoute == NoorRoutes.ZAKAT_CALCULATOR ||
            currentRoute == NoorRoutes.SALAWAT_SETTINGS ||
            currentRoute == NoorRoutes.APP_HEALTH ||
            currentRoute == NoorRoutes.APP_ERROR_LOGS ||
            currentRoute == NoorRoutes.ADHAN_RELIABILITY
        else -> currentRoute == tab.route
    }

    fun navigateToTab(route: String, resetPrayerToSchedule: Boolean = true) {
        val targetIndex = NoorTab.entries.indexOfFirst { it.route == route }
        if (targetIndex < 0) return
        if (route == NoorRoutes.PRAYER && resetPrayerToSchedule) {
            openQiblaFromHome = false
            openPrayerTimesFromHome = true
        }
        if (!isOnRootTabs) {
            navController.popBackStack(NoorRoutes.HOME, inclusive = false)
        }
        if (pagerState.currentPage != targetIndex) {
            shellScope.launch {
                pagerState.animateScrollToPage(targetIndex)
            }
        }
    }

    LaunchedEffect(openPrayerTabTrigger) {
        if (openPrayerTabTrigger) {
            navigateToTab(NoorRoutes.PRAYER)
            onConsumeOpenPrayerTabTrigger()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NoorTab.entries.forEach { tab ->
                            val selected = isTabSelected(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 2,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                },
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        NoorNavHost(
                            navController = navController,
                            pagerState = pagerState,
                            isTabSwipeEnabled = isTabSwipeEnabled,
                            isImsakiyahOpen = isImsakiyahOpen,
                            onImsakiyahOpenChanged = { isImsakiyahOpen = it },
                            onAdhkarReaderOpenChanged = { isAdhkarReaderOpen = it },
                            state = state,
                            viewModel = viewModel,
                            onOpenCitySetup = onOpenCitySetup,
                            onOpenPrayerSettings = { showPrayerSettingsSheet = true },
                            onNavigateToTab = ::navigateToTab,
                            openQiblaTrigger = openQiblaFromHome,
                            onRequestOpenQibla = {
                                openPrayerTimesFromHome = false
                                openQiblaFromHome = true
                                navigateToTab(NoorRoutes.PRAYER, resetPrayerToSchedule = false)
                            },
                            onConsumeOpenQibla = { openQiblaFromHome = false },
                            openPrayerTimesTrigger = openPrayerTimesFromHome,
                            onConsumeOpenPrayerTimes = { openPrayerTimesFromHome = false },
                            modifier = Modifier.weight(1f),
                        )
                        UnifiedMiniPlayerBar(
                            state = unifiedAudioState,
                            onExpand = { showUnifiedFullPlayer = true },
                            onTogglePause = { UnifiedAudioPlayerService.togglePause(shellContext) },
                            onNext = { UnifiedAudioPlayerService.playNext(shellContext) },
                            onPrevious = { UnifiedAudioPlayerService.playPrevious(shellContext) },
                            onClose = {
                                showUnifiedFullPlayer = false
                                UnifiedAudioPlayerService.stop(shellContext)
                            },
                        )
                    }
                }
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        UnifiedMiniPlayerBar(
                            state = unifiedAudioState,
                            onExpand = { showUnifiedFullPlayer = true },
                            onTogglePause = { UnifiedAudioPlayerService.togglePause(shellContext) },
                            onNext = { UnifiedAudioPlayerService.playNext(shellContext) },
                            onPrevious = { UnifiedAudioPlayerService.playPrevious(shellContext) },
                            onClose = {
                                showUnifiedFullPlayer = false
                                UnifiedAudioPlayerService.stop(shellContext)
                            },
                        )
                        HodaBottomNavigationBar(
                            isTabSelected = ::isTabSelected,
                            onSelectTab = { tab -> navigateToTab(tab.route) },
                        )
                    }
                },
            ) { innerPadding ->
                NoorNavHost(
                    navController = navController,
                    pagerState = pagerState,
                    isTabSwipeEnabled = isTabSwipeEnabled,
                    isImsakiyahOpen = isImsakiyahOpen,
                    onImsakiyahOpenChanged = { isImsakiyahOpen = it },
                    onAdhkarReaderOpenChanged = { isAdhkarReaderOpen = it },
                    state = state,
                    viewModel = viewModel,
                    onOpenCitySetup = onOpenCitySetup,
                    onOpenPrayerSettings = { showPrayerSettingsSheet = true },
                    onNavigateToTab = ::navigateToTab,
                    openQiblaTrigger = openQiblaFromHome,
                    onRequestOpenQibla = {
                        openPrayerTimesFromHome = false
                        openQiblaFromHome = true
                        navigateToTab(NoorRoutes.PRAYER, resetPrayerToSchedule = false)
                    },
                    onConsumeOpenQibla = { openQiblaFromHome = false },
                    openPrayerTimesTrigger = openPrayerTimesFromHome,
                    onConsumeOpenPrayerTimes = { openPrayerTimesFromHome = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }

    if (showPrayerSettingsSheet) {
        PrayerSettingsSheet(
            preferences = state.preferences,
            alertConfigs = state.prayerAlertConfigs,
            onDismiss = { showPrayerSettingsSheet = false },
            onTogglePrayerAlert = viewModel::setPrayerAlertEnabled,
            onUpdateMeetingBehavior = viewModel::setMeetingModeBehavior,
            onUpdateAdjustments = viewModel::setPrayerMinuteAdjustments,
            onUpdateHijriOffset = viewModel::setHijriOffsetDays,
            onToggleElevationDip = viewModel::setApplyElevationDip,
            onOpenAdhanSoundSettings = {
                showPrayerSettingsSheet = false
                showAdhanSoundSheet = true
            },
            onScheduleTestAdhan = {
                viewModel.scheduleTestAdhanInOneMinute()
            },
            onToggleNextPrayerNotification = viewModel::setNextPrayerNotificationEnabled,
            onNotificationPermissionGranted = viewModel::onNotificationPermissionGranted,
        )
    }

    if (showAdhanSoundSheet) {
        val sheetContainer = LocalAppContainer.current
        val sheetDownloadsManager = sheetContainer.audioDownloadsManager
        val sheetDownloadsState by sheetDownloadsManager.uiState.collectAsStateWithLifecycle()
        LaunchedEffect(sheetDownloadsManager) {
            if (sheetDownloadsState.manifest == null && !sheetDownloadsState.isLoadingManifest) {
                sheetDownloadsManager.loadManifest()
            }
        }
        AdhanSoundSettingsSheet(
            adhanPreferences = state.preferences.adhanSoundPreferences,
            previewState = state.adhanPreviewState,
            recordingState = state.adhanRecordingState,
            feedbackMessage = state.adhanFeedback,
            onDismiss = { showAdhanSoundSheet = false },
            onSetGlobalSound = viewModel::setGlobalAdhanSound,
            onSetPrayerSound = viewModel::setPrayerAdhanSound,
            onTogglePreview = viewModel::toggleAdhanPreview,
            onStopPreview = viewModel::stopAdhanPreview,
            onStartVoiceRecording = viewModel::startAdhanVoiceRecording,
            onStopVoiceRecording = viewModel::stopAdhanVoiceRecording,
            onDiscardVoiceRecording = viewModel::discardAdhanVoiceRecording,
            onToggleDraftRecordingPreview = viewModel::toggleDraftRecordingPreview,
            onSaveRecordedAdhan = viewModel::saveRecordedAdhan,
            onImportCustomFile = viewModel::importCustomAdhanFile,
            onDeleteCustomRecording = viewModel::deleteCustomAdhanRecording,
            onReportMessage = viewModel::reportAdhanMessage,
            onClearFeedback = viewModel::clearAdhanFeedback,
            onScheduleTestAdhan = viewModel::scheduleTestAdhanInOneMinute,
            nextPrayerNotificationEnabled = state.preferences.nextPrayerNotificationEnabled,
            onToggleNextPrayerNotification = viewModel::setNextPrayerNotificationEnabled,
            onNotificationPermissionGranted = viewModel::onNotificationPermissionGranted,
            audioDownloadsState = sheetDownloadsState,
            onRefreshAudioManifest = {
                shellScope.launch { sheetDownloadsManager.loadManifest() }
            },
            onDownloadAdhanItems = { items ->
                sheetDownloadsManager.requestDownloadBatch(items)
            },
            onDownloadAllAdhan = {
                val adhanItems = sheetDownloadsState.manifest?.let { manifest ->
                    AudioDownloadsManager.manifestItems(manifest).filter {
                        it.category == AudioDownloadCategory.ADHAN_NORMAL ||
                            it.category == AudioDownloadCategory.ADHAN_FAJR
                    }
                }.orEmpty()
                sheetDownloadsManager.requestDownloadBatch(adhanItems)
            },
            onConfirmMobileDataDownload = sheetDownloadsManager::confirmMobileDataDownload,
            onDismissMobileDataConfirm = sheetDownloadsManager::dismissMobileDataConfirm,
        )
    }

    if (showPermanentlyDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermanentlyDeniedDialog = false },
            modifier = Modifier.testTag("startup_notif_permanently_denied_dialog"),
            title = {
                Text(stringResource(R.string.adhan_notif_permission_title))
            },
            text = {
                Text(stringResource(R.string.adhan_notif_permanently_denied_message))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermanentlyDeniedDialog = false
                        AdhanSystemStatusHelper.openAppDetailsSettings(shellContext)
                    },
                    modifier = Modifier.testTag("startup_notif_open_settings_button"),
                ) {
                    Text(stringResource(R.string.adhan_open_app_settings_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermanentlyDeniedDialog = false }) {
                    Text("لاحقًا")
                }
            },
        )
    }

    if (showCrashRecoveryDialog) {
        AlertDialog(
            onDismissRequest = { showCrashRecoveryDialog = false },
            modifier = Modifier.testTag("crash_recovery_notice_dialog"),
            title = {
                Text(stringResource(R.string.crash_recovery_notice_title))
            },
            text = {
                Text(stringResource(R.string.crash_recovery_notice_body))
            },
            confirmButton = {
                Button(onClick = { showCrashRecoveryDialog = false }) {
                    Text(stringResource(R.string.crash_recovery_notice_ok))
                }
            },
        )
    }

    if (showUnifiedFullPlayer && unifiedAudioState.hasActiveItem) {
        UnifiedFullPlayerSheet(
            state = unifiedAudioState,
            onDismiss = { showUnifiedFullPlayer = false },
            onTogglePause = { UnifiedAudioPlayerService.togglePause(shellContext) },
            onSeekTo = { positionMs -> UnifiedAudioPlayerService.seekTo(shellContext, positionMs) },
            onNext = { UnifiedAudioPlayerService.playNext(shellContext) },
            onPrevious = { UnifiedAudioPlayerService.playPrevious(shellContext) },
            onCycleRepeat = { UnifiedAudioPlayerService.cycleRepeatMode(shellContext) },
            onSelectSpeed = { speed -> UnifiedAudioPlayerService.setPlaybackSpeed(shellContext, speed) },
            onStopAndClose = {
                showUnifiedFullPlayer = false
                UnifiedAudioPlayerService.stop(shellContext)
            },
        )
    }
}

@Composable
private fun NoorNavHost(
    navController: androidx.navigation.NavHostController,
    pagerState: PagerState,
    isTabSwipeEnabled: Boolean,
    isImsakiyahOpen: Boolean,
    onImsakiyahOpenChanged: (Boolean) -> Unit,
    onAdhkarReaderOpenChanged: (Boolean) -> Unit,
    state: NoorUiState.Ready,
    viewModel: NoorViewModel,
    onOpenCitySetup: () -> Unit,
    onOpenPrayerSettings: () -> Unit,
    onNavigateToTab: (String) -> Unit,
    openQiblaTrigger: Boolean = false,
    onRequestOpenQibla: () -> Unit = {},
    onConsumeOpenQibla: () -> Unit = {},
    openPrayerTimesTrigger: Boolean = false,
    onConsumeOpenPrayerTimes: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val appContainer = LocalAppContainer.current
    val navContext = LocalContext.current
    val goodDeedsStore = appContainer.goodDeedsStore
    val goodDeedsScope = rememberCoroutineScope()
    var recitersCatalog by remember { mutableStateOf<RecitersCatalog?>(null) }
    val selectedReciterId by appContainer.recitersRepository.selectedReciterId.collectAsStateWithLifecycle()
    val recitationPlaybackState by RecitationPlaybackService.state.collectAsStateWithLifecycle()
    LaunchedEffect(appContainer) {
        recitersCatalog = runCatching { appContainer.recitersRepository.loadCatalog() }.getOrNull()
    }
    val todayCalendarDate = remember(state.todayDateIso, state.preferences.timeZoneId) {
        CalendarDate.tryParseIso(state.todayDateIso) ?: CalendarDate.todayIn(state.preferences.timeZoneId)
    }
    LaunchedEffect(todayCalendarDate) {
        runCatching {
            goodDeedsStore.ensurePlanForDate(todayCalendarDate)
        }.onFailure { err ->
            Log.e("NoorApp", "Failed to ensure monthly good deeds plan safely", err)
        }
    }
    val currentGoodDeedsPlan by goodDeedsStore.currentPlanFlow.collectAsStateWithLifecycle(initialValue = null)
    val archivedGoodDeedsMonths by goodDeedsStore.archiveMonthsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val goodDeedsHistoryCounts by goodDeedsStore.completedHistoryCountsFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val goodDeedsSnapshot = remember(currentGoodDeedsPlan, state.todayDateIso, goodDeedsHistoryCounts) {
        currentGoodDeedsPlan?.let { plan ->
            GoodDeedsPlanner.buildDaySnapshot(
                plan = GoodDeedsPlanner.rolloverUnfinishedGoals(plan, state.todayDateIso),
                todayDateIso = state.todayDateIso,
                completedHistoryCounts = goodDeedsHistoryCounts,
            )
        }
    }
    val currentMonthArchive = remember(currentGoodDeedsPlan) {
        currentGoodDeedsPlan?.let(GoodDeedsPlanner::archivePlan)
    }
    val lastQuranSurahNameAr = remember(state.mushafDocument, state.preferences.lastQuranPage) {
        val doc = state.mushafDocument ?: return@remember null
        val page = doc.pageByNumber(state.preferences.lastQuranPage) ?: return@remember null
        val firstSurahNumber = page.ayahs.firstOrNull()?.surah ?: return@remember null
        doc.surahByNumber(firstSurahNumber)?.nameAr
    }

    NavHost(
        navController = navController,
        startDestination = NoorRoutes.HOME,
        modifier = modifier,
    ) {
        composable(NoorRoutes.HOME) {
            BackHandler(enabled = pagerState.currentPage != 0) {
                goodDeedsScope.launch {
                    pagerState.animateScrollToPage(0)
                }
            }
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = isTabSwipeEnabled,
                beyondViewportPageCount = 1,
                key = { page -> NoorTab.entries[page].route },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("main_tabs_pager"),
            ) { page ->
                when (NoorTab.entries[page]) {
                    NoorTab.HOME -> {
                        HomeFoundationScreen(
                            preferences = state.preferences,
                            todayPrayerTime = state.todayPrayerTime,
                            tomorrowPrayerTime = state.tomorrowPrayerTime,
                            hasSavedTodayReflection = (goodDeedsSnapshot?.completedTodayCount ?: 0) >= GoodDeedsPlanner.DAILY_GOAL_COUNT,
                            onOpenCitySetup = onOpenCitySetup,
                            onNavigateToPrayer = { onNavigateToTab(NoorRoutes.PRAYER) },
                            onNavigateToAdhkar = { onNavigateToTab(NoorRoutes.ADHKAR) },
                            onNavigateToTasbeeh = {
                                navController.navigate(NoorRoutes.TASBEEH) {
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToSelfReflection = {
                                navController.navigate(NoorRoutes.SELF_REFLECTION) {
                                    launchSingleTop = true
                                }
                            },
                            todayDateIso = state.todayDateIso,
                            onOpenHijriSettings = {
                                navController.navigate(NoorRoutes.SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToRuqyah = {
                                navController.navigate(NoorRoutes.RUQYAH) {
                                    launchSingleTop = true
                                }
                            },
                            lastQuranPage = state.preferences.lastQuranPage,
                            lastQuranSurahNameAr = lastQuranSurahNameAr,
                            hasQuranBookmarks = state.quranBookmarks.isNotEmpty(),
                            onNavigateToQibla = onRequestOpenQibla,
                            onNavigateToQuran = { onNavigateToTab(NoorRoutes.QURAN) },
                            onNavigateToDua = { onNavigateToTab(NoorRoutes.ADHKAR) },
                            onNavigateToStories = {
                                navController.navigate(NoorRoutes.STORIES) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSettings = {
                                navController.navigate(NoorRoutes.SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToSalawat = {
                                navController.navigate(NoorRoutes.SALAWAT_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToRecitations = recitersCatalog?.let {
                                {
                                    navController.navigate(NoorRoutes.RECITATIONS) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                        )
                    }
                    NoorTab.PRAYER -> {
                        if (isImsakiyahOpen) {
                            com.example.ui.screens.ImsakiyahScreen(
                                preferences = state.preferences,
                                onBack = { onImsakiyahOpenChanged(false) },
                            )
                        } else {
                            val audioDownloadsManager = appContainer.audioDownloadsManager
                            val audioDownloadsState by audioDownloadsManager.uiState.collectAsStateWithLifecycle()
                            LaunchedEffect(audioDownloadsManager) {
                                if (audioDownloadsState.manifest == null && !audioDownloadsState.isLoadingManifest) {
                                    audioDownloadsManager.loadManifest()
                                }
                            }
                            PrayerTimesScreen(
                                preferences = state.preferences,
                                todayPrayerTime = state.todayPrayerTime,
                                tomorrowPrayerTime = state.tomorrowPrayerTime,
                                locationSyncState = state.locationSyncState,
                                onRequestGpsUpdate = viewModel::refreshPrayerTimesFromGps,
                                onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                                onOpenCitySetup = onOpenCitySetup,
                                onOpenPrayerSettings = onOpenPrayerSettings,
                                onOpenImsakiyah = { onImsakiyahOpenChanged(true) },
                                openQiblaTrigger = openQiblaTrigger,
                                onConsumeOpenQiblaTrigger = onConsumeOpenQibla,
                                openPrayerTimesTrigger = openPrayerTimesTrigger,
                                onConsumeOpenPrayerTimesTrigger = onConsumeOpenPrayerTimes,
                                prayerAlertConfigs = state.prayerAlertConfigs,
                                onTogglePrayerAlert = viewModel::setPrayerAlertEnabled,
                                adhanPreviewState = state.adhanPreviewState,
                                adhanRecordingState = state.adhanRecordingState,
                                adhanFeedback = state.adhanFeedback,
                                onSetGlobalAdhanSound = viewModel::setGlobalAdhanSound,
                                onSetPrayerAdhanSound = viewModel::setPrayerAdhanSound,
                                onToggleAdhanPreview = viewModel::toggleAdhanPreview,
                                onStopAdhanPreview = viewModel::stopAdhanPreview,
                                onStartAdhanVoiceRecording = viewModel::startAdhanVoiceRecording,
                                onStopAdhanVoiceRecording = viewModel::stopAdhanVoiceRecording,
                                onDiscardAdhanVoiceRecording = viewModel::discardAdhanVoiceRecording,
                                onToggleDraftAdhanPreview = viewModel::toggleDraftRecordingPreview,
                                onSaveRecordedAdhan = viewModel::saveRecordedAdhan,
                                onImportCustomAdhanFile = viewModel::importCustomAdhanFile,
                                onDeleteCustomAdhanRecording = viewModel::deleteCustomAdhanRecording,
                                onReportAdhanMessage = viewModel::reportAdhanMessage,
                                onClearAdhanFeedback = viewModel::clearAdhanFeedback,
                                onScheduleTestAdhan = viewModel::scheduleTestAdhanInOneMinute,
                                onToggleNextPrayerNotification = viewModel::setNextPrayerNotificationEnabled,
                                onNotificationPermissionGranted = viewModel::onNotificationPermissionGranted,
                                audioDownloadsState = audioDownloadsState,
                                onRefreshAudioManifest = {
                                    goodDeedsScope.launch { audioDownloadsManager.loadManifest() }
                                },
                                onDownloadAdhanItems = { items ->
                                    audioDownloadsManager.requestDownloadBatch(items)
                                },
                                onDownloadAllAdhan = {
                                    val adhanItems = audioDownloadsState.manifest?.let { manifest ->
                                        AudioDownloadsManager.manifestItems(manifest).filter {
                                            it.category == AudioDownloadCategory.ADHAN_NORMAL ||
                                                it.category == AudioDownloadCategory.ADHAN_FAJR
                                        }
                                    }.orEmpty()
                                    audioDownloadsManager.requestDownloadBatch(adhanItems)
                                },
                                onConfirmMobileDataDownload = audioDownloadsManager::confirmMobileDataDownload,
                                onDismissMobileDataConfirm = audioDownloadsManager::dismissMobileDataConfirm,
                                onOpenSettings = {
                                    navController.navigate(NoorRoutes.SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                    }
                    NoorTab.QURAN -> {
                        QuranScreen(
                            mushaf = state.mushafDocument,
                            lastQuranPage = state.preferences.lastQuranPage,
                            bookmarks = state.quranBookmarks,
                            fontSizeSp = state.preferences.quranFontSizeSp,
                            themeMode = state.preferences.themeMode,
                            actionFeedback = state.quranActionFeedback,
                            onClearFeedback = viewModel::clearQuranFeedback,
                            onLastPageChanged = viewModel::setLastQuranPage,
                            onFontSizeChange = viewModel::setQuranFontSizeSp,
                            onToggleNightMode = viewModel::toggleNightMode,
                            onToggleAyahBookmark = viewModel::toggleAyahBookmark,
                            onAddAyahToDailyWird = viewModel::addAyahToDailyWird,
                            onRemoveBookmark = viewModel::removeQuranBookmark,
                            onOpenAbout = {
                                navController.navigate(NoorRoutes.ABOUT) {
                                    launchSingleTop = true
                                }
                            },
                            mushafNightModeOverride = state.preferences.mushafNightMode,
                            loadError = state.mushafLoadError,
                            onRetryLoad = viewModel::retryLoadMushaf,
                            precomputedSearchIndex = state.quranSearchIndex,
                            onPlayCurrentSurah = recitersCatalog?.let { catalog ->
                                { surahNumber ->
                                    val reciter = appContainer.recitersRepository.getSelectedReciterOrFirst(catalog)
                                    if (reciter != null) {
                                        val isSamePlaying = recitationPlaybackState.activeReciterId == reciter.id &&
                                            recitationPlaybackState.activeSurahNumber == surahNumber &&
                                            (recitationPlaybackState.isPlaying || recitationPlaybackState.isPaused)
                                        if (isSamePlaying) {
                                            RecitationPlaybackService.togglePause(navContext)
                                        } else {
                                            RecitationPlaybackService.playSurah(navContext, reciter.id, surahNumber)
                                        }
                                    }
                                }
                            },
                            playingSurahNumber = if (
                                recitationPlaybackState.isPlaying &&
                                recitationPlaybackState.activeReciterId == (
                                    recitersCatalog?.let {
                                        appContainer.recitersRepository.getSelectedReciterOrFirst(it)?.id
                                    } ?: selectedReciterId
                                )
                            ) {
                                recitationPlaybackState.activeSurahNumber
                            } else {
                                null
                            },
                            tafsirRepository = appContainer.tafsirRepository,
                        )
                    }
                    NoorTab.ADHKAR -> {
                        AdhkarAndWirdScreen(
                            hisnDocument = state.hisnDocument,
                            hisnLoadError = state.hisnLoadError,
                            todayAthkarProgress = state.todayAthkarProgress,
                            hisnFavoriteIds = state.hisnFavoriteIds,
                            morningEveningWirdSummary = state.dailyMorningEveningWird,
                            todayDateIso = state.todayDateIso,
                            dailyWirdItems = state.wirdItems,
                            todayWirdLogs = state.todayWirdLogs,
                            wirdStreakCount = state.wirdStreakCount,
                            todayWirdCompletionPercent = state.todayWirdCompletionPercent,
                            tasbeehItems = state.tasbeehItems,
                            todayTasbeehTotal = state.tasbeehTodayTotal,
                            tasbeehRecentLogs = state.tasbeehRecentLogs,
                            hapticEnabled = state.preferences.hapticEnabled,
                            onToggleHaptic = viewModel::setHapticEnabled,
                            onSaveHisnDhikrProgress = viewModel::saveHisnDhikrProgress,
                            onToggleHisnFavorite = viewModel::toggleHisnDhikrFavorite,
                            onResetHisnCategory = viewModel::resetHisnCategory,
                            onRetryLoadHisn = viewModel::retryLoadHisnAlMuslim,
                            onUpdateWirdProgress = viewModel::updateWirdProgress,
                            onAddDailyWird = viewModel::addDailyWird,
                            onDeleteDailyWird = viewModel::deleteDailyWird,
                            onIncrementTasbeeh = viewModel::incrementTasbeehWithResult,
                            onResetTasbeeh = viewModel::resetTasbeeh,
                            onUpdateTasbeehTarget = viewModel::updateTasbeehTarget,
                            onAddCustomTasbeeh = viewModel::addCustomTasbeeh,
                            onDeleteCustomTasbeeh = viewModel::deleteCustomTasbeeh,
                            lastAddedTasbeehId = state.lastAddedTasbeehId,
                            onClearLastAddedTasbeehId = viewModel::clearLastAddedTasbeehId,
                            onOpenSmartTasbeeh = {
                                navController.navigate(NoorRoutes.SMART_TASBEEH) {
                                    launchSingleTop = true
                                }
                            },
                            onReaderOpenChanged = onAdhkarReaderOpenChanged,
                        )
                    }
                    NoorTab.MORE -> {
                        MoreShellScreen(
                            wirdCount = state.wirdItems.size,
                            adhkarCount = state.hisnDocument?.totalDhikrCount ?: 0,
                            appFontSize = state.preferences.appFontSize,
                            onAppFontSizeChange = viewModel::setAppFontSize,
                            onOpenSettings = {
                                navController.navigate(NoorRoutes.SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenAdhkar = { onNavigateToTab(NoorRoutes.ADHKAR) },
                            onOpenRuqyah = {
                                navController.navigate(NoorRoutes.RUQYAH) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSelfReflection = {
                                navController.navigate(NoorRoutes.SELF_REFLECTION) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenTasbeeh = {
                                navController.navigate(NoorRoutes.TASBEEH) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSmartTasbeeh = {
                                navController.navigate(NoorRoutes.SMART_TASBEEH) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenZakatCalculator = {
                                navController.navigate(NoorRoutes.ZAKAT_CALCULATOR) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenRecitations = recitersCatalog?.let {
                                {
                                    navController.navigate(NoorRoutes.RECITATIONS) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onOpenAudioDownloads = {
                                navController.navigate(NoorRoutes.AUDIO_DOWNLOADS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenAdhanReliability = {
                                navController.navigate(NoorRoutes.ADHAN_RELIABILITY) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                }
            }
        }
        composable(NoorRoutes.TASBEEH) {
            val container = LocalAppContainer.current
            val tasbeehContext = LocalContext.current
            val scope = rememberCoroutineScope()
            val floatingState by container.smartTasbeehStore.floatingStateFlow
                .collectAsStateWithLifecycle(initialValue = FloatingTasbeehPersistedState())
            TasbeehScreen(
                items = state.tasbeehItems,
                todayTotalCount = state.tasbeehTodayTotal,
                recentLogs = state.tasbeehRecentLogs,
                hapticEnabled = state.preferences.hapticEnabled,
                onToggleHaptic = viewModel::setHapticEnabled,
                onIncrement = viewModel::incrementTasbeeh,
                onReset = viewModel::resetTasbeeh,
                onUpdateTarget = viewModel::updateTasbeehTarget,
                onAddCustomPhrase = viewModel::addCustomTasbeeh,
                onDeleteCustomPhrase = viewModel::deleteCustomTasbeeh,
                lastAddedItemId = state.lastAddedTasbeehId,
                onClearLastAddedItem = viewModel::clearLastAddedTasbeehId,
                onIncrementWithResult = viewModel::incrementTasbeehWithResult,
                onOpenSmartTasbeeh = {
                    navController.navigate(NoorRoutes.SMART_TASBEEH) {
                        launchSingleTop = true
                    }
                },
                floatingTasbeehEnabled = floatingState.enabled || FloatingTasbeehService.isServiceRunning(),
                onToggleFloatingTasbeeh = { enable ->
                    scope.launch(Dispatchers.IO) {
                        container.smartTasbeehStore.saveFloatingState(enabled = enable)
                    }
                    if (enable) {
                        FloatingTasbeehService.start(tasbeehContext)
                    } else {
                        FloatingTasbeehService.stop(tasbeehContext)
                    }
                },
            )
        }
        composable(NoorRoutes.SMART_TASBEEH) {
            val container = LocalAppContainer.current
            SmartTasbeehRoute(
                controller = container.smartTasbeehController,
                onBack = { navController.popBackStack() },
            )
        }
        composable(NoorRoutes.SETTINGS) {
            SettingsScreen(
                preferences = state.preferences,
                todayDateIso = state.todayDateIso,
                locationSyncState = state.locationSyncState,
                adhanPreviewState = state.adhanPreviewState,
                adhanRecordingState = state.adhanRecordingState,
                adhanFeedback = state.adhanFeedback,
                onBack = { navController.popBackStack() },
                onThemeModeChange = viewModel::setThemeMode,
                onToggleMeetingMode = viewModel::setMeetingModeEnabled,
                onOpenCitySetup = onOpenCitySetup,
                onOpenPrayerSettings = onOpenPrayerSettings,
                onRequestGpsUpdate = viewModel::refreshPrayerTimesFromGps,
                onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                onSetGlobalAdhanSound = viewModel::setGlobalAdhanSound,
                onSetPrayerAdhanSound = viewModel::setPrayerAdhanSound,
                onToggleAdhanPreview = viewModel::toggleAdhanPreview,
                onStopAdhanPreview = viewModel::stopAdhanPreview,
                onStartAdhanVoiceRecording = viewModel::startAdhanVoiceRecording,
                onStopAdhanVoiceRecording = viewModel::stopAdhanVoiceRecording,
                onDiscardAdhanVoiceRecording = viewModel::discardAdhanVoiceRecording,
                onToggleDraftAdhanPreview = viewModel::toggleDraftRecordingPreview,
                onSaveRecordedAdhan = viewModel::saveRecordedAdhan,
                onImportCustomAdhanFile = viewModel::importCustomAdhanFile,
                onDeleteCustomAdhanRecording = viewModel::deleteCustomAdhanRecording,
                onReportAdhanMessage = viewModel::reportAdhanMessage,
                onClearAdhanFeedback = viewModel::clearAdhanFeedback,
                onScheduleTestAdhan = viewModel::scheduleTestAdhanInOneMinute,
                onToggleNextPrayerNotification = viewModel::setNextPrayerNotificationEnabled,
                onNotificationPermissionGranted = viewModel::onNotificationPermissionGranted,
                onUpdateHijriOffset = viewModel::setHijriOffsetDays,
                onToggleFastingReminder = viewModel::setFastingReminderEnabled,
                onUpdateFastingReminderTime = viewModel::setFastingReminderTime,
                onOpenSalawatSettings = {
                    navController.navigate(NoorRoutes.SALAWAT_SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onOpenAppHealth = {
                    navController.navigate(NoorRoutes.APP_HEALTH) {
                        launchSingleTop = true
                    }
                },
                onOpenAbout = {
                    navController.navigate(NoorRoutes.ABOUT) {
                        launchSingleTop = true
                    }
                },
                onToggleGoodDeedsReminder = viewModel::setGoodDeedsReminderEnabled,
                onToggleSunriseAlert = viewModel::setSunriseAlertEnabled,
                onUpdateIqamahMinutes = viewModel::setIqamahMinutesForPrayer,
                todayPrayerTime = state.todayPrayerTime,
                onOpenAppearance = {
                    navController.navigate(NoorRoutes.APPEARANCE) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(NoorRoutes.APPEARANCE) {
            AppearanceScreen(
                selectedMode = state.preferences.themeMode,
                onSelectTheme = viewModel::setThemeMode,
                onBack = { navController.popBackStack() },
            )
        }
        composable(NoorRoutes.SELF_REFLECTION) {
            GoodDeedsScreen(
                snapshot = goodDeedsSnapshot,
                onBack = { navController.popBackStack() },
                onOpenArchive = {
                    navController.navigate(NoorRoutes.GOOD_DEEDS_ARCHIVE) {
                        launchSingleTop = true
                    }
                },
                onCompleteGoal = { goalId, noteText ->
                    goodDeedsScope.launch {
                        goodDeedsStore.completeGoal(
                            goalId = goalId,
                            todayDate = todayCalendarDate,
                            noteText = noteText,
                        )
                    }
                },
                onUndoGoal = { goalId ->
                    goodDeedsScope.launch {
                        goodDeedsStore.undoCompleteGoal(goalId)
                    }
                },
                onSaveNote = { goalId, noteText ->
                    goodDeedsScope.launch {
                        goodDeedsStore.saveGoalNote(goalId, noteText)
                    }
                },
            )
        }
        composable(NoorRoutes.GOOD_DEEDS_ARCHIVE) {
            GoodDeedsArchiveScreen(
                currentMonthArchive = currentMonthArchive,
                previousMonths = archivedGoodDeedsMonths,
                onBack = { navController.popBackStack() },
            )
        }
        composable(NoorRoutes.ABOUT) {
            AboutScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(NoorRoutes.ZAKAT_CALCULATOR) {
            ZakatCalculatorScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(NoorRoutes.APP_HEALTH) {
            AppHealthScreen(
                onBack = { navController.popBackStack() },
                onOpenErrorLogs = {
                    navController.navigate(NoorRoutes.APP_ERROR_LOGS) {
                        launchSingleTop = true
                    }
                },
                onNotificationPermissionGranted = viewModel::onNotificationPermissionGranted,
            )
        }
        composable(NoorRoutes.APP_ERROR_LOGS) {
            AppErrorLogsScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(NoorRoutes.SALAWAT_SETTINGS) {
            SalawatSettingsScreen(
                preferences = state.preferences,
                todayPrayerTime = state.todayPrayerTime,
                tomorrowPrayerTime = state.tomorrowPrayerTime,
                previewState = state.salawatPreviewState,
                feedbackMessage = state.salawatFeedback,
                onBack = { navController.popBackStack() },
                onToggleEnabled = viewModel::setSalawatEnabled,
                onSelectSound = viewModel::setSalawatSoundId,
                onTogglePreview = viewModel::toggleSalawatPreview,
                onStopPreview = viewModel::stopSalawatPreview,
                onSelectIntervalSeconds = viewModel::setSalawatIntervalSeconds,
                onUpdateStartMinute = viewModel::setSalawatStartMinuteOfDay,
                onUpdateEndMinute = viewModel::setSalawatEndMinuteOfDay,
                onToggleEndAtFajr = viewModel::setSalawatEndAtFajr,
                onClearFeedback = viewModel::clearSalawatFeedback,
            )
        }
        composable(NoorRoutes.RUQYAH) {
            val container = LocalAppContainer.current
            val scope = rememberCoroutineScope()
            var readItems by remember { mutableStateOf<List<RuqyahReadItem>>(emptyList()) }
            var isReadLoading by remember { mutableStateOf(true) }
            var audioCatalog by remember { mutableStateOf(RuqyahCatalogState(isLoading = true)) }
            val fontSizeSp by container.smartTasbeehStore.ruqyahFontSizeSpFlow
                .collectAsStateWithLifecycle(initialValue = 22)
            val downloadsManager = container.audioDownloadsManager
            val audioCatalogVersion by downloadsManager.catalogVersion
                .collectAsStateWithLifecycle()
            val audioDownloadsState by downloadsManager.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(container) {
                isReadLoading = true
                readItems = container.ruqyahRepository.loadReadRuqyahItems()
                isReadLoading = false
            }

            LaunchedEffect(container, audioCatalogVersion) {
                audioCatalog = container.ruqyahRepository.loadAudioCatalog()
            }

            LaunchedEffect(downloadsManager) {
                if (audioDownloadsState.manifest == null && !audioDownloadsState.isLoadingManifest) {
                    downloadsManager.loadManifest()
                }
            }

            RuqyahScreen(
                readItems = readItems,
                isReadLoading = isReadLoading,
                audioCatalog = audioCatalog,
                fontSizeSp = fontSizeSp,
                onChangeFontSizeSp = { newSize ->
                    scope.launch(Dispatchers.IO) {
                        container.smartTasbeehStore.saveRuqyahFontSizeSp(newSize)
                    }
                },
                onBack = { navController.popBackStack() },
                audioDownloadsState = audioDownloadsState,
                onRefreshAudioManifest = {
                    scope.launch { downloadsManager.loadManifest() }
                },
                onDownloadRuqyahItem = { item ->
                    downloadsManager.requestDownload(item)
                },
                onDownloadAllRuqyah = {
                    val ruqyahItems = audioDownloadsState.manifest?.let { manifest ->
                        AudioDownloadsManager.manifestItems(manifest).filter {
                            it.category == AudioDownloadCategory.RUQYAH
                        }
                    }.orEmpty()
                    downloadsManager.requestDownloadBatch(ruqyahItems)
                },
                onConfirmMobileDataDownload = downloadsManager::confirmMobileDataDownload,
                onDismissMobileDataConfirm = downloadsManager::dismissMobileDataConfirm,
            )
        }
        composable(NoorRoutes.STORIES) {
            val container = LocalAppContainer.current
            var storiesCatalog by remember { mutableStateOf<StoriesCatalog?>(null) }
            var isStoriesLoading by remember { mutableStateOf(true) }
            var retryTrigger by remember { mutableStateOf(0) }

            LaunchedEffect(container, retryTrigger) {
                isStoriesLoading = true
                storiesCatalog = container.storiesRepository.loadCatalog()
                isStoriesLoading = false
            }

            StoriesScreen(
                catalog = storiesCatalog,
                isLoading = isStoriesLoading,
                onBack = { navController.popBackStack() },
                onRetry = { retryTrigger++ },
            )
        }
        composable(NoorRoutes.RECITATIONS) {
            RecitationsScreen(
                catalog = recitersCatalog,
                onBack = { navController.popBackStack() },
            )
        }
        composable(NoorRoutes.AUDIO_DOWNLOADS) {
            val container = LocalAppContainer.current
            val manager = container.audioDownloadsManager
            val scope = rememberCoroutineScope()
            val downloadsState by manager.uiState.collectAsStateWithLifecycle()
            var feedbackMessage by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(manager) {
                manager.loadManifest()
            }
            LaunchedEffect(manager) {
                manager.feedbackMessages.collect { msg ->
                    feedbackMessage = msg
                }
            }

            AudioDownloadsScreen(
                uiState = downloadsState,
                feedbackMessage = feedbackMessage,
                onBack = { navController.popBackStack() },
                onRefreshManifest = {
                    scope.launch { manager.loadManifest() }
                },
                onToggleWifiOnly = manager::setWifiOnlyEnabled,
                onRequestDownload = { item -> manager.requestDownload(item) },
                onConfirmMobileDataDownload = manager::confirmMobileDataDownload,
                onDismissMobileDataConfirm = manager::dismissMobileDataConfirm,
                onDeleteItem = { item ->
                    scope.launch {
                        manager.deleteItem(item)
                    }
                },
                onClearFeedback = { feedbackMessage = null },
            )
        }
        composable(NoorRoutes.ADHAN_RELIABILITY) {
            AdhanReliabilityScreen(
                onBack = { navController.popBackStack() },
                onScheduleTestAdhan = viewModel::scheduleTestAdhanInOneMinute,
                onNotificationPermissionGranted = viewModel::onNotificationPermissionGranted,
            )
        }
    }
}
