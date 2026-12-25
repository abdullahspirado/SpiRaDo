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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.ruqyah.RuqyahCatalogState
import com.example.domain.ruqyah.RuqyahReadItem
import com.example.notifications.RuqyahPlaybackService
import com.example.notifications.RuqyahPlaybackStatus
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface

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
    val liveStatus by RuqyahPlaybackService.status.collectAsState()
    val playbackStatus = overridePlaybackStatus ?: liveStatus

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = مقروء, 1 = مسموع
    val repeatProgress = remember { mutableStateMapOf<String, Int>() }
    var selectedReciterId by rememberSaveable { mutableStateOf<String?>(null) }
    var repeatEnabled by rememberSaveable { mutableStateOf(playbackStatus.repeatEnabled) }

    val resolvedReciter = audioCatalog.reciters.firstOrNull { it.id == selectedReciterId }
        ?: audioCatalog.reciters.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.ruqyah_title),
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 680.dp)
                .alignTopCenterPadding()
                .testTag("ruqyah_screen"),
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("ruqyah_tab_read"),
                    icon = { Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                ) {
                    Text(stringResource(R.string.ruqyah_tab_read), maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("ruqyah_tab_audio"),
                    icon = { Icon(Icons.Filled.Headphones, contentDescription = null, modifier = Modifier.size(16.dp)) },
                ) {
                    Text(stringResource(R.string.ruqyah_tab_audio), maxLines = 1)
                }
            }

            if (selectedTab == 0) {
                RuqyahReadSection(
                    items = readItems,
                    isLoading = isReadLoading,
                    fontSizeSp = fontSizeSp,
                    repeatProgress = repeatProgress,
                    onChangeFontSizeSp = onChangeFontSizeSp,
                    onIncrementItem = { item ->
                        val current = repeatProgress[item.id] ?: 0
                        repeatProgress[item.id] = current + 1
                    },
                    onResetItem = { item ->
                        repeatProgress[item.id] = 0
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

private fun Modifier.alignTopCenterPadding(): Modifier = this

@Composable
private fun RuqyahReadSection(
    items: List<RuqyahReadItem>,
    isLoading: Boolean,
    fontSizeSp: Int,
    repeatProgress: Map<String, Int>,
    onChangeFontSizeSp: (Int) -> Unit,
    onIncrementItem: (RuqyahReadItem) -> Unit,
    onResetItem: (RuqyahReadItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ruqyah_read_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ruqyah_font_size_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = { onChangeFontSizeSp((fontSizeSp - 2).coerceAtLeast(16)) },
                            modifier = Modifier.testTag("ruqyah_font_decrease"),
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "تصغير الخط")
                        }
                        Text(
                            text = "$fontSizeSp",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("ruqyah_font_size_value"),
                        )
                        IconButton(
                            onClick = { onChangeFontSizeSp((fontSizeSp + 2).coerceAtMost(36)) },
                            modifier = Modifier.testTag("ruqyah_font_increase"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "تكبير الخط")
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
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = NoorGold)
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
                val count = repeatProgress[item.id] ?: 0
                val completed = count >= item.defaultRepeats
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ruqyah_read_card_${item.id}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (completed) 1.5.dp else 1.dp,
                        color = if (completed) NoorGold else MaterialTheme.colorScheme.outlineVariant,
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.titleAr,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${item.categoryAr} • ${item.sourceAr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (completed) NoorGold.copy(alpha = 0.22f) else NoorNavySurface,
                            ) {
                                Text(
                                    text = "$count / ${item.defaultRepeats}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (completed) MaterialTheme.colorScheme.onSurface else NoorGoldLight,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Text(
                            text = item.textAr,
                            fontFamily = AmiriFontFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.75f).sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { onIncrementItem(item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ruqyah_repeat_btn_${item.id}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NoorNavySurface,
                                    contentColor = NoorGoldLight,
                                ),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = NoorGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.ruqyah_count_tap))
                            }
                            OutlinedButton(
                                onClick = { onResetItem(item) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("ruqyah_reset_btn_${item.id}"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "تصفير", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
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
    onPlayTrack: (com.example.domain.ruqyah.RuqyahAudioTrack) -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ruqyah_audio_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (catalog.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = NoorGold)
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
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Headphones,
                            contentDescription = null,
                            tint = NoorGold,
                            modifier = Modifier.size(40.dp),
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
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(catalog.reciters, key = { it.id }) { reciter ->
                    FilterChip(
                        selected = reciter.id == selectedReciterId,
                        onClick = { onSelectReciter(reciter.id) },
                        label = { Text(reciter.nameAr, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("ruqyah_reciter_chip_${reciter.id}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NoorNavySurface,
                            selectedLabelColor = NoorGoldLight,
                        ),
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Repeat, contentDescription = null, tint = NoorGold)
                        Text(
                            text = stringResource(R.string.ruqyah_repeat_audio_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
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
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isThisActive) NoorNavySurface else MaterialTheme.colorScheme.surface,
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isThisActive) NoorGold else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isThisActive) NoorGold else NoorNavySurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            isThisActive && playbackStatus.isLoading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = NoorNavySurface,
                                    strokeWidth = 2.dp,
                                )
                            }

                            isThisActive && playbackStatus.isPlaying -> {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = NoorNavySurface)
                            }

                            else -> {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = NoorGold)
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.titleAr,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isThisActive) NoorGoldLight else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = track.reciterNameAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isThisActive) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF013B2C)),
                    border = BorderStroke(1.dp, NoorGold),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playbackStatus.activeTitleAr.ifBlank { "الرقية الشرعية" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = NoorGoldLight,
                            )
                            Text(
                                text = if (playbackStatus.isPlaying) {
                                    "يعمل الآن في الخلفية — ${playbackStatus.activeReciterNameAr}"
                                } else {
                                    "متوقف مؤقتًا — ${playbackStatus.activeReciterNameAr}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        Row {
                            IconButton(
                                onClick = onTogglePause,
                                modifier = Modifier.testTag("ruqyah_toggle_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (playbackStatus.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (playbackStatus.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = NoorGoldLight,
                                )
                            }
                            IconButton(
                                onClick = onStop,
                                modifier = Modifier.testTag("ruqyah_stop_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "إيقاف",
                                    tint = NoorGold,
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
