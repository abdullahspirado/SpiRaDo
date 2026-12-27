package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.entities.PrayerAlertConfigEntity
import com.example.domain.model.MeetingModeBehavior
import com.example.domain.model.PrayerMinuteAdjustments
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerType
import com.example.notifications.PrayerAlertScheduler
import com.example.ui.theme.NoorGold

/**
 * Unified prayer timing & notification settings bottom sheet:
 * - Per-prayer alert switches (with Android 13+ POST_NOTIFICATIONS runtime request)
 * - Meeting Mode behavior selector (Silent vs Lower Volume)
 * - Unified manual minute adjustments (-30..+30 min) stored in DataStore
 * - Hijri date offset (-2..+2 days)
 * - Optional horizon elevation dip toggle (disabled by default for inland cities)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerSettingsSheet(
    preferences: UserPreferences,
    alertConfigs: List<PrayerAlertConfigEntity>,
    onDismiss: () -> Unit,
    onTogglePrayerAlert: (String, Boolean) -> Unit,
    onUpdateMeetingBehavior: (MeetingModeBehavior) -> Unit,
    onUpdateAdjustments: (PrayerMinuteAdjustments) -> Unit,
    onUpdateHijriOffset: (Int) -> Unit,
    onToggleElevationDip: (Boolean) -> Unit,
    onOpenAdhanSoundSettings: (() -> Unit)? = null,
    onScheduleTestAdhan: () -> Unit = {},
    overrideReadinessStatus: com.example.notifications.AdhanReadinessStatus? = null,
    onToggleNextPrayerNotification: (Boolean) -> Unit = {},
    onNotificationPermissionGranted: () -> Unit = {},
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingEnablePrayerKey by remember { mutableStateOf<String?>(null) }
    var notificationPermissionDeniedNote by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val key = pendingEnablePrayerKey
        pendingEnablePrayerKey = null
        if (granted && key != null) {
            notificationPermissionDeniedNote = false
            onTogglePrayerAlert(key, true)
        } else {
            notificationPermissionDeniedNote = true
        }
    }

    val configByKey = remember(alertConfigs) { alertConfigs.associateBy { it.prayerKey } }
    val obligatoryPrayers = remember {
        listOf(
            PrayerType.FAJR,
            PrayerType.DHUHR,
            PrayerType.ASR,
            PrayerType.MAGHRIB,
            PrayerType.ISHA,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("prayer_settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = NoorGold,
                )
                Text(
                    text = "إعدادات المواقيت والتنبيهات",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 1. Per-prayer notification toggles
            Text(
                text = "تنبيهات الصلوات",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )

            if (notificationPermissionDeniedNote) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "لن يظهر إشعار الأذان ولن يعمل تنبيه الصلاة من دون منح إذن الإشعارات.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            AdhanReadinessAndTestCard(
                onScheduleTestAdhan = onScheduleTestAdhan,
                overrideReadinessStatus = overrideReadinessStatus,
                showNextPrayerToggle = false,
                nextPrayerNotificationEnabled = preferences.nextPrayerNotificationEnabled,
                onToggleNextPrayerNotification = onToggleNextPrayerNotification,
                onNotificationPermissionGranted = onNotificationPermissionGranted,
            )

            obligatoryPrayers.forEach { prayer ->
                val enabled = configByKey[prayer.key]?.enabled ?: true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = if (enabled) NoorGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "تنبيه صلاة ${prayer.displayNameAr}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { shouldEnable ->
                            if (shouldEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    pendingEnablePrayerKey = prayer.key
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@Switch
                                }
                            }
                            onTogglePrayerAlert(prayer.key, shouldEnable)
                        },
                        modifier = Modifier.testTag("prayer_alert_switch_${prayer.key.lowercase()}"),
                    )
                }
            }

            if (onOpenAdhanSoundSettings != null) {
                HorizontalDivider()

                Text(
                    text = "صوت الأذان",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "الصوت العام الحالي: ${preferences.adhanSoundPreferences.globalDisplayNameAr()}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedButton(
                            onClick = onOpenAdhanSoundSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prayer_settings_open_adhan_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = NoorGold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("اختيار صوت الأذان لكل صلاة")
                        }
                    }
                }
            }

            HorizontalDivider()

            // 2. Meeting Mode behavior
            Text(
                text = "سلوك وضع الاجتماعات",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MeetingModeBehavior.entries.forEach { behavior ->
                    FilterChip(
                        selected = preferences.meetingModeBehavior == behavior,
                        onClick = { onUpdateMeetingBehavior(behavior) },
                        label = { Text(behavior.displayNameAr, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meeting_behavior_${behavior.name.lowercase()}"),
                    )
                }
            }

            HorizontalDivider()

            // 3. Manual Minute Adjustments (unified in DataStore)
            Text(
                text = "التعديل اليدوي للدقائق (-30 إلى +30)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            val adj = preferences.adjustments
            MinuteAdjustmentRow("الفجر", adj.fajr) { delta ->
                onUpdateAdjustments(adj.copy(fajr = (adj.fajr + delta).coerceIn(-30, 30)))
            }
            MinuteAdjustmentRow("الشروق", adj.sunrise) { delta ->
                onUpdateAdjustments(adj.copy(sunrise = (adj.sunrise + delta).coerceIn(-30, 30)))
            }
            MinuteAdjustmentRow("الظهر", adj.dhuhr) { delta ->
                onUpdateAdjustments(adj.copy(dhuhr = (adj.dhuhr + delta).coerceIn(-30, 30)))
            }
            MinuteAdjustmentRow("العصر", adj.asr) { delta ->
                onUpdateAdjustments(adj.copy(asr = (adj.asr + delta).coerceIn(-30, 30)))
            }
            MinuteAdjustmentRow("المغرب", adj.maghrib) { delta ->
                onUpdateAdjustments(adj.copy(maghrib = (adj.maghrib + delta).coerceIn(-30, 30)))
            }
            MinuteAdjustmentRow("العشاء", adj.isha) { delta ->
                onUpdateAdjustments(adj.copy(isha = (adj.isha + delta).coerceIn(-30, 30)))
            }

            HorizontalDivider()

            // 4. Hijri Date Offset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تعديل التاريخ الهجري",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "ضبط فرق الرؤية الهلالية بالأيام (-2 إلى +2)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onUpdateHijriOffset((preferences.hijriOffsetDays - 1).coerceIn(-2, 2)) },
                        enabled = preferences.hijriOffsetDays > -2,
                        modifier = Modifier.testTag("hijri_offset_minus"),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "إنقاص يوم هجري")
                    }
                    Text(
                        text = formatSignedNumber(preferences.hijriOffsetDays),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.widthIn(min = 32.dp),
                    )
                    IconButton(
                        onClick = { onUpdateHijriOffset((preferences.hijriOffsetDays + 1).coerceIn(-2, 2)) },
                        enabled = preferences.hijriOffsetDays < 2,
                        modifier = Modifier.testTag("hijri_offset_plus"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "زيادة يوم هجري")
                    }
                }
            }

            // 5. Optional elevation horizon dip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تصحيح انخفاض الأفق للارتفاع",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "مخصص للأبراج والمناطق الساحلية المرتفعة المطلة على أفق مفتوح فقط",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = preferences.applyElevationDip,
                    onCheckedChange = onToggleElevationDip,
                    modifier = Modifier.testTag("elevation_dip_switch"),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MinuteAdjustmentRow(
    labelAr: String,
    currentMinutes: Int,
    onDelta: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = labelAr,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onDelta(-1) },
                enabled = currentMinutes > -30,
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "إنقاص دقيقة لـ $labelAr")
            }
            Text(
                text = "${formatSignedNumber(currentMinutes)} د",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.widthIn(min = 48.dp),
            )
            IconButton(
                onClick = { onDelta(1) },
                enabled = currentMinutes < 30,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "زيادة دقيقة لـ $labelAr")
            }
        }
    }
}

private fun formatSignedNumber(value: Int): String = when {
    value > 0 -> "+$value"
    else -> value.toString()
}
