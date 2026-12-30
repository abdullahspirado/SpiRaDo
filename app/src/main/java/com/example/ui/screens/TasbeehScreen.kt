package com.example.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entities.TasbeehItemEntity
import com.example.data.local.entities.TasbeehLogEntity
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface

@Composable
fun TasbeehScreen(
    items: List<TasbeehItemEntity>,
    todayTotalCount: Int,
    recentLogs: List<TasbeehLogEntity>,
    hapticEnabled: Boolean,
    onToggleHaptic: (Boolean) -> Unit,
    onIncrement: (TasbeehItemEntity) -> Unit,
    onReset: (TasbeehItemEntity) -> Unit,
    onUpdateTarget: (TasbeehItemEntity, Int) -> Unit,
    onAddCustomPhrase: (String, Int) -> Unit,
    onDeleteCustomPhrase: ((Long) -> Unit)? = null,
    lastAddedItemId: Long? = null,
    onClearLastAddedItem: () -> Unit = {},
    onIncrementWithResult: ((TasbeehItemEntity, (Boolean) -> Unit) -> Unit)? = null,
    onOpenSmartTasbeeh: (() -> Unit)? = null,
    floatingTasbeehEnabled: Boolean = false,
    onToggleFloatingTasbeeh: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showOverlayPermissionDialog by rememberSaveable { mutableStateOf(false) }

    var selectedItemId by rememberSaveable { mutableLongStateOf(-1L) }
    var pendingAutoAdvanceItemId by remember { mutableStateOf<Long?>(null) }

    val latestItems by rememberUpdatedState(items)
    val latestOnReset by rememberUpdatedState(onReset)

    LaunchedEffect(lastAddedItemId, items) {
        if (lastAddedItemId != null && items.any { it.id == lastAddedItemId }) {
            pendingAutoAdvanceItemId = null
            selectedItemId = lastAddedItemId
            onClearLastAddedItem()
        }
    }

    LaunchedEffect(pendingAutoAdvanceItemId) {
        val finishedId = pendingAutoAdvanceItemId ?: return@LaunchedEffect
        delay(900L)
        val currentItems = latestItems
        val finishedIndex = currentItems.indexOfFirst { it.id == finishedId }
        val finishedItem = currentItems.getOrNull(finishedIndex)
        if (finishedItem != null) {
            latestOnReset(finishedItem)
            if (currentItems.size > 1) {
                val nextItem = currentItems[(finishedIndex + 1) % currentItems.size]
                if (nextItem.targetCount > 0 && nextItem.currentCount >= nextItem.targetCount) {
                    latestOnReset(nextItem)
                }
                selectedItemId = nextItem.id
            }
        }
        pendingAutoAdvanceItemId = null
    }

    val selectedItem = remember(items, selectedItemId) {
        items.firstOrNull { it.id == selectedItemId } ?: items.firstOrNull()
    }

    fun navigateRelative(delta: Int) {
        pendingAutoAdvanceItemId = null
        if (items.size <= 1) return
        val currentIndex = items.indexOfFirst { it.id == selectedItem?.id }.takeIf { it >= 0 } ?: 0
        val nextIndex = (currentIndex + delta + items.size) % items.size
        selectedItemId = items[nextIndex].id
    }

    var showResetDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAddPhraseDialog by remember { mutableStateOf(false) }
    var showCustomTargetDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("tasbeeh_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.tasbeeh_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${stringResource(R.string.tasbeeh_today_total_label)}: $todayTotalCount",
                            style = MaterialTheme.typography.labelLarge,
                            color = NoorGold,
                            modifier = Modifier.testTag("tasbeeh_today_total_text"),
                        )
                    }

                    FilterChip(
                        selected = hapticEnabled,
                        onClick = { onToggleHaptic(!hapticEnabled) },
                        modifier = Modifier.testTag("tasbeeh_haptic_toggle"),
                        label = {
                            Text(
                                text = stringResource(
                                    if (hapticEnabled) R.string.tasbeeh_haptic_on else R.string.tasbeeh_haptic_off,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (hapticEnabled) Icons.Filled.Vibration else Icons.Outlined.DoNotDisturbOn,
                                contentDescription = stringResource(R.string.cd_toggle_haptic),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NoorNavySurface,
                            selectedLabelColor = NoorGoldLight,
                            selectedLeadingIconColor = NoorGold,
                        ),
                    )
                }
            }

            if (onOpenSmartTasbeeh != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSmartTasbeeh)
                            .testTag("tasbeeh_open_smart_banner"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = NoorNavySurface),
                        border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.65f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sensors,
                                contentDescription = null,
                                tint = NoorGold,
                                modifier = Modifier.size(26.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.smart_tasbeeh_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = NoorGoldLight,
                                )
                                Text(
                                    text = stringResource(R.string.smart_tasbeeh_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NoorGoldLight.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }
            }

            if (onToggleFloatingTasbeeh != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tasbeeh_floating_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (floatingTasbeehEnabled) NoorGold else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                    text = stringResource(R.string.floating_tasbeeh_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.floating_tasbeeh_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = floatingTasbeehEnabled,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        onToggleFloatingTasbeeh(false)
                                    } else if (com.example.notifications.AdhanSystemStatusHelper.canDrawOverlays(context)) {
                                        onToggleFloatingTasbeeh(true)
                                    } else {
                                        showOverlayPermissionDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("tasbeeh_floating_switch"),
                            )
                        }
                    }
                }
            }

            // Phrase selector chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(items, key = { it.id }) { item ->
                        val isSelected = selectedItem?.id == item.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                pendingAutoAdvanceItemId = null
                                selectedItemId = item.id
                            },
                            modifier = Modifier.testTag("tasbeeh_phrase_chip_${item.id}"),
                            label = {
                                Text(
                                    text = item.phraseAr,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NoorNavySurface,
                                selectedLabelColor = NoorGoldLight,
                            ),
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { showAddPhraseDialog = true },
                            modifier = Modifier.testTag("tasbeeh_add_custom_button"),
                            label = { Text(stringResource(R.string.tasbeeh_add_custom)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = NoorGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }
            }

            if (selectedItem != null) {
                // Target presets row (33, 99, 100, Custom)
                item {
                    val presets = listOf(33, 99, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = selectedItem.targetCount == preset,
                                onClick = { onUpdateTarget(selectedItem, preset) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tasbeeh_target_$preset"),
                                label = {
                                    Text(
                                        text = preset.toString(),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                },
                            )
                        }
                        FilterChip(
                            selected = selectedItem.targetCount !in presets,
                            onClick = { showCustomTargetDialog = true },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("tasbeeh_target_custom"),
                            label = {
                                Text(
                                    text = if (selectedItem.targetCount !in presets) {
                                        "${selectedItem.targetCount}"
                                    } else {
                                        stringResource(R.string.tasbeeh_custom_target)
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            },
                        )
                    }
                }

                // Main Circular Bead Counter
                item {
                    TasbeehCounterHero(
                        item = selectedItem,
                        canDelete = onDeleteCustomPhrase != null && items.size > 1,
                        canNavigate = items.size > 1,
                        onPrevious = { navigateRelative(-1) },
                        onNext = { navigateRelative(1) },
                        onTap = {
                            val isAtTarget = selectedItem.targetCount > 0 &&
                                selectedItem.currentCount >= selectedItem.targetCount
                            if (isAtTarget || pendingAutoAdvanceItemId != null) {
                                return@TasbeehCounterHero
                            }
                            if (onIncrementWithResult != null) {
                                val willHitTarget = selectedItem.targetCount > 0 &&
                                    selectedItem.currentCount + 1 == selectedItem.targetCount
                                if (hapticEnabled && !willHitTarget) {
                                    triggerTasbeehHaptic(
                                        context = context,
                                        hapticFeedback = haptic,
                                        isMilestone = false,
                                    )
                                }
                                onIncrementWithResult(selectedItem) { reachedMilestone ->
                                    if (reachedMilestone) {
                                        if (hapticEnabled) {
                                            triggerTasbeehHaptic(
                                                context = context,
                                                hapticFeedback = haptic,
                                                isMilestone = true,
                                            )
                                        }
                                        pendingAutoAdvanceItemId = selectedItem.id
                                    }
                                }
                            } else {
                                val nextCount = selectedItem.currentCount + 1
                                val reachedMilestone = selectedItem.targetCount > 0 &&
                                    nextCount == selectedItem.targetCount
                                if (hapticEnabled) {
                                    triggerTasbeehHaptic(
                                        context = context,
                                        hapticFeedback = haptic,
                                        isMilestone = reachedMilestone,
                                    )
                                }
                                onIncrement(selectedItem)
                                if (reachedMilestone) {
                                    pendingAutoAdvanceItemId = selectedItem.id
                                }
                            }
                        },
                        onRequestReset = { showResetDialog = true },
                        onRequestDelete = { showDeleteDialog = true },
                    )
                }
            }

            // Recent logs card
            if (recentLogs.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tasbeeh_recent_logs_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = NoorGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.tasbeeh_recent_logs_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            val groupedByDateAndPhrase = remember(recentLogs) {
                                recentLogs.groupBy { it.dateIso to it.phraseAr }
                                    .entries
                                    .take(5)
                                    .map { (key, logs) ->
                                        Triple(key.first, key.second, logs.sumOf { it.countAdded })
                                    }
                            }

                            groupedByDateAndPhrase.forEach { (dateIso, phrase, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "$phrase ($dateIso)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "+$count",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NoorGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showOverlayPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayPermissionDialog = false },
            title = { Text(stringResource(R.string.floating_tasbeeh_perm_title)) },
            text = { Text(stringResource(R.string.floating_tasbeeh_perm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showOverlayPermissionDialog = false
                        com.example.notifications.AdhanSystemStatusHelper.openOverlayPermissionSettings(context)
                    },
                    modifier = Modifier.testTag("tasbeeh_floating_open_overlay_settings"),
                ) {
                    Text(stringResource(R.string.floating_tasbeeh_perm_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayPermissionDialog = false }) {
                    Text(stringResource(R.string.floating_tasbeeh_perm_cancel))
                }
            },
        )
    }

    if (showResetDialog && selectedItem != null) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.tasbeeh_reset_dialog_title)) },
            text = { Text(stringResource(R.string.tasbeeh_reset_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingAutoAdvanceItemId = null
                        onReset(selectedItem)
                        showResetDialog = false
                    },
                    modifier = Modifier.testTag("tasbeeh_confirm_reset_button"),
                ) {
                    Text(stringResource(R.string.tasbeeh_confirm_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.tasbeeh_cancel))
                }
            },
        )
    }

    if (showAddPhraseDialog) {
        AddCustomTasbeehDialog(
            onDismiss = { showAddPhraseDialog = false },
            onSave = { phrase, target ->
                onAddCustomPhrase(phrase, target)
                showAddPhraseDialog = false
            },
        )
    }

    if (showDeleteDialog && selectedItem != null && onDeleteCustomPhrase != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("حذف الذكر من المسبحة؟") },
            text = { Text("سيتم حذف «${selectedItem.phraseAr}» من قائمة المسبحة.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomPhrase(selectedItem.id)
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("tasbeeh_confirm_delete_button"),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.tasbeeh_cancel))
                }
            },
        )
    }

    if (showCustomTargetDialog && selectedItem != null) {
        CustomTargetDialog(
            initialTarget = selectedItem.targetCount,
            onDismiss = { showCustomTargetDialog = false },
            onSave = { newTarget ->
                onUpdateTarget(selectedItem, newTarget)
                showCustomTargetDialog = false
            },
        )
    }
}

@Composable
private fun TasbeehCounterHero(
    item: TasbeehItemEntity,
    canDelete: Boolean,
    canNavigate: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTap: () -> Unit,
    onRequestReset: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val reachedGoal = item.targetCount > 0 && item.currentCount >= item.targetCount
    val rawProgress = when {
        reachedGoal -> 1f
        item.targetCount > 0 -> (item.currentCount.toFloat() / item.targetCount.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 220),
        label = "tasbeeh_ring_progress",
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = item.phraseAr,
                fontFamily = AmiriFontFamily,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            val tapLabel = stringResource(R.string.tasbeeh_tap_hint)
            Box(
                modifier = Modifier
                    .size(236.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(NoorNavySurface, NoorNavyDeep),
                        ),
                    )
                    .semantics { contentDescription = "$tapLabel - ${item.phraseAr}: ${item.currentCount}" }
                    .clickable(
                        role = Role.Button,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = NoorGold),
                        onClick = onTap,
                    )
                    .testTag("tasbeeh_tap_button"),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    val strokeWidth = 10.dp.toPx()
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = NoorGold,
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
                        text = item.currentCount.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = NoorGoldLight,
                        modifier = Modifier.testTag("tasbeeh_count_text"),
                    )
                    Text(
                        text = "/ ${item.targetCount}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    Text(
                        text = tapLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }

            if (reachedGoal) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NoorGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("tasbeeh_goal_reached_badge"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = NoorGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.tasbeeh_target_reached),
                            style = MaterialTheme.typography.labelMedium,
                            color = NoorGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (canNavigate) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onPrevious,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tasbeeh_prev_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(stringResource(R.string.tasbeeh_prev_button))
                    }
                    OutlinedButton(
                        onClick = onNext,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tasbeeh_next_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Text(stringResource(R.string.tasbeeh_next_button))
                        Spacer(modifier = Modifier.size(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${stringResource(R.string.tasbeeh_all_time_label)}: ${item.totalAllTime}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("tasbeeh_all_time_text"),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canDelete) {
                        OutlinedButton(
                            onClick = onRequestDelete,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("tasbeeh_delete_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "حذف الذكر",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRequestReset,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tasbeeh_reset_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.tasbeeh_reset_button))
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomTasbeehDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var phrase by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("33") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tasbeeh_custom_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text(stringResource(R.string.tasbeeh_phrase_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tasbeeh_custom_phrase_input"),
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter(Char::isDigit).take(5) },
                    label = { Text(stringResource(R.string.tasbeeh_target_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tasbeeh_custom_target_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = phrase.trim()
                    val parsedTarget = targetText.toIntOrNull()?.coerceIn(1, 10_000) ?: 33
                    if (trimmed.isNotEmpty()) {
                        onSave(trimmed, parsedTarget)
                    }
                },
                enabled = phrase.trim().isNotEmpty(),
                modifier = Modifier.testTag("tasbeeh_custom_save_button"),
            ) {
                Text(stringResource(R.string.tasbeeh_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tasbeeh_cancel))
            }
        },
    )
}

@Composable
private fun CustomTargetDialog(
    initialTarget: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var targetText by remember { mutableStateOf(initialTarget.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tasbeeh_target_hint)) },
        text = {
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it.filter(Char::isDigit).take(5) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = targetText.toIntOrNull()?.coerceIn(1, 10_000)
                    if (parsed != null) onSave(parsed)
                },
                enabled = targetText.toIntOrNull() != null,
            ) {
                Text(stringResource(R.string.tasbeeh_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tasbeeh_cancel))
            }
        },
    )
}

private fun triggerTasbeehHaptic(
    context: Context,
    hapticFeedback: HapticFeedback,
    isMilestone: Boolean,
) {
    hapticFeedback.performHapticFeedback(
        if (isMilestone) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
    )
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (isMilestone) {
                    VibrationEffect.createWaveform(longArrayOf(0L, 40L, 60L, 55L), -1)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                } else {
                    VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (isMilestone) 65L else 18L)
            }
        }
    }
}
