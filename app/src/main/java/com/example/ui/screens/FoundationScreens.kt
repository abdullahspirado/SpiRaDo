package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entities.PrayerTime
import com.example.diagnostics.AppCrashLogger
import com.example.domain.model.AppFontSize
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserPreferences
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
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
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_hero_card"),
        containerColor = HodaTheme.colors.PrimaryEmerald,
        isOnDarkSurface = true,
        elevation = spacing.cardElevation,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = spacing.heroDomeSize * 2 - spacing.xl),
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
                                maxLines = 2,
                            )
                            Text(
                                text = stringResource(R.string.home_greeting_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = HodaTheme.colors.OnEmeraldMuted,
                                maxLines = 2,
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
                                maxLines = 2,
                            )
                        },
                        leadingIcon = {
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.LOCATION_PIN,
                                contentDescription = null,
                                size = spacing.lg,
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
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meeting_mode_card"),
        containerColor = if (enabled) {
            HodaTheme.colors.PrimaryEmerald
        } else {
            MaterialTheme.colorScheme.surface
        },
        isOnDarkSurface = enabled || HodaTheme.isDark,
        elevation = spacing.cardElevation,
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
                HodaAssetIcon(
                    assetName = if (enabled) Hoda3DIcons.BELL else Hoda3DIcons.ADHAN_BELL,
                    contentDescription = null,
                    size = 28.dp,
                    modifier = Modifier.alpha(if (enabled) 0.72f else 1f),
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
                    Triple(AppThemeMode.LIGHT, "فاتح", Hoda3DIcons.DHUHR),
                    Triple(AppThemeMode.DARK, "داكن", Hoda3DIcons.CRESCENT),
                    Triple(AppThemeMode.SYSTEM, "حسب النظام", Hoda3DIcons.SETTINGS_GEAR),
                )
                modes.forEachIndexed { index, (mode, shortLabel, iconAsset) ->
                    SegmentedButton(
                        selected = selectedMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        modifier = Modifier.testTag("theme_mode_${mode.name}"),
                        icon = {
                            HodaAssetIcon(
                                assetName = iconAsset,
                                contentDescription = null,
                                size = spacing.lg,
                            )
                        },
                    ) {
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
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
    appFontSize: AppFontSize = AppFontSize.NORMAL,
    onAppFontSizeChange: (AppFontSize) -> Unit = {},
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.MORE_GRID,
                        contentDescription = null,
                        size = 34.dp,
                    )
                    Text(
                        text = stringResource(R.string.nav_more),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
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
                            HodaAssetIcon(
                                assetName = Hoda3DIcons.SETTINGS_GEAR,
                                contentDescription = null,
                                size = 30.dp,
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
                        HodaAssetIcon(
                            assetName = Hoda3DIcons.BACK_ARROW,
                            contentDescription = null,
                            size = 20.dp,
                            modifier = Modifier.graphicsLayer { scaleX = -1f },
                        )
                    }
                }
            }

            // Persisted app-wide Font Size preference («صغير / عادي / كبير»)
            item {
                AppFontSizeSelectorCard(
                    selectedSize = appFontSize,
                    onSelectSize = onAppFontSizeChange,
                )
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
                        iconAsset = Hoda3DIcons.HEADPHONE,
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
                        iconAsset = Hoda3DIcons.DOWNLOAD,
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
                        iconAsset = Hoda3DIcons.ADHAN_BELL,
                        onClick = onOpenAdhanReliability,
                        testTag = "more_open_adhan_reliability_button",
                    )
                }
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.module_adhkar_title),
                    subtitle = "الأوراد اليومية: $wirdCount • الأذكار: $adhkarCount",
                    iconAsset = Hoda3DIcons.CRESCENT,
                    onClick = onOpenAdhkar,
                    testTag = "more_wird_preview_card",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.ruqyah_title),
                    subtitle = stringResource(R.string.ruqyah_home_subtitle),
                    iconAsset = Hoda3DIcons.LOCK,
                    onClick = onOpenRuqyah,
                    testTag = "more_open_ruqyah_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.reflection_title),
                    subtitle = stringResource(R.string.reflection_subtitle),
                    iconAsset = Hoda3DIcons.HEART_HANDS,
                    onClick = onOpenSelfReflection,
                    testTag = "more_open_reflection_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.tasbeeh_title),
                    subtitle = stringResource(R.string.tasbeeh_open_button),
                    iconAsset = Hoda3DIcons.COUNTER,
                    onClick = onOpenTasbeeh,
                    testTag = "more_open_tasbeeh_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.smart_tasbeeh_title),
                    subtitle = stringResource(R.string.smart_tasbeeh_subtitle),
                    iconAsset = Hoda3DIcons.SOUND_WAVE,
                    onClick = onOpenSmartTasbeeh,
                    testTag = "more_open_smart_tasbeeh_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.zakat_title),
                    subtitle = stringResource(R.string.zakat_subtitle),
                    iconAsset = Hoda3DIcons.ZAKAT_SCALE,
                    onClick = onOpenZakatCalculator,
                    testTag = "more_open_zakat_button",
                )
            }

            item {
                MoreToolCard(
                    title = stringResource(R.string.more_send_crash_report_title),
                    subtitle = stringResource(R.string.more_send_crash_report_subtitle),
                    iconAsset = Hoda3DIcons.ENVELOPE,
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
    iconAsset: String,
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
                HodaAssetIcon(
                    assetName = iconAsset,
                    contentDescription = null,
                    size = 30.dp,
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
                )
            }
            HodaAssetIcon(
                assetName = Hoda3DIcons.BACK_ARROW,
                contentDescription = null,
                size = 18.dp,
                modifier = Modifier.graphicsLayer { scaleX = -1f },
            )
        }
    }
}

@Composable
private fun AppFontSizeSelectorCard(
    selectedSize: AppFontSize,
    onSelectSize: (AppFontSize) -> Unit,
) {
    val spacing = HodaTheme.spacing
    val options = listOf(
        AppFontSize.SMALL to stringResource(R.string.more_font_size_small),
        AppFontSize.NORMAL to stringResource(R.string.more_font_size_normal),
        AppFontSize.LARGE to stringResource(R.string.more_font_size_large),
    )
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("more_font_size_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.FONT_SIZE,
                        contentDescription = null,
                        size = 28.dp,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.more_font_size_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.more_font_size_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, (size, label) ->
                    SegmentedButton(
                        selected = selectedSize == size,
                        onClick = { onSelectSize(size) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        modifier = Modifier
                            .heightIn(min = spacing.minTouchTarget)
                            .testTag("more_font_size_${size.name}"),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selectedSize == size) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
