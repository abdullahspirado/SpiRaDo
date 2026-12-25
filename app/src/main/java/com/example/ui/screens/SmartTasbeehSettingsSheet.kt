package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.smarttasbeeh.ShakeDetectorEngine
import com.example.domain.smarttasbeeh.ShakeSensitivity
import com.example.domain.smarttasbeeh.SmartTasbeehSettings
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartTasbeehSettingsSheet(
    settings: SmartTasbeehSettings,
    onDismiss: () -> Unit,
    onToggleVolumeButton: (Boolean) -> Unit,
    onToggleShake: (Boolean) -> Unit,
    onChangeSensitivity: (ShakeSensitivity) -> Unit,
    onOpenShakeTest: () -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onToggleAutoAdvance: (Boolean) -> Unit,
    onToggleBackgroundMode: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var notificationPermissionDeniedMsg by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            notificationPermissionDeniedMsg = false
            onToggleBackgroundMode(true)
        } else {
            notificationPermissionDeniedMsg = true
            onToggleBackgroundMode(false)
        }
    }

    fun requestBackgroundModeToggle(enable: Boolean) {
        if (!enable) {
            notificationPermissionDeniedMsg = false
            onToggleBackgroundMode(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                notificationPermissionDeniedMsg = false
                onToggleBackgroundMode(true)
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            notificationPermissionDeniedMsg = false
            onToggleBackgroundMode(true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("smart_tasbeeh_settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.smart_tasbeeh_settings),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // 1. Volume button counting
            SettingToggleRow(
                title = stringResource(R.string.smart_tasbeeh_volume_title),
                description = stringResource(R.string.smart_tasbeeh_volume_desc),
                checked = settings.volumeButtonEnabled,
                onCheckedChange = onToggleVolumeButton,
                switchTestTag = "smart_settings_volume_switch",
            )

            HorizontalDivider()

            // 2. Shake counting + 3-level Sensitivity Slider + "جرب الهزة" button
            SettingToggleRow(
                title = stringResource(R.string.smart_tasbeeh_shake_title),
                description = stringResource(R.string.smart_tasbeeh_shake_desc),
                checked = settings.shakeEnabled,
                onCheckedChange = onToggleShake,
                switchTestTag = "smart_settings_shake_switch",
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(R.string.smart_tasbeeh_sensitivity_title)}: ${sensitivityLabel(settings.shakeSensitivity)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("smart_settings_sensitivity_label"),
                            )
                            Text(
                                text = sensitivityHint(settings.shakeSensitivity),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.size(8.dp))

                        Button(
                            onClick = onOpenShakeTest,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NoorNavySurface,
                                contentColor = NoorGoldLight,
                            ),
                            modifier = Modifier.testTag("smart_settings_test_shake_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sensors,
                                contentDescription = null,
                                tint = NoorGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.smart_tasbeeh_test_shake_button),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // 3-step slider: 0 = خفيفة, 1 = متوسطة, 2 = قوية
                    Slider(
                        value = settings.shakeSensitivity.stepIndex.toFloat(),
                        onValueChange = { rawValue ->
                            val next = ShakeSensitivity.fromStepIndex(rawValue.roundToInt())
                            if (next != settings.shakeSensitivity) {
                                onChangeSensitivity(next)
                            }
                        },
                        valueRange = 0f..2f,
                        steps = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_settings_sensitivity_slider"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.smart_tasbeeh_sensitivity_light),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (settings.shakeSensitivity == ShakeSensitivity.LIGHT) FontWeight.Bold else FontWeight.Normal,
                            color = if (settings.shakeSensitivity == ShakeSensitivity.LIGHT) NoorGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.smart_tasbeeh_sensitivity_medium),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (settings.shakeSensitivity == ShakeSensitivity.MEDIUM) FontWeight.Bold else FontWeight.Normal,
                            color = if (settings.shakeSensitivity == ShakeSensitivity.MEDIUM) NoorGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.smart_tasbeeh_sensitivity_strong),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (settings.shakeSensitivity == ShakeSensitivity.STRONG) FontWeight.Bold else FontWeight.Normal,
                            color = if (settings.shakeSensitivity == ShakeSensitivity.STRONG) NoorGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider()

            // 3. Vibration feedback
            SettingToggleRow(
                title = stringResource(R.string.smart_tasbeeh_vibration_title),
                description = stringResource(R.string.smart_tasbeeh_vibration_desc),
                checked = settings.vibrationEnabled,
                onCheckedChange = onToggleVibration,
                switchTestTag = "smart_settings_vibration_switch",
            )

            HorizontalDivider()

            // 4. Auto-advance on goal reached
            SettingToggleRow(
                title = stringResource(R.string.smart_tasbeeh_auto_advance_title),
                description = stringResource(R.string.smart_tasbeeh_auto_advance_desc),
                checked = settings.autoAdvanceEnabled,
                onCheckedChange = onToggleAutoAdvance,
                switchTestTag = "smart_settings_auto_advance_switch",
            )

            HorizontalDivider()

            // 5. Optional Background Mode with explicit battery warning & on-demand POST_NOTIFICATIONS
            SettingToggleRow(
                title = stringResource(R.string.smart_tasbeeh_background_title),
                description = stringResource(R.string.smart_tasbeeh_background_desc),
                checked = settings.backgroundModeEnabled,
                onCheckedChange = ::requestBackgroundModeToggle,
                switchTestTag = "smart_settings_background_switch",
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_settings_battery_warning"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.BatteryAlert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.smart_tasbeeh_battery_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (notificationPermissionDeniedMsg) {
                Text(
                    text = stringResource(R.string.smart_tasbeeh_notif_permission_denied),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("smart_settings_notif_denied_text"),
                )
            }

            HorizontalDivider()

            val floatingRunning = com.example.smarttasbeeh.FloatingTasbeehService.isServiceRunning()
            var localFloatingChecked by remember(floatingRunning) { mutableStateOf(floatingRunning) }
            var showFloatingOverlayDialog by remember { mutableStateOf(false) }
            SettingToggleRow(
                title = stringResource(R.string.floating_tasbeeh_title),
                description = stringResource(R.string.floating_tasbeeh_desc),
                checked = localFloatingChecked,
                onCheckedChange = { enable ->
                    if (!enable) {
                        localFloatingChecked = false
                        com.example.smarttasbeeh.FloatingTasbeehService.stop(context)
                    } else if (com.example.notifications.AdhanSystemStatusHelper.canDrawOverlays(context)) {
                        localFloatingChecked = true
                        com.example.smarttasbeeh.FloatingTasbeehService.start(context)
                    } else {
                        showFloatingOverlayDialog = true
                    }
                },
                switchTestTag = "smart_settings_floating_switch",
            )

            if (showFloatingOverlayDialog) {
                AlertDialog(
                    onDismissRequest = { showFloatingOverlayDialog = false },
                    title = { Text(stringResource(R.string.floating_tasbeeh_perm_title)) },
                    text = { Text(stringResource(R.string.floating_tasbeeh_perm_body)) },
                    confirmButton = {
                        Button(
                            onClick = {
                                showFloatingOverlayDialog = false
                                com.example.notifications.AdhanSystemStatusHelper.openOverlayPermissionSettings(context)
                            },
                            modifier = Modifier.testTag("smart_floating_open_overlay_settings_button"),
                        ) {
                            Text(stringResource(R.string.floating_tasbeeh_perm_open))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showFloatingOverlayDialog = false }) {
                            Text(stringResource(R.string.floating_tasbeeh_perm_cancel))
                        }
                    },
                )
            }
        }
    }
}

/**
 * Interactive Shake Test Dialog launched via "جرب الهزة".
 * Immediately shows every detected shake at the currently selected sensitivity level
 * without altering the user's real tasbeeh counter.
 */
@Composable
fun ShakeTestDialog(
    sensitivity: ShakeSensitivity,
    onChangeSensitivity: (ShakeSensitivity) -> Unit,
    onShakeDetectedInTest: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var detectedCount by remember { mutableIntStateOf(0) }
    var lastPeakForce by remember { mutableFloatStateOf(0f) }
    var flashActive by remember { mutableStateOf(false) }

    val latestSensitivity by rememberUpdatedState(sensitivity)
    val latestCallback by rememberUpdatedState(onShakeDetectedInTest)

    LaunchedEffect(detectedCount) {
        if (detectedCount > 0) {
            flashActive = true
            delay(360L)
            flashActive = false
        }
    }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val detector = ShakeDetectorEngine()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                val result = detector.onAccelerometerSample(
                    x = event.values[0],
                    y = event.values[1],
                    z = event.values[2],
                    sensitivity = latestSensitivity,
                    timestampMs = System.currentTimeMillis(),
                )
                lastPeakForce = result.linearAccelerationMps2
                if (result.detected) {
                    detectedCount += 1
                    latestCallback()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    val indicatorColor by animateColorAsState(
        targetValue = if (flashActive) MaterialTheme.colorScheme.tertiary else NoorNavySurface,
        animationSpec = tween(durationMillis = 160),
        label = "shake_test_flash",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("smart_shake_test_dialog"),
        title = {
            Text(
                text = stringResource(R.string.smart_tasbeeh_test_shake_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.smart_tasbeeh_test_shake_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                // Live sensitivity selector inside test screen so user can tune and test immediately
                val levels = listOf(
                    ShakeSensitivity.LIGHT to stringResource(R.string.smart_tasbeeh_sensitivity_light),
                    ShakeSensitivity.MEDIUM to stringResource(R.string.smart_tasbeeh_sensitivity_medium),
                    ShakeSensitivity.STRONG to stringResource(R.string.smart_tasbeeh_sensitivity_strong),
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    levels.forEachIndexed { idx, (level, label) ->
                        SegmentedButton(
                            selected = sensitivity == level,
                            onClick = { onChangeSensitivity(level) },
                            shape = SegmentedButtonDefaults.itemShape(idx, levels.size),
                            modifier = Modifier.testTag("shake_test_level_${level.name.lowercase()}"),
                        ) {
                            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }

                // Live Shake Counter Circle
                Surface(
                    shape = CircleShape,
                    color = indicatorColor,
                    border = BorderStroke(2.dp, if (flashActive) MaterialTheme.colorScheme.tertiary else NoorGold),
                    modifier = Modifier.size(124.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = detectedCount.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = NoorGoldLight,
                                modifier = Modifier.testTag("smart_shake_test_count"),
                            )
                            Text(
                                text = stringResource(R.string.smart_tasbeeh_test_shake_count_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = NoorGoldLight.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Text(
                    text = if (flashActive) {
                        stringResource(R.string.smart_tasbeeh_test_shake_detected)
                    } else {
                        stringResource(R.string.smart_tasbeeh_test_shake_waiting)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (flashActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.smart_tasbeeh_test_shake_force_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${"%.1f".format(lastPeakForce)} / ${"%.1f".format(sensitivity.thresholdMps2)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NoorGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (lastPeakForce / sensitivity.thresholdMps2).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (lastPeakForce >= sensitivity.thresholdMps2) MaterialTheme.colorScheme.tertiary else NoorGold,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("smart_shake_test_close_button"),
            ) {
                Text(stringResource(R.string.smart_tasbeeh_test_shake_close))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    detectedCount = 0
                    lastPeakForce = 0f
                },
                modifier = Modifier.testTag("smart_shake_test_reset_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text(stringResource(R.string.smart_tasbeeh_reset))
            }
        },
    )
}

@Composable
private fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTestTag),
        )
    }
}

@Composable
private fun sensitivityLabel(sensitivity: ShakeSensitivity): String = when (sensitivity) {
    ShakeSensitivity.LIGHT -> stringResource(R.string.smart_tasbeeh_sensitivity_light)
    ShakeSensitivity.MEDIUM -> stringResource(R.string.smart_tasbeeh_sensitivity_medium)
    ShakeSensitivity.STRONG -> stringResource(R.string.smart_tasbeeh_sensitivity_strong)
}

@Composable
private fun sensitivityHint(sensitivity: ShakeSensitivity): String = when (sensitivity) {
    ShakeSensitivity.LIGHT -> stringResource(R.string.smart_tasbeeh_sensitivity_light_hint)
    ShakeSensitivity.MEDIUM -> stringResource(R.string.smart_tasbeeh_sensitivity_medium_hint)
    ShakeSensitivity.STRONG -> stringResource(R.string.smart_tasbeeh_sensitivity_strong_hint)
}
