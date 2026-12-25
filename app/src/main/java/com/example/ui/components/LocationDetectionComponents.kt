package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.LocationFeedbackAction
import com.example.ui.LocationSyncState
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface

fun hasAnyLocationPermission(context: Context): Boolean {
    val hasFine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return hasFine || hasCoarse
}

fun openDeviceLocationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}

fun openAppPermissionSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}

@Composable
fun LocationPermissionRationaleDialog(
    onConfirmRequest: () -> Unit,
    onDismissToManual: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissToManual,
        modifier = Modifier.testTag("location_permission_rationale_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Filled.MyLocation,
                contentDescription = null,
                tint = NoorGold,
            )
        },
        title = {
            Text(
                text = stringResource(R.string.location_permission_rationale_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.location_permission_rationale_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmRequest,
                modifier = Modifier.testTag("location_permission_rationale_confirm"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NoorGold,
                    contentColor = NoorNavyDeep,
                ),
            ) {
                Text(
                    text = stringResource(R.string.location_permission_rationale_confirm),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissToManual,
                modifier = Modifier.testTag("location_permission_rationale_manual"),
            ) {
                Text(text = stringResource(R.string.location_permission_rationale_manual))
            }
        },
    )
}

@Composable
fun LocationFeedbackBanner(
    locationSyncState: LocationSyncState,
    modifier: Modifier = Modifier,
    testTagName: String = "location_detection_feedback",
) {
    if (locationSyncState is LocationSyncState.Idle) return
    val context = LocalContext.current
    val statusText = when (locationSyncState) {
        LocationSyncState.Idle -> ""
        LocationSyncState.Locating -> stringResource(R.string.location_detecting_progress)
        is LocationSyncState.Feedback -> locationSyncState.messageAr
    }
    val feedback = locationSyncState as? LocationSyncState.Feedback
    val isError = feedback?.isError == true
    val action = feedback?.action ?: LocationFeedbackAction.NONE

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagName),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (locationSyncState is LocationSyncState.Locating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = NoorGold,
                    )
                } else if (action == LocationFeedbackAction.OPEN_LOCATION_SETTINGS) {
                    Icon(
                        imageVector = Icons.Filled.LocationOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (isError && action != LocationFeedbackAction.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    when (action) {
                        LocationFeedbackAction.OPEN_LOCATION_SETTINGS -> {
                            Button(
                                onClick = { openDeviceLocationSettings(context) },
                                modifier = Modifier.testTag("open_location_settings_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NoorNavySurface,
                                    contentColor = NoorGoldLight,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = null,
                                    tint = NoorGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.location_open_gps_settings_button),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }

                        LocationFeedbackAction.OPEN_APP_SETTINGS -> {
                            TextButton(
                                onClick = { openAppPermissionSettings(context) },
                                modifier = Modifier.testTag("open_app_settings_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.location_open_app_settings_button),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }

                        LocationFeedbackAction.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
fun DetectMyLocationCard(
    currentPlaceNameAr: String,
    isAutoGps: Boolean,
    locationSyncState: LocationSyncState,
    onRequestGpsUpdate: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    modifier: Modifier = Modifier,
    buttonTestTag: String = "detect_my_location_button",
) {
    val context = LocalContext.current
    var showRationaleDialog by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onRequestGpsUpdate()
        } else {
            onLocationPermissionDenied()
        }
    }

    if (showRationaleDialog) {
        LocationPermissionRationaleDialog(
            onConfirmRequest = {
                showRationaleDialog = false
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onDismissToManual = {
                showRationaleDialog = false
            },
        )
    }

    val isLocating = locationSyncState is LocationSyncState.Locating

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("detect_location_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isAutoGps) NoorGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.location_detect_card_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isAutoGps && currentPlaceNameAr.isNotBlank()) {
                    Spacer(modifier = Modifier.size(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NoorGold.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = currentPlaceNameAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = NoorGold,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("detected_gps_place_badge"),
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.location_detect_privacy_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = {
                    if (hasAnyLocationPermission(context)) {
                        onRequestGpsUpdate()
                    } else {
                        showRationaleDialog = true
                    }
                },
                enabled = !isLocating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag(buttonTestTag),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NoorNavySurface,
                    contentColor = NoorGoldLight,
                ),
            ) {
                if (isLocating) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(18.dp)
                            .testTag("detect_location_loading"),
                        strokeWidth = 2.dp,
                        color = NoorGold,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.location_detecting_progress),
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = stringResource(R.string.cd_use_gps),
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.location_detect_my_location_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            LocationFeedbackBanner(
                locationSyncState = locationSyncState,
            )
        }
    }
}
