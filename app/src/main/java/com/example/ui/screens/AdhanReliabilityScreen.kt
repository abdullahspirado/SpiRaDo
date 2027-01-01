package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.notifications.AdhanReadinessStatus
import com.example.notifications.AdhanSystemStatusHelper
import com.example.notifications.OemAutostartTarget
import com.example.notifications.PrayerAlertScheduler
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaOrnamentDivider
import com.example.ui.theme.hoda.HodaTheme

@Composable
fun AdhanReliabilityScreen(
    onBack: () -> Unit,
    onScheduleTestAdhan: () -> Unit,
    onNotificationPermissionGranted: () -> Unit = {},
    overrideStatus: AdhanReadinessStatus? = null,
    overrideManufacturer: OemAutostartTarget? = null,
    overrideAutostartReviewed: Boolean? = null,
    overrideLockRecentsReviewed: Boolean? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors

    var liveStatus by remember(context) { mutableStateOf(AdhanSystemStatusHelper.snapshot(context)) }
    var liveAutostartReviewed by remember(context) {
        mutableStateOf(AdhanSystemStatusHelper.isAutostartReviewed(context))
    }
    var liveLockRecentsReviewed by remember(context) {
        mutableStateOf(AdhanSystemStatusHelper.isLockInRecentsReviewed(context))
    }
    var testScheduled by remember { mutableStateOf(false) }

    val refreshStatus = {
        liveStatus = AdhanSystemStatusHelper.snapshot(context)
        liveAutostartReviewed = AdhanSystemStatusHelper.isAutostartReviewed(context)
        liveLockRecentsReviewed = AdhanSystemStatusHelper.isLockInRecentsReviewed(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        AdhanSystemStatusHelper.markNotificationPermissionRequested(context)
        refreshStatus()
        if (granted) {
            onNotificationPermissionGranted()
        }
    }

    val status = overrideStatus ?: liveStatus
    val autostartReviewed = overrideAutostartReviewed ?: liveAutostartReviewed
    val lockRecentsReviewed = overrideLockRecentsReviewed ?: liveLockRecentsReviewed
    val detectedOem = overrideManufacturer ?: remember { OemAutostartTarget.detect() }

    val onFixNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !status.isNotificationPermanentlyDenied) {
            AdhanSystemStatusHelper.markNotificationPermissionRequested(context)
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }.onFailure {
                runCatching {
                    context.startActivity(AdhanSystemStatusHelper.buildAppNotificationSettingsIntent(context))
                }.onFailure {
                    AdhanSystemStatusHelper.openAppDetailsSettings(context)
                }
            }
        } else {
            runCatching {
                context.startActivity(AdhanSystemStatusHelper.buildAppNotificationSettingsIntent(context))
            }.onFailure {
                AdhanSystemStatusHelper.openAppDetailsSettings(context)
            }
        }
    }

    val onFixExactAlarms: () -> Unit = {
        runCatching {
            context.startActivity(PrayerAlertScheduler.buildExactAlarmSettingsIntent(context))
        }.onFailure {
            AdhanSystemStatusHelper.openAppDetailsSettings(context)
        }
    }

    val onFixFullScreen: () -> Unit = {
        AdhanSystemStatusHelper.openFullScreenIntentSettings(context)
        refreshStatus()
    }

    val onFixBattery: () -> Unit = {
        AdhanSystemStatusHelper.openBatteryOptimizationSettings(context)
        refreshStatus()
    }

    val onFixAutostart: () -> Unit = {
        AdhanSystemStatusHelper.openOemAutostartSettings(context, detectedOem)
        refreshStatus()
    }

    val onFixLockRecents: () -> Unit = {
        AdhanSystemStatusHelper.markLockInRecentsReviewed(context)
        AdhanSystemStatusHelper.openAppDetailsSettings(context)
        refreshStatus()
    }

    val hasCriticalWarning = !status.hasNotificationPermission || !status.canScheduleExactAlarms

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = spacing.xxl * 28)
                .testTag("adhan_reliability_screen"),
            contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("adhan_reliability_back_button"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.BACK_ARROW,
                            contentDescription = stringResource(R.string.adhan_reliability_back_cd),
                            size = 24.dp,
                        )
                    }
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.ADHAN_BELL,
                        contentDescription = null,
                        size = 32.dp,
                    )
                    Text(
                        text = stringResource(R.string.adhan_reliability_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                    )
                }
            }

            // Intro card
            item {
                HodaIslamicCardFrame(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    elevation = spacing.cardElevation,
                ) {
                    Text(
                        text = stringResource(R.string.adhan_reliability_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(spacing.lg),
                    )
                }
            }

            // Honest warning or ready banner
            if (hasCriticalWarning) {
                item {
                    val warningTextRes = when {
                        !status.hasNotificationPermission && !status.canScheduleExactAlarms ->
                            R.string.adhan_reliability_warning_both_body
                        !status.hasNotificationPermission ->
                            R.string.adhan_reliability_warning_notif_body
                        else ->
                            R.string.adhan_reliability_warning_exact_body
                    }
                    HodaIslamicCardFrame(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adhan_reliability_warning_card"),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        elevation = spacing.cardElevation,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.INFO,
                                    contentDescription = null,
                                    size = 24.dp,
                                )
                                Text(
                                    text = stringResource(R.string.adhan_reliability_warning_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Text(
                                text = stringResource(warningTextRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Button(
                                onClick = if (!status.hasNotificationPermission) onFixNotifications else onFixExactAlarms,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("adhan_reliability_warning_fix_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.adhan_reliability_fix_button),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            } else if (status.isAllReliabilityReady) {
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adhan_reliability_ready_card"),
                        containerColor = colors.PrimaryEmerald,
                        isOnDarkSurface = true,
                        elevation = spacing.cardElevation,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.CHECK,
                                contentDescription = null,
                                size = 24.dp,
                            )
                            Text(
                                text = stringResource(R.string.adhan_reliability_all_ready),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.OnEmerald,
                            )
                        }
                    }
                }
            }

            // Checklist Items
            item {
                ReliabilityChecklistCard(
                    assetName = Hoda3DIcons.BELL,
                    title = stringResource(R.string.adhan_reliability_item_notif_title),
                    description = stringResource(R.string.adhan_reliability_item_notif_desc),
                    statusLabel = stringResource(
                        if (status.hasNotificationPermission) R.string.adhan_reliability_status_ready
                        else R.string.adhan_reliability_status_missing,
                    ),
                    isReady = status.hasNotificationPermission,
                    isNeutral = false,
                    onFix = onFixNotifications,
                    cardTag = "adhan_reliability_item_notifications",
                    fixButtonTag = "adhan_reliability_fix_notifications",
                )
            }

            item {
                ReliabilityChecklistCard(
                    assetName = Hoda3DIcons.HISTORY_CLOCK,
                    title = stringResource(R.string.adhan_reliability_item_exact_title),
                    description = stringResource(R.string.adhan_reliability_item_exact_desc),
                    statusLabel = stringResource(
                        if (status.canScheduleExactAlarms) R.string.adhan_reliability_status_ready
                        else R.string.adhan_reliability_status_missing,
                    ),
                    isReady = status.canScheduleExactAlarms,
                    isNeutral = false,
                    onFix = onFixExactAlarms,
                    cardTag = "adhan_reliability_item_exact_alarms",
                    fixButtonTag = "adhan_reliability_fix_exact_alarms",
                )
            }

            item {
                ReliabilityChecklistCard(
                    assetName = Hoda3DIcons.SOUND_WAVE,
                    title = stringResource(R.string.adhan_reliability_item_fullscreen_title),
                    description = stringResource(R.string.adhan_reliability_item_fullscreen_desc),
                    statusLabel = stringResource(
                        if (status.canUseFullScreenIntent) R.string.adhan_reliability_status_ready
                        else R.string.adhan_reliability_status_missing,
                    ),
                    isReady = status.canUseFullScreenIntent,
                    isNeutral = false,
                    onFix = onFixFullScreen,
                    cardTag = "adhan_reliability_item_fullscreen",
                    fixButtonTag = "adhan_reliability_fix_fullscreen",
                )
            }

            item {
                ReliabilityChecklistCard(
                    assetName = Hoda3DIcons.STREAK_FLAME,
                    title = stringResource(R.string.adhan_reliability_item_battery_title),
                    description = stringResource(R.string.adhan_reliability_item_battery_desc),
                    statusLabel = stringResource(
                        if (status.isIgnoringBatteryOptimizations) R.string.adhan_reliability_status_ready
                        else R.string.adhan_reliability_status_missing,
                    ),
                    isReady = status.isIgnoringBatteryOptimizations,
                    isNeutral = false,
                    onFix = onFixBattery,
                    cardTag = "adhan_reliability_item_battery",
                    fixButtonTag = "adhan_reliability_fix_battery",
                )
            }

            item {
                ReliabilityChecklistCard(
                    assetName = Hoda3DIcons.SETTINGS_GEAR,
                    title = stringResource(R.string.adhan_reliability_item_autostart_title),
                    description = stringResource(R.string.adhan_reliability_item_autostart_desc),
                    statusLabel = stringResource(
                        if (autostartReviewed) R.string.adhan_reliability_status_reviewed
                        else R.string.adhan_reliability_status_manual,
                    ),
                    isReady = autostartReviewed,
                    isNeutral = !autostartReviewed,
                    onFix = onFixAutostart,
                    cardTag = "adhan_reliability_item_autostart",
                    fixButtonTag = "adhan_reliability_fix_autostart",
                )
            }

            item {
                ReliabilityChecklistCard(
                    assetName = Hoda3DIcons.LOCK,
                    title = stringResource(R.string.adhan_reliability_item_lock_title),
                    description = detectedOem?.lockRecentsStepsAr
                        ?: stringResource(R.string.adhan_reliability_item_lock_desc),
                    statusLabel = stringResource(
                        if (lockRecentsReviewed) R.string.adhan_reliability_status_reviewed
                        else R.string.adhan_reliability_status_manual,
                    ),
                    isReady = lockRecentsReviewed,
                    isNeutral = !lockRecentsReviewed,
                    onFix = onFixLockRecents,
                    cardTag = "adhan_reliability_item_lock_recents",
                    fixButtonTag = "adhan_reliability_fix_lock_recents",
                )
            }

            // Practical test Adhan card
            item {
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhan_reliability_test_card"),
                    containerColor = MaterialTheme.colorScheme.surface,
                    elevation = spacing.cardElevation,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.PLAY,
                                contentDescription = null,
                                size = 24.dp,
                            )
                            Text(
                                text = stringResource(R.string.adhan_reliability_test_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.adhan_reliability_test_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                onScheduleTestAdhan()
                                testScheduled = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("adhan_reliability_test_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.PrimaryEmerald,
                                contentColor = colors.OnEmerald,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.adhan_reliability_test_button),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (testScheduled) {
                            Text(
                                text = stringResource(R.string.adhan_reliability_test_scheduled),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.PrimaryEmerald,
                                modifier = Modifier.testTag("adhan_reliability_test_feedback"),
                            )
                        }
                    }
                }
            }

            // OEM section header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.adhan_reliability_oem_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.adhan_reliability_oem_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HodaOrnamentDivider()
                }
            }

            // Supported OEMs (Realme, OPPO, Xiaomi, Vivo, Huawei, Samsung) — 100% Arabic
            items(OemAutostartTarget.entries, key = { it.id }) { oem ->
                val isCurrent = detectedOem == oem
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhan_reliability_oem_${oem.id}"),
                    containerColor = MaterialTheme.colorScheme.surface,
                    elevation = spacing.cardElevation,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = oem.displayNameAr,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                Surface(
                                    color = colors.PrimaryEmerald.copy(alpha = 0.14f),
                                    shape = HodaTheme.shapes.capsule,
                                ) {
                                    Text(
                                        text = stringResource(R.string.adhan_reliability_oem_current_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.PrimaryEmerald,
                                        modifier = Modifier.padding(horizontal = spacing.sm, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = oem.autostartStepsAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = oem.lockRecentsStepsAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        OutlinedButton(
                            onClick = {
                                AdhanSystemStatusHelper.openOemAutostartSettings(context, oem)
                                refreshStatus()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("adhan_reliability_oem_open_${oem.id}"),
                        ) {
                            Text(
                                text = stringResource(R.string.adhan_reliability_oem_open_button),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReliabilityChecklistCard(
    assetName: String,
    title: String,
    description: String,
    statusLabel: String,
    isReady: Boolean,
    isNeutral: Boolean,
    onFix: () -> Unit,
    cardTag: String,
    fixButtonTag: String,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors
    val badgeBg: Color
    val badgeFg: Color
    when {
        isReady -> {
            badgeBg = colors.PrimaryEmerald.copy(alpha = 0.14f)
            badgeFg = colors.PrimaryEmerald
        }
        isNeutral -> {
            badgeBg = colors.MutedGold.copy(alpha = 0.18f)
            badgeFg = MaterialTheme.colorScheme.onSurface
        }
        else -> {
            badgeBg = MaterialTheme.colorScheme.errorContainer
            badgeFg = MaterialTheme.colorScheme.onErrorContainer
        }
    }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(spacing.minTouchTarget)
                        .clip(HodaTheme.shapes.iconBox)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    HodaAssetIcon(
                        assetName = assetName,
                        contentDescription = null,
                        size = 28.dp,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        color = badgeBg,
                        shape = HodaTheme.shapes.capsule,
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = spacing.sm, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onFix,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(fixButtonTag),
            ) {
                Text(
                    text = stringResource(R.string.adhan_reliability_fix_button),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
