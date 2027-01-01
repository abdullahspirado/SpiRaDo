package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.hijri.FastingReminderPlanner
import com.example.domain.hijri.UmmAlQuraCalendar
import com.example.domain.prayer.CalendarDate
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavySurface
import com.example.ui.theme.hoda.HodaIslamicCardFrame
import com.example.ui.theme.hoda.HodaTheme

/**
 * Permanent, high-contrast banner displayed at the top of the Home screen showing
 * the full Umm al-Qura Hijri date (day, Hijri month, Hijri year) alongside the Gregorian date.
 */
@Composable
fun HomeHijriGregorianBanner(
    date: CalendarDate,
    hijriOffsetDays: Int,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hijriFormatted = remember(date, hijriOffsetDays) {
        UmmAlQuraCalendar.formatFullHijriArabic(
            date = date,
            offsetDays = hijriOffsetDays,
            includeDayOfWeek = true,
        )
    }
    val gregorianFormatted = remember(date) {
        UmmAlQuraCalendar.formatGregorianArabic(date)
    }

    HodaIslamicCardFrame(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_hijri_gregorian_banner"),
        containerColor = NoorNavySurface,
        isOnDarkSurface = true,
        elevation = HodaTheme.spacing.cardElevation,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NoorGold.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                HodaAssetIcon(
                    assetName = Hoda3DIcons.HIJRI_CALENDAR,
                    contentDescription = stringResource(R.string.hijri_banner_title),
                    size = 30.dp,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.hijri_banner_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = NoorGoldLight.copy(alpha = 0.85f),
                    )
                    if (hijriOffsetDays != 0) {
                        val sign = if (hijriOffsetDays > 0) "+$hijriOffsetDays" else "$hijriOffsetDays"
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NoorGold.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = "تصحيح $sign",
                                style = MaterialTheme.typography.labelSmall,
                                color = NoorGoldLight,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = hijriFormatted,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.testTag("home_hijri_date_text"),
                )
                Text(
                    text = "${stringResource(R.string.hijri_banner_gregorian_label)}: $gregorianFormatted",
                    style = MaterialTheme.typography.bodySmall,
                    color = NoorGoldLight.copy(alpha = 0.92f),
                    modifier = Modifier.testTag("home_gregorian_date_text"),
                )
            }
        }
    }
}

/**
 * Settings card for:
 * 1) Manual Umm al-Qura Hijri date correction (-2, -1, 0, +1, +2 days), persisted locally.
 * 2) Fasting reminder toggle (requesting POST_NOTIFICATIONS strictly on opt-in, never on launch)
 *    with customizable evening notification time (default 8:00 PM).
 */
@Composable
fun HijriAndFastingSettingsCard(
    todayDate: CalendarDate,
    hijriOffsetDays: Int,
    fastingReminderEnabled: Boolean,
    fastingReminderHour: Int,
    fastingReminderMinute: Int,
    onUpdateHijriOffset: (Int) -> Unit,
    onToggleFastingReminder: (Boolean) -> Unit,
    onUpdateFastingReminderTime: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showPermissionDeniedNote by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            showPermissionDeniedNote = false
            onToggleFastingReminder(true)
        } else {
            showPermissionDeniedNote = true
            onToggleFastingReminder(false)
        }
    }

    val previewHijri = remember(todayDate, hijriOffsetDays) {
        UmmAlQuraCalendar.formatFullHijriArabic(
            date = todayDate,
            offsetDays = hijriOffsetDays,
            includeDayOfWeek = true,
        )
    }
    val formattedReminderTime = remember(fastingReminderHour, fastingReminderMinute) {
        FastingReminderPlanner.formatTimeArabic12h(fastingReminderHour, fastingReminderMinute)
    }

    HodaIslamicCardFrame(
        modifier = modifier
            .fillMaxWidth()
            .testTag("more_hijri_fasting_card"),
        containerColor = MaterialTheme.colorScheme.surface,
        elevation = HodaTheme.spacing.cardElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HodaAssetIcon(
                    assetName = Hoda3DIcons.CRESCENT,
                    contentDescription = null,
                    size = 26.dp,
                )
                Text(
                    text = stringResource(R.string.hijri_settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Section 1: Manual Umm al-Qura Hijri offset (-2..+2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.hijri_correction_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.hijri_correction_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val offsets = listOf(-2, -1, 0, 1, 2)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    offsets.forEachIndexed { index, offset ->
                        val label = when {
                            offset > 0 -> "+$offset"
                            else -> "$offset"
                        }
                        SegmentedButton(
                            selected = hijriOffsetDays == offset,
                            onClick = { onUpdateHijriOffset(offset) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = offsets.size),
                            modifier = Modifier.testTag("hijri_offset_$offset"),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.hijri_preview_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = previewHijri,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("hijri_preview_date_text"),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Section 2: Fasting Reminders toggle & evening time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HodaAssetIcon(
                        assetName = Hoda3DIcons.BELL,
                        contentDescription = null,
                        size = 24.dp,
                        modifier = Modifier.alpha(if (fastingReminderEnabled) 1f else 0.45f),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.fasting_reminder_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.fasting_reminder_schedule_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = fastingReminderEnabled,
                    onCheckedChange = { wantEnabled ->
                        if (!wantEnabled) {
                            showPermissionDeniedNote = false
                            onToggleFastingReminder(false)
                        } else {
                            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                showPermissionDeniedNote = false
                                onToggleFastingReminder(true)
                            }
                        }
                    },
                    modifier = Modifier.testTag("fasting_reminder_switch"),
                )
            }

            Text(
                text = stringResource(R.string.fasting_reminder_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (showPermissionDeniedNote) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.fasting_reminder_permission_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Evening reminder time selector (default 8:00 PM, editable)
            OutlinedButton(
                onClick = { showTimePickerDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("fasting_time_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.65f)),
            ) {
                HodaAssetIcon(
                    assetName = Hoda3DIcons.IQAMA_HOURGLASS,
                    contentDescription = null,
                    size = 22.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stringResource(R.string.fasting_reminder_time_label)}: $formattedReminderTime",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.testTag("fasting_time_value_text"),
                )
            }
        }
    }

    if (showTimePickerDialog) {
        FastingReminderTimeDialog(
            initialHour = fastingReminderHour,
            initialMinute = fastingReminderMinute,
            onDismiss = { showTimePickerDialog = false },
            onConfirm = { newHour, newMinute ->
                onUpdateFastingReminderTime(newHour, newMinute)
                showTimePickerDialog = false
            },
        )
    }
}

@Composable
private fun FastingReminderTimeDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var selectedHour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var selectedMinute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.fasting_reminder_time_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = FastingReminderPlanner.formatTimeArabic12h(selectedHour, selectedMinute),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("fasting_dialog_time_preview"),
                )

                // Quick evening presets arranged in two clean rows so nothing clips on compact dialogs
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    listOf(
                        listOf(19 to "7:00 م", 20 to "8:00 م"),
                        listOf(21 to "9:00 م", 22 to "10:00 م"),
                    ).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        ) {
                            rowPresets.forEach { (presetH, label) ->
                                FilterChip(
                                    selected = selectedHour == presetH && selectedMinute == 0,
                                    onClick = {
                                        selectedHour = presetH
                                        selectedMinute = 0
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("fasting_preset_$presetH"),
                                )
                            }
                        }
                    }
                }

                // Fine hour and minute adjustment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "الساعة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { selectedHour = (selectedHour + 23) % 24 },
                                modifier = Modifier.testTag("fasting_hour_dec"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CHEVRON_DOWN,
                                    contentDescription = "إنقاص الساعة",
                                    size = 20.dp,
                                )
                            }
                            Text(
                                text = selectedHour.toString().padStart(2, '0'),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(
                                onClick = { selectedHour = (selectedHour + 1) % 24 },
                                modifier = Modifier.testTag("fasting_hour_inc"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CHEVRON_DOWN,
                                    contentDescription = "زيادة الساعة",
                                    size = 20.dp,
                                    modifier = Modifier.graphicsLayer { rotationZ = 180f },
                                )
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "الدقيقة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { selectedMinute = (selectedMinute + 55) % 60 },
                                modifier = Modifier.testTag("fasting_minute_dec"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CHEVRON_DOWN,
                                    contentDescription = "إنقاص الدقائق",
                                    size = 20.dp,
                                )
                            }
                            Text(
                                text = selectedMinute.toString().padStart(2, '0'),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(
                                onClick = { selectedMinute = (selectedMinute + 5) % 60 },
                                modifier = Modifier.testTag("fasting_minute_inc"),
                            ) {
                                HodaAssetIcon(
                                    assetName = Hoda3DIcons.CHEVRON_DOWN,
                                    contentDescription = "زيادة الدقائق",
                                    size = 20.dp,
                                    modifier = Modifier.graphicsLayer { rotationZ = 180f },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedHour, selectedMinute) },
                modifier = Modifier.testTag("fasting_time_confirm_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NoorNavySurface,
                    contentColor = NoorGoldLight,
                ),
            ) {
                Text(stringResource(R.string.fasting_reminder_save_time))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tasbeeh_cancel))
            }
        },
    )
}
