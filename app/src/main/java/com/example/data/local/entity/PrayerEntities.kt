package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cities",
    indices = [Index(value = ["stateId"]), Index(value = ["normalizedName"])],
)
data class CityEntity(
    @PrimaryKey val cityId: Int,
    val stateId: Int,
    val stateName: String,
    val cityName: String,
    val normalizedName: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isSaved: Boolean = false,
    val isSelected: Boolean = false,
)

@Entity(
    tableName = "daily_prayer_times",
    primaryKeys = ["cityId", "date"],
    indices = [Index(value = ["cityId", "year"])],
)
data class DailyPrayerTimeEntity(
    val cityId: Int,
    val year: Int,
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
    val sourceKey: String,
    val updatedAtUtc: String,
)

@Entity(
    tableName = "eid_times",
    primaryKeys = ["cityId", "year"],
)
data class EidTimeEntity(
    val cityId: Int,
    val year: Int,
    val ramadanEidDate: String? = null,
    val ramadanEidTime: String? = null,
    val sacrificeEidDate: String? = null,
    val sacrificeEidTime: String? = null,
    val updatedAtUtc: String,
)

@Entity(
    tableName = "religious_days",
    primaryKeys = ["year", "date", "name"],
)
data class ReligiousDayEntity(
    val year: Int,
    val date: String,
    val hijriDate: String,
    val name: String,
    val category: String,
)

/**
 * Copyright-compliant Ilmihal entry schema.
 * Initially populated with official Diyanet links (offlineContent = null) until
 * written permission allows bundling a licensed offline JSON pack with source/volume/page.
 */
@Entity(
    tableName = "ilmihal_entries",
    indices = [Index(value = ["topicKey"]), Index(value = ["isBookmarked"])],
)
data class IlmihalEntryEntity(
    @PrimaryKey val id: String,
    val topicKey: String,
    val title: String,
    val sourceName: String,
    val volume: String,
    val pageRange: String,
    val officialUrl: String,
    val offlineContent: String? = null,
    val isBookmarked: Boolean = false,
)
