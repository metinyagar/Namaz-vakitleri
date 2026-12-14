package com.example.weather

import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface WeatherFetchResult {
    data class Success(val snapshot: CityWeatherSnapshot) : WeatherFetchResult
    data class Error(val message: String) : WeatherFetchResult
}

class WeatherRepository(
    private val okHttpClient: OkHttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
) {
    private data class CacheEntry(
        val fetchedAtMs: Long,
        val snapshot: CityWeatherSnapshot,
    )

    private val cache = mutableMapOf<Int, CacheEntry>()

    suspend fun getWeatherForCity(
        cityId: Int,
        cityName: String,
        latitude: Double,
        longitude: Double,
        forceRefresh: Boolean = false,
    ): WeatherFetchResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = synchronized(cache) {
                cache[cityId]?.takeIf { now - it.fetchedAtMs < CACHE_TTL_MS }
            }
            if (cached != null) {
                return@withContext WeatherFetchResult.Success(cached.snapshot)
            }
        }

        val latStr = String.format(Locale.US, "%.4f", latitude)
        val lonStr = String.format(Locale.US, "%.4f", longitude)
        val url = "$baseUrl?latitude=$latStr&longitude=$lonStr" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NamazVaktiAndroid/1.1")
            .get()
            .build()

        val attempt = runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                WeatherParser.parseOpenMeteoJson(body, cityId, cityName, now)
                    ?: throw IOException("Hava durumu verisi çözümlenemedi")
            }
        }

        if (attempt.isSuccess) {
            val snapshot = attempt.getOrThrow()
            synchronized(cache) {
                cache[cityId] = CacheEntry(now, snapshot)
            }
            WeatherFetchResult.Success(snapshot)
        } else {
            val message = when (attempt.exceptionOrNull()) {
                is IOException -> "Hava durumu alınamadı. Bağlantınızı kontrol edin."
                else -> "Hava durumu yüklenemedi."
            }
            WeatherFetchResult.Error(message)
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 20 * 60 * 1000L
        private const val DEFAULT_BASE_URL = "https://api.open-meteo.com/v1/forecast"
    }
}
