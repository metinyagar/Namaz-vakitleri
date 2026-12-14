package com.example.weather

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class OpenMeteoResponseDto(
    val current: OpenMeteoCurrentDto? = null,
    val daily: OpenMeteoDailyDto? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoCurrentDto(
    @param:Json(name = "temperature_2m") val temperature2m: Double? = null,
    @param:Json(name = "relative_humidity_2m") val relativeHumidity2m: Int? = null,
    @param:Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @param:Json(name = "weather_code") val weatherCode: Int? = null,
    @param:Json(name = "wind_speed_10m") val windSpeed10m: Double? = null,
    @param:Json(name = "is_day") val isDay: Int? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoDailyDto(
    @param:Json(name = "temperature_2m_max") val temperature2mMax: List<Double> = emptyList(),
    @param:Json(name = "temperature_2m_min") val temperature2mMin: List<Double> = emptyList(),
)

data class CityWeatherSnapshot(
    val cityId: Int,
    val cityName: String,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val minTempC: Double?,
    val maxTempC: Double?,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val conditionTr: String,
    val fetchedAtEpochMs: Long,
)

object WeatherParser {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(OpenMeteoResponseDto::class.java)

    fun parseOpenMeteoJson(
        rawJson: String,
        cityId: Int,
        cityName: String,
        fetchedAtEpochMs: Long = System.currentTimeMillis(),
    ): CityWeatherSnapshot? {
        val dto = runCatching { adapter.fromJson(rawJson) }.getOrNull() ?: return null
        val current = dto.current ?: return null
        val temp = current.temperature2m ?: return null
        val code = current.weatherCode ?: 0
        return CityWeatherSnapshot(
            cityId = cityId,
            cityName = cityName,
            temperatureC = temp,
            apparentTemperatureC = current.apparentTemperature ?: temp,
            minTempC = dto.daily?.temperature2mMin?.firstOrNull(),
            maxTempC = dto.daily?.temperature2mMax?.firstOrNull(),
            humidityPercent = current.relativeHumidity2m ?: 0,
            windSpeedKmh = current.windSpeed10m ?: 0.0,
            weatherCode = code,
            isDay = (current.isDay ?: 1) == 1,
            conditionTr = describeWmoCodeTr(code),
            fetchedAtEpochMs = fetchedAtEpochMs,
        )
    }

    fun describeWmoCodeTr(code: Int): String = when (code) {
        0 -> "Açık"
        1 -> "Çoğunlukla Açık"
        2 -> "Parçalı Bulutlu"
        3 -> "Çok Bulutlu"
        45, 48 -> "Sisli"
        51, 53, 55, 56, 57 -> "Çiseleyen Yağmur"
        61, 63, 65, 66, 67 -> "Yağmurlu"
        71, 73, 75, 77 -> "Kar Yağışlı"
        80, 81, 82 -> "Sağanak Yağışlı"
        85, 86 -> "Kar Sağanağı"
        95, 96, 99 -> "Gök Gürültülü Fırtına"
        else -> "Değişken"
    }
}
