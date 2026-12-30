package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entities.PrayerTime
import com.example.domain.hijri.UmmAlQuraCalendar
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.NextPrayerInfo
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaOrnamentDivider
import com.example.ui.theme.hoda.HodaTheme
import com.example.ui.theme.hoda.SafeDrawableImage
import com.example.ui.theme.hoda.resolveSafeAmiriBoldFontFamily
import kotlinx.coroutines.delay

/**
 * Redesigned Hoda Home Screen built strictly on [HodaTheme] tokens:
 * 1. Top bar: city + location icon, single-source Hijri date, settings icon.
 * 2. Hero next-prayer card: calm emerald gradient, transparent Kaaba 3D illustration, largest countdown,
 *    one thin gold hairline divider, and prayer time below.
 * 3. Five-prayer horizontal row: upcoming prayer in soft emerald capsule, passed prayers checked.
 * 4. Eight square shortcuts grid in 2 rows of 4: القبلة، الأذكار، المسبحة، المصحف، الدعاء، الأهداف، الرقية، أوقات الصلاة.
 *    (`ruqyah_shield_3d.png` is missing so its icon slot intentionally stays empty.)
 * 5. Self-reflection card («وقفة مع النفس»).
 * 6. Continue-Quran card («أكمل قراءة القرآن») shown only when saved reading progress exists.
 */
@Composable
fun HodaHomeScreen(
    preferences: UserPreferences,
    todayPrayerTime: PrayerTime?,
    tomorrowPrayerTime: PrayerTime?,
    todayDateIso: String,
    hasSavedTodayReflection: Boolean,
    lastQuranPage: Int,
    lastQuranSurahNameAr: String?,
    hasQuranBookmarks: Boolean,
    onOpenCitySetup: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHijriSettings: () -> Unit,
    onNavigateToPrayer: () -> Unit,
    onNavigateToQibla: () -> Unit,
    onNavigateToAdhkar: () -> Unit,
    onNavigateToTasbeeh: () -> Unit,
    onNavigateToQuran: () -> Unit,
    onNavigateToDua: () -> Unit,
    onNavigateToRuqyah: () -> Unit,
    onNavigateToSelfReflection: () -> Unit,
    onNavigateToSalawat: () -> Unit = {},
) {
    val spacing = HodaTheme.spacing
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

    val displayDate = remember(todayDateIso, preferences.timeZoneId) {
        CalendarDate.tryParseIso(todayDateIso) ?: CalendarDate.todayIn(preferences.timeZoneId)
    }

    // Single source of truth for Hijri date across the entire app
    val hijriFormatted = remember(displayDate, preferences.hijriOffsetDays) {
        UmmAlQuraCalendar.formatFullHijriArabic(
            date = displayDate,
            offsetDays = preferences.hijriOffsetDays,
            includeDayOfWeek = false,
        )
    }

    val showContinueQuran = lastQuranPage > 1 || hasQuranBookmarks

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
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(horizontal = spacing.xl, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            item {
                HomeTopBar(
                    cityNameAr = preferences.cityNameAr,
                    hijriDateText = hijriFormatted,
                    onClickCity = onOpenCitySetup,
                    onClickHijri = onOpenHijriSettings,
                    onClickSettings = onOpenSettings,
                )
            }

            item {
                HomeNextPrayerHeroCard(
                    cityNameAr = preferences.cityNameAr,
                    todayPrayerTime = todayPrayerTime,
                    nextPrayer = nextPrayer,
                    nowEpochMs = nowEpochMs,
                    onClick = onNavigateToPrayer,
                )
            }

            item {
                HomeFivePrayersRow(
                    todayPrayerTime = todayPrayerTime,
                    nextPrayer = nextPrayer,
                    nowEpochMs = nowEpochMs,
                    onClick = onNavigateToPrayer,
                )
            }

            item {
                HodaOrnamentDivider(horizontalPadding = spacing.lg)
            }

            item {
                HomeShortcutsGrid(
                    onQibla = onNavigateToQibla,
                    onAdhkar = onNavigateToAdhkar,
                    onTasbeeh = onNavigateToTasbeeh,
                    onQuran = onNavigateToQuran,
                    onDua = onNavigateToDua,
                    onGoals = onNavigateToSelfReflection,
                    onRuqyah = onNavigateToRuqyah,
                    onPrayerTimes = onNavigateToPrayer,
                )
            }

            item {
                HodaOrnamentDivider(horizontalPadding = spacing.lg)
            }

            item {
                HomeSelfReflectionCard(
                    hasSavedTodayReflection = hasSavedTodayReflection,
                    onClick = onNavigateToSelfReflection,
                )
            }

            item {
                HomeSalawatCard(
                    enabled = preferences.salawatPreferences.enabled,
                    onClick = onNavigateToSalawat,
                )
            }

            if (showContinueQuran) {
                item {
                    HomeContinueQuranCard(
                        lastPage = lastQuranPage.coerceAtLeast(1),
                        surahNameAr = lastQuranSurahNameAr,
                        onClick = onNavigateToQuran,
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(spacing.sm))
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    cityNameAr: String,
    hijriDateText: String,
    onClickCity: () -> Unit,
    onClickHijri: () -> Unit,
    onClickSettings: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_top_bar"),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .clip(HodaTheme.shapes.capsule)
                        .clickable(onClick = onClickCity)
                        .testTag("home_top_city_chip"),
                    shape = HodaTheme.shapes.capsule,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = spacing.cardElevation,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = stringResource(R.string.home_city_location_cd),
                            tint = HodaTheme.colors.MutedGold,
                            modifier = Modifier.size(spacing.lg),
                        )
                        Text(
                            text = cityNameAr,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = hijriDateText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clickable(onClick = onClickHijri)
                        .padding(vertical = spacing.sm)
                        .testTag("home_hijri_gregorian_banner"),
                )
            }

            IconButton(
                onClick = onClickSettings,
                modifier = Modifier.testTag("home_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.home_open_settings_cd),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        HodaGoldHairline(
            color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f),
            thickness = spacing.hairline,
        )
    }
}

@Composable
private fun HomeNextPrayerHeroCard(
    cityNameAr: String,
    todayPrayerTime: PrayerTime?,
    nextPrayer: NextPrayerInfo?,
    nowEpochMs: Long,
    onClick: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val timeZoneId = todayPrayerTime?.timeZoneId ?: java.util.TimeZone.getDefault().id
    val remainingMs = nextPrayer?.let { (it.epochMs - nowEpochMs).coerceAtLeast(0L) } ?: 0L
    val countdownText = remember(nextPrayer, remainingMs / 1_000L) {
        if (nextPrayer != null) {
            PrayerTimeCalculator.formatCountdown(remainingMs)
        } else {
            "--:--:--"
        }
    }
    val prayerTimeText = remember(nextPrayer, timeZoneId) {
        nextPrayer?.let {
            PrayerTimeCalculator.formatTimeArabic12h(
                epochMs = it.epochMs,
                timeZoneId = timeZoneId,
            )
        } ?: ""
    }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_next_prayer_card"),
        backgroundBrush = Brush.linearGradient(
            colors = listOf(
                HodaTheme.colors.PrimaryEmerald,
                HodaTheme.colors.EmeraldGradientLight,
            ),
        ),
        isOnDarkSurface = true,
        elevation = spacing.heroElevation,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xl, vertical = spacing.md),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.prayer_next_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = HodaTheme.colors.OnEmeraldMuted,
                    )
                    if (cityNameAr.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("home_next_prayer_city_line"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = HodaTheme.colors.MutedGold,
                                modifier = Modifier.size(spacing.md + spacing.xs),
                            )
                            Text(
                                text = cityNameAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = HodaTheme.colors.OnEmeraldMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Text(
                    text = if (nextPrayer != null) {
                        val suffix = if (nextPrayer.isTomorrow) " (غدًا)" else ""
                        "${nextPrayer.prayerType.displayNameAr}$suffix"
                    } else {
                        stringResource(R.string.prayer_schedule_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = HodaTheme.colors.OnEmerald,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .testTag("home_next_prayer_name"),
                )

                Text(
                    text = countdownText,
                    style = MaterialTheme.typography.displaySmall,
                    color = HodaTheme.colors.OnEmerald,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .testTag("home_next_prayer_countdown"),
                )

                // Ornamental calm gold divider
                HodaOrnamentDivider(
                    color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f),
                    diamondColor = HodaTheme.colors.MutedGold,
                )

                if (prayerTimeText.isNotEmpty()) {
                    Text(
                        text = prayerTimeText,
                        style = MaterialTheme.typography.titleMedium,
                        color = HodaTheme.colors.OnEmeraldMuted,
                        modifier = Modifier
                            .align(Alignment.Start)
                            .testTag("home_next_prayer_time"),
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Transparent Kaaba 3D resting directly on the emerald gradient (downsampled & cached)
                SafeDrawableImage(
                    resId = R.drawable.kaaba_3d,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    maxDimensionPx = 512,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .testTag("home_hero_kaaba_image"),
                )

                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun HomeFivePrayersRow(
    todayPrayerTime: PrayerTime?,
    nextPrayer: NextPrayerInfo?,
    nowEpochMs: Long,
    onClick: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val fivePrayers = remember(todayPrayerTime) {
        if (todayPrayerTime == null) {
            emptyList()
        } else {
            listOf(
                PrayerType.FAJR to todayPrayerTime.fajrEpochMs,
                PrayerType.DHUHR to todayPrayerTime.dhuhrEpochMs,
                PrayerType.ASR to todayPrayerTime.asrEpochMs,
                PrayerType.MAGHRIB to todayPrayerTime.maghribEpochMs,
                PrayerType.ISHA to todayPrayerTime.ishaEpochMs,
            )
        }
    }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_prayer_times_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = spacing.cardElevation,
        onClick = onClick,
    ) {
        if (fivePrayers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.prayer_today_loading_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isUltraCompact = maxWidth < 340.dp
                val nameFontSp = if (isUltraCompact) 10.sp else 11.sp
                val timeFontSp = if (isUltraCompact) 9.sp else 10.sp
                val checkIconSize = if (isUltraCompact) 8.dp else 9.dp

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xs, vertical = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    fivePrayers.forEach { (prayerType, epochMs) ->
                        val isNext = nextPrayer != null &&
                            !nextPrayer.isTomorrow &&
                            nextPrayer.prayerType == prayerType
                        val hasPassed = epochMs <= nowEpochMs && !isNext
                        val timeLabel = remember(epochMs, todayPrayerTime?.timeZoneId) {
                            PrayerTimeCalculator.formatTimeArabic12h(
                                epochMs = epochMs,
                                timeZoneId = todayPrayerTime?.timeZoneId ?: java.util.TimeZone.getDefault().id,
                            )
                        }
                        val itemTag = "today_prayer_item_${prayerType.key.lowercase(java.util.Locale.US)}"
                        val timeTag = "today_prayer_time_${prayerType.key.lowercase(java.util.Locale.US)}"

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .testTag(itemTag),
                            shape = HodaTheme.shapes.chip,
                            color = if (isNext) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = spacing.sm),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = prayerType.displayNameAr,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = nameFontSp,
                                            lineHeight = (nameFontSp.value + 3f).sp,
                                        ),
                                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isNext -> MaterialTheme.colorScheme.onPrimaryContainer
                                            hasPassed -> MaterialTheme.colorScheme.onSurfaceVariant
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        softWrap = true,
                                        overflow = TextOverflow.Visible,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (hasPassed) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = stringResource(R.string.home_prayer_passed_cd),
                                            tint = HodaTheme.colors.MutedGold,
                                            modifier = Modifier.size(checkIconSize),
                                        )
                                    }
                                }
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = timeFontSp,
                                        lineHeight = (timeFontSp.value + 3f).sp,
                                    ),
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isNext -> MaterialTheme.colorScheme.onPrimaryContainer
                                        hasPassed -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    softWrap = true,
                                    overflow = TextOverflow.Visible,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag(timeTag),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class HomeShortcutItem(
    val id: String,
    val labelRes: Int,
    @DrawableRes val iconRes: Int?,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
private fun HomeShortcutsGrid(
    onQibla: () -> Unit,
    onAdhkar: () -> Unit,
    onTasbeeh: () -> Unit,
    onQuran: () -> Unit,
    onDua: () -> Unit,
    onGoals: () -> Unit,
    onRuqyah: () -> Unit,
    onPrayerTimes: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    // Exact required order (2 rows x 4 square tiles). Ruqyah icon is intentionally null because
    // ruqyah_shield_3d.png is missing from the attachments and must NOT be substituted.
    val items = listOf(
        HomeShortcutItem("qibla", R.string.home_shortcut_qibla, R.drawable.qibla_compass_3d, "home_shortcut_qibla", onQibla),
        HomeShortcutItem("adhkar", R.string.home_shortcut_adhkar, R.drawable.adhkar_lantern_3d, "home_shortcut_adhkar", onAdhkar),
        HomeShortcutItem("tasbeeh", R.string.home_shortcut_tasbeeh, R.drawable.tasbeeh_3d, "home_shortcut_tasbeeh", onTasbeeh),
        HomeShortcutItem("quran", R.string.home_shortcut_quran, R.drawable.quran_3d, "home_shortcut_quran", onQuran),
        HomeShortcutItem("dua", R.string.home_shortcut_dua, R.drawable.dua_3d, "home_shortcut_dua", onDua),
        HomeShortcutItem("goals", R.string.home_shortcut_goals, R.drawable.goals_3d, "home_shortcut_goals", onGoals),
        HomeShortcutItem("ruqyah", R.string.home_shortcut_ruqyah, null, "home_shortcut_ruqyah", onRuqyah),
        HomeShortcutItem("prayer_times", R.string.home_shortcut_prayer_times, R.drawable.mosque_dome_3d, "home_shortcut_prayer_times", onPrayerTimes),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_shortcuts_grid"),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        items.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.Top,
            ) {
                rowItems.forEach { shortcut ->
                    HomeShortcutTile(
                        item = shortcut,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeShortcutTile(
    item: HomeShortcutItem,
    modifier: Modifier = Modifier,
) {
    val spacing = HodaTheme.spacing
    val context = LocalContext.current
    val density = LocalDensity.current
    val ruqyahBoldFont = remember(context) {
        resolveSafeAmiriBoldFontFamily(context)
    }
    val tileBackground = if (HodaTheme.isDark) {
        HodaTheme.colors.DarkShortcutTile
    } else {
        HodaTheme.colors.ShortcutCreamTile
    }

    Column(
        modifier = modifier
            .clip(HodaTheme.shapes.chip)
            .clickable(onClick = item.onClick)
            .padding(vertical = spacing.xs)
            .testTag(item.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        HodaIslamicCardFrame(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            containerColor = tileBackground,
            elevation = spacing.cardElevation,
            diamondSize = 5.dp,
            borderGap = 2.5.dp,
        ) {
            if (item.iconRes != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(spacing.md),
                    contentAlignment = Alignment.Center,
                ) {
                    SafeDrawableImage(
                        resId = item.iconRes,
                        contentDescription = stringResource(item.labelRes),
                        contentScale = ContentScale.Fit,
                        maxDimensionPx = 256,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${item.testTag}_image"),
                    )
                }
            } else {
                // Ruqyah tile renders pure bold two-line Arabic typography ("الرقية\nالشرعية")
                // in calm gold (#C5A45D) with reinforced stroke weight for clear legibility on cream,
                // filling the square tile with no image and no religious symbol.
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val minSideDp = minOf(maxWidth, maxHeight).value
                    val computedFontSp = (minSideDp * 0.27f).coerceIn(16f, 28f)
                    val lineHeightSp = computedFontSp * 1.15f
                    val strokeWidthPx = with(density) { 0.85.dp.toPx() }
                    val edgeContrastColor = if (HodaTheme.isDark) {
                        HodaTheme.colors.MutedGold
                    } else {
                        HodaTheme.colors.MutedGoldDeep.copy(alpha = 0.45f)
                    }
                    val calligraphyText = stringResource(R.string.home_shortcut_ruqyah_tile_two_lines)

                    // Subtle thick stroke backing gives heavy calligraphy presence & crisp edge contrast
                    Text(
                        text = calligraphyText,
                        style = TextStyle(
                            fontFamily = ruqyahBoldFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = computedFontSp.sp,
                            lineHeight = lineHeightSp.sp,
                            color = edgeContrastColor,
                            textAlign = TextAlign.Center,
                            drawStyle = Stroke(
                                width = strokeWidthPx,
                                join = StrokeJoin.Round,
                            ),
                        ),
                        maxLines = 2,
                    )
                    Text(
                        text = calligraphyText,
                        style = TextStyle(
                            fontFamily = ruqyahBoldFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = computedFontSp.sp,
                            lineHeight = lineHeightSp.sp,
                            color = HodaTheme.colors.MutedGold,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 2,
                        modifier = Modifier.testTag("${item.testTag}_calligraphy_text"),
                    )
                }
            }
        }
        Text(
            text = stringResource(item.labelRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HomeSelfReflectionCard(
    hasSavedTodayReflection: Boolean,
    onClick: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_self_reflection_card"),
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
                SafeDrawableImage(
                    resId = R.drawable.goals_3d,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    maxDimensionPx = 256,
                    modifier = Modifier.size(spacing.minTouchTarget - spacing.sm),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.reflection_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        if (hasSavedTodayReflection) {
                            R.string.home_reflection_card_subtitle_saved
                        } else {
                            R.string.home_reflection_card_subtitle_idle
                        },
                    ),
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

@Composable
private fun HomeSalawatCard(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_salawat_card"),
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
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = if (enabled) HodaTheme.colors.MutedGold else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.home_salawat_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        if (enabled) {
                            R.string.home_salawat_status_on
                        } else {
                            R.string.home_salawat_status_off
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) HodaTheme.colors.MutedGoldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("home_salawat_status_text"),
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
private fun HomeContinueQuranCard(
    lastPage: Int,
    surahNameAr: String?,
    onClick: () -> Unit,
) {
    val spacing = HodaTheme.spacing
    val subtitle = if (!surahNameAr.isNullOrBlank()) {
        stringResource(R.string.home_continue_quran_subtitle_surah_page, surahNameAr, lastPage)
    } else {
        stringResource(R.string.home_continue_quran_subtitle_page, lastPage)
    }

    HodaIslamicCardFrame(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_continue_quran_card"),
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
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = HodaTheme.colors.MutedGold,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.home_continue_quran_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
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
