package com.example.data.remote

import com.example.data.remote.dto.CityYearTimesDto
import com.example.data.remote.dto.EidTimesDto
import com.example.data.remote.dto.PlacesTreeDto
import com.example.data.remote.dto.ReligiousDaysDto
import com.example.data.remote.dto.StaticManifestDto
import retrofit2.http.GET
import retrofit2.http.Url

/**
 * Fetches pre-generated, quota-protected static Diyanet JSON files hosted on GitHub Pages.
 * The Android app NEVER connects directly to awqatsalah.diyanet.gov.tr.
 */
interface StaticPagesApi {
    @GET
    suspend fun getManifest(@Url url: String): StaticManifestDto

    @GET
    suspend fun getPlaces(@Url url: String): PlacesTreeDto

    @GET
    suspend fun getCityYearTimes(@Url url: String): CityYearTimesDto

    @GET
    suspend fun getEidTimes(@Url url: String): EidTimesDto

    @GET
    suspend fun getReligiousDays(@Url url: String): ReligiousDaysDto
}
