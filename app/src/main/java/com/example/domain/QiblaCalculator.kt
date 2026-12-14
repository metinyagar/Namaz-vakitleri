package com.example.domain

import com.example.data.local.GeoDistance
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure Kotlin spherical trigonometry calculator for Qibla direction and distance.
 * Kaaba coordinates: 21.4225° N, 39.8262° E.
 */
object QiblaCalculator {
    const val KAABA_LATITUDE = 21.4225
    const val KAABA_LONGITUDE = 39.8262

    /**
     * Returns initial great-circle bearing from (latitude, longitude) to the Kaaba
     * in degrees clockwise from True North [0.0, 360.0).
     */
    fun calculateQiblaBearingDegrees(latitude: Double, longitude: Double): Double {
        val phi1 = Math.toRadians(latitude)
        val phi2 = Math.toRadians(KAABA_LATITUDE)
        val deltaLambda = Math.toRadians(KAABA_LONGITUDE - longitude)

        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        val bearingRad = atan2(y, x)
        return normalizeDegrees(Math.toDegrees(bearingRad))
    }

    fun calculateDistanceToKaabaKm(latitude: Double, longitude: Double): Double =
        GeoDistance.haversineKm(latitude, longitude, KAABA_LATITUDE, KAABA_LONGITUDE)

    /**
     * Converts magnetic azimuth to true-north heading using GeomagneticField declination.
     */
    fun applyMagneticDeclination(magneticAzimuthDeg: Double, declinationDeg: Double): Double =
        normalizeDegrees(magneticAzimuthDeg + declinationDeg)

    /**
     * Signed shortest angular difference from currentHeading to targetBearing in [-180, +180].
     * Positive = turn right (clockwise); Negative = turn left (counter-clockwise).
     */
    fun shortestSignedDelta(targetBearingDeg: Double, currentHeadingDeg: Double): Double {
        var diff = (normalizeDegrees(targetBearingDeg) - normalizeDegrees(currentHeadingDeg) + 540.0) % 360.0 - 180.0
        if (diff == -180.0) diff = 180.0
        return diff
    }

    fun normalizeDegrees(deg: Double): Double {
        val mod = deg % 360.0
        return if (mod < 0.0) mod + 360.0 else mod
    }
}
