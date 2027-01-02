package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.AdhanAudioManager
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.audio.AudioDownloadsManager
import com.example.data.audio.AudioDownloadsUiState
import com.example.domain.adhan.AdhanSoundPreferences
import com.example.domain.adhan.BuiltInMuezzin
import com.example.domain.adhan.CustomAdhanRecording
import com.example.domain.audio.AudioDownloadCategory
import com.example.domain.audio.AudioItemDownloadState
import com.example.domain.audio.AudioManifestAdhanEntry
import com.example.domain.audio.AudioSizeFormatter
import com.example.domain.audio.DownloadableAudioItem
import com.example.domain.prayer.PrayerType
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme

/**
 * Pure Arabic "صوت الأذان" settings section supporting:
 * - Global default muezzin (default: الحرم المكي)
 * - Individual per-prayer override (الفجر، الظهر، العصر، المغرب، العشاء)
 * - Automatic Fajr variant note & Fajr preview when الفجر is selected
 * - Built-in preview play/stop buttons next to every muezzin & custom sound
 * - Custom recording via audio file upload (SAF OpenDocument, zero storage permission)
 *   or in-app microphone capture (runtime RECORD_AUDIO permission).
 */
@Composable
fun AdhanSoundSectionCard(
    adhanPreferences: AdhanSoundPreferences,
    previewState: AdhanPreviewState,
    recordingState: AdhanVoiceRecordingState,
    feedbackMessage: String?,
    onSetGlobalSound: (String) -> Unit,
    onSetPrayerSound: (PrayerType, String?) -> Unit,
    onTogglePreview: (String, Boolean) -> Unit,
    onStopPreview: () -> Unit,
    onStartVoiceRecording: () -> Unit,
    onStopVoiceRecording: () -> Unit,
    onDiscardVoiceRecording: () -> Unit,
    onToggleDraftRecordingPreview: () -> Unit,
    onSaveRecordedAdhan: (String, PrayerType?) -> Unit,
    onImportCustomFile: (Uri, String, PrayerType?) -> Unit,
    onDeleteCustomRecording: (String) -> Unit,
    onReportMessage: (String) -> Unit,
    onClearFeedback: () -> Unit,
    onScheduleTestAdhan: () -> Unit = {},
    overrideReadinessStatus: com.example.notifications.AdhanReadinessStatus? = null,
    showReadinessSection: Boolean = true,
    nextPrayerNotificationEnabled: Boolean = true,
    onToggleNextPrayerNotification: (Boolean) -> Unit = {},
    onNotificationPermissionGranted: () -> Unit = {},
    audioDownloadsState: AudioDownloadsUiState? = null,
    onRefreshAudioManifest: () -> Unit = {},
    onDownloadAdhanItems: (List<DownloadableAudioItem>) -> Unit = {},
    onDownloadAllAdhan: () -> Unit = {},
    onConfirmMobileDataDownload: () -> Unit = {},
    onDismissMobileDataConfirm: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPrayer: PrayerType? = remember(selectedTargetKey) {
        PrayerType.entries.firstOrNull { it.key == selectedTargetKey }
    }

    var pendingPickedUri by remember { mutableStateOf<Uri?>(null) }
    var customNameDraft by rememberSaveable { mutableStateOf("") }
    var showVoiceRecorderDialog by remember { mutableStateOf(false) }
    var recordDraftName by rememberSaveable { mutableStateOf("") }
    var pendingDeleteRecording by remember { mutableStateOf<CustomAdhanRecording?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            onStopPreview()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            customNameDraft = context.getString(R.string.adhan_custom_name_default)
            pendingPickedUri = uri
        }
    }

    val micDeniedMsg = stringResource(R.string.adhan_mic_permission_denied)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            recordDraftName = context.getString(R.string.adhan_custom_name_default)
            showVoiceRecorderDialog = true
        } else {
            onReportMessage(micDeniedMsg)
        }
    }

    val activeSoundIdForTarget = if (selectedPrayer == null) {
        adhanPreferences.normalizedGlobalSoundId
    } else {
        adhanPreferences.effectiveSoundIdFor(selectedPrayer)
    }
    val useFajrVariantForPreview = selectedPrayer == PrayerType.FAJR

    HodaIslamicCardFrame(
        modifier = modifier
            .fillMaxWidth()
            .testTag("adhan_sound_section_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = HodaTheme.spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HodaAssetIcon(
                    assetName = Hoda3DIcons.ADHAN_BELL,
                    contentDescription = null,
                    size = 28.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.adhan_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("adhan_section_title"),
                    )
                    Text(
                        text = stringResource(R.string.adhan_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhan_feedback_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearFeedback) {
                            Text("إخفاء")
                        }
                    }
                }
            }

            if (showReadinessSection) {
                AdhanReadinessAndTestCard(
                    onScheduleTestAdhan = onScheduleTestAdhan,
                    overrideReadinessStatus = overrideReadinessStatus,
                    showNextPrayerToggle = false,
                    nextPrayerNotificationEnabled = nextPrayerNotificationEnabled,
                    onToggleNextPrayerNotification = onToggleNextPrayerNotification,
                    onNotificationPermissionGranted = onNotificationPermissionGranted,
                )
            }

            // Quick overview of all 5 prayers + Global default
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "الاختيار العام الحالي: ${adhanPreferences.globalDisplayNameAr()}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("adhan_global_summary_text"),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AdhanSoundPreferences.OBLIGATORY_PRAYERS.forEach { prayer ->
                            val isOverridden = adhanPreferences.hasCustomOverrideFor(prayer)
                            val activeName = adhanPreferences.displayNameArFor(prayer)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isOverridden) {
                                    NoorGold.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isOverridden) NoorGold else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                onClick = { selectedTargetKey = prayer.key },
                                modifier = Modifier.testTag("adhan_summary_chip_${prayer.key.lowercase()}"),
                            ) {
                                Text(
                                    text = "${prayer.displayNameAr}: $activeName" +
                                        if (isOverridden) " (مخصّص)" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Scope selector tabs: Global vs each individual prayer
            Text(
                text = "نطاق التعيين:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedPrayer == null,
                    onClick = { selectedTargetKey = null },
                    label = {
                        Text(
                            text = stringResource(R.string.adhan_global_tab),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    modifier = Modifier.testTag("adhan_target_global"),
                )
                AdhanSoundPreferences.OBLIGATORY_PRAYERS.forEach { prayer ->
                    val hasOverride = adhanPreferences.hasCustomOverrideFor(prayer)
                    FilterChip(
                        selected = selectedPrayer == prayer,
                        onClick = { selectedTargetKey = prayer.key },
                        label = {
                            Text(
                                text = if (hasOverride) "${prayer.displayNameAr} • مخصّص" else prayer.displayNameAr,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier.testTag("adhan_target_${prayer.key.lowercase()}"),
                    )
                }
            }

            if (selectedPrayer == PrayerType.FAJR) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NoorGold.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhan_fajr_variant_notice"),
                ) {
                    Text(
                        text = stringResource(R.string.adhan_fajr_variant_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Option to clear per-prayer override and follow global choice
            if (selectedPrayer != null) {
                val followsGlobal = !adhanPreferences.hasCustomOverrideFor(selectedPrayer)
                Surface(
                    onClick = { onSetPrayerSound(selectedPrayer, null) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (followsGlobal) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (followsGlobal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adhan_use_global_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(
                            selected = followsGlobal,
                            onClick = { onSetPrayerSound(selectedPrayer, null) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.adhan_use_global_option),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "يتبع الاختيار العام (${adhanPreferences.globalDisplayNameAr()})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Built-in + full manifest muezzins list
            val builtInIds = remember { BuiltInMuezzin.entries.map { it.id }.toSet() }
            val manifestAdhanEntries = remember(audioDownloadsState?.manifest, builtInIds) {
                audioDownloadsState?.manifest?.adhan.orEmpty()
                    .filter { it.id !in builtInIds }
            }
            val manifestAdhanIds = remember(manifestAdhanEntries) {
                manifestAdhanEntries.map { it.id }.toSet()
            }
            val hasPendingManifestDownloads = remember(
                manifestAdhanEntries,
                audioDownloadsState?.itemStates,
                adhanPreferences.downloadedMuezzins,
            ) {
                manifestAdhanEntries.any { entry ->
                    val status = resolveManifestMuezzinStatus(
                        entry = entry,
                        itemStates = audioDownloadsState?.itemStates.orEmpty(),
                        downloadedFallback = adhanPreferences.downloadedMuezzins.firstOrNull { it.id == entry.id },
                    )
                    !status.bothDownloaded && !status.isAnyDownloading
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "المؤذنون المتاحون",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (hasPendingManifestDownloads) {
                    DownloadAllManifestButton(
                        testTag = "adhan_download_all_button",
                        onClick = onDownloadAllAdhan,
                    )
                }
            }

            if (audioDownloadsState != null &&
                (audioDownloadsState.isUsingOfflineManifest || !audioDownloadsState.manifestErrorAr.isNullOrBlank())
            ) {
                OfflineManifestNoticeBanner(
                    messageAr = audioDownloadsState.manifestErrorAr
                        ?: stringResource(R.string.audio_inline_offline_list_notice),
                    isRefreshing = audioDownloadsState.isLoadingManifest,
                    bannerTag = "adhan_offline_manifest_banner",
                    refreshButtonTag = "adhan_refresh_manifest_button",
                    onRefresh = onRefreshAudioManifest,
                )
            } else if (audioDownloadsState?.isLoadingManifest == true && audioDownloadsState.manifest == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("adhan_manifest_loading"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "جارٍ تحميل قائمة المؤذنين…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            BuiltInMuezzin.entries.forEach { muezzin ->
                val isSelected = if (selectedPrayer == null) {
                    adhanPreferences.normalizedGlobalSoundId == muezzin.id
                } else {
                    adhanPreferences.overrideFor(selectedPrayer) == muezzin.id ||
                        (!adhanPreferences.hasCustomOverrideFor(selectedPrayer) &&
                            adhanPreferences.normalizedGlobalSoundId == muezzin.id)
                }
                val isExplicitlySelected = if (selectedPrayer == null) {
                    adhanPreferences.normalizedGlobalSoundId == muezzin.id
                } else {
                    adhanPreferences.effectiveSoundIdFor(selectedPrayer) == muezzin.id
                }
                val isPlayingPreview = previewState is AdhanPreviewState.Playing &&
                    previewState.soundId == muezzin.id &&
                    previewState.isFajrVariant == useFajrVariantForPreview

                val subtitle = buildString {
                    if (muezzin == BuiltInMuezzin.DEFAULT) {
                        append("الافتراضي • ")
                        append(stringResource(R.string.audio_inline_available_offline))
                    } else {
                        append(stringResource(R.string.audio_inline_available_offline))
                    }
                    if (selectedPrayer == PrayerType.FAJR) {
                        append(" • نسخة الفجر")
                    }
                }

                MuezzinSelectionRow(
                    titleAr = muezzin.displayNameAr,
                    subtitleAr = subtitle,
                    selected = isSelected && isExplicitlySelected,
                    isPlayingPreview = isPlayingPreview,
                    showCheckMark = true,
                    showDelete = false,
                    rowTag = "adhan_muezzin_row_${muezzin.id}",
                    checkTag = "adhan_muezzin_check_${muezzin.id}",
                    previewButtonTag = "adhan_preview_button_${muezzin.id}",
                    deleteButtonTag = "",
                    onSelect = {
                        if (selectedPrayer == null) {
                            onSetGlobalSound(muezzin.id)
                        } else {
                            onSetPrayerSound(selectedPrayer, muezzin.id)
                        }
                    },
                    onTogglePreview = {
                        onTogglePreview(muezzin.id, useFajrVariantForPreview)
                    },
                    onDelete = {},
                )
            }

            // Show ALL muezzins present in audio_manifest.json (downloaded, downloading, failed, or not downloaded)
            manifestAdhanEntries.forEach { entry ->
                val fallback = adhanPreferences.downloadedMuezzins.firstOrNull { it.id == entry.id }
                val status = resolveManifestMuezzinStatus(
                    entry = entry,
                    itemStates = audioDownloadsState?.itemStates.orEmpty(),
                    downloadedFallback = fallback,
                )
                val isSelected = if (selectedPrayer == null) {
                    adhanPreferences.normalizedGlobalSoundId == entry.id
                } else {
                    adhanPreferences.overrideFor(selectedPrayer) == entry.id ||
                        (!adhanPreferences.hasCustomOverrideFor(selectedPrayer) &&
                            adhanPreferences.normalizedGlobalSoundId == entry.id)
                }
                val isExplicitlySelected = if (selectedPrayer == null) {
                    adhanPreferences.normalizedGlobalSoundId == entry.id
                } else {
                    adhanPreferences.effectiveSoundIdFor(selectedPrayer) == entry.id
                }
                val isPlayingPreview = previewState is AdhanPreviewState.Playing &&
                    previewState.soundId == entry.id &&
                    previewState.isFajrVariant == useFajrVariantForPreview

                val canSelect = if (selectedPrayer == PrayerType.FAJR) {
                    status.fajrDownloaded || status.normalDownloaded
                } else {
                    status.normalDownloaded
                }
                val canPreview = if (selectedPrayer == PrayerType.FAJR) {
                    status.fajrDownloaded
                } else {
                    status.normalDownloaded
                }

                ManifestMuezzinRow(
                    entry = entry,
                    status = status,
                    selected = isSelected && isExplicitlySelected && canSelect,
                    canSelect = canSelect,
                    canPreview = canPreview,
                    isFajrScope = selectedPrayer == PrayerType.FAJR,
                    isPlayingPreview = isPlayingPreview,
                    onSelect = {
                        if (selectedPrayer == null) {
                            onSetGlobalSound(entry.id)
                        } else {
                            onSetPrayerSound(selectedPrayer, entry.id)
                        }
                    },
                    onTogglePreview = {
                        onTogglePreview(entry.id, useFajrVariantForPreview)
                    },
                    onDownload = {
                        onDownloadAdhanItems(status.missingItems.ifEmpty { status.allItems })
                    },
                )
            }

            // Fallback: show any already-downloaded muezzins not listed in the current manifest
            adhanPreferences.downloadedMuezzins
                .filter { it.id !in manifestAdhanIds && it.id !in builtInIds }
                .forEach { muezzin ->
                    val isSelected = if (selectedPrayer == null) {
                        adhanPreferences.normalizedGlobalSoundId == muezzin.id
                    } else {
                        adhanPreferences.overrideFor(selectedPrayer) == muezzin.id ||
                            (!adhanPreferences.hasCustomOverrideFor(selectedPrayer) &&
                                adhanPreferences.normalizedGlobalSoundId == muezzin.id)
                    }
                    val isExplicitlySelected = if (selectedPrayer == null) {
                        adhanPreferences.normalizedGlobalSoundId == muezzin.id
                    } else {
                        adhanPreferences.effectiveSoundIdFor(selectedPrayer) == muezzin.id
                    }
                    val isPlayingPreview = previewState is AdhanPreviewState.Playing &&
                        previewState.soundId == muezzin.id &&
                        previewState.isFajrVariant == useFajrVariantForPreview

                    val subtitle = buildString {
                        append(muezzin.availabilitySummaryAr())
                        if (selectedPrayer == PrayerType.FAJR && muezzin.hasFajr) {
                            append(" • نسخة الفجر")
                        }
                    }

                    MuezzinSelectionRow(
                        titleAr = muezzin.displayNameAr,
                        subtitleAr = subtitle,
                        selected = isSelected && isExplicitlySelected,
                        isPlayingPreview = isPlayingPreview,
                        showCheckMark = true,
                        showDelete = false,
                        rowTag = "adhan_muezzin_row_${muezzin.id}",
                        checkTag = "adhan_muezzin_check_${muezzin.id}",
                        previewButtonTag = "adhan_preview_button_${muezzin.id}",
                        deleteButtonTag = "",
                        onSelect = {
                            if (selectedPrayer == null) {
                                onSetGlobalSound(muezzin.id)
                            } else {
                                onSetPrayerSound(selectedPrayer, muezzin.id)
                            }
                        },
                        onTogglePreview = {
                            onTogglePreview(muezzin.id, useFajrVariantForPreview)
                        },
                        onDelete = {},
                    )
                }

            // Custom uploaded or microphone-recorded Adhan list
            if (adhanPreferences.customRecordings.isNotEmpty()) {
                Text(
                    text = "التسجيلات المخصصة",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )

                adhanPreferences.customRecordings.forEach { rec ->
                    val isSelected = activeSoundIdForTarget == rec.id
                    val isPlayingPreview = previewState is AdhanPreviewState.Playing &&
                        previewState.soundId == rec.id
                    val durationText = if (rec.durationMs > 0L) {
                        "تسجيل مخصص • ${formatDurationArabic(rec.durationMs)}"
                    } else {
                        "تسجيل مخصص محفوظ محليًا"
                    }
                    MuezzinSelectionRow(
                        titleAr = rec.displayNameAr,
                        subtitleAr = durationText,
                        selected = isSelected,
                        isPlayingPreview = isPlayingPreview,
                        showDelete = true,
                        rowTag = "adhan_muezzin_row_${rec.id}",
                        previewButtonTag = "adhan_preview_button_${rec.id}",
                        deleteButtonTag = "adhan_delete_custom_button_${rec.id}",
                        onSelect = {
                            if (selectedPrayer == null) {
                                onSetGlobalSound(rec.id)
                            } else {
                                onSetPrayerSound(selectedPrayer, rec.id)
                            }
                        },
                        onTogglePreview = {
                            onTogglePreview(rec.id, false)
                        },
                        onDelete = {
                            pendingDeleteRecording = rec
                        },
                    )
                }
            }

            HorizontalDivider()

            // Custom Recording ("تسجيل مخصص"): upload file or record with microphone
            Text(
                text = stringResource(R.string.adhan_custom_recording_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.adhan_custom_recording_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        openDocumentLauncher.launch(arrayOf("audio/*"))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("adhan_upload_audio_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AudioFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.adhan_upload_file_button),
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            recordDraftName = context.getString(R.string.adhan_custom_name_default)
                            showVoiceRecorderDialog = true
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("adhan_record_mic_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.RECITER_MIC,
                        contentDescription = null,
                        size = 20.dp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.adhan_record_mic_button),
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }

    // Dialog to name & save an uploaded audio file
    val pickedUri = pendingPickedUri
    if (pickedUri != null) {
        AlertDialog(
            onDismissRequest = { pendingPickedUri = null },
            title = { Text(stringResource(R.string.adhan_custom_name_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (selectedPrayer != null) {
                            "سيتم حفظ الملف داخل التطبيق وتعيينه لصلاة ${selectedPrayer.displayNameAr}."
                        } else {
                            "سيتم حفظ الملف داخل التطبيق وتعيينه اختيارًا عامًا لجميع الصلوات."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = customNameDraft,
                        onValueChange = { customNameDraft = it },
                        label = { Text(stringResource(R.string.adhan_custom_name_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adhan_custom_name_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = customNameDraft.trim()
                        if (finalName.isNotEmpty()) {
                            onImportCustomFile(pickedUri, finalName, selectedPrayer)
                            pendingPickedUri = null
                        }
                    },
                    enabled = customNameDraft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("adhan_save_custom_button"),
                ) {
                    Text(stringResource(R.string.adhan_save_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPickedUri = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    // Microphone voice recording dialog
    if (showVoiceRecorderDialog) {
        AdhanVoiceRecorderDialog(
            recordingState = recordingState,
            previewState = previewState,
            nameDraft = recordDraftName,
            targetPrayer = selectedPrayer,
            onNameChange = { recordDraftName = it },
            onStartRecording = onStartVoiceRecording,
            onStopRecording = onStopVoiceRecording,
            onToggleDraftPreview = onToggleDraftRecordingPreview,
            onSaveRecorded = {
                val finalName = recordDraftName.trim()
                if (finalName.isNotEmpty()) {
                    onSaveRecordedAdhan(finalName, selectedPrayer)
                    showVoiceRecorderDialog = false
                }
            },
            onDismiss = {
                onDiscardVoiceRecording()
                showVoiceRecorderDialog = false
            },
        )
    }

    // Delete confirmation dialog
    val toDelete = pendingDeleteRecording
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteRecording = null },
            title = { Text(stringResource(R.string.adhan_delete_confirm_title)) },
            text = {
                Text(
                    "${stringResource(R.string.adhan_delete_confirm_body)}\n(${toDelete.displayNameAr})",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomRecording(toDelete.id)
                        pendingDeleteRecording = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("adhan_confirm_delete_button"),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecording = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    InlineAudioMobileDataDialog(
        state = audioDownloadsState,
        onConfirm = onConfirmMobileDataDownload,
        onDismiss = onDismissMobileDataConfirm,
    )
}

private data class ManifestMuezzinUiStatus(
    val allItems: List<DownloadableAudioItem>,
    val missingItems: List<DownloadableAudioItem>,
    val normalDownloaded: Boolean,
    val fajrDownloaded: Boolean,
    val isAnyDownloading: Boolean,
    val progressPercent: Int,
    val failedMessageAr: String?,
) {
    val bothDownloaded: Boolean get() = normalDownloaded && fajrDownloaded
    val anyDownloaded: Boolean get() = normalDownloaded || fajrDownloaded
}

private fun resolveManifestMuezzinStatus(
    entry: AudioManifestAdhanEntry,
    itemStates: Map<String, AudioItemDownloadState>,
    downloadedFallback: com.example.domain.adhan.DownloadedMuezzin?,
): ManifestMuezzinUiStatus {
    val normalItem = DownloadableAudioItem(
        key = AudioDownloadsManager.adhanNormalKey(entry.id),
        category = AudioDownloadCategory.ADHAN_NORMAL,
        itemId = entry.id,
        authorAr = entry.author,
        variantLabelAr = "العادي",
        fileEntry = entry.normal,
    )
    val fajrItem = DownloadableAudioItem(
        key = AudioDownloadsManager.adhanFajrKey(entry.id),
        category = AudioDownloadCategory.ADHAN_FAJR,
        itemId = entry.id,
        authorAr = entry.author,
        variantLabelAr = "الفجر",
        fileEntry = entry.fajr,
    )
    val normalState = itemStates[normalItem.key]
    val fajrState = itemStates[fajrItem.key]

    val normalDownloaded = normalState is AudioItemDownloadState.Downloaded ||
        (normalState !is AudioItemDownloadState.Downloading &&
            normalState !is AudioItemDownloadState.Failed &&
            downloadedFallback?.hasNormal == true)
    val fajrDownloaded = fajrState is AudioItemDownloadState.Downloaded ||
        (fajrState !is AudioItemDownloadState.Downloading &&
            fajrState !is AudioItemDownloadState.Failed &&
            downloadedFallback?.hasFajr == true)

    val isAnyDownloading = normalState is AudioItemDownloadState.Downloading ||
        fajrState is AudioItemDownloadState.Downloading
    val p1 = when (normalState) {
        is AudioItemDownloadState.Downloading -> normalState.progressPercent
        is AudioItemDownloadState.Downloaded -> 100
        else -> if (normalDownloaded) 100 else 0
    }
    val p2 = when (fajrState) {
        is AudioItemDownloadState.Downloading -> fajrState.progressPercent
        is AudioItemDownloadState.Downloaded -> 100
        else -> if (fajrDownloaded) 100 else 0
    }
    val failedMessageAr = (normalState as? AudioItemDownloadState.Failed)?.messageAr
        ?: (fajrState as? AudioItemDownloadState.Failed)?.messageAr

    val missing = buildList {
        if (!normalDownloaded) add(normalItem)
        if (!fajrDownloaded) add(fajrItem)
    }

    return ManifestMuezzinUiStatus(
        allItems = listOf(normalItem, fajrItem),
        missingItems = missing,
        normalDownloaded = normalDownloaded,
        fajrDownloaded = fajrDownloaded,
        isAnyDownloading = isAnyDownloading,
        progressPercent = ((p1 + p2) / 2).coerceIn(0, 100),
        failedMessageAr = failedMessageAr,
    )
}

@Composable
private fun ManifestMuezzinRow(
    entry: AudioManifestAdhanEntry,
    status: ManifestMuezzinUiStatus,
    selected: Boolean,
    canSelect: Boolean,
    canPreview: Boolean,
    isFajrScope: Boolean,
    isPlayingPreview: Boolean,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
    onDownload: () -> Unit,
) {
    val totalSizeBytes = entry.normal.size + entry.fajr.size
    val subtitle = when {
        status.bothDownloaded -> buildString {
            append(stringResource(R.string.audio_inline_downloaded_badge))
            append(" • ")
            append(stringResource(R.string.audio_inline_available_offline))
            if (isFajrScope) append(" • نسخة الفجر")
        }
        status.anyDownloaded && !status.isAnyDownloading ->
            stringResource(R.string.audio_inline_partial_downloaded)
        status.isAnyDownloading -> ""
        status.failedMessageAr != null -> ""
        else -> stringResource(
            R.string.audio_inline_not_downloaded_size_fmt,
            AudioSizeFormatter.formatArabicBytes(totalSizeBytes),
        )
    }

    Surface(
        onClick = { if (canSelect) onSelect() },
        enabled = canSelect,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) NoorGold else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("adhan_muezzin_row_${entry.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canSelect) {
                    RadioButton(
                        selected = selected,
                        onClick = onSelect,
                    )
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
                            text = entry.author,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected || status.bothDownloaded) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (status.anyDownloaded) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.CHECK,
                                contentDescription = stringResource(R.string.audio_inline_downloaded_badge),
                                size = 18.dp,
                                modifier = Modifier.testTag("adhan_muezzin_check_${entry.id}"),
                            )
                        }
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                when {
                    status.bothDownloaded -> {
                        InlineAudioListenButton(
                            isPlaying = isPlayingPreview,
                            contentDescriptionAr = if (isPlayingPreview) {
                                "إيقاف معاينة صوت ${entry.author}"
                            } else {
                                "استماع لمعاينة صوت ${entry.author}"
                            },
                            buttonTag = "adhan_preview_button_${entry.id}",
                            onClick = onTogglePreview,
                        )
                    }
                    status.isAnyDownloading -> Unit
                    status.failedMessageAr != null -> Unit
                    else -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (canPreview) {
                                InlineAudioListenButton(
                                    isPlaying = isPlayingPreview,
                                    contentDescriptionAr = if (isPlayingPreview) {
                                        "إيقاف معاينة صوت ${entry.author}"
                                    } else {
                                        "استماع لمعاينة صوت ${entry.author}"
                                    },
                                    buttonTag = "adhan_preview_button_${entry.id}",
                                    onClick = onTogglePreview,
                                )
                            }
                            Button(
                                onClick = onDownload,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 14.dp,
                                    vertical = 6.dp,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("adhan_download_button_${entry.id}"),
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
            }

            if (status.isAnyDownloading) {
                InlineAudioDownloadProgress(
                    progressPercent = status.progressPercent,
                    progressTag = "adhan_progress_${entry.id}",
                )
            } else if (status.failedMessageAr != null) {
                InlineAudioErrorAndRetry(
                    errorMessageAr = status.failedMessageAr,
                    errorTag = "adhan_error_${entry.id}",
                    retryButtonTag = "adhan_retry_button_${entry.id}",
                    onRetry = onDownload,
                )
            }
        }
    }
}

@Composable
private fun MuezzinSelectionRow(
    titleAr: String,
    subtitleAr: String,
    selected: Boolean,
    isPlayingPreview: Boolean,
    showDelete: Boolean,
    rowTag: String,
    previewButtonTag: String,
    deleteButtonTag: String,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
    onDelete: () -> Unit,
    showCheckMark: Boolean = false,
    checkTag: String = "",
) {
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) NoorGold else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(rowTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = titleAr,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (showCheckMark) {
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.CHECK,
                            contentDescription = stringResource(R.string.audio_inline_downloaded_badge),
                            size = 18.dp,
                            modifier = if (checkTag.isNotEmpty()) Modifier.testTag(checkTag) else Modifier,
                        )
                    }
                }
                Text(
                    text = subtitleAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            InlineAudioListenButton(
                isPlaying = isPlayingPreview,
                contentDescriptionAr = if (isPlayingPreview) {
                    "إيقاف معاينة صوت $titleAr"
                } else {
                    "تشغيل معاينة صوت $titleAr"
                },
                buttonTag = previewButtonTag,
                onClick = onTogglePreview,
            )

            if (showDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(deleteButtonTag),
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.CLOSE,
                        contentDescription = "حذف التسجيل $titleAr",
                        size = 22.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdhanVoiceRecorderDialog(
    recordingState: AdhanVoiceRecordingState,
    previewState: AdhanPreviewState,
    nameDraft: String,
    targetPrayer: PrayerType?,
    onNameChange: (String) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onToggleDraftPreview: () -> Unit,
    onSaveRecorded: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "التسجيل بالميكروفون",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (recordingState) {
                    AdhanVoiceRecordingState.Idle -> {
                        Text(
                            text = "اضغط على زر بدء التسجيل لالتقاط صوت الأذان مباشرة من الميكروفون.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = onStartRecording,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("adhan_recorder_start_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NoorNavySurface,
                                contentColor = NoorGoldLight,
                            ),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.RECITER_MIC,
                                contentDescription = null,
                                size = 22.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("بدء التسجيل الآن")
                        }
                    }

                    is AdhanVoiceRecordingState.Recording -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "جارٍ التسجيل الآن… ${formatSecondsArabic(recordingState.elapsedSeconds)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                        Button(
                            onClick = onStopRecording,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("adhan_recorder_stop_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                        ) {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.PAUSE,
                                contentDescription = null,
                                size = 20.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إيقاف وإنهاء التسجيل")
                        }
                    }

                    is AdhanVoiceRecordingState.ReadyToSave -> {
                        val isPreviewingDraft = previewState is AdhanPreviewState.Playing &&
                            previewState.soundId == AdhanAudioManager.DRAFT_PREVIEW_KEY

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "مدة التسجيل: ${formatDurationArabic(recordingState.durationMs)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                IconButton(
                                    onClick = onToggleDraftPreview,
                                    modifier = Modifier.testTag("adhan_recorder_preview_draft_button"),
                                ) {
                                    HodaAssetIcon(
                                        assetName = if (isPreviewingDraft) Hoda3DIcons.PAUSE else Hoda3DIcons.PLAY,
                                        contentDescription = if (isPreviewingDraft) "إيقاف المعاينة" else "تشغيل المعاينة",
                                        size = 24.dp,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = onNameChange,
                            label = { Text(stringResource(R.string.adhan_custom_name_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adhan_recorded_name_input"),
                        )

                        Text(
                            text = if (targetPrayer != null) {
                                "سيُحفظ ويُعيّن لصلاة ${targetPrayer.displayNameAr}."
                            } else {
                                "سيُحفظ ويُعيّن اختيارًا عامًا لجميع الصلوات."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (recordingState is AdhanVoiceRecordingState.ReadyToSave) {
                Button(
                    onClick = onSaveRecorded,
                    enabled = nameDraft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("adhan_save_recorded_button"),
                ) {
                    Text(stringResource(R.string.adhan_save_button))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

/**
 * Compact modal bottom sheet displaying the complete Adhan sound selector when opened from
 * PrayerSettingsSheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdhanSoundSettingsSheet(
    adhanPreferences: AdhanSoundPreferences,
    previewState: AdhanPreviewState,
    recordingState: AdhanVoiceRecordingState,
    feedbackMessage: String?,
    onDismiss: () -> Unit,
    onSetGlobalSound: (String) -> Unit,
    onSetPrayerSound: (PrayerType, String?) -> Unit,
    onTogglePreview: (String, Boolean) -> Unit,
    onStopPreview: () -> Unit,
    onStartVoiceRecording: () -> Unit,
    onStopVoiceRecording: () -> Unit,
    onDiscardVoiceRecording: () -> Unit,
    onToggleDraftRecordingPreview: () -> Unit,
    onSaveRecordedAdhan: (String, PrayerType?) -> Unit,
    onImportCustomFile: (Uri, String, PrayerType?) -> Unit,
    onDeleteCustomRecording: (String) -> Unit,
    onReportMessage: (String) -> Unit,
    onClearFeedback: () -> Unit,
    onScheduleTestAdhan: () -> Unit = {},
    overrideReadinessStatus: com.example.notifications.AdhanReadinessStatus? = null,
    nextPrayerNotificationEnabled: Boolean = true,
    onToggleNextPrayerNotification: (Boolean) -> Unit = {},
    onNotificationPermissionGranted: () -> Unit = {},
    audioDownloadsState: AudioDownloadsUiState? = null,
    onRefreshAudioManifest: () -> Unit = {},
    onDownloadAdhanItems: (List<DownloadableAudioItem>) -> Unit = {},
    onDownloadAllAdhan: () -> Unit = {},
    onConfirmMobileDataDownload: () -> Unit = {},
    onDismissMobileDataConfirm: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = {
            onStopPreview()
            onDismiss()
        },
        sheetState = sheetState,
        modifier = Modifier.testTag("adhan_sound_settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AdhanSoundSectionCard(
                adhanPreferences = adhanPreferences,
                previewState = previewState,
                recordingState = recordingState,
                feedbackMessage = feedbackMessage,
                onSetGlobalSound = onSetGlobalSound,
                onSetPrayerSound = onSetPrayerSound,
                onTogglePreview = onTogglePreview,
                onStopPreview = onStopPreview,
                onStartVoiceRecording = onStartVoiceRecording,
                onStopVoiceRecording = onStopVoiceRecording,
                onDiscardVoiceRecording = onDiscardVoiceRecording,
                onToggleDraftRecordingPreview = onToggleDraftRecordingPreview,
                onSaveRecordedAdhan = onSaveRecordedAdhan,
                onImportCustomFile = onImportCustomFile,
                onDeleteCustomRecording = onDeleteCustomRecording,
                onReportMessage = onReportMessage,
                onClearFeedback = onClearFeedback,
                onScheduleTestAdhan = onScheduleTestAdhan,
                overrideReadinessStatus = overrideReadinessStatus,
                showReadinessSection = false,
                nextPrayerNotificationEnabled = nextPrayerNotificationEnabled,
                onToggleNextPrayerNotification = onToggleNextPrayerNotification,
                onNotificationPermissionGranted = onNotificationPermissionGranted,
                audioDownloadsState = audioDownloadsState,
                onRefreshAudioManifest = onRefreshAudioManifest,
                onDownloadAdhanItems = onDownloadAdhanItems,
                onDownloadAllAdhan = onDownloadAllAdhan,
                onConfirmMobileDataDownload = onConfirmMobileDataDownload,
                onDismissMobileDataConfirm = onDismissMobileDataConfirm,
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

private fun formatDurationArabic(durationMs: Long): String {
    val totalSeconds = (durationMs / 1_000L).toInt().coerceAtLeast(1)
    return formatSecondsArabic(totalSeconds)
}

private fun formatSecondsArabic(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val minStr = minutes.toString().padStart(2, '0')
    val secStr = seconds.toString().padStart(2, '0')
    return "$minStr:$secStr"
}
