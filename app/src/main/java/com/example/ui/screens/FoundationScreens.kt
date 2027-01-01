package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.R
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.ui.platform.LocalContext
import com.example.diagnostics.AppCrashLogger
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaOrnamentDivider
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.hoda.SafeDrawableImage

@Composable
fun HomeFoundationScreen(
    preferences: UserPreferences,
    todayPrayerTime: PrayerTime?,
    tomorrowPrayerTime: PrayerTime?,
    hasSavedTodayReflection: Boolean = false,
    onOpenCitySetup: () -> Unit,
    onNavigateToPrayer: () -> Unit,
    onNavigateToAdhkar: () -> Unit,
    onNavigateToTasbeeh: () -> Unit = {},
    onNavigateToSelfReflection: () -> Unit = {},
    todayDateIso: String = "",
    onOpenHijriSettings: () -> Unit = {},
    onNavigateToRuqyah: () -> Unit = {},
    lastQuranPage: Int = 1,
    lastQuranSurahNameAr: String? = null,
    hasQuranBookmarks: Boolean = false,
    onNavigateToQibla: () -> Unit = onNavigateToPrayer,
    onNavigateToQuran: () -> Unit = {},
    onNavigateToDua: () -> Unit = onNavigateToAdhkar,
    onNavigateToStories: () -> Unit = {},
    onOpenSettings: () -> Unit = onOpenHijriSettings,
    onNavigateToSalawat: () -> Unit = {},
    onNavigateToRecitations: (() -> Unit)? = null,
) {
    HodaHomeScreen(
        preferences = preferences,
        todayPrayerTime = todayPrayerTime,
        tomorrowPrayerTime = tomorrowPrayerTime,
        todayDateIso = todayDateIso,
        hasSavedTodayReflection = hasSavedTodayReflection,
        lastQuranPage = lastQuranPage,
        lastQuranSurahNameAr = lastQuranSurahNameAr,
        hasQuranBookmarks = hasQuranBookmarks,
        onOpenCitySetup = onOpenCitySetup,
        onOpenSettings = onOpenSettings,
        onOpenHijriSettings = onOpenHijriSettings,
        onNavigateToPrayer = onNavigateToPrayer,
        onNavigateToQibla = onNavigateToQibla,
        onNavigateToAdhkar = onNavigateToAdhkar,
        onNavigateToTasbeeh = onNavigateToTasbeeh,
        onNavigateToQuran = onNavigateToQuran,
        onNavigateToDua = onNavigateToDua,
        onNavigateToStories = onNavigateToStories,
        onNavigateToRuqyah = onNavigateToRuqyah,
        onNavigateToSelfReflection = onNavigateToSelfReflection,
        onNavigateToSalawat = onNavigateToSalawat,
        onNavigateToRecitations = onNavigateToRecitations,
    )
}

@Composable
fun HomeBrandHeroCard(
    preferences: UserPreferences,
    onOpenCitySetup: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_hero_card"),
        shape = HodaTheme.shapes.card,
        elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(spacing.heroDomeSize * 2 - spacing.xl),
        ) {
            SafeDrawableImage(
                resId = R.drawable.img_noor_hero_bg_1795975610212,
                contentDescription = stringResource(R.string.cd_hero_background),
                contentScale = ContentScale.Crop,
                maxDimensionPx = 768,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                HodaTheme.colors.PrimaryEmerald.copy(alpha = 0.72f),
                                HodaTheme.colors.PrimaryEmerald.copy(alpha = 0.94f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(spacing.xl),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        SafeDrawableImage(
                            resId = R.drawable.ic_noor_logo_1795975610992,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            maxDimensionPx = 256,
                            modifier = Modifier
                                .size(spacing.minTouchTarget - spacing.xs)
                                .clip(HodaTheme.shapes.circle),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = HodaTheme.colors.OnEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.home_greeting_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = HodaTheme.colors.OnEmeraldMuted,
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
                                color = HodaTheme.colors.OnEmerald,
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
                                tint = HodaTheme.colors.MutedGold,
                                modifier = Modifier.size(spacing.lg),
                            )
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = "${preferences.cityNameAr}، ${preferences.countryNameAr}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = HodaTheme.colors.OnEmerald,
                    )
                    Text(
                        text = "${preferences.calculationMethod.displayNameAr} • ${preferences.asrMadhab.displayNameAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = HodaTheme.colors.OnEmeraldMuted,
                    )
                }
            }
        }
    }
}

@Composable
fun MeetingModeQuickCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val spacing = HodaTheme.spacing
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meeting_mode_card"),
        shape = HodaTheme.shapes.card,
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) {
                HodaTheme.colors.PrimaryEmerald
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = spacing.cardElevation),
        border = BorderStroke(
            width = spacing.hairline,
            color = if (enabled) HodaTheme.colors.MutedGold else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (enabled) Icons.Filled.DoNotDisturbOn else Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                )
                Column {
                    Text(
                        text = stringResource(R.string.home_meeting_mode_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (enabled) HodaTheme.colors.OnEmerald else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (enabled) R.string.home_meeting_mode_active else R.string.home_meeting_mode_inactive,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) HodaTheme.colors.OnEmeraldMuted else MaterialTheme.colorScheme.onSurfaceVariant,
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
    val spacing = HodaTheme.spacing
    HodaIslamicCardFrame(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(R.string.settings_theme_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(
                    Triple(AppThemeMode.LIGHT, "فاتح", Icons.Filled.LightMode),
                    Triple(AppThemeMode.DARK, "داكن", Icons.Filled.DarkMode),
                    Triple(AppThemeMode.SYSTEM, "حسب النظام", Icons.Filled.SettingsBrightness),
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
                                modifier = Modifier.size(spacing.lg),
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

/**
 * Clean «المزيد» hub:
 * - Prominent top «الإعدادات» entry opening the consolidated SettingsScreen.
 * - Tools & worship shortcuts below with zero duplicated settings and no trace of Huda Steps.
 */
@Composable
fun MoreShellScreen(
    wirdCount: Int = 0,
    adhkarCount: Int = 0,
    onOpenSettings: () -> Unit = {},
    onOpenAdhkar: () -> Unit = {},
    onOpenRuqyah: () -> Unit = {},
    onOpenSelfReflection: () -> Unit = {},
    onOpenTasbeeh: () -> Unit = {},
    onOpenSmartTasbeeh: () -> Unit = {},
    onOpenZakatCalculator: () -> Unit = {},
    onOpenRecitations: (() -> Unit)? = null,
    onOpenAudioDownloads: (() -> Unit)? = null,
    onOpenAdhanReliability: (() -> Unit)? = null,
    onSendCrashReport: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val spacing = HodaTheme.spacing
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
                .testTag("more_shell_screen"),
            contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_more),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Prominent entry to consolidated Settings
            item {
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("more_open_settings_button"),
                    containerColor = HodaTheme.colors.PrimaryEmerald,
                    isOnDarkSurface = true,
                    elevation = spacing.heroElevation,
                    onClick = onOpenSettings,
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
                                .background(HodaTheme.colors.EmeraldGradientLight),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                tint = HodaTheme.colors.MutedGold,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_screen_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = HodaTheme.colors.OnEmerald,
                            )
                            Text(
                                text = stringResource(R.string.settings_open_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = HodaTheme.colors.OnEmeraldMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = HodaTheme.colors.OnEmeraldMuted,
                        )
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.sm)
                        .testTag("more_shortcuts_section"),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.more_tools_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    HodaOrnamentDivider()
                }
            }

            if (onOpenRecitations != null) {
                item {
                    MoreToolCard(
                        title = stringResource(R.string.recitations_screen_title),
                        subtitle = stringResource(R.string.recitations_more_subtitle),
                        icon = Icons.Filled.Headphones,
                        onClick = onOpenRecitations,
                        testTag = "more_open_recitations_button",
                    )
                }
            }

            if (onOpenAudioDownloads != null) {
                item {
                    MoreToolCard(
                        title = stringResource(R.string.audio_downloads_title),
                        subtitle = stringResource(R.string.audio_downloads_more_subtitle),
                        icon = Icons.Filled.Headphones,
                        onClick = onOpenAudioDownloads,
                        testTag = "more_open_audio_downloads_button",
                    )
                }
            }

            if (onOpenAdhanReliability != null) {
                item {
                    MoreToolCard(
                        title = stringResource(R.string.adhan_reliability_title),
                        subtitle = stringResource(R.string.adhan_reliability_more_subtitle),
                        icon = Icons.Filled.NotificationsActive,
                        onClick = onOpenAdhanReliability,
                        testTag = "more_open_adhan_reliability_button",
                    )
                }
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.module_adhkar_title),
                    subtitle = "الأوراد اليومية: $wirdCount • الأذكار: $adhkarCount",
                    icon = Icons.Filled.AutoAwesome,
                    onClick = onOpenAdhkar,
                    testTag = "more_wird_preview_card",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.ruqyah_title),
                    subtitle = stringResource(R.string.ruqyah_home_subtitle),
                    icon = Icons.Filled.Shield,
                    onClick = onOpenRuqyah,
                    testTag = "more_open_ruqyah_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.reflection_title),
                    subtitle = stringResource(R.string.reflection_subtitle),
                    icon = Icons.Filled.SelfImprovement,
                    onClick = onOpenSelfReflection,
                    testTag = "more_open_reflection_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.tasbeeh_title),
                    subtitle = stringResource(R.string.tasbeeh_open_button),
                    icon = Icons.Outlined.RadioButtonChecked,
                    onClick = onOpenTasbeeh,
                    testTag = "more_open_tasbeeh_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.smart_tasbeeh_title),
                    subtitle = stringResource(R.string.smart_tasbeeh_subtitle),
                    icon = Icons.Filled.Sensors,
                    onClick = onOpenSmartTasbeeh,
                    testTag = "more_open_smart_tasbeeh_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.zakat_title),
                    subtitle = stringResource(R.string.zakat_subtitle),
                    icon = Icons.Filled.Calculate,
                    onClick = onOpenZakatCalculator,
                    testTag = "more_open_zakat_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.more_send_crash_report_title),
                    subtitle = stringResource(R.string.more_send_crash_report_subtitle),
                    icon = Icons.Filled.BugReport,
                    onClick = {
                        if (onSendCrashReport != null) {
                            onSendCrashReport()
                        } else {
                            AppCrashLogger.shareCrashReport(context)
                        }
                    },
                    testTag = "more_send_crash_report_button",
                )
            }
        }
    }
}

@Composable
private fun MoreToolCard(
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
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
