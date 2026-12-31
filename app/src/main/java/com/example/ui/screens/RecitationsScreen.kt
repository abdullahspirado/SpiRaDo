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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.repository.RecitersRepository
import com.example.di.LocalAppContainer
import com.example.domain.recitations.NetworkConnectionState
import com.example.domain.recitations.RecitationFormatters
import com.example.domain.recitations.ReciterEntry
import com.example.domain.recitations.RecitersCatalog
import com.example.notifications.RecitationDownloadService
import com.example.notifications.RecitationDownloadState
import com.example.notifications.RecitationPlaybackService
import com.example.notifications.RecitationPlaybackState
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme

private data class PendingDownloadRequest(
    val reciter: ReciterEntry,
    val surahNumbers: List<Int>,
    val totalBytes: Long,
    val isBulkAll: Boolean,
)

@Composable
fun RecitationsScreen(
    catalog: RecitersCatalog?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = LocalAppContainer.current.recitersRepository
    val selectedReciterId by repository.selectedReciterId.collectAsStateWithLifecycle()
    val downloadsVersion by repository.downloadsVersion.collectAsStateWithLifecycle()
    val downloadState by RecitationDownloadService.state.collectAsStateWithLifecycle()
    val playbackState by RecitationPlaybackService.state.collectAsStateWithLifecycle()

    var openedReciterId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingMeteredRequest by remember { mutableStateOf<PendingDownloadRequest?>(null) }
    var pendingDownloadAllConfirm by remember { mutableStateOf<PendingDownloadRequest?>(null) }
    var localMessageAr by remember { mutableStateOf<String?>(null) }

    val openedReciter = remember(catalog, openedReciterId) {
        val target = openedReciterId ?: return@remember null
        catalog?.reciters?.firstOrNull { it.id == target }
    }

    BackHandler {
        if (openedReciter != null) {
            openedReciterId = null
        } else {
            onBack()
        }
    }

    val effectiveMessage = localMessageAr ?: downloadState.errorMessageAr ?: playbackState.errorMessageAr

    fun dismissMessage() {
        localMessageAr = null
        RecitationDownloadService.clearError()
        RecitationPlaybackService.clearError()
    }

    fun startDownloadAfterChecks(request: PendingDownloadRequest, skipMeteredWarning: Boolean = false) {
        val network = repository.checkNetworkStatus()
        if (network == NetworkConnectionState.OFFLINE) {
            localMessageAr = context.getString(R.string.recitations_no_connection)
            return
        }
        val requiredBytes = request.totalBytes + RecitersRepository.STORAGE_SAFETY_BUFFER_BYTES
        if (repository.getAvailableStorageBytes() < requiredBytes) {
            localMessageAr = context.getString(R.string.recitations_not_enough_storage)
            return
        }
        if (
            !skipMeteredWarning &&
            network == NetworkConnectionState.METERED &&
            request.totalBytes >= RecitersRepository.METERED_WARNING_THRESHOLD_BYTES
        ) {
            pendingMeteredRequest = request
            return
        }
        localMessageAr = null
        RecitationDownloadService.clearError()
        RecitationDownloadService.enqueue(
            context = context,
            reciterId = request.reciter.id,
            surahNumbers = request.surahNumbers,
        )
    }

    fun requestPlaySurah(reciter: ReciterEntry, surahNumber: Int) {
        repository.setSelectedReciterId(reciter.id)
        val isSameActive = playbackState.activeReciterId == reciter.id &&
            playbackState.activeSurahNumber == surahNumber &&
            (playbackState.isPlaying || playbackState.isPaused)
        if (isSameActive) {
            RecitationPlaybackService.togglePause(context)
            return
        }
        val isLocal = repository.isSurahDownloaded(reciter, surahNumber)
        if (!isLocal && repository.checkNetworkStatus() == NetworkConnectionState.OFFLINE) {
            localMessageAr = context.getString(R.string.recitations_no_connection)
            return
        }
        localMessageAr = null
        RecitationPlaybackService.clearError()
        RecitationPlaybackService.playSurah(context, reciter.id, surahNumber)
    }

    if (catalog == null || catalog.reciters.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.recitations_unavailable),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("recitations_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            // Top bar
            RecitationsTopBar(
                title = openedReciter?.name ?: stringResource(R.string.recitations_screen_title),
                subtitle = openedReciter?.style,
                onBack = {
                    if (openedReciter != null) {
                        openedReciterId = null
                    } else {
                        onBack()
                    }
                },
            )

            // Inline error/status banner (offline / storage full / etc.)
            if (effectiveMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("recitations_message_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = effectiveMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = ::dismissMessage) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.recitations_dismiss),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (openedReciter == null) {
                // Reciters list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("reciters_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(catalog.reciters, key = { it.id }) { reciter ->
                        val isSelected = reciter.id == selectedReciterId
                        val downloadedCount = remember(reciter.id, downloadsVersion) {
                            repository.downloadedSurahNumbers(reciter).size
                        }
                        ReciterRowCard(
                            reciter = reciter,
                            isSelected = isSelected,
                            downloadedCount = downloadedCount,
                            onClick = {
                                repository.setSelectedReciterId(reciter.id)
                                openedReciterId = reciter.id
                            },
                        )
                    }
                }
            } else {
                // Surahs list for selected reciter
                val downloadedSurahs = remember(openedReciter.id, downloadsVersion) {
                    repository.downloadedSurahNumbers(openedReciter)
                }
                val remainingSurahs = remember(openedReciter.id, downloadedSurahs) {
                    openedReciter.surahs.filter { it.surah !in downloadedSurahs }
                }
                val remainingTotalBytes = remember(openedReciter.id, remainingSurahs) {
                    remainingSurahs.sumOf { s ->
                        openedReciter.resolveMedia(s.surah)?.bytes ?: 0L
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("reciter_surahs_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Download All header card
                    item {
                        DownloadAllHeaderCard(
                            reciter = openedReciter,
                            downloadedCount = downloadedSurahs.size,
                            totalSurahs = openedReciter.surahs.size,
                            remainingTotalBytes = remainingTotalBytes,
                            downloadState = downloadState,
                            onClickDownloadAll = {
                                if (remainingSurahs.isEmpty()) return@DownloadAllHeaderCard
                                val req = PendingDownloadRequest(
                                    reciter = openedReciter,
                                    surahNumbers = remainingSurahs.map { it.surah },
                                    totalBytes = remainingTotalBytes,
                                    isBulkAll = true,
                                )
                                pendingDownloadAllConfirm = req
                            },
                            onClickCancel = {
                                RecitationDownloadService.cancelAll(context)
                            },
                        )
                    }

                    items(openedReciter.surahs, key = { it.surah }) { surahEntry ->
                        val media = remember(openedReciter.id, surahEntry.surah) {
                            openedReciter.resolveMedia(surahEntry.surah)
                        }
                        val isDownloaded = surahEntry.surah in downloadedSurahs
                        val taskKey = RecitationDownloadService.taskKey(openedReciter.id, surahEntry.surah)
                        val isQueued = taskKey in downloadState.queuedSurahKeys
                        val isActivelyDownloading = downloadState.isDownloading &&
                            downloadState.activeReciterId == openedReciter.id &&
                            downloadState.activeSurahNumber == surahEntry.surah
                        val isActiveTrack = playbackState.activeReciterId == openedReciter.id &&
                            playbackState.activeSurahNumber == surahEntry.surah

                        SurahRecitationRow(
                            surahNumber = surahEntry.surah,
                            sizeBytes = media?.bytes ?: 0L,
                            isDownloaded = isDownloaded,
                            isQueued = isQueued,
                            isActivelyDownloading = isActivelyDownloading,
                            downloadProgress = if (isActivelyDownloading) downloadState.currentFileProgress else 0f,
                            isPlaying = isActiveTrack && playbackState.isPlaying,
                            isLoadingAudio = isActiveTrack && playbackState.isLoading,
                            onPlayClick = { requestPlaySurah(openedReciter, surahEntry.surah) },
                            onDownloadClick = {
                                if (isDownloaded || isQueued || isActivelyDownloading) return@SurahRecitationRow
                                startDownloadAfterChecks(
                                    PendingDownloadRequest(
                                        reciter = openedReciter,
                                        surahNumbers = listOf(surahEntry.surah),
                                        totalBytes = media?.bytes ?: 0L,
                                        isBulkAll = false,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            // Docked Player Bar when a surah is active
            if (playbackState.hasActiveTrack) {
                RecitationPlayerBar(
                    state = playbackState,
                    onTogglePause = { RecitationPlaybackService.togglePause(context) },
                    onNext = { RecitationPlaybackService.playNext(context) },
                    onPrevious = { RecitationPlaybackService.playPrevious(context) },
                    onSeekTo = { positionMs -> RecitationPlaybackService.seekTo(context, positionMs) },
                    onClose = { RecitationPlaybackService.stop(context) },
                )
            }
        }
    }

    // Confirm "Download All" with exact total size before starting
    pendingDownloadAllConfirm?.let { req ->
        val sizeText = RecitationFormatters.formatBytes(req.totalBytes)
        AlertDialog(
            onDismissRequest = { pendingDownloadAllConfirm = null },
            modifier = Modifier.testTag("download_all_confirm_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.recitations_download_all_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.recitations_download_all_message,
                        req.reciter.name,
                        req.surahNumbers.size,
                        sizeText,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDownloadAllConfirm = null
                        startDownloadAfterChecks(req)
                    },
                    modifier = Modifier.testTag("download_all_confirm_button"),
                ) {
                    Text(stringResource(R.string.recitations_start_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDownloadAllConfirm = null }) {
                    Text(stringResource(R.string.recitations_cancel))
                }
            },
        )
    }

    // Warning when NOT on Wi-Fi and download is large
    pendingMeteredRequest?.let { req ->
        val sizeText = RecitationFormatters.formatBytes(req.totalBytes)
        AlertDialog(
            onDismissRequest = { pendingMeteredRequest = null },
            modifier = Modifier.testTag("metered_download_warning_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.recitations_metered_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.recitations_metered_message, sizeText),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingMeteredRequest = null
                        startDownloadAfterChecks(req, skipMeteredWarning = true)
                    },
                    modifier = Modifier.testTag("metered_warning_continue_button"),
                ) {
                    Text(stringResource(R.string.recitations_continue_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMeteredRequest = null }) {
                    Text(stringResource(R.string.recitations_cancel))
                }
            },
        )
    }
}

@Composable
private fun RecitationsTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("recitations_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_recitations_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = NoorGold,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
        HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f))
    }
}

@Composable
private fun ReciterRowCard(
    reciter: ReciterEntry,
    isSelected: Boolean,
    downloadedCount: Int,
    onClick: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reciter_card_${reciter.id}"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
        onClick = onClick,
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
                    .size(48.dp)
                    .clip(HodaTheme.shapes.iconBox)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = reciter.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NoorGold.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = reciter.style,
                            style = MaterialTheme.typography.labelSmall,
                            color = NoorGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (downloadedCount > 0) {
                        Text(
                            text = stringResource(R.string.recitations_downloaded_count, downloadedCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.cd_selected_reciter),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DownloadAllHeaderCard(
    reciter: ReciterEntry,
    downloadedCount: Int,
    totalSurahs: Int,
    remainingTotalBytes: Long,
    downloadState: RecitationDownloadState,
    onClickDownloadAll: () -> Unit,
    onClickCancel: () -> Unit,
) {
    val isDownloadingForThisReciter = downloadState.isDownloading && downloadState.activeReciterId == reciter.id
    val allDownloaded = downloadedCount >= totalSurahs && totalSurahs > 0

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .testTag("download_all_header_card"),
        containerColor = MaterialTheme.colorScheme.surface,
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
                        text = reciter.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${reciter.style} • منزّل $downloadedCount من $totalSurahs سورة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isDownloadingForThisReciter) {
                val activeSurahName = downloadState.activeSurahNumber?.let {
                    "سورة ${RecitationFormatters.surahNameAr(it)}"
                } ?: ""
                val overallPercent = (downloadState.overallProgress * 100f).toInt().coerceIn(0, 100)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "جارٍ التنزيل: $activeSurahName",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "$overallPercent%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = NoorGold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { downloadState.overallProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = NoorGold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${RecitationFormatters.formatBytes(downloadState.overallBytesDownloaded)} / ${RecitationFormatters.formatBytes(downloadState.overallBytesTotal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onClickCancel,
                            modifier = Modifier.testTag("download_cancel_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(stringResource(R.string.recitations_cancel_download))
                        }
                    }
                }
            } else if (allDownloaded) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.DownloadDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.recitations_all_downloaded),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                val formattedTotal = RecitationFormatters.formatBytes(remainingTotalBytes)
                Button(
                    onClick = onClickDownloadAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_all_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.recitations_download_all_with_size, formattedTotal),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SurahRecitationRow(
    surahNumber: Int,
    sizeBytes: Long,
    isDownloaded: Boolean,
    isQueued: Boolean,
    isActivelyDownloading: Boolean,
    downloadProgress: Float,
    isPlaying: Boolean,
    isLoadingAudio: Boolean,
    onPlayClick: () -> Unit,
    onDownloadClick: () -> Unit,
) {
    val surahName = RecitationFormatters.surahNameAr(surahNumber)
    val sizeText = RecitationFormatters.formatBytes(sizeBytes)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlayClick)
            .testTag("surah_recitation_row_$surahNumber"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isPlaying) 1.2.dp else 0.75.dp,
            color = if (isPlaying) NoorGold else HodaTheme.colors.MutedGold.copy(alpha = 0.25f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Surah number badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = surahNumber.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "سورة $surahName",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isDownloaded) "$sizeText • بدون نت" else sizeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDownloaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Play/Pause button
            IconButton(
                onClick = onPlayClick,
                modifier = Modifier.testTag("surah_play_button_$surahNumber"),
            ) {
                if (isLoadingAudio) {
                    CircularProgressIndicator(
                        color = NoorGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_recitation_pause else R.string.cd_recitation_play,
                            surahName,
                        ),
                        tint = if (isPlaying) NoorGold else MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Download / status button
            when {
                isDownloaded -> {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("surah_downloaded_icon_$surahNumber"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DownloadDone,
                            contentDescription = stringResource(R.string.cd_surah_downloaded, surahName),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                isActivelyDownloading -> {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            progress = { downloadProgress },
                            color = NoorGold,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                isQueued -> {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                else -> {
                    IconButton(
                        onClick = onDownloadClick,
                        modifier = Modifier.testTag("surah_download_button_$surahNumber"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.cd_download_surah, surahName),
                            tint = NoorGold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecitationPlayerBar(
    state: RecitationPlaybackState,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val surahName = state.activeSurahNumber?.let { RecitationFormatters.surahNameAr(it) }.orEmpty()
    val durationMs = state.durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val sliderFraction = if (isDragging) {
        dragFraction
    } else {
        (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    LaunchedEffect(state.activeSurahNumber) {
        isDragging = false
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recitation_player_bar"),
        color = NoorNavySurface,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "سورة $surahName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = NoorGoldLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = state.activeReciterName,
                        style = MaterialTheme.typography.labelSmall,
                        color = NoorGoldLight.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("player_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_recitation_stop),
                        tint = NoorGoldLight.copy(alpha = 0.85f),
                    )
                }
            }

            Slider(
                value = sliderFraction,
                onValueChange = { value ->
                    isDragging = true
                    dragFraction = value
                },
                onValueChangeFinished = {
                    val targetMs = (dragFraction * durationMs).toLong()
                    isDragging = false
                    onSeekTo(targetMs)
                },
                colors = SliderDefaults.colors(
                    thumbColor = NoorGold,
                    activeTrackColor = NoorGold,
                    inactiveTrackColor = NoorGoldLight.copy(alpha = 0.25f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_slider"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = RecitationFormatters.formatDuration(
                        if (isDragging) (dragFraction * durationMs).toLong() else state.positionMs,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = NoorGoldLight.copy(alpha = 0.8f),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier.testTag("player_prev_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext, // RTL visual previous
                            contentDescription = stringResource(R.string.cd_recitation_prev),
                            tint = NoorGoldLight,
                        )
                    }
                    Surface(
                        onClick = onTogglePause,
                        shape = CircleShape,
                        color = NoorGold,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_toggle_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    color = NoorNavySurface,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(
                                        if (state.isPlaying) R.string.cd_recitation_pause else R.string.cd_recitation_play,
                                        surahName,
                                    ),
                                    tint = NoorNavySurface,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.testTag("player_next_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious, // RTL visual next
                            contentDescription = stringResource(R.string.cd_recitation_next),
                            tint = NoorGoldLight,
                        )
                    }
                }

                Text(
                    text = RecitationFormatters.formatDuration(state.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = NoorGoldLight.copy(alpha = 0.8f),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
