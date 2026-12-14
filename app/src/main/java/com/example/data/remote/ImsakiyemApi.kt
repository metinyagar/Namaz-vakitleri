package com.example.data.remote

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * Open, free, keyless Diyanet prayer times API (ezanvakti.imsakiyem.com).
 * Provides official Diyanet yearly and monthly timetables by Diyanet district ID (cityId).
 */
interface ImsakiyemApi {
    @GET("api/prayer-times/{districtId}/yearly")
    suspend fun getYearlyTimesRaw(@Path("districtId") districtId: Int): ResponseBody

    @GET("api/prayer-times/{districtId}/monthly")
    suspend fun getMonthlyTimesRaw(@Path("districtId") districtId: Int): ResponseBody
}
