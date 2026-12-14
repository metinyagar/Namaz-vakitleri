package com.example.data.remote.dto

import com.squareup.moshi.JsonClass

/**
 * Version 1 static JSON contracts published via GitHub Pages by data-pipeline/src/sync_prayer_times.py.
 */
@JsonClass(generateAdapter = true)
data class StaticManifestDto(
    val schemaVersion: Int,
    val source: String,
    val generatedAtUtc: String,
    val availableYears: List<Int>,
    val placesPath: String,
    val placesSha256: String,
    val religiousDaysPaths: Map<String, String>,
    val cityCount: Int,
    val nextYearStatus: String,
)

@JsonClass(generateAdapter = true)
data class PlacesTreeDto(
    val schemaVersion: Int,
    val source: String,
    val countryId: Int,
    val countryName: String,
    val generatedAtUtc: String,
    val states: List<StateDto>,
)

@JsonClass(generateAdapter = true)
data class StateDto(
    val stateId: Int,
    val name: String,
    val cities: List<CityDto>,
)

@JsonClass(generateAdapter = true)
data class CityDto(
    val cityId: Int,
    val stateId: Int,
    val name: String,
    val normalizedName: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@JsonClass(generateAdapter = true)
data class CityYearTimesDto(
    val schemaVersion: Int,
    val source: String,
    val cityId: Int,
    val cityName: String,
    val stateName: String,
    val year: Int,
    val timezone: String,
    val generatedAtUtc: String,
    val sha256: String,
    val days: List<PrayerDayDto>,
)

@JsonClass(generateAdapter = true)
data class PrayerDayDto(
    val date: String,
    val hijriDate: String,
    val hijriDay: Int? = null,
    val hijriMonth: Int? = null,
    val hijriYear: Int? = null,
    val imsak: String,
    val gunes: String,
    val ogle: String,
    val ikindi: String,
    val aksam: String,
    val yatsi: String,
    val qiblaTime: String? = null,
    val astronomicalSunrise: String? = null,
    val astronomicalSunset: String? = null,
)

@JsonClass(generateAdapter = true)
data class EidTimesDto(
    val schemaVersion: Int,
    val source: String,
    val cityId: Int,
    val year: Int,
    val generatedAtUtc: String,
    val ramadanEidDate: String? = null,
    val ramadanEidTime: String? = null,
    val sacrificeEidDate: String? = null,
    val sacrificeEidTime: String? = null,
)

@JsonClass(generateAdapter = true)
data class ReligiousDaysDto(
    val schemaVersion: Int,
    val source: String,
    val year: Int,
    val generatedAtUtc: String,
    val days: List<ReligiousDayItemDto>,
)

@JsonClass(generateAdapter = true)
data class ReligiousDayItemDto(
    val date: String,
    val hijriDate: String,
    val name: String,
    val category: String,
)
