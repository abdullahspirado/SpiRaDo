package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.audio.AudioDownloadsManager
import com.example.data.audio.AudioDownloadsUiState
import com.example.data.repository.RuqyahRepository
import com.example.domain.audio.AudioDownloadCategory
import com.example.domain.audio.AudioItemDownloadState
import com.example.domain.audio.AudioManifestRuqyahEntry
import com.example.domain.audio.AudioSizeFormatter
import com.example.domain.audio.DownloadableAudioItem
import com.example.domain.ruqyah.RuqyahAudioTrack
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.domain.ruqyah.RuqyahReciter
import com.example.domain.ruqyah.RuqyahRepeatStages
import com.example.domain.ruqyah.RuqyahRepeatState
import com.example.notifications.RuqyahPlaybackService
import com.example.notifications.RuqyahPlaybackStatus
import com.example.ui.components.DownloadAllManifestButton
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.components.InlineAudioDownloadProgress
import com.example.ui.components.InlineAudioErrorAndRetry
import com.example.ui.components.InlineAudioListenButton
import com.example.ui.components.InlineAudioMobileDataDialog
import com.example.ui.components.OfflineManifestNoticeBanner
import com.example.ui.theme.hoda.AmiriQuranFontFamily
import com.example.ui.theme.hoda.HodaIslamicCardFrame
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
    audioDownloadsState: AudioDownloadsUiState? = null,
    onRefreshAudioManifest: () -> Unit = {},
    onDownloadRuqyahItem: (DownloadableAudioItem) -> Unit = {},
    onDownloadAllRuqyah: () -> Unit = {},
    onConfirmMobileDataDownload: () -> Unit = {},
    onDismissMobileDataConfirm: () -> Unit = {},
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
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.BACK_ARROW,
                                contentDescription = stringResource(R.string.back_button),
                                size = 24.dp,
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
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.TAFSIR_BOOK,
                                    contentDescription = null,
                                    size = 20.dp,
                                )
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.ruqyah_tab_read),
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                            )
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
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.HEADPHONE,
                                    contentDescription = null,
                                    size = 20.dp,
                                )
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.ruqyah_tab_audio),
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                            )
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
                            audioDownloadsState = audioDownloadsState,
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
                                    localFilePath = track.localFilePath,
                                    expectedSizeBytes = track.expectedSizeBytes,
                                    expectedSha256 = track.expectedSha256,
                                )
                            },
                            onTogglePause = { RuqyahPlaybackService.togglePause(context) },
                            onStop = { RuqyahPlaybackService.stop(context) },
                            onRefreshAudioManifest = onRefreshAudioManifest,
                            onDownloadRuqyahItem = onDownloadRuqyahItem,
                            onDownloadAllRuqyah = onDownloadAllRuqyah,
                        )
                    }
                }
            }
        }
    }

    InlineAudioMobileDataDialog(
        state = audioDownloadsState,
        onConfirm = onConfirmMobileDataDownload,
        onDismiss = onDismissMobileDataConfirm,
    )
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
            HodaIslamicCardFrame(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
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
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.CHEVRON_DOWN,
                                contentDescription = stringResource(R.string.ruqyah_font_decrease_cd),
                                size = 20.dp,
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
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.CHEVRON_DOWN,
                                contentDescription = stringResource(R.string.ruqyah_font_increase_cd),
                                size = 20.dp,
                                modifier = Modifier.graphicsLayer { rotationZ = 180f },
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
                    HodaIslamicCardFrame(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ruqyah_read_card_${item.id}"),
                        containerColor = if (completed) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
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
                                            HodaAssetIcon(
                                                assetName = Hoda3DIcons.CHECK,
                                                contentDescription = stringResource(R.string.ruqyah_completed_label),
                                                size = 18.dp,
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
                                        .heightIn(min = spacing.minTouchTarget)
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
                                        HodaAssetIcon(
                                            assetName = Hoda3DIcons.CHECK,
                                            contentDescription = null,
                                            size = 18.dp,
                                        )
                                        Spacer(modifier = Modifier.size(spacing.xs))
                                        Text(
                                            text = stringResource(R.string.ruqyah_completed_label),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    } else {
                                        HodaAssetIcon(
                                            assetName = Hoda3DIcons.COUNTER,
                                            contentDescription = null,
                                            size = 20.dp,
                                        )
                                        Spacer(modifier = Modifier.size(spacing.xs))
                                        Text(stringResource(R.string.ruqyah_count_tap))
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onResetItem(item) },
                                    modifier = Modifier
                                        .heightIn(min = spacing.minTouchTarget)
                                        .testTag("ruqyah_reset_btn_${item.id}"),
                                    shape = HodaTheme.shapes.capsule,
                                ) {
                                    HodaAssetIcon(
                                        assetName = Hoda3DIcons.RESET,
                                        contentDescription = stringResource(R.string.ruqyah_reset_cd),
                                        size = 18.dp,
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

private data class UnifiedRuqyahReciterRowModel(
    val id: String,
    val nameAr: String,
    val playableReciter: RuqyahReciter?,
    val manifestEntry: AudioManifestRuqyahEntry?,
    val downloadItem: DownloadableAudioItem?,
    val downloadState: AudioItemDownloadState,
    val isBundled: Boolean,
) {
    val isReadyToPlay: Boolean
        get() = playableReciter != null && playableReciter.tracks.isNotEmpty()
}

@Composable
private fun RuqyahAudioSection(
    catalog: RuqyahCatalogState,
    audioDownloadsState: AudioDownloadsUiState?,
    selectedReciterId: String?,
    repeatEnabled: Boolean,
    playbackStatus: RuqyahPlaybackStatus,
    onSelectReciter: (String) -> Unit,
    onToggleRepeat: (Boolean) -> Unit,
    onPlayTrack: (RuqyahAudioTrack) -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onRefreshAudioManifest: () -> Unit,
    onDownloadRuqyahItem: (DownloadableAudioItem) -> Unit,
    onDownloadAllRuqyah: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors

    val unifiedReciters = remember(catalog.reciters, audioDownloadsState?.manifest, audioDownloadsState?.itemStates) {
        val itemStates = audioDownloadsState?.itemStates.orEmpty()
        val manifestMap = audioDownloadsState?.manifest?.ruqyah.orEmpty().associateBy { it.id }
        val byId = LinkedHashMap<String, UnifiedRuqyahReciterRowModel>()

        // 1. Add bundled + verified downloaded reciters from catalog
        catalog.reciters.forEach { reciter ->
            val manifestEntry = manifestMap[reciter.id]
            val downloadItem = manifestEntry?.let { entry ->
                DownloadableAudioItem(
                    key = AudioDownloadsManager.ruqyahKey(entry.id),
                    category = AudioDownloadCategory.RUQYAH,
                    itemId = entry.id,
                    authorAr = entry.author,
                    variantLabelAr = "الرقية الكاملة",
                    fileEntry = entry.file,
                )
            }
            val isBundled = reciter.tracks.any { it.localFilePath.isNullOrBlank() }
            val state = downloadItem?.let { itemStates[it.key] }
                ?: AudioItemDownloadState.Downloaded(reciter.tracks.firstOrNull()?.expectedSizeBytes ?: 0L)
            byId[reciter.id] = UnifiedRuqyahReciterRowModel(
                id = reciter.id,
                nameAr = reciter.nameAr,
                playableReciter = reciter,
                manifestEntry = manifestEntry,
                downloadItem = downloadItem,
                downloadState = state,
                isBundled = isBundled,
            )
        }

        // 2. Append all manifest reciters that are NOT yet downloaded/playable
        audioDownloadsState?.manifest?.ruqyah.orEmpty().forEach { entry ->
            if (byId.containsKey(entry.id)) return@forEach
            val downloadItem = DownloadableAudioItem(
                key = AudioDownloadsManager.ruqyahKey(entry.id),
                category = AudioDownloadCategory.RUQYAH,
                itemId = entry.id,
                authorAr = entry.author,
                variantLabelAr = "الرقية الكاملة",
                fileEntry = entry.file,
            )
            val rawState = itemStates[downloadItem.key] ?: AudioItemDownloadState.NotDownloaded
            byId[entry.id] = UnifiedRuqyahReciterRowModel(
                id = entry.id,
                nameAr = entry.author,
                playableReciter = null,
                manifestEntry = entry,
                downloadItem = downloadItem,
                downloadState = rawState,
                isBundled = false,
            )
        }

        byId.values.toList()
    }

    val hasPendingManifestDownloads = remember(unifiedReciters) {
        unifiedReciters.any { row ->
            !row.isReadyToPlay &&
                row.downloadItem != null &&
                row.downloadState !is AudioItemDownloadState.Downloading
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ruqyah_audio_list"),
        contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (catalog.isLoading && unifiedReciters.isEmpty()) {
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

        if (audioDownloadsState != null &&
            (audioDownloadsState.isUsingOfflineManifest || !audioDownloadsState.manifestErrorAr.isNullOrBlank())
        ) {
            item(key = "ruqyah_offline_notice") {
                OfflineManifestNoticeBanner(
                    messageAr = audioDownloadsState.manifestErrorAr
                        ?: stringResource(R.string.audio_inline_offline_list_notice),
                    isRefreshing = audioDownloadsState.isLoadingManifest,
                    bannerTag = "ruqyah_offline_manifest_banner",
                    refreshButtonTag = "ruqyah_refresh_manifest_button",
                    onRefresh = onRefreshAudioManifest,
                )
            }
        } else if (audioDownloadsState?.isLoadingManifest == true && audioDownloadsState.manifest == null) {
            item(key = "ruqyah_manifest_loading") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.xs)
                        .testTag("ruqyah_manifest_loading"),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "جارٍ تحميل قائمة القراء…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (unifiedReciters.isEmpty()) {
            item {
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ruqyah_audio_empty_card"),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.HEADPHONE,
                            contentDescription = null,
                            size = spacing.xxl + spacing.lg,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.ruqyah_select_reciter),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (hasPendingManifestDownloads) {
                    DownloadAllManifestButton(
                        testTag = "ruqyah_download_all_button",
                        onClick = onDownloadAllRuqyah,
                    )
                }
            }
            Spacer(modifier = Modifier.height(spacing.sm))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                items(unifiedReciters, key = { it.id }) { reciter ->
                    FilterChip(
                        selected = reciter.id == selectedReciterId,
                        onClick = { if (reciter.isReadyToPlay) onSelectReciter(reciter.id) },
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
            HodaIslamicCardFrame(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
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
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.RESET,
                            contentDescription = null,
                            size = 20.dp,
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

        // Unified list of ALL Ruqyah reciters (bundled + downloaded + manifest not yet downloaded)
        items(unifiedReciters, key = { "reciter_row_${it.id}" }) { row ->
            val playableTrack = row.playableReciter?.tracks?.firstOrNull()
            val isThisActive = playableTrack != null && playbackStatus.activeTrackId == playableTrack.id
            val isSelected = row.id == selectedReciterId
            val state = row.downloadState

            HodaIslamicCardFrame(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ruqyah_reciter_row_${row.id}"),
                containerColor = if (isThisActive) {
                    colors.PrimaryEmerald
                } else {
                    MaterialTheme.colorScheme.surface
                },
                isOnDarkSurface = isThisActive || HodaTheme.isDark,
                onClick = if (playableTrack != null) {
                    {
                        onSelectReciter(row.id)
                        if (isThisActive && (playbackStatus.isPlaying || playbackStatus.isPaused)) {
                            onTogglePause()
                        } else {
                            onPlayTrack(playableTrack)
                        }
                    }
                } else {
                    null
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(spacing.minTouchTarget)
                                .clip(HodaTheme.shapes.circle)
                                .background(
                                    when {
                                        isThisActive -> colors.MutedGold
                                        row.isReadyToPlay -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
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
                                    HodaAssetIcon(
                                        assetName = Hoda3DIcons.SOUND_WAVE,
                                        contentDescription = null,
                                        size = 24.dp,
                                    )
                                }
                                row.isReadyToPlay -> {
                                    HodaAssetIcon(
                                        assetName = Hoda3DIcons.PLAY,
                                        contentDescription = null,
                                        size = 24.dp,
                                    )
                                }
                                else -> {
                                    HodaAssetIcon(
                                        assetName = Hoda3DIcons.HEADPHONE,
                                        contentDescription = null,
                                        size = 24.dp,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = row.nameAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected || row.isReadyToPlay) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isThisActive) colors.OnEmerald else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (row.isReadyToPlay) {
                                    HodaAssetIcon(
                                        assetName = Hoda3DIcons.CHECK,
                                        contentDescription = stringResource(R.string.audio_inline_downloaded_badge),
                                        size = 18.dp,
                                        modifier = Modifier.testTag("ruqyah_reciter_check_${row.id}"),
                                    )
                                }
                            }
                            val subtitle = when {
                                row.isReadyToPlay && row.isBundled ->
                                    stringResource(R.string.audio_inline_available_offline)
                                row.isReadyToPlay ->
                                    "${stringResource(R.string.audio_inline_downloaded_badge)} • ${stringResource(R.string.audio_inline_ready_play_desc)}"
                                state is AudioItemDownloadState.Downloading -> ""
                                state is AudioItemDownloadState.Failed -> ""
                                row.manifestEntry != null -> stringResource(
                                    R.string.audio_inline_not_downloaded_size_fmt,
                                    AudioSizeFormatter.formatArabicBytes(row.manifestEntry.file.size),
                                )
                                else -> ""
                            }
                            if (subtitle.isNotEmpty()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isThisActive) colors.OnEmeraldMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        when {
                            playableTrack != null -> {
                                InlineAudioListenButton(
                                    isPlaying = isThisActive && playbackStatus.isPlaying,
                                    contentDescriptionAr = if (isThisActive && playbackStatus.isPlaying) {
                                        stringResource(R.string.ruqyah_pause_cd)
                                    } else {
                                        stringResource(R.string.ruqyah_play_cd)
                                    },
                                    buttonTag = "ruqyah_play_reciter_${row.id}",
                                    isOnDarkSurface = isThisActive,
                                    onClick = {
                                        onSelectReciter(row.id)
                                        if (isThisActive && (playbackStatus.isPlaying || playbackStatus.isPaused)) {
                                            onTogglePause()
                                        } else {
                                            onPlayTrack(playableTrack)
                                        }
                                    },
                                )
                            }
                            state is AudioItemDownloadState.Downloading -> Unit
                            state is AudioItemDownloadState.Failed -> Unit
                            row.downloadItem != null -> {
                                Button(
                                    onClick = { onDownloadRuqyahItem(row.downloadItem) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ruqyah_download_button_${row.id}"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.audio_inline_download_button),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    if (!row.isReadyToPlay) {
                        when (state) {
                            is AudioItemDownloadState.Downloading -> {
                                InlineAudioDownloadProgress(
                                    progressPercent = state.progressPercent,
                                    progressTag = "ruqyah_progress_${row.id}",
                                )
                            }
                            is AudioItemDownloadState.Failed -> {
                                val itemToRetry = row.downloadItem
                                if (itemToRetry != null) {
                                    InlineAudioErrorAndRetry(
                                        errorMessageAr = state.messageAr,
                                        errorTag = "ruqyah_error_${row.id}",
                                        retryButtonTag = "ruqyah_retry_button_${row.id}",
                                        onRetry = { onDownloadRuqyahItem(itemToRetry) },
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }

        // Extra tracks for the selected reciter if a reciter happens to have more than 1 track
        val activeReciter = catalog.reciters.firstOrNull { it.id == selectedReciterId }
            ?: catalog.reciters.firstOrNull()
        val extraTracks = activeReciter?.tracks?.drop(1).orEmpty()
        if (extraTracks.isNotEmpty()) {
            items(extraTracks, key = { it.id }) { track ->
                val isThisActive = playbackStatus.activeTrackId == track.id
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ruqyah_track_card_${track.id}"),
                    containerColor = if (isThisActive) {
                        colors.PrimaryEmerald
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    isOnDarkSurface = isThisActive || HodaTheme.isDark,
                    onClick = {
                        if (isThisActive && (playbackStatus.isPlaying || playbackStatus.isPaused)) {
                            onTogglePause()
                        } else {
                            onPlayTrack(track)
                        }
                    },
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
                            HodaAssetIcon(
                                assetName = if (isThisActive && playbackStatus.isPlaying) {
                                    Hoda3DIcons.SOUND_WAVE
                                } else {
                                    Hoda3DIcons.PLAY
                                },
                                contentDescription = null,
                                size = 24.dp,
                            )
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
        }

        if (playbackStatus.isPlaying || playbackStatus.isPaused || playbackStatus.isLoading) {
            item {
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ruqyah_now_playing_card"),
                    containerColor = colors.PrimaryEmerald,
                    isOnDarkSurface = true,
                    elevation = spacing.heroElevation,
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
                                HodaAssetIcon(
                                    assetName = if (playbackStatus.isPlaying) Hoda3DIcons.PAUSE else Hoda3DIcons.PLAY,
                                    contentDescription = stringResource(
                                        if (playbackStatus.isPlaying) R.string.ruqyah_pause_cd else R.string.ruqyah_play_cd,
                                    ),
                                    size = 24.dp,
                                )
                            }
                            IconButton(
                                onClick = onStop,
                                modifier = Modifier.testTag("ruqyah_stop_button"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.STOP_SQUARE,
                                    contentDescription = stringResource(R.string.ruqyah_stop_cd),
                                    size = 24.dp,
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
