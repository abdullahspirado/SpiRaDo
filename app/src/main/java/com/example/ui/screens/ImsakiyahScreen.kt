package com.example.ui.screens

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CalendarDate
import com.example.domain.prayer.ImsakiyahBuilder
import com.example.domain.prayer.ImsakiyahDayRow
import com.example.ui.components.Hoda3DIcons
import com.example.ui.components.HodaAssetIcon
import com.example.ui.theme.hoda.HodaGoldHairline
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImsakiyahScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val shareErrorMsg = stringResource(R.string.imsakiyah_share_error)

    val today = remember(preferences.timeZoneId) {
        CalendarDate.todayIn(preferences.timeZoneId)
    }
    val allowedYears = remember(today.year) {
        ImsakiyahBuilder.allowedYears(today.year)
    }
    var selectedYear by rememberSaveable { mutableIntStateOf(today.year) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(today.month) }
    var showYearMenu by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }

    val use24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    val monthSheet = remember(
        selectedYear,
        selectedMonth,
        preferences.cityId,
        preferences.latitude,
        preferences.longitude,
        preferences.calculationMethod,
        preferences.asrMadhab,
        preferences.adjustments,
        preferences.hijriOffsetDays,
        preferences.timeZoneId,
        use24Hour,
        today,
    ) {
        ImsakiyahBuilder.buildMonth(
            year = selectedYear,
            month = selectedMonth,
            preferences = preferences,
            use24HourFormat = use24Hour,
            todayDate = today,
        )
    }

    val minYear = allowedYears.first()
    val maxYear = allowedYears.last()
    val canGoPrev = selectedYear > minYear || selectedMonth > 1
    val canGoNext = selectedYear < maxYear || selectedMonth < 12

    val hScrollState = rememberScrollState()
    val isDark = HodaTheme.isDark
    val ramadanRowColor = if (isDark) {
        HodaTheme.colors.MutedGold.copy(alpha = 0.22f)
    } else {
        Color(0xFFFDF1D0)
    }
    val todayRowColor = if (isDark) {
        HodaTheme.colors.PrimaryEmerald.copy(alpha = 0.45f)
    } else {
        Color(0xFFD8EFE7)
    }
    val altRowColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
    } else {
        Color(0xFFF6F3EA)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 920.dp)
                    .testTag("imsakiyah_screen"),
            ) {
                // Top Bar
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("imsakiyah_back_button"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.BACK_ARROW,
                                    contentDescription = stringResource(R.string.imsakiyah_back_cd),
                                    size = 26.dp,
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    HodaAssetIcon(
                                        assetName = Hoda3DIcons.IMSAKIYA_TABLE,
                                        contentDescription = null,
                                        size = 26.dp,
                                    )
                                    Text(
                                        text = stringResource(R.string.imsakiyah_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = preferences.cityNameAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }

                            IconButton(
                                enabled = !isSharing,
                                onClick = {
                                    isSharing = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.Default) {
                                            ImsakiyahBitmapExporter.exportAndShare(context, monthSheet)
                                        }
                                        isSharing = false
                                        if (result.isFailure) {
                                            snackbarHostState.showSnackbar(shareErrorMsg)
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("imsakiyah_share_button"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.SHARE,
                                    contentDescription = stringResource(R.string.imsakiyah_share_cd),
                                    size = 24.dp,
                                    modifier = Modifier.alpha(if (isSharing) 0.45f else 1f),
                                )
                            }
                        }
                        HodaGoldHairline(color = HodaTheme.colors.MutedGold.copy(alpha = 0.55f))
                    }
                }

                // Month & Year Controls
                HodaIslamicCardFrame(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    elevation = HodaTheme.spacing.cardElevation,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // In RTL, Start (Right) arrow navigates to previous month
                            IconButton(
                                enabled = canGoPrev,
                                onClick = {
                                    if (selectedMonth > 1) {
                                        selectedMonth -= 1
                                    } else if (selectedYear > minYear) {
                                        selectedYear -= 1
                                        selectedMonth = 12
                                    }
                                },
                                modifier = Modifier.testTag("imsakiyah_prev_month"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.BACK_ARROW,
                                    contentDescription = stringResource(R.string.imsakiyah_prev_month_cd),
                                    size = 22.dp,
                                    modifier = Modifier.alpha(if (canGoPrev) 1f else 0.35f),
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = monthSheet.monthNameAr,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("imsakiyah_current_month_label"),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Box {
                                        TextButton(
                                            onClick = { showYearMenu = true },
                                            modifier = Modifier.testTag("imsakiyah_year_selector"),
                                        ) {
                                            Text(
                                                text = "$selectedYear",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = HodaTheme.colors.PrimaryEmerald,
                                            )
                                            HodaAssetIcon(
                                                assetName = Hoda3DIcons.BACK_ARROW,
                                                contentDescription = null,
                                                size = 16.dp,
                                                modifier = Modifier
                                                    .padding(start = 4.dp)
                                                    .graphicsLayer { rotationZ = 90f },
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showYearMenu,
                                            onDismissRequest = { showYearMenu = false },
                                        ) {
                                            allowedYears.forEach { yr ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "$yr م",
                                                            fontWeight = if (yr == selectedYear) FontWeight.Bold else FontWeight.Normal,
                                                        )
                                                    },
                                                    onClick = {
                                                        selectedYear = yr
                                                        showYearMenu = false
                                                    },
                                                    modifier = Modifier.testTag("imsakiyah_year_option_$yr"),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (monthSheet.hijriSpanLabel.isNotBlank()) {
                                    Text(
                                        text = monthSheet.hijriSpanLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // In RTL, End (Left) arrow navigates to next month
                            IconButton(
                                enabled = canGoNext,
                                onClick = {
                                    if (selectedMonth < 12) {
                                        selectedMonth += 1
                                    } else if (selectedYear < maxYear) {
                                        selectedYear += 1
                                        selectedMonth = 1
                                    }
                                },
                                modifier = Modifier.testTag("imsakiyah_next_month"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.BACK_ARROW,
                                    contentDescription = stringResource(R.string.imsakiyah_next_month_cd),
                                    size = 22.dp,
                                    modifier = Modifier
                                        .graphicsLayer { scaleX = -1f }
                                        .alpha(if (canGoNext) 1f else 0.35f),
                                )
                            }
                        }

                        // Compact Legend Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ImsakiyahLegendChip(
                                color = todayRowColor,
                                label = stringResource(R.string.imsakiyah_today_legend),
                            )
                            ImsakiyahLegendChip(
                                color = ramadanRowColor,
                                label = stringResource(R.string.imsakiyah_ramadan_legend),
                            )
                        }
                        Text(
                            text = stringResource(R.string.imsakiyah_imsak_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Horizontally scrollable table with sticky header synced to body rows
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("imsakiyah_table_list"),
                    contentPadding = PaddingValues(bottom = 18.dp),
                ) {
                    stickyHeader {
                        ImsakiyahTableHeaderRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(hScrollState),
                        )
                    }

                    itemsIndexed(
                        items = monthSheet.rows,
                        key = { _, row -> row.date.toIsoString() },
                    ) { index, row ->
                        val rowBg = when {
                            row.isToday -> todayRowColor
                            row.isRamadan -> ramadanRowColor
                            index % 2 == 1 -> altRowColor
                            else -> MaterialTheme.colorScheme.surface
                        }
                        ImsakiyahTableDataRow(
                            row = row,
                            backgroundColor = rowBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(hScrollState)
                                .testTag("imsakiyah_row_${row.date.day}"),
                        )
                        HorizontalDivider(
                            color = HodaTheme.colors.MutedGold.copy(alpha = 0.25f),
                            thickness = 0.75.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImsakiyahLegendChip(
    color: Color,
    label: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private object ImsakiyahColWidths {
    val Day: Dp = 92.dp
    val Hijri: Dp = 104.dp
    val Time: Dp = 78.dp
    val Maghrib: Dp = 88.dp
}

@Composable
private fun ImsakiyahTableHeaderRow(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("imsakiyah_sticky_header"),
        color = HodaTheme.colors.PrimaryEmerald,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_day), ImsakiyahColWidths.Day)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_hijri), ImsakiyahColWidths.Hijri)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_imsak), ImsakiyahColWidths.Time)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_fajr), ImsakiyahColWidths.Time)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_sunrise), ImsakiyahColWidths.Time)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_dhuhr), ImsakiyahColWidths.Time)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_asr), ImsakiyahColWidths.Time)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_maghrib), ImsakiyahColWidths.Maghrib)
            ImsakiyahHeaderCell(stringResource(R.string.imsakiyah_col_isha), ImsakiyahColWidths.Time)
        }
    }
}

@Composable
private fun ImsakiyahHeaderCell(
    text: String,
    width: Dp,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = Color(0xFFFBF7EA),
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp),
    )
}

@Composable
private fun ImsakiyahTableDataRow(
    row: ImsakiyahDayRow,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
) {
    val isBold = row.isToday
    val maghribColor = if (HodaTheme.isDark) HodaTheme.colors.MutedGoldSoft else Color(0xFF8A6218)

    Row(
        modifier = modifier
            .background(backgroundColor)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ImsakiyahDataCell(
            text = row.dayLabelAr,
            width = ImsakiyahColWidths.Day,
            bold = true,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ImsakiyahDataCell(
            text = row.hijriShortText,
            width = ImsakiyahColWidths.Hijri,
            bold = isBold || row.isRamadan,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ImsakiyahDataCell(
            text = row.imsakText,
            width = ImsakiyahColWidths.Time,
            bold = true,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ImsakiyahDataCell(
            text = row.fajrText,
            width = ImsakiyahColWidths.Time,
            bold = isBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ImsakiyahDataCell(
            text = row.sunriseText,
            width = ImsakiyahColWidths.Time,
            bold = isBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ImsakiyahDataCell(
            text = row.dhuhrText,
            width = ImsakiyahColWidths.Time,
            bold = isBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ImsakiyahDataCell(
            text = row.asrText,
            width = ImsakiyahColWidths.Time,
            bold = isBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ImsakiyahDataCell(
            text = row.maghribText,
            width = ImsakiyahColWidths.Maghrib,
            bold = true,
            color = maghribColor,
        )
        ImsakiyahDataCell(
            text = row.ishaText,
            width = ImsakiyahColWidths.Time,
            bold = isBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ImsakiyahDataCell(
    text: String,
    width: Dp,
    bold: Boolean,
    color: Color,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 3.dp),
    )
}
