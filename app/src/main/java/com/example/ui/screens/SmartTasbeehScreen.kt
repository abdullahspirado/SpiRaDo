package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.smarttasbeeh.ShakeDetectorEngine
import com.example.domain.smarttasbeeh.SmartTasbeehGoal
import com.example.smarttasbeeh.SmartTasbeehController
import com.example.smarttasbeeh.SmartTasbeehUiState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface
import kotlinx.coroutines.delay

/**
 * Full-screen Smart Tasbeeh route connected to the application-scoped [SmartTasbeehController].
 * Registers the foreground accelerometer listener and hardware volume-key interception flag.
 */
@Composable
fun SmartTasbeehRoute(
    controller: SmartTasbeehController,
    onBack: () -> Unit,
) {
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showShakeTestDialog by rememberSaveable { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val screenToken = remember { Any() }

    // Tell MainActivity & ForegroundService that SmartTasbeehScreen is actively in the foreground
    // using a unique token + NavBackStackEntry lifecycle so crossfade transitions or backgrounding
    // can never leave the foreground flag stale.
    DisposableEffect(lifecycleOwner, controller, screenToken) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            controller.onSmartScreenEntered(screenToken)
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START,
                Lifecycle.Event.ON_RESUME,
                -> controller.onSmartScreenEntered(screenToken)
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY,
                -> controller.onSmartScreenExited(screenToken)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.onSmartScreenExited(screenToken)
            controller.setShakeTestActive(false)
        }
    }

    DisposableEffect(controller, showShakeTestDialog) {
        controller.setShakeTestActive(showShakeTestDialog)
        onDispose {
            controller.setShakeTestActive(false)
        }
    }

    // Foreground Accelerometer shake detection (paused while ShakeTestDialog is open)
    val latestSensitivity by rememberUpdatedState(uiState.state.settings.shakeSensitivity)
    val shakeEnabled = uiState.state.settings.shakeEnabled && !showShakeTestDialog

    DisposableEffect(context, shakeEnabled) {
        if (!shakeEnabled) {
            onDispose { }
        } else {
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
                    if (result.detected) {
                        controller.onShakeDetected()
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
    }

    SmartTasbeehScreenContent(
        uiState = uiState,
        onBack = onBack,
        onTapAnywhere = { controller.onScreenTap() },
        onSelectGoal = controller::selectGoal,
        onNextDhikr = controller::nextDhikr,
        onPreviousDhikr = controller::previousDhikr,
        onResetCount = controller::resetCount,
        onOpenSettings = { showSettingsSheet = true },
    )

    if (showSettingsSheet) {
        SmartTasbeehSettingsSheet(
            settings = uiState.state.settings,
            onDismiss = { showSettingsSheet = false },
            onToggleVolumeButton = controller::setVolumeButtonEnabled,
            onToggleShake = controller::setShakeEnabled,
            onChangeSensitivity = controller::setShakeSensitivity,
            onOpenShakeTest = { showShakeTestDialog = true },
            onToggleVibration = controller::setVibrationEnabled,
            onToggleAutoAdvance = controller::setAutoAdvanceEnabled,
            onToggleBackgroundMode = controller::setBackgroundModeEnabled,
        )
    }

    if (showShakeTestDialog) {
        ShakeTestDialog(
            sensitivity = uiState.state.settings.shakeSensitivity,
            onChangeSensitivity = controller::setShakeSensitivity,
            onShakeDetectedInTest = controller::triggerTestShakeVibration,
            onDismiss = { showShakeTestDialog = false },
        )
    }
}

/**
 * Pure stateless Smart Tasbeeh UI composable so it is straightforward to render and test.
 * Tapping anywhere on the main surface increments the centered counter by 1.
 */
@Composable
fun SmartTasbeehScreenContent(
    uiState: SmartTasbeehUiState,
    onBack: () -> Unit,
    onTapAnywhere: () -> Unit,
    onSelectGoal: (SmartTasbeehGoal) -> Unit,
    onNextDhikr: () -> Unit,
    onPreviousDhikr: () -> Unit,
    onResetCount: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state = uiState.state
    val settings = state.settings
    val tapHint = stringResource(R.string.smart_tasbeeh_tap_anywhere)

    var pulseActive by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.pulseSequence) {
        if (uiState.pulseSequence > 0L) {
            pulseActive = true
            delay(110L)
            pulseActive = false
        }
    }
    val counterScale by animateFloatAsState(
        targetValue = if (pulseActive) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "smart_tasbeeh_pulse_scale",
    )

    val targetCount = state.goal.targetCount
    val rawProgress = if (targetCount != null && targetCount > 0) {
        (state.currentCount.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 200),
        label = "smart_tasbeeh_ring",
    )

    // Entire screen surface is tappable to count +1
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .semantics {
                contentDescription = "$tapHint - ${uiState.currentDhikrText}: ${state.currentCount}"
            }
            .clickable(
                enabled = !state.isGoalReached,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = NoorGold.copy(alpha = 0.28f)),
                onClick = onTapAnywhere,
            )
            .testTag("smart_tasbeeh_tap_surface"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar + Goal selector
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("smart_tasbeeh_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_smart_tasbeeh_back),
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.smart_tasbeeh_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (settings.backgroundModeEnabled) {
                            Text(
                                text = stringResource(R.string.smart_tasbeeh_background_active_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("smart_tasbeeh_bg_badge"),
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("smart_tasbeeh_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.cd_smart_tasbeeh_settings),
                            tint = NoorGold,
                        )
                    }
                }

                // Target selector (33 / 100 / مفتوح)
                val goals = listOf(
                    SmartTasbeehGoal.THIRTY_THREE to stringResource(R.string.smart_tasbeeh_goal_33),
                    SmartTasbeehGoal.ONE_HUNDRED to stringResource(R.string.smart_tasbeeh_goal_100),
                    SmartTasbeehGoal.OPEN to stringResource(R.string.smart_tasbeeh_goal_open),
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_tasbeeh_goal_selector"),
                ) {
                    goals.forEachIndexed { index, (goal, label) ->
                        val tag = when (goal) {
                            SmartTasbeehGoal.THIRTY_THREE -> "smart_tasbeeh_goal_33"
                            SmartTasbeehGoal.ONE_HUNDRED -> "smart_tasbeeh_goal_100"
                            SmartTasbeehGoal.OPEN -> "smart_tasbeeh_goal_open"
                        }
                        SegmentedButton(
                            selected = state.goal == goal,
                            onClick = { onSelectGoal(goal) },
                            shape = SegmentedButtonDefaults.itemShape(index, goals.size),
                            modifier = Modifier.testTag(tag),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Center section: Current Dhikr with manual navigation + Large Centered Counter
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Current Dhikr card with manual Prev / Next arrows
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onPreviousDhikr,
                            enabled = uiState.dhikrPhrases.size > 1,
                            modifier = Modifier.testTag("smart_tasbeeh_prev_dhikr"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_smart_tasbeeh_prev),
                                tint = NoorGold,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (uiState.dhikrPhrases.isEmpty()) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = NoorGold,
                                )
                            } else {
                                Text(
                                    text = uiState.currentDhikrText,
                                    fontFamily = AmiriFontFamily,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("smart_tasbeeh_current_dhikr"),
                                )
                                Text(
                                    text = "${uiState.currentDhikrIndex + 1} / ${uiState.dhikrPhrases.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        IconButton(
                            onClick = onNextDhikr,
                            enabled = uiState.dhikrPhrases.size > 1,
                            modifier = Modifier.testTag("smart_tasbeeh_next_dhikr"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_smart_tasbeeh_next),
                                tint = NoorGold,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Huge Centered Counter Ring
                Box(
                    modifier = Modifier
                        .size(252.dp)
                        .scale(counterScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(NoorNavySurface, NoorNavyDeep),
                            ),
                        )
                        .testTag("smart_tasbeeh_counter_ring"),
                    contentAlignment = Alignment.Center,
                ) {
                    val emeraldAccent = MaterialTheme.colorScheme.tertiary
                    val ringColor = if (state.isGoalReached) emeraldAccent else NoorGold

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                    ) {
                        val strokeWidth = 11.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = if (targetCount == null) NoorGold.copy(alpha = 0.65f) else ringColor,
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = state.currentCount.toString(),
                            fontSize = 68.sp,
                            lineHeight = 72.sp,
                            fontWeight = FontWeight.Bold,
                            color = NoorGoldLight,
                            modifier = Modifier.testTag("smart_tasbeeh_count_text"),
                        )
                        Text(
                            text = if (targetCount != null) {
                                "/ $targetCount"
                            } else {
                                stringResource(R.string.smart_tasbeeh_goal_open_desc)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.testTag("smart_tasbeeh_goal_label"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Status / feedback badges
                AnimatedVisibility(visible = state.isGoalReached) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("smart_tasbeeh_goal_reached_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.smart_tasbeeh_goal_reached),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.lastAutoAdvancedFromDhikr != null && !state.isGoalReached) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NoorGold.copy(alpha = 0.16f),
                        modifier = Modifier.testTag("smart_tasbeeh_auto_advanced_badge"),
                    ) {
                        Text(
                            text = stringResource(R.string.smart_tasbeeh_auto_advanced_notice),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NoorGold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (state.currentCount == 0) {
                        stringResource(R.string.smart_tasbeeh_choose_goal_hint)
                    } else {
                        tapHint
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            // Bottom bar: Active input indicators + Reset button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (settings.volumeButtonEnabled) {
                        ActiveFeaturePill(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = "الصوت",
                            onClick = onOpenSettings,
                        )
                    }
                    if (settings.shakeEnabled) {
                        ActiveFeaturePill(
                            icon = Icons.Filled.Vibration,
                            label = "الهزة",
                            onClick = onOpenSettings,
                        )
                    }
                    if (settings.backgroundModeEnabled) {
                        ActiveFeaturePill(
                            icon = Icons.Filled.NotificationsActive,
                            label = "الخلفية",
                            onClick = onOpenSettings,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onResetCount,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("smart_tasbeeh_reset_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.smart_tasbeeh_reset))
                }
            }
        }
    }
}

@Composable
private fun ActiveFeaturePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NoorGold,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
