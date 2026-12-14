package com.example.mosques

import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface NearbyMosquesFetchResult {
    data class Success(val mosques: List<NearbyMosque>) : NearbyMosquesFetchResult
    data class Error(val message: String) : NearbyMosquesFetchResult
}

class NearbyMosquesRepository(
    private val okHttpClient: OkHttpClient,
    private val endpoints: List<String> = DEFAULT_ENDPOINTS,
) {
    private data class CacheKey(
        val latKey: String,
        val lonKey: String,
        val radiusMeters: Int,
    )

    private data class CacheEntry(
        val timestampMs: Long,
        val mosques: List<NearbyMosque>,
    )

    private val cache = mutableMapOf<CacheKey, CacheEntry>()

    suspend fun findNearbyMosques(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
    ): NearbyMosquesFetchResult = withContext(Dispatchers.IO) {
        val key = CacheKey(
            latKey = String.format(Locale.US, "%.3f", latitude),
            lonKey = String.format(Locale.US, "%.3f", longitude),
            radiusMeters = radiusMeters,
        )
        val now = System.currentTimeMillis()
        val cached = synchronized(cache) {
            cache[key]?.takeIf { now - it.timestampMs < CACHE_TTL_MS }
        }
        if (cached != null) {
            return@withContext NearbyMosquesFetchResult.Success(cached.mosques)
        }

        val query = NearbyMosqueParser.buildOverpassQuery(latitude, longitude, radiusMeters)
        val body = FormBody.Builder()
            .add("data", query)
            .build()

        var lastFailure: Throwable? = null
        for (endpoint in endpoints) {
            val request = Request.Builder()
                .url(endpoint)
                .header("User-Agent", "NamazVaktiAndroid/1.1")
                .post(body)
                .build()

            val attempt = runCatching {
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}")
                    }
                    val raw = response.body?.string().orEmpty()
                    if (raw.isBlank()) {
                        throw IOException("Boş yanıt")
                    }
                    NearbyMosqueParser.parseOverpassJson(raw, latitude, longitude)
                }
            }
            if (attempt.isSuccess) {
                val list = attempt.getOrThrow()
                synchronized(cache) {
                    cache[key] = CacheEntry(now, list)
                }
                return@withContext NearbyMosquesFetchResult.Success(list)
            } else {
                lastFailure = attempt.exceptionOrNull()
            }
        }

        val reason = when (lastFailure) {
            is IOException -> "Yakındaki camiler şu an alınamadı. İnternet bağlantınızı kontrol edip tekrar deneyin."
            else -> "Camiler aranırken beklenmeyen bir hata oluştu."
        }
        NearbyMosquesFetchResult.Error(reason)
    }

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        val DEFAULT_ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
        )
    }
}
