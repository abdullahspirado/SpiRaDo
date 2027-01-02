package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.audio.AudioDownloadsUiState
import com.example.domain.audio.AudioSizeFormatter
import com.example.domain.quran.MushafFormatting

/**
 * Shared pure-Arabic inline components for displaying remote/offline audio manifest status,
 * optional "تنزيل الكل" button, download progress bar, error + retry row, and mobile-data
 * confirmation dialog across Adhan settings and Ruqyah screens without touching AudioDownloadsScreen.
 */
@Composable
fun OfflineManifestNoticeBanner(
    messageAr: String,
    isRefreshing: Boolean,
    bannerTag: String,
    refreshButtonTag: String,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag(bannerTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HodaAssetIcon(
                assetName = Hoda3DIcons.INFO,
                contentDescription = null,
                size = 20.dp,
            )
            Text(
                text = messageAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(refreshButtonTag),
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.audio_inline_retry_list_button),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadAllManifestButton(
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
    ) {
        Text(
            text = stringResource(R.string.audio_inline_download_all_button),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun InlineAudioDownloadProgress(
    progressPercent: Int,
    progressTag: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(progressTag),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = AudioSizeFormatter.formatProgressLabelAr(progressPercent),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        LinearProgressIndicator(
            progress = { progressPercent.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun InlineAudioErrorAndRetry(
    errorMessageAr: String,
    errorTag: String,
    retryButtonTag: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = errorMessageAr,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag(errorTag),
        )
        OutlinedButton(
            onClick = onRetry,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(retryButtonTag),
        ) {
            Text(
                text = stringResource(R.string.audio_downloads_retry_button),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun InlineAudioListenButton(
    isPlaying: Boolean,
    contentDescriptionAr: String,
    buttonTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOnDarkSurface: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        border = if (isOnDarkSurface) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(buttonTag),
    ) {
        HodaAssetIcon(
            assetName = if (isPlaying) Hoda3DIcons.PAUSE else Hoda3DIcons.PLAY,
            contentDescription = contentDescriptionAr,
            size = 18.dp,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(
                if (isPlaying) R.string.audio_inline_stop_preview_button
                else R.string.audio_inline_listen_button,
            ),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (isOnDarkSurface) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.primary
            },
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun InlineAudioMobileDataDialog(
    state: AudioDownloadsUiState?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val pending = state?.pendingMobileDataConfirm ?: return
    val batch = state.pendingMobileDataBatch
    val body = if (batch.size > 1) {
        val totalBytes = batch.sumOf { it.fileEntry.size }
        val countAr = "${MushafFormatting.toArabicIndicDigits(batch.size)} ملفات"
        stringResource(
            R.string.audio_inline_mobile_data_batch_fmt,
            countAr,
            AudioSizeFormatter.formatArabicBytes(totalBytes),
        )
    } else {
        stringResource(
            R.string.audio_downloads_mobile_data_body_fmt,
            "${pending.authorAr} — ${pending.variantLabelAr}",
            AudioSizeFormatter.formatArabicBytes(pending.fileEntry.size),
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.audio_downloads_mobile_data_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("audio_inline_mobile_data_confirm"),
            ) {
                Text(stringResource(R.string.audio_downloads_continue_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("audio_inline_mobile_data_cancel"),
            ) {
                Text(stringResource(R.string.audio_downloads_cancel_button))
            }
        },
    )
}
