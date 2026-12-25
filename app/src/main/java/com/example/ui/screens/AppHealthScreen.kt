package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.diagnostics.AppCrashLogger
import com.example.notifications.AdhanReadinessStatus
import com.example.notifications.AdhanSystemStatusHelper
import com.example.notifications.DeviceManufacturerGuide
import com.example.notifications.NextPrayerForegroundService
import com.example.notifications.PrayerAlertScheduler
import com.example.notifications.PrayerKeepAliveWorker
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppHealthScreen(
    onBack: () -> Unit,
    onOpenErrorLogs: () -> Unit,
    onNotificationPermissionGranted: () -> Unit = {},
    overrideStatus: AdhanReadinessStatus? = null,
    overrideManufacturer: DeviceManufacturerGuide? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var measuredStatus by remember {
        mutableStateOf(AdhanSystemStatusHelper.snapshot(context))
    }
    var errorLogCount by remember {
        mutableStateOf(runCatching { AppCrashLogger.readLogs(context).size }.getOrDefault(0))
    }
    var isRestartingService by remember { mutableStateOf(false) }
    var feedbackMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val status = overrideStatus ?: measuredStatus
    val detectedBrand = remember(overrideManufacturer) {
        overrideManufacturer ?: DeviceManufacturerGuide.detect()
    }
    var expandedBrandId by rememberSaveable {
        mutableStateOf(detectedBrand?.id ?: DeviceManufacturerGuide.XIAOMI.id)
    }

    fun refreshSnapshot() {
        measuredStatus = AdhanSystemStatusHelper.snapshot(context)
        errorLogCount = runCatching { AppCrashLogger.readLogs(context).size }.getOrDefault(0)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshSnapshot()
        if (granted) {
            onNotificationPermissionGranted()
            feedbackMessage = context.getString(R.string.app_health_notif_granted_feedback)
        } else {
            feedbackMessage = context.getString(R.string.app_health_notif_denied_feedback)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_health_title),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("app_health_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_app_health_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("app_health_screen"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = stringResource(R.string.app_health_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!status.hasNotificationPermission) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_health_notif_closed_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = stringResource(R.string.app_health_notif_closed_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 1. Notifications Permission
                item {
                    HealthStatusCard(
                        icon = if (status.hasNotificationPermission) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        title = stringResource(R.string.app_health_notif_title),
                        statusText = stringResource(
                            if (status.hasNotificationPermission) R.string.app_health_status_granted else R.string.app_health_status_missing,
                        ),
                        isHealthy = status.hasNotificationPermission,
                        description = stringResource(R.string.app_health_notif_desc),
                        actionLabel = stringResource(
                            if (status.hasNotificationPermission) R.string.app_health_open_settings else R.string.app_health_fix_now,
                        ),
                        cardTag = "health_notifications_card",
                        buttonTag = "health_notifications_button",
                        onAction = {
                            if (!status.hasNotificationPermission &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !status.isNotificationPermanentlyDenied
                            ) {
                                AdhanSystemStatusHelper.markNotificationPermissionRequested(context)
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                runCatching {
                                    context.startActivity(
                                        AdhanSystemStatusHelper.buildAppNotificationSettingsIntent(context),
                                    )
                                }.onFailure {
                                    AdhanSystemStatusHelper.openAppDetailsSettings(context)
                                }
                            }
                        },
                    )
                }

                // 2. Battery Optimization Exemption
                item {
                    HealthStatusCard(
                        icon = Icons.Filled.BatteryChargingFull,
                        title = stringResource(R.string.app_health_battery_title),
                        statusText = stringResource(
                            if (status.isIgnoringBatteryOptimizations) R.string.app_health_status_granted else R.string.app_health_status_missing,
                        ),
                        isHealthy = status.isIgnoringBatteryOptimizations,
                        description = stringResource(R.string.app_health_battery_desc),
                        actionLabel = stringResource(
                            if (status.isIgnoringBatteryOptimizations) R.string.app_health_open_battery_list else R.string.app_health_allow_battery,
                        ),
                        cardTag = "health_battery_card",
                        buttonTag = "health_battery_button",
                        onAction = {
                            if (status.isIgnoringBatteryOptimizations) {
                                runCatching {
                                    context.startActivity(
                                        AdhanSystemStatusHelper.buildBatteryOptimizationListSettingsIntent(),
                                    )
                                }
                            } else {
                                AdhanSystemStatusHelper.openBatteryOptimizationSettings(context)
                            }
                        },
                    )
                }

                // 3. Exact Alarms Permission
                item {
                    HealthStatusCard(
                        icon = Icons.Filled.Alarm,
                        title = stringResource(R.string.app_health_exact_alarm_title),
                        statusText = stringResource(
                            if (status.canScheduleExactAlarms) R.string.app_health_status_allowed else R.string.app_health_status_missing,
                        ),
                        isHealthy = status.canScheduleExactAlarms,
                        description = stringResource(R.string.app_health_exact_alarm_desc),
                        actionLabel = stringResource(R.string.app_health_open_exact_alarm_settings),
                        cardTag = "health_exact_alarm_card",
                        buttonTag = "health_exact_alarm_button",
                        onAction = {
                            runCatching {
                                context.startActivity(
                                    PrayerAlertScheduler.buildExactAlarmSettingsIntent(context),
                                )
                            }
                        },
                    )
                }

                // 4. Ongoing Foreground Service Status + Restart Action
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("health_service_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (status.isNextPrayerServiceRunning) {
                                NoorGold.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = null,
                                    tint = if (status.isNextPrayerServiceRunning) NoorGold else MaterialTheme.colorScheme.error,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.app_health_service_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(
                                            if (status.isNextPrayerServiceRunning) {
                                                R.string.app_health_service_running
                                            } else {
                                                R.string.app_health_service_stopped
                                            },
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (status.isNextPrayerServiceRunning) {
                                            NoorGold
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.app_health_service_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Button(
                                onClick = {
                                    if (isRestartingService) return@Button
                                    isRestartingService = true
                                    feedbackMessage = null
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            val restarted = NextPrayerForegroundService.restart(context)
                                            PrayerKeepAliveWorker.schedulePeriodicWatchdog(context)
                                            PrayerKeepAliveWorker.enqueueImmediateRecovery(context)
                                            delay(450L)
                                            restarted
                                        }
                                        refreshSnapshot()
                                        isRestartingService = false
                                        feedbackMessage = context.getString(
                                            if (ok) {
                                                R.string.app_health_service_restart_success
                                            } else {
                                                R.string.app_health_service_restart_failed
                                            },
                                        )
                                    }
                                },
                                enabled = !isRestartingService,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("health_restart_service_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NoorNavySurface,
                                    contentColor = NoorGoldLight,
                                ),
                            ) {
                                if (isRestartingService) {
                                    CircularProgressIndicator(
                                        color = NoorGold,
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        tint = NoorGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.app_health_restart_service_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            feedbackMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("health_feedback_message"),
                                )
                            }
                        }
                    }
                }

                // 4b. Floating Tasbeeh & Overlay Permission
                item {
                    HealthStatusCard(
                        icon = Icons.Filled.PhoneAndroid,
                        title = stringResource(R.string.app_health_floating_title),
                        statusText = buildString {
                            append(
                                stringResource(
                                    if (status.isFloatingTasbeehRunning) R.string.app_health_floating_running
                                    else R.string.app_health_floating_stopped,
                                ),
                            )
                            append(" • ")
                            append(
                                stringResource(
                                    if (status.canDrawOverlays) R.string.app_health_floating_perm_granted
                                    else R.string.app_health_floating_perm_missing,
                                ),
                            )
                        },
                        isHealthy = status.canDrawOverlays,
                        description = stringResource(R.string.app_health_floating_desc),
                        actionLabel = stringResource(R.string.app_health_floating_open_perm),
                        cardTag = "health_floating_tasbeeh_card",
                        buttonTag = "health_floating_tasbeeh_button",
                        onAction = {
                            AdhanSystemStatusHelper.openOverlayPermissionSettings(context)
                        },
                    )
                }

                // 5. Error Logs Entry (Last 5 errors)
                item {
                    OutlinedButton(
                        onClick = onOpenErrorLogs,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("health_open_error_logs_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BugReport,
                            contentDescription = null,
                            tint = NoorGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (errorLogCount > 0) {
                                "${stringResource(R.string.app_health_open_error_logs)} ($errorLogCount)"
                            } else {
                                stringResource(R.string.app_health_open_error_logs)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                // 6. Manufacturer Battery & Autostart Instructions
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = null,
                            tint = NoorGold,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_health_oem_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(R.string.app_health_oem_section_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                items(
                    items = DeviceManufacturerGuide.entries,
                    key = { it.id },
                ) { guide ->
                    val isCurrentDevice = detectedBrand?.id == guide.id
                    val isExpanded = expandedBrandId == guide.id
                    ManufacturerGuideCard(
                        guide = guide,
                        isCurrentDevice = isCurrentDevice,
                        isExpanded = isExpanded,
                        onToggle = {
                            expandedBrandId = if (isExpanded) "" else guide.id
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthStatusCard(
    icon: ImageVector,
    title: String,
    statusText: String,
    isHealthy: Boolean,
    description: String,
    actionLabel: String,
    cardTag: String,
    buttonTag: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isHealthy) {
                NoorGold.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isHealthy) NoorGold else MaterialTheme.colorScheme.error,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isHealthy) NoorGold else MaterialTheme.colorScheme.error,
                    )
                }
                Icon(
                    imageVector = if (isHealthy) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (isHealthy) NoorGold else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(buttonTag),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isHealthy) MaterialTheme.colorScheme.outlineVariant else NoorGold,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ManufacturerGuideCard(
    guide: DeviceManufacturerGuide,
    isCurrentDevice: Boolean,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("oem_guide_${guide.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isCurrentDevice) 1.5.dp else 1.dp,
            color = if (isCurrentDevice) NoorGold else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = guide.displayNameAr,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isCurrentDevice) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NoorGold.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = stringResource(R.string.app_health_current_device_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = NoorGold,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    OemStepItem(
                        label = stringResource(R.string.app_health_oem_autostart_label),
                        body = guide.autostartStepsAr,
                    )
                    OemStepItem(
                        label = stringResource(R.string.app_health_oem_battery_label),
                        body = guide.batteryStepsAr,
                    )
                    OemStepItem(
                        label = stringResource(R.string.app_health_oem_lock_label),
                        body = guide.lockRecentsStepsAr,
                    )
                }
            }
        }
    }
}

@Composable
private fun OemStepItem(
    label: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = NoorGold,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
