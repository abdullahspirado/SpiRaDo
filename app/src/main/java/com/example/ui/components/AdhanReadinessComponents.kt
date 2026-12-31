package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.notifications.AdhanReadinessStatus
import com.example.notifications.AdhanSystemStatusHelper
import com.example.notifications.PrayerAlertScheduler
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme

/**
 * Displays live readiness of all background permissions required for reliable automatic Adhan
 * (`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`),
 * an always-visible notification status indicator + settings shortcut, the ongoing next-prayer
 * countdown toggle, and the 1-minute Adhan test trigger (`تجربة الأذان بعد دقيقة`).
 */
@Composable
fun AdhanReadinessAndTestCard(
    onScheduleTestAdhan: () -> Unit,
    modifier: Modifier = Modifier,
    overrideReadinessStatus: AdhanReadinessStatus? = null,
    showNextPrayerToggle: Boolean = true,
    nextPrayerNotificationEnabled: Boolean = true,
    onToggleNextPrayerNotification: (Boolean) -> Unit = {},
    onNotificationPermissionGranted: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var measuredStatus by remember {
        mutableStateOf(AdhanSystemStatusHelper.snapshot(context))
    }
    var notificationExplicitlyDenied by remember { mutableStateOf(false) }
    var testScheduledLocally by remember { mutableStateOf(false) }

    val status = overrideReadinessStatus ?: measuredStatus

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val updated = AdhanSystemStatusHelper.snapshot(context)
                val becameGranted = !measuredStatus.hasNotificationPermission && updated.hasNotificationPermission
                measuredStatus = updated
                if (updated.hasNotificationPermission) {
                    notificationExplicitlyDenied = false
                    if (becameGranted) {
                        onNotificationPermissionGranted()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        measuredStatus = AdhanSystemStatusHelper.snapshot(context)
        if (!granted) {
            notificationExplicitlyDenied = true
        } else {
            notificationExplicitlyDenied = false
            onNotificationPermissionGranted()
        }
    }

    HodaIslamicCardFrame(
        modifier = modifier
            .fillMaxWidth()
            .testTag("adhan_readiness_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = HodaTheme.spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (status.isFullyReady) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.CHECK,
                        contentDescription = null,
                        size = 24.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.adhan_readiness_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (status.isFullyReady) {
                            stringResource(R.string.adhan_readiness_all_ready)
                        } else {
                            stringResource(R.string.adhan_readiness_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Always-visible indicator: "الإشعارات مفعلة" / "الإشعارات غير مفعلة" + Settings button
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (status.hasNotificationPermission) {
                        NoorGold.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adhan_notif_status_badge"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HodaAssetIcon(
                        assetName = if (status.hasNotificationPermission) {
                            Hoda3DIcons.ADHAN_BELL
                        } else {
                            Hoda3DIcons.BELL
                        },
                        contentDescription = null,
                        size = 24.dp,
                        modifier = Modifier.alpha(if (status.hasNotificationPermission) 1f else 0.45f),
                    )
                    Text(
                        text = stringResource(
                            if (status.hasNotificationPermission) {
                                R.string.adhan_notif_status_enabled
                            } else {
                                R.string.adhan_notif_status_disabled
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (status.hasNotificationPermission) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adhan_notif_status_text"),
                    )
                    OutlinedButton(
                        onClick = {
                            AdhanSystemStatusHelper.openAppDetailsSettings(context)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("adhan_status_open_settings_button"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.SETTINGS_GEAR,
                            contentDescription = null,
                            size = 18.dp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.adhan_open_app_settings_button),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // 1. Notifications Permission (Android 13+)
            if (!status.hasNotificationPermission) {
                val isPermanentlyDenied =
                    status.isNotificationPermanentlyDenied || notificationExplicitlyDenied
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhan_notification_warning_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.BELL,
                                contentDescription = null,
                                size = 20.dp,
                                modifier = Modifier.alpha(0.55f),
                            )
                            Text(
                                text = stringResource(R.string.adhan_notif_permission_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Text(
                            text = stringResource(
                                if (isPermanentlyDenied) {
                                    R.string.adhan_notif_permanently_denied_message
                                } else {
                                    R.string.adhan_notif_permission_warning
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("adhan_notif_warning_message"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isPermanentlyDenied) {
                                Button(
                                    onClick = {
                                        AdhanSystemStatusHelper.markNotificationPermissionRequested(context)
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("adhan_grant_notifications_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.adhan_notif_grant_button),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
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
                                        .height(48.dp)
                                        .testTag("adhan_open_notifications_settings_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.adhan_notif_settings_button),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            } else {
                                Button(
                                    onClick = {
                                        AdhanSystemStatusHelper.openAppDetailsSettings(context)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("adhan_open_app_settings_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.adhan_open_app_settings_button),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Ongoing Next Prayer Countdown Notification Toggle (shown only in Settings -> الإشعارات)
            if (showNextPrayerToggle) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (nextPrayerNotificationEnabled) {
                            NoorGold.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("next_prayer_notif_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.IQAMA_HOURGLASS,
                            contentDescription = null,
                            size = 24.dp,
                            modifier = Modifier.alpha(if (nextPrayerNotificationEnabled) 1f else 0.5f),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.next_prayer_notif_toggle_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.next_prayer_notif_toggle_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = nextPrayerNotificationEnabled,
                            onCheckedChange = { enabled ->
                                onToggleNextPrayerNotification(enabled)
                                if (enabled &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !status.hasNotificationPermission &&
                                    !status.isNotificationPermanentlyDenied &&
                                    !notificationExplicitlyDenied
                                ) {
                                    AdhanSystemStatusHelper.markNotificationPermissionRequested(context)
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.testTag("next_prayer_notif_switch"),
                        )
                    }
                }
            }

            // 2. Exact Alarms Permission (Android 12+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !status.canScheduleExactAlarms) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhan_exact_alarm_warning_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.BELL,
                                contentDescription = null,
                                size = 22.dp,
                            )
                            Text(
                                text = stringResource(R.string.adhan_exact_alarm_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = stringResource(R.string.adhan_exact_alarm_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        PrayerAlertScheduler.buildExactAlarmSettingsIntent(context),
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("adhan_exact_alarm_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NoorNavySurface,
                                contentColor = NoorGoldLight,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.adhan_exact_alarm_button),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }

            // 3. Battery Optimization Exemption ("السماح بالعمل في الخلفية")
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (status.isIgnoringBatteryOptimizations) {
                        NoorGold.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adhan_battery_section_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BatteryChargingFull,
                            contentDescription = null,
                            tint = NoorGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.adhan_battery_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.adhan_battery_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (status.isIgnoringBatteryOptimizations) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("adhan_battery_exempted_badge"),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.CHECK,
                                contentDescription = null,
                                size = 18.dp,
                            )
                            Text(
                                text = stringResource(R.string.adhan_battery_enabled_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = NoorGold,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                AdhanSystemStatusHelper.openBatteryOptimizationSettings(context)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("adhan_battery_optimization_button"),
                            border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.8f)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BatteryChargingFull,
                                contentDescription = null,
                                tint = NoorGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.adhan_battery_button),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // 4. 1-Minute Adhan Test Button ("تجربة الأذان بعد دقيقة")
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = {
                        testScheduledLocally = true
                        onScheduleTestAdhan()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("adhan_test_one_minute_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.PLAY,
                        contentDescription = null,
                        size = 22.dp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.adhan_test_one_minute_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = if (testScheduledLocally) {
                        stringResource(R.string.adhan_test_scheduled_feedback)
                    } else {
                        stringResource(R.string.adhan_test_one_minute_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (testScheduledLocally) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("adhan_test_one_minute_status"),
                )
            }
        }
    }
}
