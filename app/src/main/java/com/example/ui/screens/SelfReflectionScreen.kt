package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.entities.SelfReflectionEntity
import com.example.domain.reflection.ReflectionFocusArea
import com.example.domain.reflection.ReflectionQuestion
import com.example.domain.reflection.ReflectionQuestionCatalog
import com.example.domain.reflection.WeeklyReflectionSummary
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelfReflectionScreen(
    todayDateIso: String,
    todayReflection: SelfReflectionEntity?,
    allReflections: List<SelfReflectionEntity>,
    weeklySummary: WeeklyReflectionSummary,
    showWeeklySummary: Boolean,
    feedbackMessage: String?,
    onBack: () -> Unit,
    onToggleWeeklySummary: (Boolean) -> Unit,
    onSaveTodayReflection: (
        question: ReflectionQuestion,
        noteText: String,
        focusArea: ReflectionFocusArea?,
        nextWeekGoal: String,
    ) -> Unit,
    onUpdateHistoricalReflection: (
        reflectionId: Long,
        noteText: String,
        focusArea: ReflectionFocusArea?,
        nextWeekGoal: String,
    ) -> Unit,
    onDeleteReflection: (Long) -> Unit,
    onClearFeedback: () -> Unit = {},
) {
    DisposableEffect(Unit) {
        onDispose { onClearFeedback() }
    }

    val defaultQuestion = remember(todayDateIso) {
        ReflectionQuestionCatalog.defaultForDate(todayDateIso)
    }

    var currentQuestionId by rememberSaveable(todayDateIso) {
        mutableStateOf(todayReflection?.questionId ?: defaultQuestion.id)
    }
    var noteDraft by rememberSaveable(todayDateIso) {
        mutableStateOf(todayReflection?.noteText.orEmpty())
    }
    var selectedFocusArea by rememberSaveable(todayDateIso) {
        mutableStateOf<ReflectionFocusArea?>(
            if (todayReflection != null) {
                parseOptionalFocusArea(todayReflection.focusArea)
            } else {
                defaultQuestion.suggestedFocusArea
            },
        )
    }
    var nextWeekGoalDraft by rememberSaveable(todayDateIso) {
        mutableStateOf(todayReflection?.nextWeekGoal.orEmpty())
    }
    var isDirty by rememberSaveable(todayDateIso) { mutableStateOf(false) }

    // Sync editor from Room only when the user does not have unsaved local edits
    LaunchedEffect(todayDateIso, todayReflection?.id, todayReflection?.updatedAtEpochMs) {
        if (!isDirty && todayReflection != null && todayReflection.dateIso == todayDateIso) {
            currentQuestionId = todayReflection.questionId
            noteDraft = todayReflection.noteText
            selectedFocusArea = parseOptionalFocusArea(todayReflection.focusArea)
            nextWeekGoalDraft = todayReflection.nextWeekGoal
        }
    }

    val activeQuestion = remember(currentQuestionId) {
        ReflectionQuestionCatalog.findById(currentQuestionId) ?: defaultQuestion
    }

    var editingEntry by remember { mutableStateOf<SelfReflectionEntity?>(null) }
    var deletingEntry by remember { mutableStateOf<SelfReflectionEntity?>(null) }
    val focusManager = LocalFocusManager.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("self_reflection_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("self_reflection_list"),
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
                        modifier = Modifier.testTag("reflection_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_reflection_back),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.reflection_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.reflection_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Explicit Local-Only Privacy Banner
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_privacy_badge"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = NoorGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.reflection_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Today's Daily Reflective Question + Free-form Private Editor
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_question_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.55f)),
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
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NoorNavySurface,
                            ) {
                                Text(
                                    text = stringResource(R.string.reflection_content_type_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NoorGoldLight,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = todayDateIso,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        AnimatedContent(
                            targetState = activeQuestion,
                            label = "reflection_question_transition",
                        ) { question ->
                            Text(
                                text = question.textAr,
                                fontFamily = AmiriFontFamily,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("reflection_question_text"),
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val next = ReflectionQuestionCatalog.nextAfter(currentQuestionId)
                                currentQuestionId = next.id
                                if (todayReflection == null && !isDirty) {
                                    selectedFocusArea = next.suggestedFocusArea
                                } else if (todayReflection != null) {
                                    isDirty = true
                                }
                            },
                            modifier = Modifier.testTag("reflection_change_question_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.6f)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = NoorGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.reflection_change_question))
                        }

                        HorizontalDivider()

                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = {
                                noteDraft = it
                                isDirty = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reflection_note_input"),
                            label = { Text(stringResource(R.string.reflection_note_label)) },
                            placeholder = { Text(stringResource(R.string.reflection_note_hint)) },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                        )

                        Text(
                            text = stringResource(R.string.reflection_focus_area_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ReflectionFocusArea.entries.forEach { area ->
                                FilterChip(
                                    selected = selectedFocusArea == area,
                                    onClick = {
                                        selectedFocusArea = if (selectedFocusArea == area) null else area
                                        isDirty = true
                                    },
                                    modifier = Modifier.testTag("reflection_focus_${area.name}"),
                                    label = { Text(area.labelAr, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = nextWeekGoalDraft,
                            onValueChange = {
                                nextWeekGoalDraft = it
                                isDirty = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reflection_goal_input"),
                            label = { Text(stringResource(R.string.reflection_next_week_goal_label)) },
                            placeholder = { Text(stringResource(R.string.reflection_next_week_goal_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                        )

                        Button(
                            onClick = {
                                if (noteDraft.isNotBlank() || nextWeekGoalDraft.isNotBlank()) {
                                    focusManager.clearFocus()
                                    isDirty = false
                                    onSaveTodayReflection(
                                        activeQuestion,
                                        noteDraft,
                                        selectedFocusArea,
                                        nextWeekGoalDraft,
                                    )
                                }
                            },
                            enabled = noteDraft.isNotBlank() || nextWeekGoalDraft.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("reflection_save_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NoorNavySurface,
                                contentColor = NoorGoldLight,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Save,
                                contentDescription = null,
                                tint = NoorGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = stringResource(
                                    if (todayReflection != null) {
                                        R.string.reflection_update_button
                                    } else {
                                        R.string.reflection_save_button
                                    },
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(visible = !feedbackMessage.isNullOrBlank()) {
                    feedbackMessage?.let { msg ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reflection_feedback_banner"),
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

            // Optional Weekly Reflection Summary (strictly factual, zero psychological inference)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_weekly_summary_section"),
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.reflection_weekly_summary_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.reflection_weekly_summary_optional_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = showWeeklySummary,
                                onCheckedChange = onToggleWeeklySummary,
                                modifier = Modifier.testTag("reflection_weekly_summary_toggle"),
                            )
                        }

                        AnimatedVisibility(visible = showWeeklySummary) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reflection_weekly_summary_card"),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                HorizontalDivider()
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = NoorNavySurface,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.reflection_weekly_days_label),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "${weeklySummary.daysUsedInWeek} / 7",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = NoorGoldLight,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.testTag("reflection_weekly_days_count"),
                                        )
                                    }
                                }

                                if (weeklySummary.topFocusAreas.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.reflection_weekly_focus_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        weeklySummary.topFocusAreas.take(3).forEach { (area, count) ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                            ) {
                                                Text(
                                                    text = "${area.labelAr} ($count)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                if (weeklySummary.nextWeekGoals.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.reflection_weekly_goals_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    weeklySummary.nextWeekGoals.forEach { (dateIso, goalText) ->
                                        Text(
                                            text = "• $goalText ($dateIso)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.reflection_weekly_disclaimer),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // History by Date
            item {
                Text(
                    text = "${stringResource(R.string.reflection_history_title)} (${allReflections.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (allReflections.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = stringResource(R.string.reflection_empty_history),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else {
                items(allReflections, key = { it.id }) { entry ->
                    val focusArea = parseOptionalFocusArea(entry.focusArea)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reflection_history_card_${entry.id}"),
                        shape = RoundedCornerShape(16.dp),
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
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (entry.dateIso == todayDateIso) {
                                        stringResource(R.string.reflection_today_date_format, entry.dateIso)
                                    } else {
                                        entry.dateIso
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NoorGold,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            focusManager.clearFocus()
                                            editingEntry = entry
                                        },
                                        modifier = Modifier.testTag("reflection_edit_btn_${entry.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = stringResource(R.string.reflection_edit_button),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            focusManager.clearFocus()
                                            deletingEntry = entry
                                        },
                                        modifier = Modifier.testTag("reflection_delete_btn_${entry.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = stringResource(R.string.reflection_delete_button),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = entry.questionTextAr,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (entry.noteText.isNotBlank()) {
                                Text(
                                    text = entry.noteText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("reflection_history_note_${entry.id}"),
                                )
                            }

                            focusArea?.let { area ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        text = area.labelAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            if (entry.nextWeekGoal.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.reflection_next_goal_prefix, entry.nextWeekGoal),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NoorGold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingEntry?.let { entry ->
        EditReflectionDialog(
            entry = entry,
            onDismiss = { editingEntry = null },
            onSave = { updatedNote, updatedFocus, updatedGoal ->
                if (entry.dateIso == todayDateIso) {
                    isDirty = false
                }
                onUpdateHistoricalReflection(entry.id, updatedNote, updatedFocus, updatedGoal)
                editingEntry = null
            },
        )
    }

    deletingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingEntry = null },
            title = { Text(stringResource(R.string.reflection_delete_dialog_title)) },
            text = { Text(stringResource(R.string.reflection_delete_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReflection(entry.id)
                        if (entry.dateIso == todayDateIso) {
                            noteDraft = ""
                            nextWeekGoalDraft = ""
                            isDirty = false
                        }
                        deletingEntry = null
                    },
                    modifier = Modifier.testTag("reflection_delete_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.reflection_delete_button),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEntry = null }) {
                    Text(stringResource(R.string.tasbeeh_cancel))
                }
            },
        )
    }
}

@Composable
private fun EditReflectionDialog(
    entry: SelfReflectionEntity,
    onDismiss: () -> Unit,
    onSave: (String, ReflectionFocusArea?, String) -> Unit,
) {
    var editedNote by remember(entry.id) { mutableStateOf(entry.noteText) }
    var editedGoal by remember(entry.id) { mutableStateOf(entry.nextWeekGoal) }
    var editedFocus by remember(entry.id) {
        mutableStateOf(parseOptionalFocusArea(entry.focusArea))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 520.dp)
                .testTag("reflection_edit_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.reflection_edit_dialog_title)} (${entry.dateIso})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = entry.questionTextAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = editedNote,
                    onValueChange = { editedNote = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_edit_note_input"),
                    label = { Text(stringResource(R.string.reflection_note_label)) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = editedGoal,
                    onValueChange = { editedGoal = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_edit_goal_input"),
                    label = { Text(stringResource(R.string.reflection_next_week_goal_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReflectionFocusArea.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            pair.forEach { area ->
                                FilterChip(
                                    selected = editedFocus == area,
                                    onClick = {
                                        editedFocus = if (editedFocus == area) null else area
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reflection_edit_focus_${area.name}"),
                                    label = {
                                        Text(
                                            text = area.labelAr,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.tasbeeh_cancel))
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Button(
                        onClick = { onSave(editedNote, editedFocus, editedGoal) },
                        enabled = editedNote.isNotBlank() || editedGoal.isNotBlank(),
                        modifier = Modifier.testTag("reflection_edit_save_button"),
                    ) {
                        Text(stringResource(R.string.tasbeeh_save))
                    }
                }
            }
        }
    }
}

private fun parseOptionalFocusArea(name: String): ReflectionFocusArea? {
    if (name.isBlank()) return null
    return runCatching { ReflectionFocusArea.valueOf(name) }.getOrNull()
}
