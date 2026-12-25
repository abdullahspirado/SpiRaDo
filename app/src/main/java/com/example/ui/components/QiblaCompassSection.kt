package com.example.ui.components

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.prayer.QiblaCalculator
import com.example.ui.theme.NoorGold
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Live offline Qibla compass powered by Android hardware rotation/magnetic sensors
 * with true-north declination compensation and graceful fallback when no magnetometer exists.
 */
@Composable
fun QiblaCompassSection(
    latitude: Double,
    longitude: Double,
    altitudeMeters: Double,
    cityNameAr: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val qibla = remember(latitude, longitude) {
        QiblaCalculator.calculate(latitude, longitude)
    }

    val declinationDeg = remember(latitude, longitude, altitudeMeters) {
        runCatching {
            GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                altitudeMeters.toFloat(),
                System.currentTimeMillis(),
            ).declination
        }.getOrDefault(0f)
    }

    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var sensorAvailable by remember { mutableStateOf(false) }
    var needsCalibration by remember { mutableStateOf(false) }
    var accuracyLevel by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }

    DisposableEffect(context, declinationDeg) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val hasHardwareCompass = rotationSensor != null || (accelSensor != null && magnetSensor != null)
        sensorAvailable = hasHardwareCompass

        if (!hasHardwareCompass || sensorManager == null) {
            onDispose {}
        } else {
            val rotationMatrix = FloatArray(9)
            val orientationAngles = FloatArray(3)
            var lastAccel: FloatArray? = null
            var lastMagnet: FloatArray? = null
            var smoothedAzimuth = 0f
            var hasInitialFix = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    var computedDeg: Float? = null
                    when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            SensorManager.getOrientation(rotationMatrix, orientationAngles)
                            val magneticDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                            computedDeg = ((magneticDeg + declinationDeg) % 360f + 360f) % 360f
                        }

                        Sensor.TYPE_ACCELEROMETER -> {
                            lastAccel = event.values.clone()
                        }

                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            lastMagnet = event.values.clone()
                        }
                    }

                    if (computedDeg == null && lastAccel != null && lastMagnet != null) {
                        if (SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMagnet)) {
                            SensorManager.getOrientation(rotationMatrix, orientationAngles)
                            val magneticDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                            computedDeg = ((magneticDeg + declinationDeg) % 360f + 360f) % 360f
                        }
                    }

                    if (computedDeg != null) {
                        if (!hasInitialFix) {
                            smoothedAzimuth = computedDeg
                            hasInitialFix = true
                        } else {
                            val delta = ((computedDeg - smoothedAzimuth + 540f) % 360f) - 180f
                            smoothedAzimuth = ((smoothedAzimuth + delta * 0.18f) % 360f + 360f) % 360f
                        }
                        azimuthDeg = smoothedAzimuth
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    accuracyLevel = accuracy
                    needsCalibration = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
                }
            }

            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
            }

            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    val deltaToQibla = QiblaCalculator.shortestAngleDelta(
        currentHeadingDeg = azimuthDeg.toDouble(),
        targetBearingDeg = qibla.bearingDegrees,
    )
    val isAligned = sensorAvailable && abs(deltaToQibla) <= 6.0

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("qibla_compass_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val emeraldAccent = MaterialTheme.colorScheme.tertiary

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
                        imageVector = Icons.Filled.Explore,
                        contentDescription = "بوصلة القبلة",
                        tint = NoorGold,
                    )
                    Column {
                        Text(
                            text = "اتجاه القبلة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = cityNameAr,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isAligned) emeraldAccent.copy(alpha = 0.16f) else NoorGold.copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isAligned) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = emeraldAccent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.0f°", qibla.bearingDegrees),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isAligned) emeraldAccent else NoorGold,
                        )
                    }
                }
            }

            // Interactive Compass Dial
            val dialRotation = if (sensorAvailable) -azimuthDeg else 0f
            val pointerRotation = if (sensorAvailable) deltaToQibla.toFloat() else qibla.bearingDegrees.toFloat()
            val primaryColor = MaterialTheme.colorScheme.primary
            val outlineColor = MaterialTheme.colorScheme.outlineVariant
            val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
            val pointerColor = if (isAligned) emeraldAccent else NoorGold

            Box(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension * 0.44f

                    drawCircle(
                        color = surfaceVariantColor.copy(alpha = 0.5f),
                        radius = radius,
                        center = center,
                    )
                    drawCircle(
                        color = if (isAligned) emeraldAccent else outlineColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = if (isAligned) 6f else 3f),
                    )

                    // Compass degree ticks rotated with device heading
                    rotate(degrees = dialRotation, pivot = center) {
                        for (deg in 0 until 360 step 15) {
                            val rad = Math.toRadians((deg - 90).toDouble())
                            val isCardinal = deg % 90 == 0
                            val innerR = radius * if (isCardinal) 0.80f else 0.88f
                            val outerR = radius * 0.96f
                            drawLine(
                                color = if (deg == 0) Color(0xFFD94A4A) else outlineColor,
                                start = Offset(
                                    center.x + (cos(rad) * innerR).toFloat(),
                                    center.y + (sin(rad) * innerR).toFloat(),
                                ),
                                end = Offset(
                                    center.x + (cos(rad) * outerR).toFloat(),
                                    center.y + (sin(rad) * outerR).toFloat(),
                                ),
                                strokeWidth = if (isCardinal) 5f else 2f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Qibla pointer needle
                    rotate(degrees = pointerRotation, pivot = center) {
                        val tipY = center.y - radius * 0.74f
                        val tailY = center.y + radius * 0.25f
                        val halfBase = radius * 0.11f

                        val arrowPath = Path().apply {
                            moveTo(center.x, tipY)
                            lineTo(center.x - halfBase, center.y)
                            lineTo(center.x + halfBase, center.y)
                            close()
                        }
                        drawPath(path = arrowPath, color = pointerColor)

                        drawLine(
                            color = primaryColor.copy(alpha = 0.5f),
                            start = center,
                            end = Offset(center.x, tailY),
                            strokeWidth = 6f,
                            cap = StrokeCap.Round,
                        )

                        // Kaaba marker dot at needle tip
                        drawCircle(
                            color = pointerColor,
                            radius = radius * 0.08f,
                            center = Offset(center.x, tipY),
                        )
                    }

                    // Center pivot
                    drawCircle(
                        color = primaryColor,
                        radius = radius * 0.07f,
                        center = center,
                    )
                }
            }

            // Direction guidance & distance
            val statusText = when {
                !sensorAvailable ->
                    "مستشعر البوصلة المغناطيسية غير متوفر على هذا الجهاز. اتجاه القبلة هو ${qibla.bearingDegrees.roundToInt()}° من الشمال الحقيقي."
                isAligned ->
                    "أنت الآن بمواجهة القبلة المشرفة بإذن الله."
                deltaToQibla > 0 ->
                    "أدِر الهاتف نحو اليمين بمقدار ${abs(deltaToQibla).roundToInt()}° لمحاذاة القبلة."
                else ->
                    "أدِر الهاتف نحو اليسار بمقدار ${abs(deltaToQibla).roundToInt()}° لمحاذاة القبلة."
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isAligned) FontWeight.Bold else FontWeight.Medium,
                color = if (isAligned) emeraldAccent else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = "المسافة إلى الكعبة المشرفة: ${String.format(Locale.US, "%,.0f", qibla.distanceKm)} كم",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (sensorAvailable && needsCalibration) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NoorGold.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "دقة المستشعر منخفضة؛ حرّك الهاتف على شكل رقم 8 في الهواء لمعايرة البوصلة وإبعادها عن المعادن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
