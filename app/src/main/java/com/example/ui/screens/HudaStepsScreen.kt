package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entities.HudaDailyStepEntity
import com.example.domain.huda.HudaCommitmentLevel
import com.example.domain.huda.HudaProgressSummary
import com.example.domain.huda.HudaStepCategory
import com.example.domain.huda.HudaStepStatus
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface

@Composable
fun HudaStepsScreen(
    todayDateIso: String,
    commitmentLevel: HudaCommitmentLevel,
    todaySteps: List<HudaDailyStepEntity>,
    historySteps: List<HudaDailyStepEntity>,
    progressSummary: HudaProgressSummary,
    feedbackMessage: String?,
    onBack: () -> Unit,
    onChangeCommitmentLevel: (HudaCommitmentLevel) -> Unit,
    onToggleComplete: (Long) -> Unit,
    onSwapStep: (Long) -> Unit,
    onPostponeStep: (Long) -> Unit,
    onSkipStep: (Long) -> Unit,
    onRestoreStep: (Long) -> Unit,
    onClearFeedback: () -> Unit = {},
) {
    DisposableEffect(Unit) {
        onDispose { onClearFeedback() }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val groupedHistory = remember(historySteps) {
        historySteps.groupBy { it.dateIso }.entries.toList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("huda_steps_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("huda_steps_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("huda_steps_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_huda_back),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.huda_steps_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.huda_steps_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                HudaProgressSummaryCard(
                    todayDateIso = todayDateIso,
                    summary = progressSummary,
                )
            }

            item {
                HudaCommitmentSelectorCard(
                    selectedLevel = commitmentLevel,
                    onSelectLevel = onChangeCommitmentLevel,
                )
            }

            item {
                AnimatedVisibility(visible = !feedbackMessage.isNullOrBlank()) {
                    feedbackMessage?.let { msg ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("huda_feedback_banner"),
                            shape = RoundedCornerShape(12.dp),
                            color = NoorNavySurface,
                            border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = NoorGoldLight,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("huda_tab_today"),
                    ) {
                        Text(
                            text = "${stringResource(R.string.huda_tab_today)} (${todaySteps.size})",
                            maxLines = 1,
                        )
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("huda_tab_history"),
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.huda_tab_history),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                if (todaySteps.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = stringResource(R.string.huda_empty_today),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(todaySteps, key = { it.id }) { step ->
                        HudaStepCard(
                            step = step,
                            onToggleComplete = { onToggleComplete(step.id) },
                            onSwapStep = { onSwapStep(step.id) },
                            onPostponeStep = { onPostponeStep(step.id) },
                            onSkipStep = { onSkipStep(step.id) },
                            onRestoreStep = { onRestoreStep(step.id) },
                        )
                    }
                }
            } else {
                if (groupedHistory.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = stringResource(R.string.huda_empty_history),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    groupedHistory.forEach { (dateIso, stepsOnDate) ->
                        item(key = "header_$dateIso") {
                            val completedOnDay = stepsOnDate.count { it.status == HudaStepStatus.COMPLETED.name }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (dateIso == todayDateIso) "اليوم • $dateIso" else dateIso,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NoorGold,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "المنجز: $completedOnDay من ${stepsOnDate.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(stepsOnDate, key = { "hist_${it.id}" }) { step ->
                            HudaHistoryRowCard(step = step)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudaProgressSummaryCard(
    todayDateIso: String,
    summary: HudaProgressSummary,
) {
    val todayFraction = if (summary.todayActiveTotal > 0) {
        (summary.todayCompleted.toFloat() / summary.todayActiveTotal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("huda_progress_summary_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NoorNavySurface),
        border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.huda_progress_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = NoorGoldLight,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = todayDateIso,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }

            Text(
                text = summary.encouragementAr,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
            )

            LinearProgressIndicator(
                progress = { todayFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = NoorGold,
                trackColor = Color.White.copy(alpha = 0.16f),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HudaStatPill(
                    label = stringResource(R.string.huda_stat_total_label),
                    value = "${summary.totalCompletedAllTime}",
                    testTag = "huda_stat_total_completed",
                    modifier = Modifier.weight(1f),
                )
                HudaStatPill(
                    label = stringResource(R.string.huda_stat_weekly_label),
                    value = "${summary.weeklyPercent}%",
                    testTag = "huda_stat_weekly_percent",
                    modifier = Modifier.weight(1f),
                )
                HudaStatPill(
                    label = stringResource(R.string.huda_stat_monthly_label),
                    value = "${summary.monthlyPercent}%",
                    testTag = "huda_stat_monthly_percent",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HudaStatPill(
    label: String,
    value: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.3f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = NoorGoldLight,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HudaCommitmentSelectorCard(
    selectedLevel: HudaCommitmentLevel,
    onSelectLevel: (HudaCommitmentLevel) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("huda_commitment_selector"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.huda_commitment_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val levels = HudaCommitmentLevel.entries
                levels.forEachIndexed { idx, level ->
                    SegmentedButton(
                        selected = selectedLevel == level,
                        onClick = { onSelectLevel(level) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = levels.size),
                        modifier = Modifier.testTag("huda_level_${level.name}"),
                    ) {
                        Text(
                            text = "${level.labelAr} (${level.dailyCount})",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
            Text(
                text = selectedLevel.descriptionAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HudaStepCard(
    step: HudaDailyStepEntity,
    onToggleComplete: () -> Unit,
    onSwapStep: () -> Unit,
    onPostponeStep: () -> Unit,
    onSkipStep: () -> Unit,
    onRestoreStep: () -> Unit,
) {
    val category = runCatching { HudaStepCategory.valueOf(step.category) }
        .getOrDefault(HudaStepCategory.FAITH)
    val status = runCatching { HudaStepStatus.valueOf(step.status) }
        .getOrDefault(HudaStepStatus.PENDING)

    val isCompleted = status == HudaStepStatus.COMPLETED
    val isDeferred = status == HudaStepStatus.POSTPONED || status == HudaStepStatus.SKIPPED

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("huda_step_card_${step.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isCompleted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                isDeferred -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (isCompleted) 1.5.dp else 1.dp,
            color = if (isCompleted) NoorGold else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = categoryIcon(category),
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = category.labelAr,
                        style = MaterialTheme.typography.labelMedium,
                        color = NoorGold,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = stringResource(R.string.huda_content_type_behavioral),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = step.titleAr,
                fontFamily = AmiriFontFamily,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("huda_step_title_${step.id}"),
            )

            Text(
                text = step.descriptionAr,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (status) {
                HudaStepStatus.PENDING -> {
                    Button(
                        onClick = onToggleComplete,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("huda_complete_btn_${step.id}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NoorNavySurface,
                            contentColor = NoorGoldLight,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = NoorGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.huda_mark_completed),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(
                            onClick = onSwapStep,
                            modifier = Modifier.testTag("huda_swap_btn_${step.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.huda_swap_step))
                        }
                        TextButton(
                            onClick = onPostponeStep,
                            modifier = Modifier.testTag("huda_postpone_btn_${step.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.huda_postpone_step))
                        }
                        TextButton(
                            onClick = onSkipStep,
                            modifier = Modifier.testTag("huda_skip_btn_${step.id}"),
                        ) {
                            Text(stringResource(R.string.huda_skip_step))
                        }
                    }
                }

                HudaStepStatus.COMPLETED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = stringResource(R.string.huda_completed_badge),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        OutlinedButton(
                            onClick = onToggleComplete,
                            modifier = Modifier.testTag("huda_undo_btn_${step.id}"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.huda_undo_completed))
                        }
                    }
                }

                HudaStepStatus.POSTPONED, HudaStepStatus.SKIPPED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (status == HudaStepStatus.POSTPONED) {
                                stringResource(R.string.huda_postponed_note)
                            } else {
                                stringResource(R.string.huda_skipped_note)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onRestoreStep,
                            modifier = Modifier.testTag("huda_restore_btn_${step.id}"),
                        ) {
                            Text(stringResource(R.string.huda_restore_step))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudaHistoryRowCard(step: HudaDailyStepEntity) {
    val category = runCatching { HudaStepCategory.valueOf(step.category) }
        .getOrDefault(HudaStepCategory.FAITH)
    val status = runCatching { HudaStepStatus.valueOf(step.status) }
        .getOrDefault(HudaStepStatus.PENDING)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("huda_history_card_${step.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = step.titleAr,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = category.labelAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (status == HudaStepStatus.COMPLETED) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ) {
                Text(
                    text = status.labelAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status == HudaStepStatus.COMPLETED) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private fun categoryIcon(category: HudaStepCategory): ImageVector = when (category) {
    HudaStepCategory.FAITH -> Icons.Filled.AutoAwesome
    HudaStepCategory.ETHICS -> Icons.Filled.Favorite
    HudaStepCategory.SOCIAL -> Icons.Filled.Groups
    HudaStepCategory.CHARITY -> Icons.Filled.VolunteerActivism
    HudaStepCategory.HABITS -> Icons.Filled.Tune
}
