package com.example.qibla

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.domain.QiblaCalculator
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class CompassReading(
    val hasSensor: Boolean = true,
    val trueNorthHeadingDeg: Float = 0f,
    val magneticDeclinationDeg: Float = 0f,
    val needsCalibration: Boolean = false,
)

/**
 * Lifecycle-aware compass sensor observer using TYPE_ROTATION_VECTOR (preferred)
 * with automatic fallback to TYPE_ACCELEROMETER + TYPE_MAGNETIC_FIELD,
 * correcting magnetic azimuth to True North via android.hardware.GeomagneticField.
 */
@Composable
fun rememberCompassReading(
    latitude: Double,
    longitude: Double,
): State<CompassReading> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(CompassReading()) }

    DisposableEffect(context, latitude, longitude) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val declination = GeomagneticField(
            latitude.toFloat(),
            longitude.toFloat(),
            0f,
            System.currentTimeMillis(),
        ).declination

        val canUseRotation = rotationSensor != null
        val canUseLegacyPair = accelSensor != null && magnetSensor != null

        if (!canUseRotation && !canUseLegacyPair) {
            state.value = CompassReading(
                hasSensor = false,
                trueNorthHeadingDeg = 0f,
                magneticDeclinationDeg = declination,
                needsCalibration = false,
            )
            return@DisposableEffect onDispose { }
        }

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var lastGravity: FloatArray? = null
        var lastMagnet: FloatArray? = null
        var smoothedSin = 0.0
        var smoothedCos = 1.0
        var hasInitialSample = false
        var lowAccuracy = false

        fun updateHeading(rawMagneticDeg: Double) {
            val trueDeg = QiblaCalculator.applyMagneticDeclination(rawMagneticDeg, declination.toDouble())
            val rad = Math.toRadians(trueDeg)
            val alpha = 0.16
            if (!hasInitialSample) {
                smoothedSin = sin(rad)
                smoothedCos = cos(rad)
                hasInitialSample = true
            } else {
                smoothedSin = smoothedSin + alpha * (sin(rad) - smoothedSin)
                smoothedCos = smoothedCos + alpha * (cos(rad) - smoothedCos)
            }
            val smoothDeg = QiblaCalculator.normalizeDegrees(Math.toDegrees(atan2(smoothedSin, smoothedCos)))
            state.value = CompassReading(
                hasSensor = true,
                trueNorthHeadingDeg = smoothDeg.toFloat(),
                magneticDeclinationDeg = declination,
                needsCalibration = lowAccuracy,
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        val magneticDeg = Math.toDegrees(orientation[0].toDouble())
                        updateHeading(magneticDeg)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        lastGravity = event.values.clone()
                        val g = lastGravity
                        val m = lastMagnet
                        if (g != null && m != null && SensorManager.getRotationMatrix(rotationMatrix, null, g, m)) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            updateHeading(Math.toDegrees(orientation[0].toDouble()))
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        lastMagnet = event.values.clone()
                        val g = lastGravity
                        val m = lastMagnet
                        if (g != null && m != null && SensorManager.getRotationMatrix(rotationMatrix, null, g, m)) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            updateHeading(Math.toDegrees(orientation[0].toDouble()))
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                    lowAccuracy = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
                    state.value = state.value.copy(needsCalibration = lowAccuracy)
                }
            }
        }

        if (canUseRotation) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    return state
}
