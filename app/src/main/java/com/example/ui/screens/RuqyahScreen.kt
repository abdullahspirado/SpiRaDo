package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.RuqyahRepository
import com.example.domain.ruqyah.RuqyahAudioTrack
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.domain.ruqyah.RuqyahRepeatStages
import com.example.domain.ruqyah.RuqyahRepeatState
import com.example.notifications.RuqyahPlaybackService
import com.example.notifications.RuqyahPlaybackStatus
import com.example.ui.theme.hoda.AmiriQuranFontFamily
import com.example.ui.theme.hoda.HodaTheme

/**
 * Unified Hoda Ruqyah screen containing strictly authentic, fixed Quran & Sunnah texts
 * grouped into three clear headings:
 * - آيات الرقية
 * - رقية النبي صلى الله عليه وسلم
 * - أدعية الشفاء
 * Styled exclusively with [HodaTheme] tokens and pure Arabic RTL.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuqyahScreen(
    readItems: List<RuqyahReadItem>,
    isReadLoading: Boolean,
    audioCatalog: RuqyahCatalogState,
    fontSizeSp: Int,
    onChangeFontSizeSp: (Int) -> Unit,
    onBack: () -> Unit,
    overridePlaybackStatus: RuqyahPlaybackStatus? = null,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val spacing = HodaTheme.spacing
    val liveStatus by RuqyahPlaybackService.status.collectAsState()
    val playbackStatus = overridePlaybackStatus ?: liveStatus

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = مقروء, 1 = مسموع
    val repeatStates = remember { mutableStateMapOf<String, RuqyahRepeatState>() }
    var selectedReciterId by rememberSaveable { mutableStateOf<String?>(null) }
    var repeatEnabled by rememberSaveable { mutableStateOf(playbackStatus.repeatEnabled) }

    val resolvedReciter = audioCatalog.reciters.firstOrNull { it.id == selectedReciterId }
        ?: audioCatalog.reciters.firstOrNull()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    title = {
                        Text(
                            text = stringResource(R.string.ruqyah_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("ruqyah_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_button),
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = spacing.xxl * 28)
                        .testTag("ruqyah_screen"),
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.xl, vertical = spacing.sm),
                    ) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag("ruqyah_tab_read"),
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(spacing.lg),
                                )
                            },
                        ) {
                            Text(stringResource(R.string.ruqyah_tab_read), maxLines = 1)
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag("ruqyah_tab_audio"),
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Headphones,
                                    contentDescription = null,
                                    modifier = Modifier.size(spacing.lg),
                                )
                            },
                        ) {
                            Text(stringResource(R.string.ruqyah_tab_audio), maxLines = 1)
                        }
                    }

                    if (selectedTab == 0) {
                        RuqyahReadSection(
                            items = readItems,
                            isLoading = isReadLoading,
                            fontSizeSp = fontSizeSp,
                            repeatStates = repeatStates,
                            onChangeFontSizeSp = onChangeFontSizeSp,
                            onIncrementItem = { item ->
                                val stages = RuqyahRepeatStages.resolveStages(item)
                                val current = repeatStates[item.id] ?: RuqyahRepeatState()
                                if (!current.isCompleted) {
                                    repeatStates[item.id] = RuqyahRepeatStages.increment(current, stages)
                                }
                            },
                            onResetItem = { item ->
                                repeatStates[item.id] = RuqyahRepeatStages.reset()
                            },
                        )
                    } else {
                        RuqyahAudioSection(
                            catalog = audioCatalog,
                            selectedReciterId = resolvedReciter?.id,
                            repeatEnabled = repeatEnabled,
                            playbackStatus = playbackStatus,
                            onSelectReciter = { selectedReciterId = it },
                            onToggleRepeat = { enabled ->
                                repeatEnabled = enabled
                                if (playbackStatus.isPlaying || playbackStatus.isPaused) {
                                    RuqyahPlaybackService.setRepeat(context, enabled)
                                }
                            },
                            onPlayTrack = { track ->
                                RuqyahPlaybackService.playTrack(
                                    context = context,
                                    trackId = track.id,
                                    reciterId = track.reciterId,
                                    titleAr = track.titleAr,
                                    reciterNameAr = track.reciterNameAr,
                                    assetPath = track.assetPath,
                                    repeatEnabled = repeatEnabled,
                                )
                            },
                            onTogglePause = { RuqyahPlaybackService.togglePause(context) },
                            onStop = { RuqyahPlaybackService.stop(context) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuqyahReadSection(
    items: List<RuqyahReadItem>,
    isLoading: Boolean,
    fontSizeSp: Int,
    repeatStates: Map<String, RuqyahRepeatState>,
    onChangeFontSizeSp: (Int) -> Unit,
    onIncrementItem: (RuqyahReadItem) -> Unit,
    onResetItem: (RuqyahReadItem) -> Unit,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors

    // Group authentic fixed texts strictly into the 3 required clear headings in canonical order.
    val groupedSections = remember(items) {
        val canonicalOrder = listOf(
            RuqyahRepository.SECTION_VERSES,
            RuqyahRepository.SECTION_PROPHETIC,
            RuqyahRepository.SECTION_HEALING,
        )
        val byCategory = items.groupBy { it.categoryAr }
        buildList {
            canonicalOrder.forEach { sectionTitle ->
                val sectionItems = byCategory[sectionTitle].orEmpty()
                if (sectionItems.isNotEmpty()) add(sectionTitle to sectionItems)
            }
            byCategory.forEach { (category, sectionItems) ->
                if (category !in canonicalOrder && sectionItems.isNotEmpty()) {
                    add(category to sectionItems)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ruqyah_read_list"),
        contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = HodaTheme.shapes.chip,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
                border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ruqyah_font_size_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        IconButton(
                            onClick = { onChangeFontSizeSp((fontSizeSp - 2).coerceAtLeast(16)) },
                            modifier = Modifier.testTag("ruqyah_font_decrease"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = stringResource(R.string.ruqyah_font_decrease_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "$fontSizeSp",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("ruqyah_font_size_value"),
                        )
                        IconButton(
                            onClick = { onChangeFontSizeSp((fontSizeSp + 2).coerceAtMost(36)) },
                            modifier = Modifier.testTag("ruqyah_font_increase"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.ruqyah_font_increase_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.xxl),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            groupedSections.forEach { (sectionTitle, sectionItems) ->
                item(key = "section_$sectionTitle") {
                    RuqyahSectionHeader(
                        title = sectionTitle,
                        testTag = when (sectionTitle) {
                            RuqyahRepository.SECTION_VERSES -> "ruqyah_section_verses"
                            RuqyahRepository.SECTION_PROPHETIC -> "ruqyah_section_prophetic"
                            RuqyahRepository.SECTION_HEALING -> "ruqyah_section_healing"
                            else -> "ruqyah_section_$sectionTitle"
                        },
                    )
                }
                items(sectionItems, key = { it.id }) { item ->
                    val stages = remember(item.id, item.defaultRepeats, item.repeatStages, item.textAr) {
                        RuqyahRepeatStages.resolveStages(item)
                    }
                    val repeatState = repeatStates[item.id] ?: RuqyahRepeatState()
                    val stageIndex = RuqyahRepeatStages.currentStageIndex(repeatState, stages)
                    val target = RuqyahRepeatStages.currentTarget(repeatState, stages)
                    val count = RuqyahRepeatStages.currentCount(repeatState, stages)
                    val completed = repeatState.isCompleted
                    val isMultiStage = stages.size > 1
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ruqyah_read_card_${item.id}"),
                        shape = HodaTheme.shapes.card,
                        colors = CardDefaults.cardColors(
                            containerColor = if (completed) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
                        border = BorderStroke(
                            width = spacing.hairline,
                            color = if (completed) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Text(
                                        text = item.titleAr,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = item.sourceAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (isMultiStage) {
                                        Surface(
                                            shape = HodaTheme.shapes.chip,
                                            color = if (completed) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                colors.MutedGold.copy(alpha = 0.16f)
                                            },
                                            modifier = Modifier.testTag("ruqyah_stage_badge_${item.id}"),
                                        ) {
                                            Text(
                                                text = if (completed) {
                                                    stringResource(R.string.ruqyah_all_stages_completed)
                                                } else {
                                                    stringResource(
                                                        R.string.ruqyah_stage_progress,
                                                        stageIndex + 1,
                                                        stages.size,
                                                    )
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (completed) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    colors.PrimaryEmerald
                                                },
                                                modifier = Modifier.padding(
                                                    horizontal = spacing.sm,
                                                    vertical = spacing.xs,
                                                ),
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = HodaTheme.shapes.chip,
                                    color = if (completed) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.testTag("ruqyah_count_badge_${item.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = spacing.md,
                                            vertical = spacing.xs,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (completed) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = stringResource(R.string.ruqyah_completed_label),
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(spacing.lg),
                                            )
                                        }
                                        Text(
                                            text = "$count / $target",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (completed) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                thickness = spacing.hairline,
                                color = colors.MutedGold.copy(alpha = 0.35f),
                            )

                            Text(
                                text = item.textAr,
                                fontFamily = AmiriQuranFontFamily,
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.8f).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { onIncrementItem(item) },
                                    enabled = !completed,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(spacing.minTouchTarget)
                                        .testTag("ruqyah_repeat_btn_${item.id}"),
                                    shape = HodaTheme.shapes.capsule,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        disabledContainerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                        disabledContentColor = MaterialTheme.colorScheme.tertiary,
                                    ),
                                ) {
                                    if (completed) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(spacing.lg),
                                        )
                                        Spacer(modifier = Modifier.size(spacing.xs))
                                        Text(
                                            text = stringResource(R.string.ruqyah_completed_label),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(spacing.lg),
                                        )
                                        Spacer(modifier = Modifier.size(spacing.xs))
                                        Text(stringResource(R.string.ruqyah_count_tap))
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onResetItem(item) },
                                    modifier = Modifier
                                        .height(spacing.minTouchTarget)
                                        .testTag("ruqyah_reset_btn_${item.id}"),
                                    shape = HodaTheme.shapes.capsule,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.ruqyah_reset_cd),
                                        tint = colors.MutedGold,
                                        modifier = Modifier.size(spacing.lg),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuqyahSectionHeader(
    title: String,
    testTag: String,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.sm)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        HorizontalDivider(
            thickness = spacing.hairline,
            color = colors.MutedGold.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun RuqyahAudioSection(
    catalog: RuqyahCatalogState,
    selectedReciterId: String?,
    repeatEnabled: Boolean,
    playbackStatus: RuqyahPlaybackStatus,
    onSelectReciter: (String) -> Unit,
    onToggleRepeat: (Boolean) -> Unit,
    onPlayTrack: (RuqyahAudioTrack) -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ruqyah_audio_list"),
        contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (catalog.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.xxl),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            return@LazyColumn
        }

        if (!catalog.hasPlayableTracks) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ruqyah_audio_empty_card"),
                    shape = HodaTheme.shapes.card,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
                    border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Headphones,
                            contentDescription = null,
                            tint = colors.MutedGold,
                            modifier = Modifier.size(spacing.xxl + spacing.lg),
                        )
                        Text(
                            text = catalog.missingFilesMessageAr ?: stringResource(R.string.ruqyah_audio_missing),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        item {
            Text(
                text = stringResource(R.string.ruqyah_select_reciter),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                items(catalog.reciters, key = { it.id }) { reciter ->
                    FilterChip(
                        selected = reciter.id == selectedReciterId,
                        onClick = { onSelectReciter(reciter.id) },
                        label = { Text(reciter.nameAr, fontWeight = FontWeight.Bold) },
                        shape = HodaTheme.shapes.chip,
                        modifier = Modifier.testTag("ruqyah_reciter_chip_${reciter.id}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = HodaTheme.shapes.chip,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
                border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = null,
                            tint = colors.MutedGold,
                        )
                        Text(
                            text = stringResource(R.string.ruqyah_repeat_audio_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Switch(
                        checked = repeatEnabled,
                        onCheckedChange = onToggleRepeat,
                        modifier = Modifier.testTag("ruqyah_repeat_switch"),
                    )
                }
            }
        }

        val activeReciter = catalog.reciters.firstOrNull { it.id == selectedReciterId }
            ?: catalog.reciters.first()

        items(activeReciter.tracks, key = { it.id }) { track ->
            val isThisActive = playbackStatus.activeTrackId == track.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (isThisActive && (playbackStatus.isPlaying || playbackStatus.isPaused)) {
                            onTogglePause()
                        } else {
                            onPlayTrack(track)
                        }
                    }
                    .testTag("ruqyah_track_card_${track.id}"),
                shape = HodaTheme.shapes.card,
                colors = CardDefaults.cardColors(
                    containerColor = if (isThisActive) {
                        colors.PrimaryEmerald
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
                border = BorderStroke(
                    width = spacing.hairline,
                    color = if (isThisActive) {
                        colors.PrimaryEmerald
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(spacing.minTouchTarget)
                            .clip(HodaTheme.shapes.circle)
                            .background(
                                if (isThisActive) colors.MutedGold else MaterialTheme.colorScheme.primaryContainer,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            isThisActive && playbackStatus.isLoading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(spacing.xl),
                                    color = colors.PrimaryEmerald,
                                    strokeWidth = spacing.hairline + spacing.hairline,
                                )
                            }

                            isThisActive && playbackStatus.isPlaying -> {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = colors.PrimaryEmerald,
                                )
                            }

                            else -> {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.titleAr,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isThisActive) colors.OnEmerald else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = track.reciterNameAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isThisActive) colors.OnEmeraldMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (playbackStatus.isPlaying || playbackStatus.isPaused || playbackStatus.isLoading) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ruqyah_now_playing_card"),
                    shape = HodaTheme.shapes.card,
                    colors = CardDefaults.cardColors(containerColor = colors.PrimaryEmerald),
                    elevation = CardDefaults.cardElevation(defaultElevation = spacing.heroElevation),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playbackStatus.activeTitleAr.ifBlank { stringResource(R.string.ruqyah_title) },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.MutedGoldSoft,
                            )
                            Text(
                                text = if (playbackStatus.isPlaying) {
                                    stringResource(R.string.ruqyah_now_playing_status, playbackStatus.activeReciterNameAr)
                                } else {
                                    stringResource(R.string.ruqyah_paused_status, playbackStatus.activeReciterNameAr)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.OnEmeraldMuted,
                            )
                        }
                        Row {
                            IconButton(
                                onClick = onTogglePause,
                                modifier = Modifier.testTag("ruqyah_toggle_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (playbackStatus.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(
                                        if (playbackStatus.isPlaying) R.string.ruqyah_pause_cd else R.string.ruqyah_play_cd,
                                    ),
                                    tint = colors.MutedGoldSoft,
                                )
                            }
                            IconButton(
                                onClick = onStop,
                                modifier = Modifier.testTag("ruqyah_stop_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.ruqyah_stop_cd),
                                    tint = colors.MutedGold,
                                )
                            }
                        }
                    }
                }
            }
        }

        playbackStatus.errorMessageAr?.let { err ->
            item {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
