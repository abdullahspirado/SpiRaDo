package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.audio.UnifiedAudioFormatters
import com.example.domain.audio.UnifiedAudioSourceType
import com.example.domain.audio.UnifiedAudioSpeed
import com.example.domain.audio.UnifiedAudioState
import com.example.domain.audio.UnifiedRepeatMode
import com.example.ui.theme.hoda.HodaColors

private fun coverArtResFor(sourceType: UnifiedAudioSourceType): Int = when (sourceType) {
    UnifiedAudioSourceType.QURAN_RECITATION -> R.drawable.quran_3d
    UnifiedAudioSourceType.RUQYAH -> R.drawable.ruqyah_3d
    UnifiedAudioSourceType.ADHAN_PREVIEW -> R.drawable.mosque_dome_3d
}

@Composable
private fun rememberPressScale(interactionSource: MutableInteractionSource, pressedScale: Float = 0.92f): Float {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "unified_player_press_scale",
    )
    return scale
}

/**
 * Compact docked mini-player shown above the bottom navigation bar whenever any audio
 * (Quran, Ruqyah, or Adhan preview) is active in [com.example.notifications.UnifiedAudioPlayerService].
 */
@Composable
fun UnifiedMiniPlayerBar(
    state: UnifiedAudioState,
    onExpand: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state.isVisibleInMiniPlayer,
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier,
    ) {
        val item = state.activeItem ?: return@AnimatedVisibility
        val cardInteraction = remember { MutableInteractionSource() }
        val cardScale = rememberPressScale(cardInteraction, pressedScale = 0.985f)
        val openFullDesc = stringResource(R.string.unified_player_open_full_cd)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .scale(cardScale)
                .testTag("unified_mini_player_bar"),
            shape = RoundedCornerShape(18.dp),
            color = HodaColors.PrimaryEmerald,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, HodaColors.MutedGold.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                HodaColors.PrimaryEmerald,
                                HodaColors.EmeraldGradientLight.copy(alpha = 0.92f),
                                HodaColors.PrimaryEmerald,
                            ),
                        ),
                    ),
            ) {
                // Thin progress strip along the top edge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(HodaColors.OnEmerald.copy(alpha = 0.16f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(state.progressFraction.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(HodaColors.MutedGold, HodaColors.HeroCountdownGold),
                                ),
                            ),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = openFullDesc,
                            onClick = onExpand,
                        )
                        .semantics { contentDescription = openFullDesc }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Rounded cover art medallion
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HodaColors.OnEmerald.copy(alpha = 0.10f))
                            .border(
                                width = 1.dp,
                                color = HodaColors.MutedGold.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(coverArtResFor(item.sourceType)),
                            contentDescription = item.sourceType.labelAr,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Title & reciter/muezzin name (expands cleanly with font scale)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.titleAr.ifBlank { item.sourceType.labelAr },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = HodaColors.OnEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("unified_mini_title"),
                        )
                        Text(
                            text = item.subtitleAr.ifBlank { item.sourceType.labelAr },
                            style = MaterialTheme.typography.bodySmall,
                            color = HodaColors.MutedGoldSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("unified_mini_subtitle"),
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Previous button
                    MiniControlIconButton(
                        onClick = onPrevious,
                        enabled = state.canGoPrevious,
                        contentDescription = stringResource(R.string.unified_player_previous),
                        tag = "unified_mini_prev_button",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = null,
                            tint = if (state.canGoPrevious) {
                                HodaColors.OnEmerald
                            } else {
                                HodaColors.OnEmerald.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    // Highlighted Play/Pause button
                    val toggleInteraction = remember { MutableInteractionSource() }
                    val toggleScale = rememberPressScale(toggleInteraction, pressedScale = 0.88f)
                    val toggleDesc = stringResource(
                        if (state.isPlaying) R.string.unified_player_pause else R.string.unified_player_play,
                    )
                    IconButton(
                        onClick = onTogglePause,
                        interactionSource = toggleInteraction,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .scale(toggleScale)
                            .testTag("unified_mini_toggle_button")
                            .semantics { contentDescription = toggleDesc },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(HodaColors.MutedGold),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = HodaColors.PrimaryEmerald,
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = HodaColors.PrimaryEmerald,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }

                    // Next button
                    MiniControlIconButton(
                        onClick = onNext,
                        enabled = state.canGoNext,
                        contentDescription = stringResource(R.string.unified_player_next),
                        tag = "unified_mini_next_button",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = if (state.canGoNext) {
                                HodaColors.OnEmerald
                            } else {
                                HodaColors.OnEmerald.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    // Close button
                    MiniControlIconButton(
                        onClick = onClose,
                        enabled = true,
                        contentDescription = stringResource(R.string.unified_player_close),
                        tag = "unified_mini_close_button",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = HodaColors.MutedGoldSoft,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniControlIconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    contentDescription: String,
    tag: String,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, pressedScale = 0.88f)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .scale(scale)
            .testTag(tag)
            .semantics { this.contentDescription = contentDescription },
    ) {
        content()
    }
}

/**
 * Full-screen emerald & gold unified player sheet opened from the mini-player bar
 * or by tapping the persistent notification.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedFullPlayerSheet(
    state: UnifiedAudioState,
    onDismiss: () -> Unit,
    onTogglePause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onStopAndClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HodaColors.PrimaryEmerald,
        contentColor = HodaColors.OnEmerald,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        UnifiedFullPlayerContent(
            state = state,
            onDismiss = onDismiss,
            onTogglePause = onTogglePause,
            onSeekTo = onSeekTo,
            onNext = onNext,
            onPrevious = onPrevious,
            onCycleRepeat = onCycleRepeat,
            onSelectSpeed = onSelectSpeed,
            onStopAndClose = onStopAndClose,
        )
    }
}

@Composable
internal fun UnifiedFullPlayerContent(
    state: UnifiedAudioState,
    onDismiss: () -> Unit,
    onTogglePause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onStopAndClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = state.activeItem ?: return
    val scrollState = rememberScrollState()
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = state.durationMs.coerceAtLeast(0L)
    val displayedFraction = if (isDraggingSeek) dragFraction else state.progressFraction
    val displayedPositionMs = if (isDraggingSeek && durationMs > 0L) {
        (durationMs * dragFraction).toLong().coerceIn(0L, durationMs)
    } else {
        state.positionMs
    }

    val repeatLabel = stringResource(
        when (state.repeatMode) {
            UnifiedRepeatMode.OFF -> R.string.unified_player_repeat_off
            UnifiedRepeatMode.ONE -> R.string.unified_player_repeat_one
            UnifiedRepeatMode.ALL -> R.string.unified_player_repeat_all
        },
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HodaColors.EmeraldGradientLight,
                        HodaColors.PrimaryEmerald,
                        HodaColors.DarkBackground,
                    ),
                ),
            )
            .navigationBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("unified_full_player_sheet"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Subtle handle
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(HodaColors.MutedGoldSoft.copy(alpha = 0.5f)),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Top bar: source badge + dismiss button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val dismissDesc = stringResource(R.string.unified_player_dismiss)
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("unified_full_dismiss_button")
                    .semantics { contentDescription = dismissDesc },
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = HodaColors.OnEmerald,
                    modifier = Modifier.size(28.dp),
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = HodaColors.MutedGold.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, HodaColors.MutedGold.copy(alpha = 0.55f)),
            ) {
                Text(
                    text = item.sourceType.labelAr,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = HodaColors.HeroCountdownGold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            val closeDesc = stringResource(R.string.unified_player_close)
            IconButton(
                onClick = onStopAndClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("unified_full_top_close_button")
                    .semantics { contentDescription = closeDesc },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = HodaColors.MutedGoldSoft,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Soft rounded emerald & gold cover art card
        Surface(
            modifier = Modifier
                .widthIn(max = 220.dp)
                .fillMaxWidth(0.62f),
            shape = RoundedCornerShape(28.dp),
            color = HodaColors.OnEmerald.copy(alpha = 0.08f),
            border = BorderStroke(1.5.dp, HodaColors.MutedGold.copy(alpha = 0.6f)),
            shadowElevation = 12.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                HodaColors.MutedGold.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(coverArtResFor(item.sourceType)),
                    contentDescription = item.sourceType.labelAr,
                    modifier = Modifier.size(128.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Track title & reciter/muezzin name
        Text(
            text = item.titleAr.ifBlank { item.sourceType.labelAr },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = HodaColors.OnEmerald,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("unified_full_title"),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.subtitleAr.ifBlank { item.sourceType.labelAr },
            style = MaterialTheme.typography.titleMedium,
            color = HodaColors.MutedGoldSoft,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("unified_full_subtitle"),
        )

        // Optional calm interruption / ducking hints
        if (state.isDucked) {
            Spacer(modifier = Modifier.height(10.dp))
            StatusHintPill(
                text = stringResource(R.string.unified_player_ducked_hint),
                tag = "unified_full_ducked_hint",
            )
        } else if (state.pausedByInterruption && state.isPaused) {
            Spacer(modifier = Modifier.height(10.dp))
            StatusHintPill(
                text = stringResource(R.string.unified_player_paused_call_hint),
                tag = "unified_full_call_hint",
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Seek bar with current & remaining time in Arabic digits
        Slider(
            value = displayedFraction.coerceIn(0f, 1f),
            onValueChange = { value ->
                isDraggingSeek = true
                dragFraction = value
            },
            onValueChangeFinished = {
                if (durationMs > 0L) {
                    onSeekTo((durationMs * dragFraction).toLong())
                }
                isDraggingSeek = false
            },
            enabled = durationMs > 0L,
            colors = SliderDefaults.colors(
                thumbColor = HodaColors.HeroCountdownGold,
                activeTrackColor = HodaColors.MutedGold,
                inactiveTrackColor = HodaColors.OnEmerald.copy(alpha = 0.22f),
                disabledThumbColor = HodaColors.MutedGoldSoft.copy(alpha = 0.45f),
                disabledActiveTrackColor = HodaColors.MutedGold.copy(alpha = 0.35f),
                disabledInactiveTrackColor = HodaColors.OnEmerald.copy(alpha = 0.12f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("unified_full_seek_slider"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = UnifiedAudioFormatters.formatArabicTime(displayedPositionMs),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = HodaColors.OnEmerald,
                    modifier = Modifier.testTag("unified_full_elapsed_time"),
                )
                Text(
                    text = stringResource(R.string.unified_player_elapsed_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = HodaColors.MutedGoldSoft.copy(alpha = 0.78f),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = UnifiedAudioFormatters.formatArabicRemainingTime(displayedPositionMs, durationMs),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = HodaColors.HeroCountdownGold,
                    modifier = Modifier.testTag("unified_full_remaining_time"),
                )
                Text(
                    text = stringResource(R.string.unified_player_remaining_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = HodaColors.MutedGoldSoft.copy(alpha = 0.78f),
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Main transport controls row: Repeat | Previous | Play/Pause | Next
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            // Repeat mode cycle button
            val repeatInteraction = remember { MutableInteractionSource() }
            val repeatScale = rememberPressScale(repeatInteraction, pressedScale = 0.88f)
            val isRepeatActive = state.repeatMode != UnifiedRepeatMode.OFF
            IconButton(
                onClick = onCycleRepeat,
                interactionSource = repeatInteraction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .scale(repeatScale)
                    .testTag("unified_full_repeat_button")
                    .semantics { contentDescription = repeatLabel },
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRepeatActive) {
                                HodaColors.MutedGold.copy(alpha = 0.24f)
                            } else {
                                HodaColors.OnEmerald.copy(alpha = 0.10f)
                            },
                        )
                        .border(
                            width = if (isRepeatActive) 1.dp else 0.dp,
                            color = if (isRepeatActive) HodaColors.MutedGold else Color.Transparent,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.repeatMode == UnifiedRepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = null,
                        tint = if (isRepeatActive) HodaColors.HeroCountdownGold else HodaColors.OnEmerald,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Previous
            FullCircleTransportButton(
                onClick = onPrevious,
                enabled = state.canGoPrevious,
                size = 52.dp,
                contentDescription = stringResource(R.string.unified_player_previous),
                tag = "unified_full_prev_button",
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = if (state.canGoPrevious) {
                        HodaColors.OnEmerald
                    } else {
                        HodaColors.OnEmerald.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(30.dp),
                )
            }

            // Play / Pause golden hero button
            val playInteraction = remember { MutableInteractionSource() }
            val playScale = rememberPressScale(playInteraction, pressedScale = 0.9f)
            val playDesc = stringResource(
                if (state.isPlaying) R.string.unified_player_pause else R.string.unified_player_play,
            )
            Surface(
                onClick = onTogglePause,
                interactionSource = playInteraction,
                shape = CircleShape,
                color = HodaColors.MutedGold,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(74.dp)
                    .scale(playScale)
                    .testTag("unified_full_toggle_button")
                    .semantics { contentDescription = playDesc },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 3.dp,
                            color = HodaColors.PrimaryEmerald,
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = HodaColors.PrimaryEmerald,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }

            // Next
            FullCircleTransportButton(
                onClick = onNext,
                enabled = state.canGoNext,
                size = 52.dp,
                contentDescription = stringResource(R.string.unified_player_next),
                tag = "unified_full_next_button",
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = if (state.canGoNext) {
                        HodaColors.OnEmerald
                    } else {
                        HodaColors.OnEmerald.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(30.dp),
                )
            }

            // Repeat mode readable hint chip triggers cycle too (keeps row symmetric)
            FullCircleTransportButton(
                onClick = onStopAndClose,
                enabled = true,
                size = 44.dp,
                contentDescription = stringResource(R.string.unified_player_stop_and_close),
                tag = "unified_full_stop_icon_button",
            ) {
                Icon(
                    imageVector = Icons.Rounded.StopCircle,
                    contentDescription = null,
                    tint = HodaColors.MutedGoldSoft,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Repeat status label pill so the user always reads the exact mode in Arabic
        Surface(
            onClick = onCycleRepeat,
            shape = RoundedCornerShape(50),
            color = HodaColors.OnEmerald.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, HodaColors.MutedGold.copy(alpha = 0.3f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 40.dp)
                .testTag("unified_full_repeat_label"),
        ) {
            Text(
                text = repeatLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (state.repeatMode == UnifiedRepeatMode.OFF) {
                    HodaColors.OnEmerald.copy(alpha = 0.85f)
                } else {
                    HodaColors.HeroCountdownGold
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Playback speed selector card (٠٫٧٥× / ١× / ١٫٢٥× / ١٫٥×)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = HodaColors.OnEmerald.copy(alpha = 0.07f),
            border = BorderStroke(1.dp, HodaColors.MutedGold.copy(alpha = 0.25f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.unified_player_speed_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = HodaColors.MutedGoldSoft,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UnifiedAudioSpeed.OPTIONS.forEach { speedOption ->
                        val selected = UnifiedAudioSpeed.normalize(state.playbackSpeed) == speedOption
                        val speedLabel = UnifiedAudioSpeed.formatLabelAr(speedOption)
                        val speedInteraction = remember { MutableInteractionSource() }
                        val speedScale = rememberPressScale(speedInteraction, pressedScale = 0.92f)
                        Surface(
                            onClick = { onSelectSpeed(speedOption) },
                            interactionSource = speedInteraction,
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                HodaColors.MutedGold
                            } else {
                                HodaColors.OnEmerald.copy(alpha = 0.10f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) {
                                    HodaColors.HeroCountdownGold
                                } else {
                                    HodaColors.OnEmerald.copy(alpha = 0.18f)
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .scale(speedScale)
                                .testTag("unified_speed_${speedOption.toString().replace('.', '_')}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            ) {
                                Text(
                                    text = speedLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) HodaColors.PrimaryEmerald else HodaColors.OnEmerald,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Clear stop & close button
        TextButton(
            onClick = onStopAndClose,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("unified_full_stop_and_close_button"),
        ) {
            Text(
                text = stringResource(R.string.unified_player_stop_and_close),
                style = MaterialTheme.typography.labelLarge,
                color = HodaColors.MutedGoldSoft,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun FullCircleTransportButton(
    onClick: () -> Unit,
    enabled: Boolean,
    size: Dp,
    contentDescription: String,
    tag: String,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, pressedScale = 0.88f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = HodaColors.OnEmerald.copy(alpha = if (enabled) 0.12f else 0.05f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .scale(scale)
            .testTag(tag)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun StatusHintPill(
    text: String,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = HodaColors.MutedGold.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, HodaColors.MutedGold.copy(alpha = 0.45f)),
        modifier = Modifier.testTag(tag),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = HodaColors.HeroCountdownGold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}
