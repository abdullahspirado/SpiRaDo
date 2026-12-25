package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CitiesCatalog
import com.example.domain.model.CityInfo
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ResolvedGeographicLocation(
    val cityId: String,
    val cityNameAr: String,
    val countryNameAr: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double,
    val timeZoneId: String,
    val recommendedMethod: CalculationMethod,
    val matchedCatalogCity: CityInfo? = null,
)

data class GeocodedPlaceParts(
    val subLocality: String? = null,
    val locality: String? = null,
    val subAdminArea: String? = null,
    val adminArea: String? = null,
    val countryName: String? = null,
)

sealed interface LocationResult {
    data class Success(val location: ResolvedGeographicLocation) : LocationResult
    data object PermissionMissing : LocationResult
    data object GpsDisabled : LocationResult
    data class Unavailable(val messageAr: String) : LocationResult
}

interface LocationProvider {
    fun hasLocationPermission(): Boolean
    fun isLocationServiceEnabled(): Boolean = true
    suspend fun getCurrentLocation(): LocationResult
}

/**
 * Pure Kotlin geographic matcher that pairs raw GPS coordinates with either:
 * 1) Online Geocoder neighborhood + governorate ("المنطقة، المحافظة"), or
 * 2) Nearest offline neighborhood/district/city in [CitiesCatalog] formatted as "المنطقة، المحافظة",
 * and constructs a deterministic cityId for Room caching.
 */
object LocationCityMatcher {
    private const val EARTH_RADIUS_KM = 6_371.0
    private const val NEARBY_CITY_THRESHOLD_KM = 80.0
    private const val REGIONAL_METHOD_THRESHOLD_KM = 600.0

    /**
     * Picks the most precise available online Geocoder place name:
     * subLocality (district/neighborhood) -> locality -> subAdminArea -> adminArea (governorate),
     * formatted as "المنطقة، المحافظة" when two distinct administrative levels are present.
     */
    fun formatGeocodedPlaceName(
        subLocality: String?,
        locality: String?,
        subAdminArea: String?,
        adminArea: String?,
    ): String? {
        val cleanSubLocality = subLocality?.trim()?.takeIf { it.isNotEmpty() }
        val cleanLocality = locality?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSubAdmin = subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAdmin = cleanAdministrativePrefix(adminArea)

        val primary = cleanSubLocality
            ?: cleanLocality
            ?: cleanAdministrativePrefix(cleanSubAdmin)
            ?: cleanAdmin
            ?: return null

        val governorateCandidate = when {
            cleanAdmin != null && !isSamePlaceName(primary, cleanAdmin) -> cleanAdmin
            cleanLocality != null && !isSamePlaceName(primary, cleanLocality) -> cleanLocality
            cleanSubAdmin != null -> {
                val cleanedSub = cleanAdministrativePrefix(cleanSubAdmin)
                cleanedSub?.takeIf { !isSamePlaceName(primary, it) }
            }
            else -> null
        }

        return if (governorateCandidate != null) {
            "$primary، $governorateCandidate"
        } else {
            primary
        }
    }

    private fun cleanAdministrativePrefix(value: String?): String? {
        val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val prefixes = listOf("محافظة ", "محافظه ", "منطقة ", "منطقه ", "إمارة ", "امارة ", "ولاية ")
        for (prefix in prefixes) {
            if (trimmed.startsWith(prefix) && trimmed.length > prefix.length) {
                return trimmed.removePrefix(prefix).trim()
            }
        }
        return trimmed
    }

    private fun isSamePlaceName(first: String, second: String): Boolean {
        val n1 = CitiesCatalog.normalizeArabic(cleanAdministrativePrefix(first) ?: first)
            .lowercase(Locale.ROOT)
        val n2 = CitiesCatalog.normalizeArabic(cleanAdministrativePrefix(second) ?: second)
            .lowercase(Locale.ROOT)
        return n1 == n2
    }

    fun resolveCoordinates(
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double = 0.0,
        deviceTimeZoneId: String = TimeZone.getDefault().id,
        geocodedCityName: String? = null,
        geocodedCountryName: String? = null,
        geocodedSubLocality: String? = null,
        geocodedLocality: String? = null,
        geocodedSubAdminArea: String? = null,
        geocodedAdminArea: String? = null,
    ): ResolvedGeographicLocation {
        val clampedLat = latitude.coerceIn(-90.0, 90.0)
        val clampedLon = longitude.coerceIn(-180.0, 180.0)
        val clampedAlt = altitudeMeters.coerceIn(0.0, 9_000.0)

        val nearest = CitiesCatalog.allCities.minByOrNull { city ->
            haversineDistanceKm(clampedLat, clampedLon, city.latitude, city.longitude)
        }
        val nearestDistanceKm = nearest?.let {
            haversineDistanceKm(clampedLat, clampedLon, it.latitude, it.longitude)
        } ?: Double.MAX_VALUE

        val nearbyCity = nearest?.takeIf { nearestDistanceKm <= NEARBY_CITY_THRESHOLD_KM }
        val gpsCityId = buildGpsCityId(clampedLat, clampedLon)

        val formattedOnlinePlace = formatGeocodedPlaceName(
            subLocality = geocodedSubLocality,
            locality = geocodedLocality,
            subAdminArea = geocodedSubAdminArea,
            adminArea = geocodedAdminArea,
        ) ?: geocodedCityName?.trim()?.takeIf { it.isNotEmpty() }

        val labelCity = when {
            !formattedOnlinePlace.isNullOrBlank() -> formattedOnlinePlace
            nearbyCity != null -> nearbyCity.formattedPlaceNameAr
            else -> "الموقع الحالي"
        }
        val labelCountry = when {
            !geocodedCountryName.isNullOrBlank() -> geocodedCountryName.trim()
            nearbyCity != null -> nearbyCity.countryAr
            else -> "GPS"
        }
        val resolvedMethod = if (nearest != null && nearestDistanceKm <= REGIONAL_METHOD_THRESHOLD_KM) {
            nearest.recommendedMethod
        } else {
            CalculationMethod.MUSLIM_WORLD_LEAGUE
        }
        val resolvedTimeZone = deviceTimeZoneId.ifBlank {
            nearest?.timeZoneId ?: TimeZone.getDefault().id
        }

        return ResolvedGeographicLocation(
            cityId = gpsCityId,
            cityNameAr = labelCity,
            countryNameAr = labelCountry,
            latitude = clampedLat,
            longitude = clampedLon,
            altitudeMeters = clampedAlt,
            timeZoneId = resolvedTimeZone,
            recommendedMethod = resolvedMethod,
            matchedCatalogCity = nearbyCity,
        )
    }

    fun buildGpsCityId(latitude: Double, longitude: Double): String {
        val latBucket = round(latitude * 100.0) / 100.0
        val lonBucket = round(longitude * 100.0) / 100.0
        return String.format(Locale.US, "gps_%.2f_%.2f", latBucket, lonBucket)
    }

    fun haversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1) * PI / 180.0
        val dLon = (lon2 - lon1) * PI / 180.0
        val rLat1 = lat1 * PI / 180.0
        val rLat2 = lat2 * PI / 180.0
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0) * sin(dLon / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_KM * c
    }
}

/**
 * Android FusedLocationProviderClient implementation using foreground location permissions only.
 * Works completely offline via hardware GPS without requiring internet connectivity;
 * online Geocoder is used strictly as best-effort enrichment for neighborhood naming.
 */
class FusedDeviceLocationProvider(
    private val context: Context,
) : LocationProvider {

    private val appContext = context.applicationContext
    private val fusedClient by lazy {
        LocationServices.getFusedLocationProviderClient(appContext)
    }

    override fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    override fun isLocationServiceEnabled(): Boolean {
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            val gpsEnabled = runCatching {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            }.getOrDefault(false)
            val networkEnabled = runCatching {
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
            gpsEnabled || networkEnabled
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): LocationResult {
        if (!hasLocationPermission()) {
            return LocationResult.PermissionMissing
        }
        if (!isLocationServiceEnabled()) {
            return LocationResult.GpsDisabled
        }

        // GPS works offline without internet: request high-accuracy hardware GPS fix first,
        // then balanced power accuracy, then cached Fused/LocationManager fixes.
        val androidLocation = (
            withTimeoutOrNull(8_000L) { fetchCurrentFix(Priority.PRIORITY_HIGH_ACCURACY) }
                ?: withTimeoutOrNull(4_000L) { fetchCurrentFix(Priority.PRIORITY_BALANCED_POWER_ACCURACY) }
                ?: withTimeoutOrNull(3_000L) { fetchLastKnownLocation() }
                ?: fetchLastKnownFromLocationManager()
            ) ?: return LocationResult.Unavailable(
            "تعذر التقاط إشارة GPS حاليًا. تأكد من وجودك في مكان مكشوف أو اختر مدينتك يدويًا.",
        )

        val geocoded = reverseGeocodeBestEffort(
            latitude = androidLocation.latitude,
            longitude = androidLocation.longitude,
        )

        val resolved = LocationCityMatcher.resolveCoordinates(
            latitude = androidLocation.latitude,
            longitude = androidLocation.longitude,
            altitudeMeters = if (androidLocation.hasAltitude()) androidLocation.altitude else 0.0,
            deviceTimeZoneId = TimeZone.getDefault().id,
            geocodedCountryName = geocoded.countryName,
            geocodedSubLocality = geocoded.subLocality,
            geocodedLocality = geocoded.locality,
            geocodedSubAdminArea = geocoded.subAdminArea,
            geocodedAdminArea = geocoded.adminArea,
        )
        return LocationResult.Success(resolved)
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchCurrentFix(priority: Int): Location? = suspendCancellableCoroutine { cont ->
        val tokenSource = CancellationTokenSource()
        cont.invokeOnCancellation { tokenSource.cancel() }
        fusedClient.getCurrentLocation(
            priority,
            tokenSource.token,
        ).addOnSuccessListener { location ->
            if (cont.isActive) cont.resume(location)
        }.addOnFailureListener {
            if (cont.isActive) cont.resume(null)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchLastKnownLocation(): Location? = suspendCancellableCoroutine { cont ->
        fusedClient.lastLocation
            .addOnSuccessListener { location ->
                if (cont.isActive) cont.resume(location)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
    }

    @SuppressLint("MissingPermission")
    private fun fetchLastKnownFromLocationManager(): Location? {
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        return providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @Suppress("DEPRECATION")
    private suspend fun reverseGeocodeBestEffort(
        latitude: Double,
        longitude: Double,
    ): GeocodedPlaceParts = withContext(Dispatchers.IO) {
        runCatching {
            if (!Geocoder.isPresent()) return@runCatching GeocodedPlaceParts()
            val geocoder = Geocoder(appContext, Locale.forLanguageTag("ar"))
            val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(4_000L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            },
                        )
                    }
                }
            } else {
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }
            GeocodedPlaceParts(
                subLocality = address?.subLocality,
                locality = address?.locality,
                subAdminArea = address?.subAdminArea,
                adminArea = address?.adminArea,
                countryName = address?.countryName,
            )
        }.getOrDefault(GeocodedPlaceParts())
    }
}
