package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.audio.AudioDownloadsManager
import com.example.data.audio.AudioDownloadsUiState
import com.example.domain.audio.AudioDownloadCategory
import com.example.domain.audio.AudioItemDownloadState
import com.example.domain.audio.AudioSizeFormatter
import com.example.domain.audio.DownloadableAudioItem
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaOrnamentDivider
import com.example.ui.theme.hoda.HodaTheme

@Composable
fun AudioDownloadsScreen(
    uiState: AudioDownloadsUiState,
    feedbackMessage: String?,
    onBack: () -> Unit,
    onRefreshManifest: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onRequestDownload: (DownloadableAudioItem) -> Unit,
    onConfirmMobileDataDownload: () -> Unit,
    onDismissMobileDataConfirm: () -> Unit,
    onDeleteItem: (DownloadableAudioItem) -> Unit,
    onClearFeedback: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val colors = HodaTheme.colors
    var pendingDeleteItem by remember { mutableStateOf<DownloadableAudioItem?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("audio_downloads_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = spacing.xxl * 28),
            contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("audio_downloads_back_button"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.BACK_ARROW,
                            contentDescription = stringResource(R.string.cd_audio_downloads_back),
                            size = 24.dp,
                        )
                    }
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.DOWNLOAD,
                        contentDescription = null,
                        size = 32.dp,
                    )
                    Text(
                        text = stringResource(R.string.audio_downloads_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = onRefreshManifest,
                        modifier = Modifier.testTag("audio_downloads_refresh_button"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.RESET,
                            contentDescription = stringResource(R.string.audio_downloads_refresh_cd),
                            size = 22.dp,
                        )
                    }
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_downloads_feedback_card"),
                        containerColor = colors.PrimaryEmerald,
                        isOnDarkSurface = true,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.lg, vertical = spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.INFO,
                                contentDescription = null,
                                size = 20.dp,
                            )
                            Text(
                                text = feedbackMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.OnEmerald,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = onClearFeedback,
                                modifier = Modifier.testTag("audio_downloads_dismiss_feedback"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CLOSE,
                                    contentDescription = stringResource(R.string.audio_downloads_close_cd),
                                    size = 18.dp,
                                )
                            }
                        }
                    }
                }
            }

            item {
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_downloads_summary_card"),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.audio_downloads_total_size_fmt,
                                AudioSizeFormatter.formatArabicBytes(uiState.totalDownloadedBytes),
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("audio_downloads_total_size_text"),
                        )
                        Text(
                            text = stringResource(R.string.audio_downloads_network_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (uiState.isUsingOfflineManifest && uiState.manifest != null) {
                            Text(
                                text = stringResource(R.string.audio_downloads_offline_manifest_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.MutedGold,
                            )
                        }
                        HodaOrnamentDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.audio_downloads_wifi_only_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(modifier = Modifier.width(spacing.sm))
                            Switch(
                                checked = uiState.wifiOnlyEnabled,
                                onCheckedChange = onToggleWifiOnly,
                                modifier = Modifier.testTag("audio_downloads_wifi_only_switch"),
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingManifest && uiState.manifest == null) {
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
            } else if (uiState.manifest == null) {
                item {
                    HodaIslamicCardFrame(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = uiState.manifestErrorAr
                                    ?: stringResource(R.string.audio_downloads_manifest_error),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Button(
                                onClick = onRefreshManifest,
                                modifier = Modifier.testTag("audio_downloads_retry_manifest_button"),
                            ) {
                                Text(text = stringResource(R.string.audio_downloads_retry_button))
                            }
                        }
                    }
                }
            } else {
                val manifest = uiState.manifest
                if (manifest.adhan.isNotEmpty()) {
                    item {
                        AudioSectionHeader(
                            title = stringResource(R.string.audio_downloads_section_adhan),
                            assetName = Hoda3DIcons.ADHAN_BELL,
                        )
                    }
                    items(manifest.adhan, key = { "adhan_${it.id}" }) { entry ->
                        val normalItem = DownloadableAudioItem(
                            key = AudioDownloadsManager.adhanNormalKey(entry.id),
                            category = AudioDownloadCategory.ADHAN_NORMAL,
                            itemId = entry.id,
                            authorAr = entry.author,
                            variantLabelAr = stringResource(R.string.audio_downloads_variant_normal),
                            fileEntry = entry.normal,
                        )
                        val fajrItem = DownloadableAudioItem(
                            key = AudioDownloadsManager.adhanFajrKey(entry.id),
                            category = AudioDownloadCategory.ADHAN_FAJR,
                            itemId = entry.id,
                            authorAr = entry.author,
                            variantLabelAr = stringResource(R.string.audio_downloads_variant_fajr),
                            fileEntry = entry.fajr,
                        )
                        HodaIslamicCardFrame(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("audio_adhan_card_${entry.id}"),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.lg),
                                verticalArrangement = Arrangement.spacedBy(spacing.md),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(HodaTheme.shapes.iconBox)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        HodaAssetIcon(
                                            assetName = Hoda3DIcons.ADHAN_BELL,
                                            contentDescription = null,
                                            size = 24.dp,
                                        )
                                    }
                                    Text(
                                        text = entry.author,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                AudioDownloadVariantRow(
                                    labelAr = stringResource(R.string.audio_downloads_variant_normal),
                                    item = normalItem,
                                    state = uiState.itemStates[normalItem.key]
                                        ?: AudioItemDownloadState.NotDownloaded,
                                    onDownload = { onRequestDownload(normalItem) },
                                    onRequestDelete = { pendingDeleteItem = normalItem },
                                )

                                HodaOrnamentDivider()

                                AudioDownloadVariantRow(
                                    labelAr = stringResource(R.string.audio_downloads_variant_fajr),
                                    item = fajrItem,
                                    state = uiState.itemStates[fajrItem.key]
                                        ?: AudioItemDownloadState.NotDownloaded,
                                    onDownload = { onRequestDownload(fajrItem) },
                                    onRequestDelete = { pendingDeleteItem = fajrItem },
                                )
                            }
                        }
                    }
                }

                if (manifest.ruqyah.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(spacing.xs))
                        AudioSectionHeader(
                            title = stringResource(R.string.audio_downloads_section_ruqyah),
                            assetName = Hoda3DIcons.HEADPHONE,
                        )
                    }
                    items(manifest.ruqyah, key = { "ruqyah_${it.id}" }) { entry ->
                        val ruqyahItem = DownloadableAudioItem(
                            key = AudioDownloadsManager.ruqyahKey(entry.id),
                            category = AudioDownloadCategory.RUQYAH,
                            itemId = entry.id,
                            authorAr = entry.author,
                            variantLabelAr = stringResource(R.string.audio_downloads_variant_ruqyah),
                            fileEntry = entry.file,
                        )
                        HodaIslamicCardFrame(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("audio_ruqyah_card_${entry.id}"),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.lg),
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(HodaTheme.shapes.iconBox)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        HodaAssetIcon(
                                            assetName = Hoda3DIcons.HEADPHONE,
                                            contentDescription = null,
                                            size = 24.dp,
                                        )
                                    }
                                    Text(
                                        text = entry.author,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                AudioDownloadVariantRow(
                                    labelAr = stringResource(R.string.audio_downloads_variant_ruqyah),
                                    item = ruqyahItem,
                                    state = uiState.itemStates[ruqyahItem.key]
                                        ?: AudioItemDownloadState.NotDownloaded,
                                    onDownload = { onRequestDownload(ruqyahItem) },
                                    onRequestDelete = { pendingDeleteItem = ruqyahItem },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingMobileItem = uiState.pendingMobileDataConfirm
    if (pendingMobileItem != null) {
        AlertDialog(
            onDismissRequest = onDismissMobileDataConfirm,
            title = { Text(text = stringResource(R.string.audio_downloads_mobile_data_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.audio_downloads_mobile_data_body_fmt,
                        pendingMobileItem.authorAr,
                        AudioSizeFormatter.formatArabicBytes(pendingMobileItem.fileEntry.size),
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmMobileDataDownload,
                    modifier = Modifier.testTag("audio_downloads_mobile_confirm_button"),
                ) {
                    Text(text = stringResource(R.string.audio_downloads_continue_button))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissMobileDataConfirm,
                    modifier = Modifier.testTag("audio_downloads_mobile_cancel_button"),
                ) {
                    Text(text = stringResource(R.string.audio_downloads_cancel_button))
                }
            },
        )
    }

    val toDelete = pendingDeleteItem
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text(text = stringResource(R.string.audio_downloads_delete_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.audio_downloads_delete_body_fmt,
                        "${toDelete.authorAr} (${toDelete.variantLabelAr})",
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteItem = null
                        onDeleteItem(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("audio_downloads_delete_confirm_button"),
                ) {
                    Text(text = stringResource(R.string.audio_downloads_delete_button))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteItem = null },
                    modifier = Modifier.testTag("audio_downloads_delete_cancel_button"),
                ) {
                    Text(text = stringResource(R.string.audio_downloads_cancel_button))
                }
            },
        )
    }
}

@Composable
private fun AudioSectionHeader(
    title: String,
    assetName: String,
) {
    val spacing = HodaTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            HodaAssetIcon(
                assetName = assetName,
                contentDescription = null,
                size = 22.dp,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        HodaOrnamentDivider()
    }
}

@Composable
private fun AudioDownloadVariantRow(
    labelAr: String,
    item: DownloadableAudioItem,
    state: AudioItemDownloadState,
    onDownload: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val sizeText = AudioSizeFormatter.formatArabicBytes(item.fileEntry.size)
    val safeTag = item.key.replace(':', '_')

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_item_row_$safeTag"),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "$labelAr • $sizeText",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                when (state) {
                    is AudioItemDownloadState.Downloading -> {
                        Text(
                            text = AudioSizeFormatter.formatProgressLabelAr(state.progressPercent),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("audio_item_status_$safeTag"),
                        )
                    }

                    is AudioItemDownloadState.Downloaded -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.CHECK,
                                contentDescription = null,
                                size = 16.dp,
                            )
                            Text(
                                text = stringResource(R.string.audio_downloads_status_downloaded),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("audio_item_status_$safeTag"),
                            )
                        }
                    }

                    is AudioItemDownloadState.Failed -> {
                        Text(
                            text = state.messageAr,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("audio_item_status_$safeTag"),
                        )
                    }

                    AudioItemDownloadState.NotDownloaded -> Unit
                }
            }

            Spacer(modifier = Modifier.width(spacing.sm))

            when (state) {
                AudioItemDownloadState.NotDownloaded,
                is AudioItemDownloadState.Failed,
                -> {
                    Button(
                        onClick = onDownload,
                        modifier = Modifier.testTag("audio_download_button_$safeTag"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.DOWNLOAD,
                            contentDescription = null,
                            size = 18.dp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.audio_downloads_action_download),
                            maxLines = 1,
                        )
                    }
                }

                is AudioItemDownloadState.Downloading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                is AudioItemDownloadState.Downloaded -> {
                    OutlinedButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.testTag("audio_delete_button_$safeTag"),
                    ) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.CLOSE,
                            contentDescription = null,
                            size = 16.dp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.audio_downloads_delete_button),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (state is AudioItemDownloadState.Downloading) {
            LinearProgressIndicator(
                progress = { (state.progressPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            )
        }
    }
}
