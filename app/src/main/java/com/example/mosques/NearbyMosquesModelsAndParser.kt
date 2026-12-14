package com.example.mosques

import com.example.data.local.GeoDistance
import com.example.data.local.TurkishTextNormalizer
import com.example.domain.QiblaCalculator
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@JsonClass(generateAdapter = true)
data class OverpassResponseDto(
    val elements: List<OverpassElementDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OverpassElementDto(
    val type: String = "",
    val id: Long = 0L,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassCenterDto? = null,
    val tags: Map<String, String> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class OverpassCenterDto(
    val lat: Double,
    val lon: Double,
)

data class NearbyMosque(
    val id: String,
    val name: String,
    val address: String?,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val bearingDegrees: Double,
) {
    val formattedDistance: String
        get() = formatDistanceTr(distanceMeters)

    val walkingMinutesEstimate: Int
        get() = (distanceMeters / 75.0).roundToInt().coerceAtLeast(1)

    val compassDirectionTr: String
        get() = compassDirectionTr(bearingDegrees)
}

object NearbyMosqueParser {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(OverpassResponseDto::class.java)

    fun buildOverpassQuery(latitude: Double, longitude: Double, radiusMeters: Int): String {
        val safeRadius = radiusMeters.coerceIn(250, 20_000)
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lonStr = String.format(Locale.US, "%.6f", longitude)
        return """
            [out:json][timeout:15];
            (
              nwr["amenity"="place_of_worship"]["religion"="muslim"](around:$safeRadius,$latStr,$lonStr);
              nwr["building"="mosque"](around:$safeRadius,$latStr,$lonStr);
            );
            out center tags 60;
        """.trimIndent()
    }

    fun parseOverpassJson(
        rawJson: String,
        originLat: Double,
        originLon: Double,
    ): List<NearbyMosque> {
        val response = runCatching { adapter.fromJson(rawJson) }.getOrNull() ?: return emptyList()
        val rawMosques = response.elements.mapNotNull { element ->
            val lat = element.lat ?: element.center?.lat ?: return@mapNotNull null
            val lon = element.lon ?: element.center?.lon ?: return@mapNotNull null
            val tags = element.tags
            val name = tags["name:tr"]?.trim()?.takeIf { it.isNotEmpty() }
                ?: tags["name"]?.trim()?.takeIf { it.isNotEmpty() }
                ?: DEFAULT_MOSQUE_NAME
            val address = buildAddress(tags)
            val distMeters = GeoDistance.haversineKm(originLat, originLon, lat, lon) * 1000.0
            val bearing = bearingDegrees(originLat, originLon, lat, lon)
            NearbyMosque(
                id = "${element.type}_${element.id}",
                name = name,
                address = address,
                latitude = lat,
                longitude = lon,
                distanceMeters = distMeters,
                bearingDegrees = bearing,
            )
        }

        return deduplicateMosques(rawMosques).sortedBy { it.distanceMeters }
    }

    private fun buildAddress(tags: Map<String, String>): String? {
        val street = tags["addr:street"]?.trim()?.takeIf { it.isNotEmpty() }
        val house = tags["addr:housenumber"]?.trim()?.takeIf { it.isNotEmpty() }
        val streetLine = when {
            street != null && house != null -> "$street No:$house"
            street != null -> street
            else -> null
        }
        val neighbourhood = tags["addr:neighbourhood"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: tags["addr:suburb"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: tags["addr:quarter"]?.trim()?.takeIf { it.isNotEmpty() }
        val district = tags["addr:district"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: tags["addr:town"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: tags["addr:city"]?.trim()?.takeIf { it.isNotEmpty() }

        val parts = listOfNotNull(streetLine, neighbourhood, district).distinct()
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    private fun deduplicateMosques(items: List<NearbyMosque>): List<NearbyMosque> {
        val result = mutableListOf<NearbyMosque>()
        for (candidate in items) {
            val normCandidate = TurkishTextNormalizer.normalize(candidate.name)
            val existingIdx = result.indexOfFirst { existing ->
                val closeEnough = GeoDistance.haversineKm(
                    existing.latitude,
                    existing.longitude,
                    candidate.latitude,
                    candidate.longitude,
                ) * 1000.0 <= 45.0
                if (!closeEnough) return@indexOfFirst false
                val normExisting = TurkishTextNormalizer.normalize(existing.name)
                normExisting == normCandidate ||
                    existing.name == DEFAULT_MOSQUE_NAME ||
                    candidate.name == DEFAULT_MOSQUE_NAME
            }
            if (existingIdx < 0) {
                result += candidate
            } else {
                val existing = result[existingIdx]
                val candidateScore = richnessScore(candidate)
                val existingScore = richnessScore(existing)
                if (candidateScore > existingScore) {
                    result[existingIdx] = candidate
                }
            }
        }
        return result
    }

    private fun richnessScore(item: NearbyMosque): Int {
        var score = 0
        if (item.name != DEFAULT_MOSQUE_NAME) score += 2
        if (!item.address.isNullOrBlank()) score += 1
        return score
    }

    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaLambda = Math.toRadians(lon2 - lon1)
        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        return QiblaCalculator.normalizeDegrees(Math.toDegrees(atan2(y, x)))
    }

    private const val DEFAULT_MOSQUE_NAME = "Cami / Mescit"
}

fun formatDistanceTr(distanceMeters: Double): String {
    val safe = distanceMeters.coerceAtLeast(0.0)
    return if (safe < 1000.0) {
        "${safe.roundToInt()} m"
    } else {
        String.format(Locale.forLanguageTag("tr-TR"), "%.1f km", safe / 1000.0)
    }
}

fun compassDirectionTr(bearingDeg: Double): String {
    val normalized = QiblaCalculator.normalizeDegrees(bearingDeg)
    val dirs = listOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
    val idx = ((normalized + 22.5) / 45.0).toInt() % 8
    return dirs[idx]
}
