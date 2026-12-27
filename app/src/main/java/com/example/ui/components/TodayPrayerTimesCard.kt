package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entities.PrayerTime
import com.example.domain.prayer.HijriDate
import com.example.domain.prayer.NextPrayerInfo
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.PrayerType
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import java.util.Locale

private data class TodayPrayerRowItem(
    val type: PrayerType,
    val epochMs: Long,
    val icon: ImageVector,
)

/**
 * Clean, reusable Jetpack Compose card that displays today's 6 prayer times
 * directly from a Room [PrayerTime] entity.
 */
@Composable
fun TodayPrayerTimesCard(
    todayPrayerTime: PrayerTime?,
    nextPrayer: NextPrayerInfo?,
    nowEpochMs: Long,
    modifier: Modifier = Modifier,
    onRecalculate: (() -> Unit)? = null,
    onOpenFullSchedule: (() -> Unit)? = null,
    isRecalculating: Boolean = false,
    cityNameAr: String? = null,
    showIntegratedNextPrayerHeader: Boolean = false,
    hijriOffsetDays: Int = 0,
) {
    val rows = remember(todayPrayerTime) {
        if (todayPrayerTime == null) {
            emptyList()
        } else {
            listOf(
                TodayPrayerRowItem(PrayerType.FAJR, todayPrayerTime.fajrEpochMs, Icons.Filled.WbTwilight),
                TodayPrayerRowItem(PrayerType.SUNRISE, todayPrayerTime.sunriseEpochMs, Icons.Filled.WbSunny),
                TodayPrayerRowItem(PrayerType.DHUHR, todayPrayerTime.dhuhrEpochMs, Icons.Filled.WbSunny),
                TodayPrayerRowItem(PrayerType.ASR, todayPrayerTime.asrEpochMs, Icons.Filled.AccessTime),
                TodayPrayerRowItem(PrayerType.MAGHRIB, todayPrayerTime.maghribEpochMs, Icons.Filled.WbTwilight),
                TodayPrayerRowItem(PrayerType.ISHA, todayPrayerTime.ishaEpochMs, Icons.Filled.NightsStay),
            )
        }
    }

    val resolvedCityName = cityNameAr?.takeIf { it.isNotBlank() } ?: todayPrayerTime?.cityNameAr.orEmpty()

    val dateSubtitle = remember(todayPrayerTime, showIntegratedNextPrayerHeader, hijriOffsetDays) {
        if (todayPrayerTime == null) {
            ""
        } else {
            val parsedDate = com.example.domain.prayer.CalendarDate.tryParseIso(todayPrayerTime.dateIso)
            val hijriText = if (parsedDate != null) {
                com.example.domain.hijri.UmmAlQuraCalendar.formatFullHijriArabic(
                    date = parsedDate,
                    offsetDays = hijriOffsetDays,
                    includeDayOfWeek = false,
                )
            } else if (todayPrayerTime.hijriYear > 0) {
                HijriDate(
                    year = todayPrayerTime.hijriYear,
                    month = todayPrayerTime.hijriMonth,
                    day = todayPrayerTime.hijriDay,
                ).formatArabic()
            } else {
                ""
            }
            when {
                showIntegratedNextPrayerHeader && hijriText.isNotEmpty() -> "$hijriText • ${todayPrayerTime.dateIso}"
                showIntegratedNextPrayerHeader -> todayPrayerTime.dateIso
                hijriText.isNotEmpty() -> "${todayPrayerTime.cityNameAr} • $hijriText (${todayPrayerTime.dateIso})"
                else -> "${todayPrayerTime.cityNameAr} • ${todayPrayerTime.dateIso}"
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("today_prayer_times_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showIntegratedNextPrayerHeader) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_next_prayer_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = NoorNavySurface,
                    border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.prayer_next_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NoorGoldLight.copy(alpha = 0.9f),
                                )
                                Text(
                                    text = if (nextPrayer != null) {
                                        val tomorrowTag = if (nextPrayer.isTomorrow) " (غدًا)" else ""
                                        "${nextPrayer.prayerType.displayNameAr}$tomorrowTag"
                                    } else {
                                        stringResource(R.string.prayer_schedule_title)
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }

                            if (nextPrayer != null) {
                                val remainingMs = (nextPrayer.epochMs - nowEpochMs).coerceAtLeast(0L)
                                val countdown = PrayerTimeCalculator.formatCountdown(remainingMs)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = PrayerTimeCalculator.formatTimeArabic12h(
                                            epochMs = nextPrayer.epochMs,
                                            timeZoneId = todayPrayerTime?.timeZoneId ?: java.util.TimeZone.getDefault().id,
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = NoorGoldLight,
                                    )
                                    Text(
                                        text = countdown,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.testTag("home_next_prayer_countdown"),
                                    )
                                }
                            }
                        }

                        if (resolvedCityName.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_next_prayer_city_line"),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = NoorGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = resolvedCityName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NoorGoldLight.copy(alpha = 0.92f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (showIntegratedNextPrayerHeader) {
                            stringResource(R.string.home_prayer_combined_subtitle)
                        } else {
                            stringResource(R.string.prayer_schedule_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (dateSubtitle.isNotEmpty()) {
                        Text(
                            text = dateSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("today_prayer_date_subtitle"),
                        )
                    }
                }

                if (todayPrayerTime != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = stringResource(R.string.prayer_today_offline_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (todayPrayerTime == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .testTag("today_prayers_empty_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        color = NoorGold,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = stringResource(R.string.prayer_today_loading_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onRecalculate != null) {
                        OutlinedButton(
                            onClick = onRecalculate,
                            enabled = !isRecalculating,
                            modifier = Modifier.testTag("today_prayers_recalculate_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (isRecalculating) {
                                CircularProgressIndicator(
                                    color = NoorGold,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = stringResource(R.string.prayer_today_recalculate_button))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    rows.forEachIndexed { index, item ->
                        val isNext = nextPrayer != null &&
                            !nextPrayer.isTomorrow &&
                            nextPrayer.prayerType == item.type
                        val hasPassed = item.epochMs <= nowEpochMs
                        val formattedTime = PrayerTimeCalculator.formatTimeArabic12h(
                            epochMs = item.epochMs,
                            timeZoneId = todayPrayerTime.timeZoneId,
                        )
                        val keyLower = item.type.key.lowercase(Locale.US)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isNext) NoorNavySurface else Color.Transparent,
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("today_prayer_item_$keyLower"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (hasPassed && !isNext) Icons.Filled.CheckCircle else item.icon,
                                    contentDescription = null,
                                    tint = when {
                                        isNext -> NoorGold
                                        hasPassed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = item.type.displayNameAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isNext -> Color.White
                                        hasPassed -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (isNext) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = NoorGold.copy(alpha = 0.22f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.prayer_today_upcoming_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NoorGoldLight,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold,
                                color = when {
                                    isNext -> NoorGoldLight
                                    hasPassed -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.testTag("today_prayer_time_$keyLower"),
                            )
                        }

                        if (index < rows.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                thickness = 0.75.dp,
                            )
                        }
                    }
                }

                if (onOpenFullSchedule != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        TextButton(
                            onClick = onOpenFullSchedule,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("today_prayer_open_full_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.prayer_open_full_schedule),
                                style = MaterialTheme.typography.labelLarge,
                                color = NoorGold,
                            )
                        }
                    }
                }
            }
        }
    }
}
