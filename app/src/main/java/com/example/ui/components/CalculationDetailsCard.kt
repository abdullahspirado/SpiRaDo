package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme
import java.util.Locale

@Composable
fun CalculationDetailsCard(
    preferences: UserPreferences,
    todayPrayerTime: PrayerTime? = null,
    modifier: Modifier = Modifier,
) {
    HodaIslamicCardFrame(
        modifier = modifier
            .fillMaxWidth()
            .testTag("prayer_calc_details_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = HodaTheme.spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HodaAssetIcon(
                    assetName = Hoda3DIcons.LOCATION_PIN,
                    contentDescription = null,
                    size = 24.dp,
                )
                Text(
                    text = stringResource(R.string.prayer_calc_details_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            val coordsFormatted = String.format(
                Locale.US,
                "%.4f°, %.4f° (ارتفاع %.0f م)",
                preferences.latitude,
                preferences.longitude,
                preferences.altitudeMeters,
            )
            val ishaSummary = preferences.calculationMethod.ishaMinutesAfterMaghrib?.let {
                "$it د بعد المغرب"
            } ?: "${preferences.calculationMethod.ishaAngle}°"

            Text(
                text = "الطريقة: ${preferences.calculationMethod.displayNameAr} (الفجر ${preferences.calculationMethod.fajrAngle}° • العشاء $ishaSummary)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "المذهب: ${preferences.asrMadhab.displayNameAr} • المنطقة الزمنية: ${preferences.timeZoneId}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "الإحداثيات: $coordsFormatted",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (todayPrayerTime != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.CHECK,
                        contentDescription = null,
                        size = 18.dp,
                    )
                    Text(
                        text = stringResource(R.string.prayer_offline_cache_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}
