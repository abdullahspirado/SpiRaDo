package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.gooddeeds.GoodDeedsDaySnapshot
import com.example.domain.gooddeeds.GoodDeedsFormatters
import com.example.domain.gooddeeds.GoodDeedsPlanner
import com.example.domain.gooddeeds.MonthlyGoodDeedGoal
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaOrnamentDivider
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.hoda.SafeDrawableImage

/**
 * Transformed «وقفة مع النفس» screen: monthly good deeds goals powered by `assets/hoda_good_deeds.json`.
 * - Shows monthly progress bar (e.g., ٢٤ من ٦٠) and consecutive-days streak counter.
 * - Shows strictly 2 focused goal cards per day, each with title, how_to line, small category chip,
 *   "تم" button, and an optional "اكتب حصل إيه" note stored directly with the goal in DataStore.
 * - Unfinished goals from past days roll over automatically and wait safely in the postponed queue.
 * - Pure Arabic RTL using HodaTheme tokens exclusively.
 */
@Composable
fun GoodDeedsScreen(
    snapshot: GoodDeedsDaySnapshot?,
    onBack: () -> Unit,
    onOpenArchive: () -> Unit,
    onCompleteGoal: (goalId: String, noteText: String) -> Unit,
    onUndoGoal: (goalId: String) -> Unit,
    onSaveNote: (goalId: String, noteText: String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val spacing = HodaTheme.spacing
    var showPostponedQueue by rememberSaveable { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("good_deeds_screen"),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (snapshot == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = spacing.xxl * 28)
                        .testTag("good_deeds_list"),
                    contentPadding = PaddingValues(
                        horizontal = spacing.xl,
                        vertical = spacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    // Header with goals_3d icon and Archive button
                    item {
                        GoodDeedsHeader(
                            monthKey = snapshot.monthKey,
                            onBack = onBack,
                            onOpenArchive = onOpenArchive,
                        )
                    }

                    // Monthly progress & streak hero card
                    item {
                        GoodDeedsSummaryHeroCard(
                            snapshot = snapshot,
                            showPostponedQueue = showPostponedQueue,
                            onTogglePostponedQueue = { showPostponedQueue = !showPostponedQueue },
                        )
                    }

                    // Month completed celebration
                    if (snapshot.monthCompletedCount >= snapshot.monthTotalCount && snapshot.monthTotalCount > 0) {
                        item {
                            GoodDeedsCompletionBanner(
                                title = stringResource(R.string.good_deeds_month_complete_title),
                                body = stringResource(R.string.good_deeds_day_complete_body),
                            )
                        }
                    } else if (snapshot.completedTodayCount >= GoodDeedsPlanner.DAILY_GOAL_COUNT) {
                        item {
                            GoodDeedsCompletionBanner(
                                title = stringResource(R.string.good_deeds_day_complete_title),
                                body = stringResource(
                                    if (snapshot.totalUnfinishedCarriedCount > 0) {
                                        R.string.good_deeds_day_complete_with_postponed
                                    } else {
                                        R.string.good_deeds_day_complete_body
                                    },
                                ),
                            )
                        }
                    }

                    // Section title for today's 2 goals
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.good_deeds_today_section),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CALENDAR_MONTH,
                                    contentDescription = null,
                                    size = 22.dp,
                                )
                                Text(
                                    text = GoodDeedsFormatters.formatDateArabic(snapshot.todayDateIso),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Strictly 2 daily goal cards (plus any additional completed today)
                    items(snapshot.displayedGoals, key = { it.id }) { goal ->
                        GoodDeedGoalCard(
                            goal = goal,
                            onComplete = { note -> onCompleteGoal(goal.id, note) },
                            onUndo = { onUndoGoal(goal.id) },
                            onSaveNote = { note -> onSaveNote(goal.id, note) },
                        )
                    }

                    // Collapsible postponed queue (so default screen stays focused on strictly 2 cards)
                    if (snapshot.queuedPostponedGoals.isNotEmpty() && showPostponedQueue) {
                        item {
                            Text(
                                text = stringResource(R.string.good_deeds_postponed_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = spacing.xs)
                                    .testTag("good_deeds_postponed_section"),
                            )
                        }
                        items(snapshot.queuedPostponedGoals, key = { "queued_${it.id}" }) { goal ->
                            GoodDeedGoalCard(
                                goal = goal,
                                onComplete = { note -> onCompleteGoal(goal.id, note) },
                                onUndo = { onUndoGoal(goal.id) },
                                onSaveNote = { note -> onSaveNote(goal.id, note) },
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(spacing.sm))
                    }
                }
            }
        }
    }
}

@Composable
private fun GoodDeedsHeader(
    monthKey: String,
    onBack: () -> Unit,
    onOpenArchive: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("good_deeds_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("good_deeds_back_button"),
        ) {
            HodaAssetIcon(
                assetName = Hoda3DIcons.BACK_ARROW,
                contentDescription = stringResource(R.string.cd_reflection_back),
                size = 24.dp,
            )
        }
        Surface(
            shape = HodaTheme.shapes.iconBox,
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = spacing.cardElevation,
            modifier = Modifier.size(spacing.minTouchTarget),
        ) {
            Box(contentAlignment = Alignment.Center) {
                SafeDrawableImage(
                    resId = R.drawable.goals_3d,
                    contentDescription = stringResource(R.string.good_deeds_cd_goals_icon),
                    contentScale = ContentScale.Fit,
                    maxDimensionPx = 256,
                    modifier = Modifier
                        .size(spacing.minTouchTarget - spacing.sm)
                        .testTag("good_deeds_header_icon"),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = stringResource(R.string.reflection_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.good_deeds_screen_subtitle,
                    GoodDeedsFormatters.formatMonthKey(monthKey),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(
            onClick = onOpenArchive,
            shape = HodaTheme.shapes.capsule,
            contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.xs),
            modifier = Modifier
                .height(spacing.minTouchTarget)
                .testTag("good_deeds_open_archive_button"),
        ) {
            HodaAssetIcon(
                assetName = Hoda3DIcons.HISTORY_CLOCK,
                contentDescription = null,
                size = 18.dp,
            )
            Spacer(modifier = Modifier.size(spacing.xs))
            Text(
                text = stringResource(R.string.good_deeds_archive_button),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
    HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f))
}

@Composable
private fun GoodDeedsSummaryHeroCard(
    snapshot: GoodDeedsDaySnapshot,
    showPostponedQueue: Boolean,
    onTogglePostponedQueue: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors
    val targetFraction = if (snapshot.monthTotalCount <= 0) {
        0f
    } else {
        (snapshot.monthCompletedCount.toFloat() / snapshot.monthTotalCount.toFloat()).coerceIn(0f, 1f)
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 360),
        label = "good_deeds_month_progress",
    )

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("good_deeds_summary_card"),
        backgroundBrush = Brush.linearGradient(
            colors = listOf(colors.PrimaryEmerald, colors.EmeraldGradientLight),
        ),
        isOnDarkSurface = true,
        elevation = spacing.heroElevation,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xl),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = stringResource(R.string.good_deeds_month_progress_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.OnEmeraldMuted,
                        )
                        Text(
                            text = stringResource(
                                R.string.good_deeds_month_progress_value,
                                GoodDeedsFormatters.toArabicDigits(snapshot.monthCompletedCount),
                                GoodDeedsFormatters.toArabicDigits(snapshot.monthTotalCount),
                            ),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.OnEmerald,
                            modifier = Modifier.testTag("good_deeds_month_progress_text"),
                        )
                    }
                    Surface(
                        shape = HodaTheme.shapes.capsule,
                        color = colors.OnEmerald.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "${GoodDeedsFormatters.toArabicDigits(snapshot.monthCompletionPercent)}٪",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.MutedGoldSoft,
                            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
                        )
                    }
                }

                // Smooth progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spacing.sm)
                        .clip(HodaTheme.shapes.capsule)
                        .background(colors.OnEmerald.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = animatedFraction)
                            .height(spacing.sm)
                            .clip(HodaTheme.shapes.capsule)
                            .background(colors.MutedGold),
                    )
                }

                // Ornamental calm gold divider
                HodaOrnamentDivider(
                    color = colors.MutedGold.copy(alpha = 0.55f),
                    diamondColor = colors.MutedGold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.STREAK_FLAME,
                            contentDescription = null,
                            size = 24.dp,
                        )
                        Column {
                            Text(
                                text = stringResource(
                                    R.string.good_deeds_streak_label,
                                    GoodDeedsFormatters.toArabicDigits(snapshot.streakDays),
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.OnEmerald,
                                modifier = Modifier.testTag("good_deeds_streak_text"),
                            )
                            Text(
                                text = stringResource(R.string.good_deeds_streak_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.OnEmeraldMuted,
                            )
                        }
                    }

                    if (snapshot.totalUnfinishedCarriedCount > 0) {
                        Surface(
                            shape = HodaTheme.shapes.capsule,
                            color = colors.OnEmerald.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(HodaTheme.shapes.capsule)
                                .clickable(onClick = onTogglePostponedQueue)
                                .testTag("good_deeds_postponed_badge"),
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = spacing.md,
                                    vertical = spacing.sm,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.good_deeds_postponed_badge,
                                        GoodDeedsFormatters.toArabicDigits(snapshot.totalUnfinishedCarriedCount),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.OnEmerald,
                                )
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CHEVRON_DOWN,
                                    contentDescription = null,
                                    size = 18.dp,
                                    modifier = if (showPostponedQueue) {
                                        Modifier.graphicsLayer { rotationZ = 180f }
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoodDeedsCompletionBanner(
    title: String,
    body: String,
) {
    val spacing = HodaTheme.spacing
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("good_deeds_day_complete_banner"),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        elevation = spacing.cardElevation,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            HodaAssetIcon(
                assetName = Hoda3DIcons.CHECK,
                contentDescription = null,
                size = 26.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun GoodDeedGoalCard(
    goal: MonthlyGoodDeedGoal,
    onComplete: (String) -> Unit,
    onUndo: () -> Unit,
    onSaveNote: (String) -> Unit,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors
    var draftNote by remember(goal.id) { mutableStateOf(goal.noteText) }
    LaunchedEffect(goal.noteText) {
        if (goal.noteText != draftNote && draftNote.isEmpty()) {
            draftNote = goal.noteText
        }
    }
    var noteExpanded by rememberSaveable(goal.id) { mutableStateOf(goal.noteText.isNotBlank()) }
    val hasUnsavedChanges = draftNote.trim() != goal.noteText.trim()

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("good_deed_card_${goal.id}"),
        containerColor = if (goal.isCompleted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        elevation = spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Category chip + optional postponed tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = HodaTheme.shapes.chip,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("good_deed_category_${goal.id}"),
                ) {
                    Text(
                        text = goal.categoryNameAr,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
                    )
                }
                if (goal.isCarriedOver && goal.carriedOverFromDateIso != null) {
                    Surface(
                        shape = HodaTheme.shapes.chip,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.HISTORY_CLOCK,
                                contentDescription = null,
                                size = 16.dp,
                            )
                            Text(
                                text = stringResource(
                                    R.string.good_deeds_postponed_from_prefix,
                                    GoodDeedsFormatters.formatDateArabic(goal.carriedOverFromDateIso),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            // Title & how_to
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = goal.titleAr,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = goal.howToAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Action row: "تم" button (or done status + undo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (goal.isCompleted) {
                    Surface(
                        shape = HodaTheme.shapes.capsule,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(spacing.minTouchTarget),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.CHECK,
                                contentDescription = null,
                                size = 22.dp,
                            )
                            Spacer(modifier = Modifier.size(spacing.sm))
                            Text(
                                text = stringResource(R.string.good_deeds_done_button),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    TextButton(
                        onClick = onUndo,
                        modifier = Modifier
                            .height(spacing.minTouchTarget)
                            .testTag("good_deed_undo_button_${goal.id}"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.RESET,
                            contentDescription = null,
                            size = 18.dp,
                        )
                        Spacer(modifier = Modifier.size(spacing.xs))
                        Text(text = stringResource(R.string.good_deeds_undo_button))
                    }
                } else {
                    Button(
                        onClick = { onComplete(draftNote) },
                        shape = HodaTheme.shapes.capsule,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(spacing.minTouchTarget)
                            .testTag("good_deed_done_button_${goal.id}"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.CHECK,
                            contentDescription = null,
                            size = 22.dp,
                        )
                        Spacer(modifier = Modifier.size(spacing.sm))
                        Text(
                            text = stringResource(R.string.good_deeds_done_button),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // Optional "اكتب حصل إيه" note toggle & input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HodaTheme.shapes.chip)
                    .clickable { noteExpanded = !noteExpanded }
                    .padding(vertical = spacing.xs)
                    .testTag("good_deed_note_toggle_${goal.id}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (goal.noteText.isNotBlank() && !noteExpanded) {
                        stringResource(R.string.good_deeds_note_saved_prefix, goal.noteText)
                    } else {
                        stringResource(R.string.good_deeds_note_label)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (noteExpanded) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                HodaAssetIcon(
                    assetName = Hoda3DIcons.CHEVRON_DOWN,
                    contentDescription = null,
                    size = 20.dp,
                    modifier = if (noteExpanded) Modifier.graphicsLayer { rotationZ = 180f } else Modifier,
                )
            }

            AnimatedVisibility(visible = noteExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = draftNote,
                        onValueChange = { draftNote = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.good_deeds_note_hint),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        singleLine = true,
                        shape = HodaTheme.shapes.chip,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("good_deed_note_input_${goal.id}"),
                    )
                    IconButton(
                        onClick = { onSaveNote(draftNote) },
                        enabled = hasUnsavedChanges,
                        modifier = Modifier.testTag("good_deed_note_save_${goal.id}"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.CHECK,
                            contentDescription = stringResource(R.string.good_deeds_note_save_cd),
                            size = 24.dp,
                            modifier = if (hasUnsavedChanges) Modifier else Modifier.alpha(0.38f),
                        )
                    }
                }
            }
        }
    }
}
