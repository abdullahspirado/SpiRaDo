package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.domain.model.AppThemeMode
import com.example.domain.model.LocationMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerType
import com.example.ui.LocationSyncState
import com.example.ui.components.AdhanReadinessAndTestCard
import com.example.ui.components.AdhanSoundSectionCard
import com.example.ui.components.DetectMyLocationCard
import com.example.ui.components.HijriAndFastingSettingsCard
import com.example.ui.theme.hoda.HodaTheme

/**
 * Consolidated Settings screen accessed from «المزيد ← الإعدادات» (and the Home settings icon).
 * Organizes all app settings into 5 clear, non-duplicated sections using HodaTheme tokens only:
 * 1. المظهر (Appearance)
 * 2. الأذان والأصوات (Adhan & Audio)
 * 3. الإشعارات (Notifications)
 * 4. الموقع والمواقيت (Location & Times)
 * 5. عن التطبيق (About & Privacy)
 */
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    todayDateIso: String,
    locationSyncState: LocationSyncState,
    adhanPreviewState: AdhanPreviewState,
    adhanRecordingState: AdhanVoiceRecordingState,
    adhanFeedback: String?,
    onBack: () -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onToggleMeetingMode: (Boolean) -> Unit,
    onOpenCitySetup: () -> Unit,
    onOpenPrayerSettings: () -> Unit,
    onRequestGpsUpdate: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onSetGlobalAdhanSound: (String) -> Unit,
    onSetPrayerAdhanSound: (PrayerType, String?) -> Unit,
    onToggleAdhanPreview: (String, Boolean) -> Unit,
    onStopAdhanPreview: () -> Unit,
    onStartAdhanVoiceRecording: () -> Unit,
    onStopAdhanVoiceRecording: () -> Unit,
    onDiscardAdhanVoiceRecording: () -> Unit,
    onToggleDraftAdhanPreview: () -> Unit,
    onSaveRecordedAdhan: (String, PrayerType?) -> Unit,
    onImportCustomAdhanFile: (Uri, String, PrayerType?) -> Unit,
    onDeleteCustomAdhanRecording: (String) -> Unit,
    onReportAdhanMessage: (String) -> Unit,
    onClearAdhanFeedback: () -> Unit,
    onScheduleTestAdhan: () -> Unit,
    onToggleNextPrayerNotification: (Boolean) -> Unit,
    onNotificationPermissionGranted: () -> Unit,
    onUpdateHijriOffset: (Int) -> Unit,
    onToggleFastingReminder: (Boolean) -> Unit,
    onUpdateFastingReminderTime: (Int, Int) -> Unit,
    onOpenSalawatSettings: () -> Unit,
    onOpenAppHealth: () -> Unit,
    onOpenAbout: () -> Unit,
    onToggleGoodDeedsReminder: (Boolean) -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val spacing = HodaTheme.spacing
    val todayDate = remember(todayDateIso, preferences.timeZoneId) {
        CalendarDate.tryParseIso(todayDateIso) ?: CalendarDate.todayIn(preferences.timeZoneId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = spacing.xxl * 28)
                .testTag("settings_screen"),
            contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.lg),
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
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_settings_back),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // 1. المظهر
            item {
                SettingsSectionHeader(
                    title = stringResource(R.string.settings_section_appearance),
                    icon = Icons.Filled.Palette,
                    testTag = "settings_section_appearance",
                )
            }
            item {
                ThemeModeSelectorCard(
                    selectedMode = preferences.themeMode,
                    onThemeModeChange = onThemeModeChange,
                )
            }

            // 2. الأذان والأصوات (بدون تكرار إشعار الصلاة الجاية)
            item {
                SettingsSectionHeader(
                    title = stringResource(R.string.settings_section_adhan_audio),
                    icon = Icons.Filled.VolumeUp,
                    testTag = "settings_section_adhan_audio",
                )
            }
            item {
                AdhanSoundSectionCard(
                    adhanPreferences = preferences.adhanSoundPreferences,
                    previewState = adhanPreviewState,
                    recordingState = adhanRecordingState,
                    feedbackMessage = adhanFeedback,
                    onSetGlobalSound = onSetGlobalAdhanSound,
                    onSetPrayerSound = onSetPrayerAdhanSound,
                    onTogglePreview = onToggleAdhanPreview,
                    onStopPreview = onStopAdhanPreview,
                    onStartVoiceRecording = onStartAdhanVoiceRecording,
                    onStopVoiceRecording = onStopAdhanVoiceRecording,
                    onDiscardVoiceRecording = onDiscardAdhanVoiceRecording,
                    onToggleDraftRecordingPreview = onToggleDraftAdhanPreview,
                    onSaveRecordedAdhan = onSaveRecordedAdhan,
                    onImportCustomFile = onImportCustomAdhanFile,
                    onDeleteCustomRecording = onDeleteCustomAdhanRecording,
                    onReportMessage = onReportAdhanMessage,
                    onClearFeedback = onClearAdhanFeedback,
                    onScheduleTestAdhan = onScheduleTestAdhan,
                    showReadinessSection = false,
                    nextPrayerNotificationEnabled = preferences.nextPrayerNotificationEnabled,
                    onToggleNextPrayerNotification = onToggleNextPrayerNotification,
                    onNotificationPermissionGranted = onNotificationPermissionGranted,
                )
            }

            // 3. الإشعارات
            item {
                SettingsSectionHeader(
                    title = stringResource(R.string.settings_section_notifications),
                    icon = Icons.Filled.NotificationsActive,
                    testTag = "settings_section_notifications",
                )
            }
            item {
                AdhanReadinessAndTestCard(
                    onScheduleTestAdhan = onScheduleTestAdhan,
                    showNextPrayerToggle = true,
                    nextPrayerNotificationEnabled = preferences.nextPrayerNotificationEnabled,
                    onToggleNextPrayerNotification = onToggleNextPrayerNotification,
                    onNotificationPermissionGranted = onNotificationPermissionGranted,
                )
            }
            item {
                MeetingModeQuickCard(
                    enabled = preferences.meetingModeEnabled,
                    onToggle = onToggleMeetingMode,
                )
            }
            item {
                SettingsActionRowCard(
                    title = stringResource(R.string.salawat_title),
                    subtitle = stringResource(R.string.salawat_subtitle),
                    icon = Icons.Filled.NotificationsActive,
                    onClick = onOpenSalawatSettings,
                    testTag = "settings_open_salawat_button",
                )
            }
            item {
                SettingsToggleRowCard(
                    title = stringResource(R.string.good_deeds_reminder_toggle_title),
                    subtitle = stringResource(R.string.good_deeds_reminder_toggle_desc),
                    checked = preferences.goodDeedsReminderEnabled,
                    onCheckedChange = onToggleGoodDeedsReminder,
                    cardTestTag = "settings_good_deeds_reminder_card",
                    switchTestTag = "settings_good_deeds_reminder_switch",
                )
            }

            // 4. الموقع والمواقيت
            item {
                SettingsSectionHeader(
                    title = stringResource(R.string.settings_section_location),
                    icon = Icons.Filled.LocationOn,
                    testTag = "settings_section_location",
                )
            }
            item {
                HomeBrandHeroCard(
                    preferences = preferences,
                    onOpenCitySetup = onOpenCitySetup,
                )
            }
            item {
                DetectMyLocationCard(
                    currentPlaceNameAr = preferences.cityNameAr,
                    isAutoGps = preferences.locationMode == LocationMode.AUTO_GPS,
                    locationSyncState = locationSyncState,
                    onRequestGpsUpdate = onRequestGpsUpdate,
                    onLocationPermissionDenied = onLocationPermissionDenied,
                    buttonTestTag = "settings_detect_my_location_button",
                )
            }
            item {
                Button(
                    onClick = onOpenCitySetup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spacing.minTouchTarget + spacing.xs)
                        .testTag("settings_change_city_button"),
                    shape = HodaTheme.shapes.capsule,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(spacing.lg),
                    )
                    Spacer(modifier = Modifier.size(spacing.sm))
                    Text(
                        text = stringResource(R.string.settings_location_change),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            item {
                OutlinedButton(
                    onClick = onOpenPrayerSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spacing.minTouchTarget + spacing.xs)
                        .testTag("settings_open_prayer_sheet_button"),
                    shape = HodaTheme.shapes.capsule,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = HodaTheme.colors.MutedGold,
                        modifier = Modifier.size(spacing.lg),
                    )
                    Spacer(modifier = Modifier.size(spacing.sm))
                    Text(
                        text = "ضبط دقائق الصلوات والتنبيهات الفردية",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
            item {
                HijriAndFastingSettingsCard(
                    todayDate = todayDate,
                    hijriOffsetDays = preferences.hijriOffsetDays,
                    fastingReminderEnabled = preferences.fastingReminderEnabled,
                    fastingReminderHour = preferences.fastingReminderHour,
                    fastingReminderMinute = preferences.fastingReminderMinute,
                    onUpdateHijriOffset = onUpdateHijriOffset,
                    onToggleFastingReminder = onToggleFastingReminder,
                    onUpdateFastingReminderTime = onUpdateFastingReminderTime,
                )
            }

            // 5. عن التطبيق
            item {
                SettingsSectionHeader(
                    title = stringResource(R.string.settings_section_about),
                    icon = Icons.Filled.Info,
                    testTag = "settings_section_about",
                )
            }
            item {
                SettingsActionRowCard(
                    title = stringResource(R.string.app_health_open_button),
                    subtitle = stringResource(R.string.app_health_subtitle),
                    icon = Icons.Filled.Shield,
                    onClick = onOpenAppHealth,
                    testTag = "settings_open_app_health_button",
                )
            }
            item {
                SettingsActionRowCard(
                    title = stringResource(R.string.about_title),
                    subtitle = stringResource(R.string.app_tagline),
                    icon = Icons.Filled.Info,
                    onClick = onOpenAbout,
                    testTag = "settings_open_about_button",
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = HodaTheme.shapes.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.settings_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(spacing.sm))
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    icon: ImageVector,
    testTag: String,
) {
    val spacing = HodaTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.sm)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = HodaTheme.colors.MutedGold,
                modifier = Modifier.size(spacing.xl),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        HorizontalDivider(
            thickness = spacing.hairline,
            color = HodaTheme.colors.MutedGold.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun SettingsActionRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    val spacing = HodaTheme.spacing
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HodaTheme.shapes.card)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = HodaTheme.shapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
        border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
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
                    .clip(HodaTheme.shapes.iconBox)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun SettingsToggleRowCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    cardTestTag: String,
    switchTestTag: String,
) {
    val spacing = HodaTheme.spacing
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        shape = HodaTheme.shapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
        border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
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
                    .clip(HodaTheme.shapes.iconBox)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag(switchTestTag),
            )
        }
    }
}
