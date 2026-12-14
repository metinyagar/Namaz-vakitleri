package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Free, keyless fallback API using Method 13 (Diyanet İşleri Başkanlığı approximation).
 * Called ONLY when Diyanet static JSON is unavailable AND the user explicitly consents
 * to sending city coordinates to api.aladhan.com.
 */
interface AlAdhanApi {
    @GET("v1/calendar/{year}")
    suspend fun getAnnualCalendar(
        @Path("year") year: Int,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int = 13,
    ): AlAdhanAnnualResponseDto
}

@JsonClass(generateAdapter = true)
data class AlAdhanAnnualResponseDto(
    val code: Int,
    val status: String,
    val data: Map<String, List<AlAdhanDayDto>>,
)

@JsonClass(generateAdapter = true)
data class AlAdhanDayDto(
    val timings: AlAdhanTimingsDto,
    val date: AlAdhanDateWrapperDto,
)

@JsonClass(generateAdapter = true)
data class AlAdhanTimingsDto(
    @Json(name = "Fajr") val fajr: String,
    @Json(name = "Sunrise") val sunrise: String,
    @Json(name = "Dhuhr") val dhuhr: String,
    @Json(name = "Asr") val asr: String,
    @Json(name = "Maghrib") val maghrib: String,
    @Json(name = "Isha") val isha: String,
)

@JsonClass(generateAdapter = true)
data class AlAdhanDateWrapperDto(
    val gregorian: AlAdhanGregorianDto,
    val hijri: AlAdhanHijriDto,
)

@JsonClass(generateAdapter = true)
data class AlAdhanGregorianDto(
    val date: String, // DD-MM-YYYY
)

@JsonClass(generateAdapter = true)
data class AlAdhanHijriDto(
    val day: String,
    val month: AlAdhanHijriMonthDto,
    val year: String,
)

@JsonClass(generateAdapter = true)
data class AlAdhanHijriMonthDto(
    val number: Int,
)
