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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.LocalAppContainer
import com.example.domain.recitations.RecitationFormatters
import kotlinx.coroutines.launch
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
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.AppThemeMode
import com.example.domain.model.LocationMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.IqamahDurations
import com.example.domain.prayer.PrayerType
import com.example.ui.LocationSyncState
import java.util.Locale
import com.example.ui.components.AdhanReadinessAndTestCard
import com.example.ui.components.CalculationDetailsCard
import com.example.ui.components.DetectMyLocationCard
import com.example.ui.components.HijriAndFastingSettingsCard
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaOrnamentDivider
import com.example.ui.theme.hoda.HodaTheme

/**
 * Consolidated Settings screen accessed from «المزيد ← الإعدادات» (and the Home settings icon).
 * Organizes app settings into 4 clear, non-duplicated sections using HodaTheme tokens only:
 * 1. المظهر (Appearance)
 * 2. الإشعارات (Notifications)
 * 3. الموقع والمواقيت (Location & Times, including astronomical calculation details)
 * 4. عن التطبيق (About & Privacy)
 *
 * Per-prayer Adhan enable/disable and muezzin sound selection live inside PrayerTimesScreen.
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
    onToggleSunriseAlert: (Boolean) -> Unit = {},
    onUpdateIqamahMinutes: (PrayerType, Int) -> Unit = { _, _ -> },
    todayPrayerTime: PrayerTime? = null,
    onOpenAppearance: () -> Unit = {},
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
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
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
                    HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f))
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
                val displayTheme = when (preferences.themeMode) {
                    AppThemeMode.DARK -> AppThemeMode.NAVY
                    AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                    else -> preferences.themeMode
                }
                SettingsActionRowCard(
                    title = stringResource(R.string.appearance_screen_title),
                    subtitle = stringResource(R.string.appearance_current_value, displayTheme.labelAr),
                    icon = Icons.Filled.Palette,
                    onClick = onOpenAppearance,
                    testTag = "settings_open_appearance_button",
                )
            }

            // 2. الإشعارات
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
                SettingsToggleRowCard(
                    title = stringResource(R.string.settings_sunrise_alert_title),
                    subtitle = stringResource(R.string.settings_sunrise_alert_desc),
                    checked = preferences.sunriseAlertEnabled,
                    onCheckedChange = onToggleSunriseAlert,
                    cardTestTag = "settings_sunrise_alert_card",
                    switchTestTag = "settings_sunrise_alert_switch",
                )
            }
            item {
                IqamahDurationsCard(
                    durations = preferences.iqamahDurations,
                    onUpdateMinutes = onUpdateIqamahMinutes,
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

            item {
                CalculationDetailsCard(
                    preferences = preferences,
                    todayPrayerTime = todayPrayerTime,
                )
            }

            item {
                RecitationsStorageSettingsCard()
            }

            // 4. عن التطبيق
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
        HodaOrnamentDivider()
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
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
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
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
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

@Composable
private fun IqamahDurationsCard(
    durations: IqamahDurations,
    onUpdateMinutes: (PrayerType, Int) -> Unit,
) {
    val spacing = HodaTheme.spacing
    val prayers = remember {
        listOf(
            PrayerType.FAJR,
            PrayerType.DHUHR,
            PrayerType.ASR,
            PrayerType.MAGHRIB,
            PrayerType.ISHA,
        )
    }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_iqamah_durations_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.settings_iqamah_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_iqamah_section_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(
                color = HodaTheme.colors.MutedGold.copy(alpha = 0.28f),
                modifier = Modifier.padding(vertical = spacing.xs),
            )
            prayers.forEach { prayer ->
                val currentMinutes = durations.minutesFor(prayer)
                val key = prayer.key.lowercase(Locale.US)
                val minutesArabicIndic = com.example.notifications.NextPrayerNotificationFormatter.toArabicIndic(currentMinutes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_iqamah_row_$key"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = prayer.displayNameAr,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        IconButton(
                            onClick = {
                                if (currentMinutes > IqamahDurations.MIN_MINUTES) {
                                    onUpdateMinutes(prayer, currentMinutes - 1)
                                }
                            },
                            enabled = currentMinutes > IqamahDurations.MIN_MINUTES,
                            modifier = Modifier.testTag("settings_iqamah_minus_$key"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = stringResource(R.string.cd_iqamah_decrease, prayer.displayNameAr),
                                tint = HodaTheme.colors.MutedGoldDeep,
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_iqamah_minutes_value, minutesArabicIndic),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("settings_iqamah_value_$key"),
                        )
                        IconButton(
                            onClick = {
                                if (currentMinutes < IqamahDurations.MAX_MINUTES) {
                                    onUpdateMinutes(prayer, currentMinutes + 1)
                                }
                            },
                            enabled = currentMinutes < IqamahDurations.MAX_MINUTES,
                            modifier = Modifier.testTag("settings_iqamah_plus_$key"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.cd_iqamah_increase, prayer.displayNameAr),
                                tint = HodaTheme.colors.MutedGoldDeep,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecitationsStorageSettingsCard() {
    val spacing = HodaTheme.spacing
    val repository = LocalAppContainer.current.recitersRepository
    val downloadsVersion by repository.downloadsVersion.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var totalBytes by remember { mutableLongStateOf(0L) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(downloadsVersion) {
        totalBytes = repository.getTotalDownloadedBytes()
    }

    val formattedSize = remember(totalBytes) {
        RecitationFormatters.formatBytes(totalBytes)
    }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_recitations_storage_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                )
                Text(
                    text = stringResource(R.string.settings_recitations_storage_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = if (totalBytes > 0L) {
                    stringResource(R.string.settings_recitations_storage_size, formattedSize)
                } else {
                    stringResource(R.string.settings_recitations_empty_storage)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_recitations_storage_size_text"),
            )
            if (totalBytes > 0L) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spacing.minTouchTarget)
                        .testTag("settings_delete_recitations_button"),
                    shape = HodaTheme.shapes.capsule,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(spacing.lg),
                    )
                    Spacer(modifier = Modifier.size(spacing.sm))
                    Text(
                        text = stringResource(R.string.settings_recitations_delete_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            modifier = Modifier.testTag("settings_delete_recitations_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.settings_recitations_delete_confirm_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_recitations_delete_confirm_body, formattedSize),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            repository.deleteAllDownloadedRecitations()
                            totalBytes = repository.getTotalDownloadedBytes()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("settings_delete_recitations_confirm_button"),
                ) {
                    Text(stringResource(R.string.settings_recitations_delete_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.recitations_cancel))
                }
            },
        )
    }
}

