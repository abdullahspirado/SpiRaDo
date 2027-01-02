package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.LocationMode
import com.example.data.audio.AudioDownloadsUiState
import com.example.domain.audio.DownloadableAudioItem
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.IqamahCountdownResolver
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanSystemStatusHelper
import com.example.notifications.PrayerAlertScheduler
import com.example.ui.LocationSyncState
import com.example.ui.components.AdhanSoundSectionCard
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.components.LocationFeedbackBanner
import com.example.ui.components.LocationPermissionRationaleDialog
import com.example.ui.components.QiblaCompassSection
import com.example.ui.components.hasAnyLocationPermission
import com.example.ui.components.prayerIconAssetName
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.hoda.HODA_MAX_CONSTRAINED_FONT_SCALE
import com.example.ui.theme.hoda.HodaCappedFontScale
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.hoda.SafeDrawableImage
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun PrayerTimesScreen(
    preferences: UserPreferences,
    todayPrayerTime: PrayerTime?,
    tomorrowPrayerTime: PrayerTime?,
    locationSyncState: LocationSyncState,
    onRequestGpsUpdate: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onOpenCitySetup: () -> Unit,
    onOpenPrayerSettings: () -> Unit = {},
    onOpenImsakiyah: () -> Unit = {},
    openQiblaTrigger: Boolean = false,
    onConsumeOpenQiblaTrigger: () -> Unit = {},
    openPrayerTimesTrigger: Boolean = false,
    onConsumeOpenPrayerTimesTrigger: () -> Unit = {},
    prayerAlertConfigs: List<PrayerAlertConfigEntity> = emptyList(),
    onTogglePrayerAlert: (String, Boolean) -> Unit = { _, _ -> },
    adhanPreviewState: AdhanPreviewState = AdhanPreviewState.Idle,
    adhanRecordingState: AdhanVoiceRecordingState = AdhanVoiceRecordingState.Idle,
    adhanFeedback: String? = null,
    onSetGlobalAdhanSound: (String) -> Unit = {},
    onSetPrayerAdhanSound: (PrayerType, String?) -> Unit = { _, _ -> },
    onToggleAdhanPreview: (String, Boolean) -> Unit = { _, _ -> },
    onStopAdhanPreview: () -> Unit = {},
    onStartAdhanVoiceRecording: () -> Unit = {},
    onStopAdhanVoiceRecording: () -> Unit = {},
    onDiscardAdhanVoiceRecording: () -> Unit = {},
    onToggleDraftAdhanPreview: () -> Unit = {},
    onSaveRecordedAdhan: (String, PrayerType?) -> Unit = { _, _ -> },
    onImportCustomAdhanFile: (Uri, String, PrayerType?) -> Unit = { _, _, _ -> },
    onDeleteCustomAdhanRecording: (String) -> Unit = {},
    onReportAdhanMessage: (String) -> Unit = {},
    onClearAdhanFeedback: () -> Unit = {},
    onScheduleTestAdhan: () -> Unit = {},
    onToggleNextPrayerNotification: (Boolean) -> Unit = {},
    onNotificationPermissionGranted: () -> Unit = {},
    audioDownloadsState: AudioDownloadsUiState? = null,
    onRefreshAudioManifest: () -> Unit = {},
    onDownloadAdhanItems: (List<DownloadableAudioItem>) -> Unit = {},
    onDownloadAllAdhan: () -> Unit = {},
    onConfirmMobileDataDownload: () -> Unit = {},
    onDismissMobileDataConfirm: () -> Unit = {},
    onOpenSettings: () -> Unit = onOpenPrayerSettings,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var selectedMode by rememberSaveable { mutableIntStateOf(0) }
    var showLocationRationale by rememberSaveable { mutableStateOf(false) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var readinessStatus by remember {
        mutableStateOf(AdhanSystemStatusHelper.snapshot(context))
    }

    LaunchedEffect(openQiblaTrigger, openPrayerTimesTrigger) {
        if (openQiblaTrigger) {
            selectedMode = 1
            onConsumeOpenQiblaTrigger()
        } else if (openPrayerTimesTrigger) {
            selectedMode = 0
            onConsumeOpenPrayerTimesTrigger()
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                readinessStatus = AdhanSystemStatusHelper.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var pendingEnablePrayerKey by rememberSaveable { mutableStateOf<String?>(null) }

    val prayerNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        readinessStatus = AdhanSystemStatusHelper.snapshot(context)
        val pendingKey = pendingEnablePrayerKey
        pendingEnablePrayerKey = null
        if (granted) {
            onNotificationPermissionGranted()
            if (pendingKey != null) {
                onTogglePrayerAlert(pendingKey, true)
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowEpochMs = System.currentTimeMillis()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onRequestGpsUpdate()
        } else {
            onLocationPermissionDenied()
        }
    }

    if (showLocationRationale) {
        LocationPermissionRationaleDialog(
            onConfirmRequest = {
                showLocationRationale = false
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onDismissToManual = {
                showLocationRationale = false
            },
        )
    }

    val nextPrayer = remember(todayPrayerTime, tomorrowPrayerTime, nowEpochMs) {
        PrayerTimeCalculator.resolveNextPrayer(
            today = todayPrayerTime,
            tomorrow = tomorrowPrayerTime,
            nowEpochMs = nowEpochMs,
            includeSunrise = false,
        )
    }

    val activeIqamah = remember(todayPrayerTime, preferences.iqamahDurations, nowEpochMs) {
        IqamahCountdownResolver.resolveActive(
            today = todayPrayerTime,
            durations = preferences.iqamahDurations,
            nowEpochMs = nowEpochMs,
        )
    }

    val scheduleRows = remember(todayPrayerTime) {
        if (todayPrayerTime == null) {
            emptyList()
        } else {
            listOf(
                PrayerScheduleRow(PrayerType.FAJR, todayPrayerTime.fajrEpochMs, prayerIconAssetName(PrayerType.FAJR)),
                PrayerScheduleRow(PrayerType.SUNRISE, todayPrayerTime.sunriseEpochMs, prayerIconAssetName(PrayerType.SUNRISE)),
                PrayerScheduleRow(PrayerType.DHUHR, todayPrayerTime.dhuhrEpochMs, prayerIconAssetName(PrayerType.DHUHR)),
                PrayerScheduleRow(PrayerType.ASR, todayPrayerTime.asrEpochMs, prayerIconAssetName(PrayerType.ASR)),
                PrayerScheduleRow(PrayerType.MAGHRIB, todayPrayerTime.maghribEpochMs, prayerIconAssetName(PrayerType.MAGHRIB)),
                PrayerScheduleRow(PrayerType.ISHA, todayPrayerTime.ishaEpochMs, prayerIconAssetName(PrayerType.ISHA)),
            )
        }
    }

    // Font scale above 130% is capped strictly inside Prayer Times so schedule rows stay aligned.
    HodaCappedFontScale(maxFontScale = HODA_MAX_CONSTRAINED_FONT_SCALE) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("prayer_times_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_qibla_segmented_row"),
                    ) {
                        SegmentedButton(
                            selected = selectedMode == 0,
                            onClick = { selectedMode = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("prayer_tab_schedule"),
                            icon = {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.IQAMA_HOURGLASS,
                                    contentDescription = null,
                                    size = 20.dp,
                                )
                            },
                        ) {
                            Text(
                                text = "مواقيت الصلاة",
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                        SegmentedButton(
                            selected = selectedMode == 1,
                            onClick = { selectedMode = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("prayer_tab_qibla"),
                            icon = {
                                SafeDrawableImage(
                                    resId = R.drawable.qibla_compass_3d,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    maxDimensionPx = 128,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                        ) {
                            Text(
                                text = "بوصلة القبلة",
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                    HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f))
                }
            }

            if (selectedMode == 1) {
                item {
                    QiblaCompassSection(
                        latitude = preferences.latitude,
                        longitude = preferences.longitude,
                        altitudeMeters = preferences.altitudeMeters,
                        cityNameAr = "${preferences.cityNameAr}، ${preferences.countryNameAr}",
                    )
                }
            } else {
                item {
                    NextPrayerHeroCard(
                        preferences = preferences,
                        todayPrayerTime = todayPrayerTime,
                        nextPrayer = nextPrayer,
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (hasAnyLocationPermission(context)) {
                                    onRequestGpsUpdate()
                                } else {
                                    showLocationRationale = true
                                }
                            },
                            enabled = locationSyncState !is LocationSyncState.Locating,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("prayer_use_gps_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NoorNavySurface,
                                contentColor = NoorGoldLight,
                            ),
                        ) {
                            if (locationSyncState is LocationSyncState.Locating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NoorGold,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.MyLocation,
                                    contentDescription = stringResource(R.string.cd_use_gps),
                                    tint = NoorGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.prayer_use_gps_button),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenCitySetup,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("prayer_change_city_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.7f)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = NoorGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.prayer_change_city_button),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val targetIndex = listState.layoutInfo.totalItemsCount - 3
                                val soundIndex = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == "adhan_sound_section" }?.index
                                val fallbackIndex = if (scheduleRows.isEmpty()) 5 else 5 + scheduleRows.size + 1
                                runCatching {
                                    listState.animateScrollToItem(
                                        (soundIndex ?: fallbackIndex).coerceIn(0, targetIndex.coerceAtLeast(0)),
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("prayer_top_adhan_sound_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HodaTheme.colors.PrimaryEmerald,
                            contentColor = HodaTheme.colors.OnEmerald,
                        ),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.ADHAN_BELL,
                            contentDescription = null,
                            size = 24.dp,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.adhan_sound_button_top),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onOpenPrayerSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("prayer_open_settings_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.SETTINGS_GEAR,
                            contentDescription = null,
                            size = 22.dp,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "التنبيهات، التعديل اليدوي للدقائق، والتاريخ الهجري",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                if (!readinessStatus.hasNotificationPermission ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !readinessStatus.canScheduleExactAlarms)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prayer_adhan_permission_banner"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = when {
                                        !readinessStatus.hasNotificationPermission &&
                                            readinessStatus.isNotificationPermanentlyDenied ->
                                            stringResource(R.string.adhan_notif_permanently_denied_message)
                                        !readinessStatus.hasNotificationPermission ->
                                            stringResource(R.string.adhan_notif_permission_warning)
                                        else ->
                                            stringResource(R.string.adhan_exact_alarm_warning)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!readinessStatus.hasNotificationPermission) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !readinessStatus.isNotificationPermanentlyDenied
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    AdhanSystemStatusHelper.markNotificationPermissionRequested(context)
                                                    prayerNotifPermissionLauncher.launch(
                                                        Manifest.permission.POST_NOTIFICATIONS,
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("prayer_banner_grant_notif_button"),
                                            ) {
                                                Text(stringResource(R.string.adhan_notif_grant_button))
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            AdhanSystemStatusHelper.buildAppNotificationSettingsIntent(context),
                                                        )
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("prayer_banner_open_notif_settings_button"),
                                            ) {
                                                Text(stringResource(R.string.adhan_notif_settings_button))
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = {
                                                    AdhanSystemStatusHelper.openAppDetailsSettings(context)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("prayer_banner_open_app_settings_button"),
                                            ) {
                                                Text(stringResource(R.string.adhan_open_app_settings_button))
                                            }
                                        }
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !readinessStatus.canScheduleExactAlarms) {
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        PrayerAlertScheduler.buildExactAlarmSettingsIntent(context),
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("prayer_banner_exact_alarm_button"),
                                        ) {
                                            Text(stringResource(R.string.adhan_exact_alarm_button))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (locationSyncState !is LocationSyncState.Idle) {
                    item {
                        LocationFeedbackBanner(
                            locationSyncState = locationSyncState,
                            testTagName = "prayer_location_feedback",
                        )
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.prayer_schedule_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

            if (scheduleRows.isEmpty()) {
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        elevation = HodaTheme.spacing.cardElevation,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = NoorGold)
                        }
                    }
                }
            } else {
                items(scheduleRows, key = { it.type.key }) { row ->
                    val isNext = nextPrayer != null &&
                        !nextPrayer.isTomorrow &&
                        nextPrayer.prayerType == row.type
                    val formattedTime = PrayerTimeCalculator.formatTimeArabic12h(
                        epochMs = row.epochMs,
                        timeZoneId = todayPrayerTime?.timeZoneId ?: preferences.timeZoneId,
                    )

                    HodaIslamicCardFrame(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_row_${row.type.key.lowercase(Locale.US)}"),
                        containerColor = if (isNext) {
                            NoorNavySurface
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        cornerRadius = 16.dp,
                        isOnDarkSurface = isNext || HodaTheme.isDark,
                        elevation = if (isNext) HodaTheme.spacing.heroElevation else HodaTheme.spacing.cardElevation,
                        diamondSize = 5.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isNext) {
                                                    NoorGold.copy(alpha = 0.2f)
                                                } else {
                                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        HodaAssetIcon(
                                            assetName = row.iconAsset,
                                            contentDescription = null,
                                            size = 34.dp,
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = row.type.displayNameAr,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isNext) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (isNext) {
                                            Text(
                                                text = stringResource(R.string.prayer_next_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NoorGoldLight,
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = formattedTime,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNext) NoorGoldLight else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("prayer_time_value_${row.type.key.lowercase(Locale.US)}"),
                                )
                            }

                            if (row.type != PrayerType.SUNRISE) {
                                val rowKey = row.type.key.lowercase(Locale.US)
                                val isIqamahActiveHere = activeIqamah?.prayerType == row.type
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                AdhanPlaybackService.startAdhan(
                                                    context = context,
                                                    prayerKey = row.type.key,
                                                    prayerNameAr = row.type.displayNameAr,
                                                    cityNameAr = preferences.cityNameAr,
                                                    volumeScale = 1.0f,
                                                    isTestAdhan = false,
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isNext) NoorGoldLight.copy(alpha = 0.7f) else HodaTheme.colors.MutedGold.copy(alpha = 0.7f),
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("prayer_play_adhan_$rowKey"),
                                    ) {
                                        HodaAssetIcon(
                                            assetName = Hoda3DIcons.PLAY,
                                            contentDescription = stringResource(R.string.prayer_play_adhan_cd, row.type.displayNameAr),
                                            size = 20.dp,
                                        )
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text(
                                            text = "الأذان",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isNext) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                        )
                                    }

                                    if (isIqamahActiveHere) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isNext) {
                                                NoorGold.copy(alpha = 0.24f)
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                            border = BorderStroke(1.dp, HodaTheme.colors.MutedGold.copy(alpha = 0.7f)),
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .testTag("prayer_iqamah_countdown_$rowKey"),
                                        ) {
                                            Text(
                                                text = IqamahCountdownResolver.formatLabelArabicIndic(activeIqamah.remainingMs),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isNext) NoorGoldLight else MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                maxLines = 2,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

                item {
                    AdhanPerPrayerTogglesCard(
                        alertConfigs = prayerAlertConfigs,
                        onTogglePrayerAlert = { prayerKey, shouldEnable ->
                            if (shouldEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    pendingEnablePrayerKey = prayerKey
                                    prayerNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@AdhanPerPrayerTogglesCard
                                }
                            }
                            onTogglePrayerAlert(prayerKey, shouldEnable)
                        },
                    )
                }

                item(key = "adhan_sound_section") {
                    AdhanSoundSectionCard(
                        adhanPreferences = preferences.adhanSoundPreferences,
                        previewState = adhanPreviewState,
                        recordingState = adhanRecordingState,
                        feedbackMessage = adhanFeedback,
                        onSetGlobalSound = onSetGlobalAdhanSound,
                        onSetPrayerSound = onSetPrayerAdhanSound,
                        onTogglePreview = onToggleAdhanPreview,
                        onStopPreview = onStopAdhanPreview,
                        onStartVoiceRecording = onStartAdhanVoiceRecording,
                        onStopVoiceRecording = onStopAdhanVoiceRecording,
                        onDiscardVoiceRecording = onDiscardAdhanVoiceRecording,
                        onToggleDraftRecordingPreview = onToggleDraftAdhanPreview,
                        onSaveRecordedAdhan = onSaveRecordedAdhan,
                        onImportCustomFile = onImportCustomAdhanFile,
                        onDeleteCustomRecording = onDeleteCustomAdhanRecording,
                        onReportMessage = onReportAdhanMessage,
                        onClearFeedback = onClearAdhanFeedback,
                        onScheduleTestAdhan = onScheduleTestAdhan,
                        showReadinessSection = false,
                        nextPrayerNotificationEnabled = preferences.nextPrayerNotificationEnabled,
                        onToggleNextPrayerNotification = onToggleNextPrayerNotification,
                        onNotificationPermissionGranted = onNotificationPermissionGranted,
                        audioDownloadsState = audioDownloadsState,
                        onRefreshAudioManifest = onRefreshAudioManifest,
                        onDownloadAdhanItems = onDownloadAdhanItems,
                        onDownloadAllAdhan = onDownloadAllAdhan,
                        onConfirmMobileDataDownload = onConfirmMobileDataDownload,
                        onDismissMobileDataConfirm = onDismissMobileDataConfirm,
                    )
                }

                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_open_imsakiyah_card"),
                        containerColor = MaterialTheme.colorScheme.surface,
                        elevation = HodaTheme.spacing.cardElevation,
                        onClick = onOpenImsakiyah,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.IMSAKIYA_TABLE,
                                    contentDescription = null,
                                    size = 34.dp,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.imsakiyah_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.imsakiyah_card_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.BACK_ARROW,
                                contentDescription = null,
                                size = 20.dp,
                                modifier = Modifier.graphicsLayer { scaleX = -1f },
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                            .testTag("prayer_calc_method_link"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.prayer_calc_method_row,
                                preferences.calculationMethod.displayNameAr,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.BACK_ARROW,
                            contentDescription = null,
                            size = 18.dp,
                            modifier = Modifier.graphicsLayer { scaleX = -1f },
                        )
                    }
                }
            }
        }
    }
    }
}

private data class PrayerScheduleRow(
    val type: PrayerType,
    val epochMs: Long,
    val iconAsset: String,
)

@Composable
private fun NextPrayerHeroCard(
    preferences: UserPreferences,
    todayPrayerTime: PrayerTime?,
    nextPrayer: com.example.domain.prayer.NextPrayerInfo?,
) {
    val hijriLabel = remember(todayPrayerTime, preferences.hijriOffsetDays, preferences.timeZoneId) {
        val date = todayPrayerTime?.dateIso?.let { com.example.domain.prayer.CalendarDate.tryParseIso(it) }
            ?: com.example.domain.prayer.CalendarDate.todayIn(preferences.timeZoneId)
        com.example.domain.hijri.UmmAlQuraCalendar.formatFullHijriArabic(
            date = date,
            offsetDays = preferences.hijriOffsetDays,
            includeDayOfWeek = false,
        )
    }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prayer_next_hero_card"),
        backgroundBrush = Brush.linearGradient(
            colors = listOf(NoorNavyDeep, NoorNavySurface),
        ),
        isOnDarkSurface = true,
        elevation = HodaTheme.spacing.heroElevation,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${preferences.cityNameAr}، ${preferences.countryNameAr}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        if (hijriLabel.isNotEmpty() && todayPrayerTime != null) {
                            Text(
                                text = "$hijriLabel • ${todayPrayerTime.dateIso}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NoorGoldLight.copy(alpha = 0.85f),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NoorGold.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = stringResource(
                                if (preferences.locationMode == LocationMode.AUTO_GPS) {
                                    R.string.prayer_location_gps_badge
                                } else {
                                    R.string.prayer_location_city_badge
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = NoorGoldLight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                if (nextPrayer != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.prayer_next_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                            Text(
                                text = nextPrayer.prayerType.displayNameAr + if (nextPrayer.isTomorrow) " (غدًا)" else "",
                                style = MaterialTheme.typography.headlineMedium,
                                color = NoorGoldLight,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("prayer_next_name"),
                            )
                            Text(
                                text = PrayerTimeCalculator.formatTimeArabic12h(
                                    epochMs = nextPrayer.epochMs,
                                    timeZoneId = todayPrayerTime?.timeZoneId ?: preferences.timeZoneId,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.prayer_remaining_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                            Text(
                                text = PrayerTimeCalculator.formatCountdown(nextPrayer.remainingMs),
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("prayer_next_countdown"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdhanPerPrayerTogglesCard(
    alertConfigs: List<PrayerAlertConfigEntity>,
    onTogglePrayerAlert: (String, Boolean) -> Unit,
) {
    val configByKey = remember(alertConfigs) { alertConfigs.associateBy { it.prayerKey } }
    val obligatoryPrayers = remember { PrayerType.entries.filter { it != PrayerType.SUNRISE } }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prayer_times_adhan_toggles_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = HodaTheme.spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                HodaAssetIcon(
                    assetName = Hoda3DIcons.ADHAN_BELL,
                    contentDescription = null,
                    size = 28.dp,
                )
                Text(
                    text = stringResource(R.string.prayer_adhan_toggles_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            obligatoryPrayers.forEach { prayer ->
                val enabled = configByKey[prayer.key]?.enabled ?: true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = prayer.displayNameAr,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = { shouldEnable ->
                            onTogglePrayerAlert(prayer.key, shouldEnable)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag(
                            "prayer_screen_adhan_switch_${prayer.key.lowercase(Locale.US)}",
                        ),
                    )
                }
            }
        }
    }
}
