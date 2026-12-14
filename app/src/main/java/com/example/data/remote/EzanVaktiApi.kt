package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * Open, free, keyless Diyanet prayer times API (ezanvakti.emushaf.net).
 * Returns official Diyanet monthly (30-day) timetables by Diyanet district/city ID (IlceID)
 * and Turkey's province/district hierarchy. All fetched data is validated and stored locally in Room.
 */
interface EzanVaktiApi {
    @GET("vakitler/{ilceId}")
    suspend fun getMonthlyTimes(@Path("ilceId") ilceId: Int): List<EzanVaktiDayDto>

    @GET("sehirler/{ulkeId}")
    suspend fun getProvinces(@Path("ulkeId") ulkeId: Int = 2): List<EzanVaktiProvinceDto>

    @GET("ilceler/{sehirId}")
    suspend fun getDistricts(@Path("sehirId") sehirId: Int): List<EzanVaktiDistrictDto>
}

@JsonClass(generateAdapter = true)
data class EzanVaktiDayDto(
    @Json(name = "MiladiTarihKisa") val miladiTarihKisa: String? = null,
    @Json(name = "HicriTarihUzun") val hicriTarihUzun: String? = null,
    @Json(name = "HicriTarihKisa") val hicriTarihKisa: String? = null,
    @Json(name = "Imsak") val imsak: String? = null,
    @Json(name = "Gunes") val gunes: String? = null,
    @Json(name = "Ogle") val ogle: String? = null,
    @Json(name = "Ikindi") val ikindi: String? = null,
    @Json(name = "Aksam") val aksam: String? = null,
    @Json(name = "Yatsi") val yatsi: String? = null,
    @Json(name = "KibleSaati") val kibleSaati: String? = null,
)

@JsonClass(generateAdapter = true)
data class EzanVaktiProvinceDto(
    @Json(name = "SehirID") val sehirId: String,
    @Json(name = "SehirAdi") val sehirAdi: String,
    @Json(name = "SehirAdiEn") val sehirAdiEn: String? = null,
)

@JsonClass(generateAdapter = true)
data class EzanVaktiDistrictDto(
    @Json(name = "IlceID") val ilceId: String,
    @Json(name = "IlceAdi") val ilceAdi: String,
    @Json(name = "IlceAdiEn") val ilceAdiEn: String? = null,
)
