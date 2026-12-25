package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.net.Uri
import com.example.R
import com.example.audio.AdhanPreviewState
import com.example.audio.AdhanVoiceRecordingState
import com.example.data.local.entities.PrayerTime
import com.example.domain.huda.HudaProgressSummary
import com.example.domain.model.AppThemeMode
import com.example.domain.model.LocationMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType
import com.example.ui.LocationSyncState
import com.example.ui.components.AdhanSoundSectionCard
import com.example.ui.components.DetectMyLocationCard
import com.example.ui.components.HijriAndFastingSettingsCard
import com.example.ui.components.HomeHijriGregorianBanner
import com.example.ui.components.TodayPrayerTimesCard
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface
import kotlinx.coroutines.delay

@Composable
fun HomeFoundationScreen(
    preferences: UserPreferences,
    wirdCount: Int,
    adhkarCount: Int,
    prayerAlertCount: Int,
    tasbeehTodayTotal: Int = 0,
    todayPrayerTime: PrayerTime?,
    tomorrowPrayerTime: PrayerTime?,
    hudaProgressSummary: HudaProgressSummary? = null,
    hasSavedTodayReflection: Boolean = false,
    onToggleMeetingMode: (Boolean) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onOpenCitySetup: () -> Unit,
    onRecalculatePrayerTimes: () -> Unit = {},
    onNavigateToPrayer: () -> Unit,
    onNavigateToAdhkar: () -> Unit,
    onNavigateToTasbeeh: () -> Unit = {},
    onNavigateToSmartTasbeeh: () -> Unit = {},
    onNavigateToHudaSteps: () -> Unit = {},
    onNavigateToSelfReflection: () -> Unit = {},
    todayDateIso: String = "",
    onOpenHijriSettings: () -> Unit = {},
    onNavigateToZakat: () -> Unit = {},
    onNavigateToSalawat: () -> Unit = {},
    onNavigateToRuqyah: () -> Unit = {},
    isRecalculatingPrayerTimes: Boolean = false,
) {
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowEpochMs = System.currentTimeMillis()
        }
    }

    val nextPrayer = remember(todayPrayerTime, tomorrowPrayerTime, nowEpochMs) {
        PrayerTimeCalculator.resolveNextPrayer(
            today = todayPrayerTime,
            tomorrow = tomorrowPrayerTime,
            nowEpochMs = nowEpochMs,
            includeSunrise = false,
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val displayDate = remember(todayDateIso, preferences.timeZoneId) {
            CalendarDate.tryParseIso(todayDateIso) ?: CalendarDate.todayIn(preferences.timeZoneId)
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                HomeHijriGregorianBanner(
                    date = displayDate,
                    hijriOffsetDays = preferences.hijriOffsetDays,
                    onClick = onOpenHijriSettings,
                )
            }

            item {
                TodayPrayerTimesCard(
                    todayPrayerTime = todayPrayerTime,
                    nextPrayer = nextPrayer,
                    nowEpochMs = nowEpochMs,
                    onRecalculate = onRecalculatePrayerTimes,
                    onOpenFullSchedule = onNavigateToPrayer,
                    isRecalculating = isRecalculatingPrayerTimes,
                    cityNameAr = preferences.cityNameAr,
                    showIntegratedNextPrayerHeader = true,
                )
            }

            item {
                val salawat = preferences.salawatPreferences
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateToSalawat)
                        .testTag("home_salawat_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NoorNavySurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = NoorGold,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.salawat_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (salawat.enabled) {
                                    "مفعّل • كل ${com.example.domain.salawat.SalawatReminderPreferences.formatIntervalAr(salawat.safeIntervalSeconds)}"
                                } else {
                                    stringResource(R.string.salawat_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateToRuqyah)
                        .testTag("home_ruqyah_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.7f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF013B2C)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = NoorGoldLight,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ruqyah_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.ruqyah_home_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBrandHeroCard(
    preferences: UserPreferences,
    onOpenCitySetup: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_hero_card"),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_noor_hero_bg_1795975610212),
                contentDescription = stringResource(R.string.cd_hero_background),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                NoorNavyDeep.copy(alpha = 0.45f),
                                NoorNavyDeep.copy(alpha = 0.92f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_noor_logo_1795975610992),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_brand_full),
                                style = MaterialTheme.typography.titleLarge,
                                color = NoorGoldLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.home_greeting_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    AssistChip(
                        onClick = onOpenCitySetup,
                        modifier = Modifier.testTag("home_change_city_chip"),
                        label = {
                            Text(
                                text = preferences.cityNameAr,
                                color = NoorGoldLight,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = NoorGold,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${preferences.cityNameAr}، ${preferences.countryNameAr}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text(
                        text = "${preferences.calculationMethod.displayNameAr} • ${preferences.timeZoneId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NoorGoldLight.copy(alpha = 0.9f),
                    )
                    Text(
                        text = "المذهب: ${preferences.asrMadhab.displayNameAr}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MeetingModeQuickCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meeting_mode_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) {
                NoorNavySurface
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) NoorGold else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (enabled) Icons.Filled.DoNotDisturbOn else Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = if (enabled) NoorGold else MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text(
                        text = stringResource(R.string.home_meeting_mode_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (enabled) R.string.home_meeting_mode_active else R.string.home_meeting_mode_inactive,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) NoorGoldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("meeting_mode_switch"),
            )
        }
    }
}

@Composable
fun ThemeModeSelectorCard(
    selectedMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_theme_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(
                    Triple(AppThemeMode.SYSTEM, "النظام", Icons.Filled.SettingsBrightness),
                    Triple(AppThemeMode.LIGHT, "نهاري", Icons.Filled.LightMode),
                    Triple(AppThemeMode.DARK, "ليلي", Icons.Filled.DarkMode),
                )
                modes.forEachIndexed { index, (mode, shortLabel, icon) ->
                    SegmentedButton(
                        selected = selectedMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        modifier = Modifier.testTag("theme_mode_${mode.name}"),
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    ) {
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MoreShellScreen(
    preferences: UserPreferences,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onToggleMeetingMode: (Boolean) -> Unit,
    onOpenCitySetup: () -> Unit,
    onOpenPrayerSettings: () -> Unit = {},
    onOpenTasbeeh: () -> Unit = {},
    onOpenSmartTasbeeh: () -> Unit = {},
    onOpenHudaSteps: () -> Unit = {},
    onOpenSelfReflection: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    todayDateIso: String = "",
    onUpdateHijriOffset: (Int) -> Unit = {},
    onToggleFastingReminder: (Boolean) -> Unit = {},
    onUpdateFastingReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onOpenZakatCalculator: () -> Unit = {},
    locationSyncState: LocationSyncState = LocationSyncState.Idle,
    onRequestGpsUpdate: () -> Unit = {},
    onLocationPermissionDenied: () -> Unit = {},
    adhanPreviewState: AdhanPreviewState = AdhanPreviewState.Idle,
    adhanRecordingState: AdhanVoiceRecordingState = AdhanVoiceRecordingState.Idle,
    adhanFeedback: String? = null,
    onSetGlobalAdhanSound: (String) -> Unit = {},
    onSetPrayerAdhanSound: (PrayerType, String?) -> Unit = { _, _ -> },
    onToggleAdhanPreview: (String, Boolean) -> Unit = { _, _ -> },
    onStopAdhanPreview: () -> Unit = {},
    onStartAdhanVoiceRecording: () -> Unit = {},
    onStopAdhanVoiceRecording: () -> Unit = {},
    onDiscardAdhanVoiceRecording: () -> Unit = {},
    onToggleDraftAdhanPreview: () -> Unit = {},
    onSaveRecordedAdhan: (String, PrayerType?) -> Unit = { _, _ -> },
    onImportCustomAdhanFile: (Uri, String, PrayerType?) -> Unit = { _, _, _ -> },
    onDeleteCustomAdhanRecording: (String) -> Unit = {},
    onReportAdhanMessage: (String) -> Unit = {},
    onClearAdhanFeedback: () -> Unit = {},
    onOpenSalawatSettings: () -> Unit = {},
    onScheduleTestAdhan: () -> Unit = {},
    onToggleNextPrayerNotification: (Boolean) -> Unit = {},
    onNotificationPermissionGranted: () -> Unit = {},
    onOpenAppHealth: () -> Unit = {},
    wirdCount: Int = 0,
    adhkarCount: Int = 0,
    onOpenAdhkar: () -> Unit = {},
    onOpenRuqyah: () -> Unit = {},
) {
    val todayDate = remember(todayDateIso, preferences.timeZoneId) {
        CalendarDate.tryParseIso(todayDateIso) ?: CalendarDate.todayIn(preferences.timeZoneId)
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("more_shell_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.module_more_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                ThemeModeSelectorCard(
                    selectedMode = preferences.themeMode,
                    onThemeModeChange = onThemeModeChange,
                )
            }

            item {
                MeetingModeQuickCard(
                    enabled = preferences.meetingModeEnabled,
                    onToggle = onToggleMeetingMode,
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
                    nextPrayerNotificationEnabled = preferences.nextPrayerNotificationEnabled,
                    onToggleNextPrayerNotification = onToggleNextPrayerNotification,
                    onNotificationPermissionGranted = onNotificationPermissionGranted,
                )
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
                Button(
                    onClick = onOpenAppHealth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_app_health_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.app_health_open_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.more_location_zakat_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("more_location_zakat_section"),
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
                    buttonTestTag = "more_detect_my_location_button",
                )
            }

            item {
                Button(
                    onClick = onOpenCitySetup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_change_city_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.settings_location_change),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenZakatCalculator)
                        .testTag("more_open_zakat_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NoorNavySurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Calculate,
                                contentDescription = null,
                                tint = NoorGold,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.zakat_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.zakat_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onOpenSalawatSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_salawat_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.salawat_open_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Button(
                    onClick = onOpenPrayerSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_prayer_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "إعدادات المواقيت والتنبيهات والهجري",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.more_shortcuts_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("more_shortcuts_section"),
                )
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAdhkar)
                        .testTag("more_wird_preview_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NoorNavySurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = NoorGold,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.module_adhkar_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "الأوراد اليومية: $wirdCount • الأذكار: $adhkarCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onOpenRuqyah,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_ruqyah_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF013B2C),
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = NoorGoldLight,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.ruqyah_title),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Button(
                    onClick = onOpenHudaSteps,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_huda_steps_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.huda_steps_open_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Button(
                    onClick = onOpenSelfReflection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_reflection_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SelfImprovement,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.reflection_open_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Button(
                    onClick = onOpenTasbeeh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_tasbeeh_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RadioButtonChecked,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.tasbeeh_open_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Button(
                    onClick = onOpenSmartTasbeeh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_smart_tasbeeh_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoorNavySurface,
                        contentColor = NoorGoldLight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sensors,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.smart_tasbeeh_open_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Button(
                    onClick = onOpenAbout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("more_open_about_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.about_title),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            text = stringResource(R.string.settings_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
