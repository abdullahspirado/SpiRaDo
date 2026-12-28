package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.data.location.LocationCityMatcher
import com.example.domain.model.AsrMadhab
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import com.example.domain.model.CityInfo
import com.example.ui.LocationSyncState
import com.example.ui.components.LocationFeedbackBanner
import com.example.ui.theme.hoda.SafeDrawableImage
import com.example.ui.components.LocationPermissionRationaleDialog
import com.example.ui.components.hasAnyLocationPermission
import com.example.ui.theme.NoorGold
import com.example.ui.theme.NoorGoldLight
import com.example.ui.theme.NoorNavyDeep
import com.example.ui.theme.NoorNavySurface

@Composable
fun OnboardingScreen(
    initialCityId: String,
    initialMethod: CalculationMethod,
    initialMadhab: AsrMadhab,
    isEditMode: Boolean = false,
    onDismissEdit: (() -> Unit)? = null,
    onConfirmSetup: (CityInfo, CalculationMethod, AsrMadhab) -> Unit,
    isAutoGps: Boolean = false,
    currentCityNameAr: String = "",
    currentLat: Double? = null,
    currentLon: Double? = null,
    locationSyncState: LocationSyncState = LocationSyncState.Idle,
    onRequestGpsUpdate: () -> Unit = {},
    onLocationPermissionDenied: () -> Unit = {},
    onConfirmGpsSetup: ((CalculationMethod, AsrMadhab) -> Unit)? = null,
) {
    if (isEditMode && onDismissEdit != null) {
        BackHandler(onBack = onDismissEdit)
    }

    val context = LocalContext.current
    var showLocationRationale by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onRequestGpsUpdate()
        } else {
            onLocationPermissionDenied()
        }
    }

    val resolvedInitialCityId = remember(initialCityId, currentLat, currentLon) {
        CitiesCatalog.findById(initialCityId)?.id ?: if (currentLat != null && currentLon != null) {
            CitiesCatalog.allCities.minByOrNull { city ->
                LocationCityMatcher.haversineDistanceKm(currentLat, currentLon, city.latitude, city.longitude)
            }?.id ?: CitiesCatalog.allCities.first().id
        } else {
            CitiesCatalog.allCities.first().id
        }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCityId by rememberSaveable(resolvedInitialCityId) { mutableStateOf(resolvedInitialCityId) }
    var selectedMethod by rememberSaveable { mutableStateOf(initialMethod) }
    var selectedMadhab by rememberSaveable { mutableStateOf(initialMadhab) }
    var manualCityChosen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isAutoGps, currentCityNameAr, initialMethod) {
        if (isAutoGps && currentCityNameAr.isNotBlank()) {
            manualCityChosen = false
            selectedMethod = initialMethod
        }
    }

    if (showLocationRationale) {
        LocationPermissionRationaleDialog(
            onConfirmRequest = {
                showLocationRationale = false
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onDismissToManual = {
                showLocationRationale = false
            },
        )
    }

    val selectedCity = remember(selectedCityId) {
        CitiesCatalog.findById(selectedCityId) ?: CitiesCatalog.allCities.first()
    }
    val filteredCities = remember(searchQuery) {
        CitiesCatalog.search(searchQuery)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        onClick = {
                            if (isAutoGps && !manualCityChosen && onConfirmGpsSetup != null) {
                                onConfirmGpsSetup(selectedMethod, selectedMadhab)
                            } else {
                                onConfirmSetup(selectedCity, selectedMethod, selectedMadhab)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .height(54.dp)
                            .testTag("onboarding_complete_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NoorGold,
                            contentColor = NoorNavyDeep,
                        ),
                    ) {
                        Text(
                            text = if (isEditMode) {
                                "حفظ التغييرات"
                            } else {
                                stringResource(R.string.onboarding_start_button)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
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
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    OnboardingHeroHeader(
                        isEditMode = isEditMode,
                        onDismissEdit = onDismissEdit,
                    )
                }

                if (isAutoGps && currentCityNameAr.isNotBlank() && !manualCityChosen) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .testTag("onboarding_active_gps_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = "الموقع الحالي عبر GPS: $currentCityNameAr. يمكنك المتابعة مباشرةً أو اختيار مدينة يدويًا أدناه.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                item {
                    val isLocating = locationSyncState is LocationSyncState.Locating
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_city_section),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (hasAnyLocationPermission(context)) {
                                        onRequestGpsUpdate()
                                    } else {
                                        showLocationRationale = true
                                    }
                                },
                                enabled = !isLocating,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("detect_my_location_button"),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NoorNavySurface,
                                    contentColor = NoorGoldLight,
                                ),
                            ) {
                                if (isLocating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .testTag("detect_location_loading"),
                                        strokeWidth = 2.dp,
                                        color = NoorGold,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.MyLocation,
                                        contentDescription = stringResource(R.string.cd_use_gps),
                                        tint = NoorGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.location_detect_my_location_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (locationSyncState !is LocationSyncState.Idle) {
                            LocationFeedbackBanner(
                                locationSyncState = locationSyncState,
                            )
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_city_search"),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.onboarding_search_city_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = stringResource(R.string.cd_search_clear),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                }

                if (filteredCities.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_empty_city_results),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filteredCities, key = { it.id }) { city ->
                                val isSelected = city.id == selectedCity.id && (!isAutoGps || manualCityChosen)
                                CitySelectionCard(
                                    city = city,
                                    isSelected = isSelected,
                                    onClick = {
                                        manualCityChosen = true
                                        selectedCityId = city.id
                                        selectedMethod = city.recommendedMethod
                                    },
                                )
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_method_section),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        CalculationMethod.entries.forEach { method ->
                            val isSelected = method == selectedMethod
                            SelectableOptionRow(
                                title = method.displayNameAr,
                                subtitle = buildString {
                                    append("زاوية الفجر ${method.fajrAngle}°")
                                    if (method.ishaMinutesAfterMaghrib != null) {
                                        append(" • العشاء بعد المغرب بـ ${method.ishaMinutesAfterMaghrib} دقيقة")
                                    } else if (method.ishaAngle != null) {
                                        append(" • زاوية العشاء ${method.ishaAngle}°")
                                    }
                                },
                                selected = isSelected,
                                testTag = "method_option_${method.name}",
                                onClick = { selectedMethod = method },
                            )
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_madhab_section),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AsrMadhab.entries.forEach { madhab ->
                                val selected = madhab == selectedMadhab
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedMadhab = madhab },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("madhab_option_${madhab.name}"),
                                    label = {
                                        Text(
                                            text = if (madhab == AsrMadhab.SHAFI) "الجمهور" else "الحنفي",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                        Text(
                            text = selectedMadhab.displayNameAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeroHeader(
    isEditMode: Boolean,
    onDismissEdit: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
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
                            NoorNavyDeep.copy(alpha = 0.55f),
                            NoorNavyDeep.copy(alpha = 0.90f),
                        ),
                    ),
                ),
        )
        if (isEditMode && onDismissEdit != null) {
            IconButton(
                onClick = onDismissEdit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .testTag("onboarding_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "العودة دون حفظ",
                    tint = Color.White,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SafeDrawableImage(
                resId = R.drawable.ic_noor_logo_1795975610992,
                contentDescription = stringResource(R.string.cd_app_logo),
                contentScale = ContentScale.Crop,
                maxDimensionPx = 256,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (isEditMode) {
                    stringResource(R.string.settings_location_change)
                } else {
                    stringResource(R.string.onboarding_welcome_title)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = NoorGoldLight,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.onboarding_welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
            )
        }
    }
}

@Composable
private fun CitySelectionCard(
    city: CityInfo,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (isSelected) {
        NoorNavySurface
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isSelected) NoorGold else MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier
            .width(172.dp)
            .clickable(onClick = onClick)
            .testTag("city_card_${city.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationCity,
                    contentDescription = null,
                    tint = if (isSelected) NoorGold else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = NoorGold,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = city.nameAr,
                style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = if (!city.governorateAr.isNullOrBlank()) {
                    "${city.governorateAr} • ${city.countryAr}"
                } else {
                    city.countryAr
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isSelected) NoorGoldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = if (isSelected) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = city.timeZoneId,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SelectableOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) NoorGold else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = NoorGold,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
