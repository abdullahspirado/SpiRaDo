package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.SalawatPreviewState
import com.example.data.local.entities.PrayerTime
import com.example.domain.model.UserPreferences
import com.example.domain.salawat.SalawatCustomUnit
import com.example.domain.salawat.SalawatReminderPreferences
import com.example.domain.salawat.SalawatScheduleCalculator
import com.example.domain.salawat.SalawatSoundOption
import com.example.ui.theme.NoorAmberDark
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SalawatSettingsScreen(
    preferences: UserPreferences,
    todayPrayerTime: PrayerTime?,
    tomorrowPrayerTime: PrayerTime?,
    previewState: SalawatPreviewState,
    feedbackMessage: String?,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectSound: (String) -> Unit,
    onTogglePreview: (String) -> Unit,
    onStopPreview: () -> Unit,
    onSelectIntervalSeconds: (Int) -> Unit,
    onUpdateStartMinute: (Int) -> Unit,
    onUpdateEndMinute: (Int) -> Unit,
    onToggleEndAtFajr: (Boolean) -> Unit,
    onClearFeedback: () -> Unit,
) {
    val context = LocalContext.current
    val salawat = preferences.salawatPreferences

    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onToggleEnabled(true)
    }

    var customValueInput by rememberSaveable { mutableStateOf("") }
    var customUnit by rememberSaveable { mutableStateOf(SalawatCustomUnit.MINUTES) }
    var customErrorAr by remember { mutableStateOf<String?>(null) }

    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }

    val nowMs = remember(salawat, todayPrayerTime, tomorrowPrayerTime) { System.currentTimeMillis() }
    val windowEvaluation = remember(salawat, preferences.timeZoneId, todayPrayerTime, tomorrowPrayerTime, nowMs) {
        SalawatScheduleCalculator.evaluateWindow(
            nowEpochMs = nowMs,
            salawatPrefs = salawat,
            timeZoneId = preferences.timeZoneId,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = preferences,
        )
    }
    val resolvedFajrMinute = remember(preferences.timeZoneId, todayPrayerTime, tomorrowPrayerTime, nowMs) {
        SalawatScheduleCalculator.resolveDisplayFajrMinuteOfDay(
            nowEpochMs = nowMs,
            timeZoneId = preferences.timeZoneId,
            todayPrayerTime = todayPrayerTime,
            tomorrowPrayerTime = tomorrowPrayerTime,
            userPreferencesForFallback = preferences,
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("salawat_settings_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.salawat_title),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            onStopPreview()
                            onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("salawat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_salawat_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("salawat_settings_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (feedbackMessage != null) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onClearFeedback)
                                .testTag("salawat_feedback_banner"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = NoorNavySurface),
                            border = BorderStroke(1.dp, NoorGold.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = feedbackMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NoorGoldLight,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                // 1. Master Enable / Disable Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("salawat_enable_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (salawat.enabled) NoorNavySurface else MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(
                            width = 1.25.dp,
                            color = if (salawat.enabled) NoorGold else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (salawat.enabled) NoorGoldLight else NoorGold,
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = stringResource(R.string.salawat_enable_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (salawat.enabled) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = stringResource(
                                                if (salawat.enabled) {
                                                    R.string.salawat_enabled_desc
                                                } else {
                                                    R.string.salawat_disabled_desc
                                                },
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (salawat.enabled) {
                                                NoorGoldLight
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                                Switch(
                                    checked = salawat.enabled,
                                    onCheckedChange = { enableRequested ->
                                        if (enableRequested &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            )
                                        } else {
                                            onToggleEnabled(enableRequested)
                                        }
                                    },
                                    modifier = Modifier.testTag("salawat_enabled_switch"),
                                )
                            }

                            HorizontalDivider(
                                color = if (salawat.enabled) {
                                    NoorGold.copy(alpha = 0.25f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            )

                            Text(
                                text = if (salawat.usesForegroundService) {
                                    stringResource(R.string.salawat_foreground_mode_label)
                                } else {
                                    stringResource(R.string.salawat_alarm_mode_label)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (salawat.enabled) {
                                    NoorGoldLight
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.testTag("salawat_execution_mode_label"),
                            )
                        }
                    }
                }

                // 2. Sound Choice + Preview Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("salawat_sound_section"),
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = NoorGold,
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.salawat_sound_section_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(R.string.salawat_sound_section_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            SalawatSoundOption.entries.forEach { option ->
                                val isSelected = salawat.selectedSound == option
                                val isPlayingThis = previewState is SalawatPreviewState.Playing &&
                                    previewState.soundId == option.id

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clickable { onSelectSound(option.id) }
                                        .testTag("salawat_sound_row_${option.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        NoorGold.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) NoorGold else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { onSelectSound(option.id) },
                                            modifier = Modifier.testTag("salawat_sound_radio_${option.id}"),
                                        )
                                        Text(
                                            text = option.displayNameAr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedButton(
                                            onClick = { onTogglePreview(option.id) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("salawat_preview_button_${option.id}"),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isPlayingThis) {
                                                    Icons.Filled.Stop
                                                } else {
                                                    Icons.Filled.PlayArrow
                                                },
                                                contentDescription = if (isPlayingThis) "إيقاف المعاينة" else "معاينة الصوت",
                                                tint = NoorGold,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text(
                                                text = if (isPlayingThis) "إيقاف" else "معاينة",
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Interval Selection Card (Presets + Custom Input + Battery Warning)
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("salawat_interval_section"),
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = NoorGold,
                                    )
                                    Text(
                                        text = stringResource(R.string.salawat_interval_section_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = NoorGold.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "كل ${SalawatReminderPreferences.formatIntervalAr(salawat.safeIntervalSeconds)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                            .testTag("salawat_current_interval_badge"),
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SalawatReminderPreferences.PRESET_INTERVALS.forEach { preset ->
                                    val selected = salawat.safeIntervalSeconds == preset.seconds
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            customErrorAr = null
                                            onSelectIntervalSeconds(preset.seconds)
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("salawat_preset_${preset.seconds}"),
                                        label = {
                                            Text(
                                                text = preset.labelAr,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NoorNavySurface,
                                            selectedLabelColor = NoorGoldLight,
                                        ),
                                    )
                                }
                            }

                            if (salawat.usesForegroundService) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("salawat_battery_warning"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = NoorAmberDark.copy(alpha = 0.14f),
                                    ),
                                    border = BorderStroke(1.2.dp, NoorAmberDark),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.BatteryAlert,
                                            contentDescription = null,
                                            tint = NoorAmberDark,
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = stringResource(R.string.salawat_battery_warning_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = NoorAmberDark,
                                            )
                                            Text(
                                                text = stringResource(R.string.salawat_battery_warning_body),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()

                            Text(
                                text = stringResource(R.string.salawat_custom_interval_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = customValueInput,
                                    onValueChange = {
                                        customValueInput = it
                                        customErrorAr = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("salawat_custom_interval_input"),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    label = { Text(stringResource(R.string.salawat_custom_interval_hint)) },
                                )
                                Button(
                                    onClick = {
                                        val parsed = parseArabicOrAsciiInt(customValueInput)
                                        if (parsed == null || parsed <= 0) {
                                            customErrorAr = "أدخل رقمًا صحيحًا أكبر من الصفر."
                                        } else {
                                            val totalSeconds = parsed.toLong() * customUnit.secondsMultiplier
                                            if (totalSeconds < SalawatReminderPreferences.MIN_INTERVAL_SECONDS) {
                                                customErrorAr = "الحد الأدنى للفترة هو ٥ ثوانٍ حفاظًا على استقرار التشغيل."
                                            } else if (totalSeconds > SalawatReminderPreferences.MAX_INTERVAL_SECONDS) {
                                                customErrorAr = "الحد الأقصى للفترة هو ٢٤ ساعة."
                                            } else {
                                                customErrorAr = null
                                                onSelectIntervalSeconds(totalSeconds.toInt())
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 54.dp)
                                        .testTag("salawat_custom_interval_apply"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NoorNavySurface,
                                        contentColor = NoorGoldLight,
                                    ),
                                ) {
                                    Text(stringResource(R.string.salawat_custom_interval_apply))
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SalawatCustomUnit.entries.forEach { unit ->
                                    val selected = customUnit == unit
                                    FilterChip(
                                        selected = selected,
                                        onClick = { customUnit = unit },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("salawat_custom_unit_${unit.name}"),
                                        label = {
                                            Text(
                                                text = unit.labelAr,
                                                modifier = Modifier.fillMaxWidth(),
                                                textAlign = TextAlign.Center,
                                            )
                                        },
                                    )
                                }
                            }

                            if (customErrorAr != null) {
                                Text(
                                    text = customErrorAr!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("salawat_custom_interval_error"),
                                )
                            }
                        }
                    }
                }

                // 4. Operating Hours Card (Start, End, Midnight Crossing, "حتى أذان الفجر")
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("salawat_hours_section"),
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccessTime,
                                    contentDescription = null,
                                    tint = NoorGold,
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.salawat_hours_section_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(R.string.salawat_hours_section_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (windowEvaluation.crossesMidnight) {
                                Surface(
                                    modifier = Modifier.testTag("salawat_midnight_badge"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = NoorGold.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.salawat_midnight_crossing_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { editingStartTime = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .testTag("salawat_start_time_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = stringResource(R.string.salawat_start_time_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = SalawatReminderPreferences.formatMinuteOfDayAr(salawat.safeStartMinute),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { editingEndTime = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .testTag("salawat_end_time_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = stringResource(R.string.salawat_end_time_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        val endLabel = if (salawat.endAtFajr) {
                                            val fajrStr = resolvedFajrMinute?.let {
                                                SalawatReminderPreferences.formatMinuteOfDayAr(it)
                                            }
                                            if (fajrStr != null) "أذان الفجر ($fajrStr)" else "أذان الفجر"
                                        } else {
                                            SalawatReminderPreferences.formatMinuteOfDayAr(salawat.safeEndMinute)
                                        }
                                        Text(
                                            text = endLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }

                            // Quick option: "حتى أذان الفجر"
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable { onToggleEndAtFajr(!salawat.endAtFajr) }
                                    .testTag("salawat_until_fajr_toggle"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (salawat.endAtFajr) {
                                    NoorGold.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                border = BorderStroke(
                                    width = if (salawat.endAtFajr) 1.5.dp else 1.dp,
                                    color = if (salawat.endAtFajr) NoorGold else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WbTwilight,
                                            contentDescription = null,
                                            tint = NoorGold,
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            val fajrDisplay = resolvedFajrMinute?.let {
                                                " (${SalawatReminderPreferences.formatMinuteOfDayAr(it)})"
                                            }.orEmpty()
                                            Text(
                                                text = "${stringResource(R.string.salawat_until_fajr_option)}$fajrDisplay",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = stringResource(R.string.salawat_until_fajr_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = salawat.endAtFajr,
                                        onCheckedChange = onToggleEndAtFajr,
                                        modifier = Modifier.testTag("salawat_until_fajr_switch"),
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Adhan Non-Overlap Note Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("salawat_adhan_guard_note"),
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
                                text = stringResource(R.string.salawat_adhan_guard_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (editingStartTime) {
        SalawatArabicTimePickerDialog(
            titleAr = "تحديد وقت البداية",
            initialMinuteOfDay = salawat.safeStartMinute,
            onDismiss = { editingStartTime = false },
            onConfirm = { pickedMinute ->
                editingStartTime = false
                onUpdateStartMinute(pickedMinute)
            },
        )
    }

    if (editingEndTime) {
        SalawatArabicTimePickerDialog(
            titleAr = "تحديد وقت النهاية",
            initialMinuteOfDay = resolvedFajrMinute?.takeIf { salawat.endAtFajr } ?: salawat.safeEndMinute,
            onDismiss = { editingEndTime = false },
            onConfirm = { pickedMinute ->
                editingEndTime = false
                onUpdateEndMinute(pickedMinute)
            },
        )
    }
}

@Composable
private fun SalawatArabicTimePickerDialog(
    titleAr: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val clamped = SalawatReminderPreferences.normalizeMinuteOfDay(initialMinuteOfDay)
    val initialHour24 = clamped / 60
    val initialIsPm = initialHour24 >= 12
    val initialHour12 = when {
        initialHour24 == 0 -> 12
        initialHour24 > 12 -> initialHour24 - 12
        else -> initialHour24
    }

    var hour12 by remember { mutableIntStateOf(initialHour12) }
    var minute by remember { mutableIntStateOf(clamped % 60) }
    var isPm by remember { mutableStateOf(initialIsPm) }

    val computedMinuteOfDay = remember(hour12, minute, isPm) {
        val hour24 = when {
            !isPm && hour12 == 12 -> 0
            isPm && hour12 == 12 -> 12
            isPm -> hour12 + 12
            else -> hour12
        }
        hour24 * 60 + minute
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = titleAr,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NoorNavySurface,
                ) {
                    Text(
                        text = SalawatReminderPreferences.formatMinuteOfDayAr(computedMinuteOfDay),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = NoorGoldLight,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }

                // Hour stepper (1..12)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("الساعة", style = MaterialTheme.typography.titleSmall)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { hour12 = if (hour12 <= 1) 12 else hour12 - 1 },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "إنقاص ساعة")
                        }
                        Text(
                            text = SalawatReminderPreferences.toArabicDigits(hour12),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = { hour12 = if (hour12 >= 12) 1 else hour12 + 1 },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "زيادة ساعة")
                        }
                    }
                }

                // Minute stepper (0..59)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("الدقيقة", style = MaterialTheme.typography.titleSmall)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { minute = if (minute <= 0) 55 else minute - 5 },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "إنقاص خمس دقائق")
                        }
                        Text(
                            text = SalawatReminderPreferences.toArabicDigits(minute).padStart(2, '٠'),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = { minute = if (minute >= 55) 0 else minute + 5 },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "زيادة خمس دقائق")
                        }
                    }
                }

                // AM / PM purely in Arabic (صباحًا / مساءً)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !isPm,
                        onClick = { isPm = false },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        label = {
                            Text(
                                text = "صباحًا (ص)",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                        },
                    )
                    FilterChip(
                        selected = isPm,
                        onClick = { isPm = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        label = {
                            Text(
                                text = "مساءً (م)",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                        },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(computedMinuteOfDay) },
                modifier = Modifier.testTag("salawat_time_picker_confirm"),
            ) {
                Text("حفظ الوقت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

private fun parseArabicOrAsciiInt(input: String): Int? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val normalized = buildString(trimmed.length) {
        for (ch in trimmed) {
            when (ch) {
                in '0'..'9' -> append(ch)
                in '\u0660'..'\u0669' -> append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                else -> return null
            }
        }
    }
    return normalized.toIntOrNull()
}
