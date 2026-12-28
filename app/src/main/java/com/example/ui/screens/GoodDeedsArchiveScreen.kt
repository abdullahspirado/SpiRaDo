package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import com.example.R
import com.example.domain.gooddeeds.ArchivedGoodDeedsMonth
import com.example.domain.gooddeeds.GoodDeedsArchiveEntry
import com.example.domain.gooddeeds.GoodDeedsFormatters
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.hoda.SafeDrawableImage

/**
 * Archive screen displaying completion ratios for the current month and previous months,
 * with expandable lists showing every completed goal, the exact date it was completed on,
 * and its optional reflection note. Strictly uses HodaTheme tokens and pure Arabic RTL.
 */
@Composable
fun GoodDeedsArchiveScreen(
    currentMonthArchive: ArchivedGoodDeedsMonth?,
    previousMonths: List<ArchivedGoodDeedsMonth>,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val spacing = HodaTheme.spacing

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("good_deeds_archive_screen"),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = spacing.xxl * 28)
                    .testTag("good_deeds_archive_list"),
                contentPadding = PaddingValues(
                    horizontal = spacing.xl,
                    vertical = spacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("good_deeds_archive_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.good_deeds_cd_archive_back),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Surface(
                            shape = HodaTheme.shapes.iconBox,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(spacing.minTouchTarget),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                SafeDrawableImage(
                                    resId = R.drawable.goals_3d,
                                    contentDescription = stringResource(R.string.good_deeds_cd_goals_icon),
                                    contentScale = ContentScale.Fit,
                                    maxDimensionPx = 256,
                                    modifier = Modifier.size(spacing.minTouchTarget - spacing.sm),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.good_deeds_archive_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Current month live summary
                if (currentMonthArchive != null) {
                    item {
                        Text(
                            text = stringResource(R.string.good_deeds_archive_current_month),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item {
                        ArchivedMonthCard(
                            month = currentMonthArchive,
                            initiallyExpanded = true,
                        )
                    }
                }

                // Previous months
                item {
                    Text(
                        text = stringResource(R.string.good_deeds_archive_previous_months),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (previousMonths.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("good_deeds_archive_empty"),
                            shape = HodaTheme.shapes.card,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.xl),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = HodaTheme.colors.MutedGold,
                                    modifier = Modifier.size(spacing.xxl),
                                )
                                Text(
                                    text = stringResource(R.string.good_deeds_archive_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(previousMonths, key = { it.monthKey }) { month ->
                        ArchivedMonthCard(
                            month = month,
                            initiallyExpanded = false,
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

@Composable
private fun ArchivedMonthCard(
    month: ArchivedGoodDeedsMonth,
    initiallyExpanded: Boolean,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors
    var expanded by rememberSaveable(month.monthKey) { mutableStateOf(initiallyExpanded) }
    val progress = if (month.totalGoals <= 0) {
        0f
    } else {
        (month.completedGoals.toFloat() / month.totalGoals.toFloat()).coerceIn(0f, 1f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("good_deeds_archive_month_${month.monthKey}"),
        shape = HodaTheme.shapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
        border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HodaTheme.shapes.card)
                    .clickable { expanded = !expanded }
                    .padding(spacing.xl),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = GoodDeedsFormatters.formatMonthKey(month.monthKey),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.good_deeds_month_progress_value,
                            GoodDeedsFormatters.toArabicDigits(month.completedGoals),
                            GoodDeedsFormatters.toArabicDigits(month.totalGoals),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = HodaTheme.shapes.capsule,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${GoodDeedsFormatters.toArabicDigits(month.completionPercent)}٪",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
                    )
                }
                Spacer(modifier = Modifier.size(spacing.sm))
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = colors.MutedGold,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xl)
                    .height(spacing.sm)
                    .clip(HodaTheme.shapes.capsule)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = progress)
                        .height(spacing.sm)
                        .clip(HodaTheme.shapes.capsule)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }

            Spacer(modifier = Modifier.height(spacing.md))

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = spacing.xl,
                            end = spacing.xl,
                            bottom = spacing.xl,
                        ),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    if (month.completedEntries.isEmpty()) {
                        Text(
                            text = stringResource(R.string.good_deeds_archive_no_completed_yet),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = spacing.xs),
                        )
                    } else {
                        month.completedEntries.forEach { entry ->
                            ArchivedEntryRow(entry = entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchivedEntryRow(entry: GoodDeedsArchiveEntry) {
    val spacing = HodaTheme.spacing
    Surface(
        shape = HodaTheme.shapes.chip,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("good_deeds_archive_entry_${entry.goalId}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(spacing.xl),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = entry.titleAr,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.size(spacing.xs))
                    Surface(
                        shape = HodaTheme.shapes.chip,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = entry.categoryNameAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.good_deeds_archive_done_on,
                        GoodDeedsFormatters.formatDateArabic(entry.completedDateIso),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entry.noteText.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.good_deeds_note_saved_prefix, entry.noteText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
