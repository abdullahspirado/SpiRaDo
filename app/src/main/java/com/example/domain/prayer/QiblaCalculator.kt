package com.example.domain.prayer

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class QiblaDirection(
    val bearingDegrees: Double,
    val distanceKm: Double,
)

/**
 * Computes the great-circle initial bearing (Qibla angle clockwise from True North)
 * and Haversine distance from any geographic coordinate to the Kaaba in Makkah.
 */
object QiblaCalculator {
    const val KAABA_LATITUDE = 21.4225
    const val KAABA_LONGITUDE = 39.8262
    private const val EARTH_RADIUS_KM = 6_371.0

    fun calculate(latitude: Double, longitude: Double): QiblaDirection {
        val lat1 = latitude.coerceIn(-89.9, 89.9) * PI / 180.0
        val lon1 = longitude.coerceIn(-180.0, 180.0) * PI / 180.0
        val lat2 = KAABA_LATITUDE * PI / 180.0
        val lon2 = KAABA_LONGITUDE * PI / 180.0

        val dLon = lon2 - lon1
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val rawBearingDeg = atan2(y, x) * 180.0 / PI
        val normalizedBearing = ((rawBearingDeg % 360.0) + 360.0) % 360.0

        val dLat = lat2 - lat1
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(lat1) * cos(lat2) * sin(dLon / 2.0) * sin(dLon / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        val distanceKm = EARTH_RADIUS_KM * c

        return QiblaDirection(
            bearingDegrees = normalizedBearing,
            distanceKm = distanceKm,
        )
    }

    /**
     * Shortest signed angular delta in [-180, 180] from [currentHeadingDeg] to [targetBearingDeg].
     */
    fun shortestAngleDelta(currentHeadingDeg: Double, targetBearingDeg: Double): Double {
        return ((targetBearingDeg - currentHeadingDeg + 540.0) % 360.0) - 180.0
    }
}
