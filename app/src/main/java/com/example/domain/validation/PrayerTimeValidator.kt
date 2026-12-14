package com.example.domain.validation

import com.example.data.remote.dto.CityYearTimesDto
import com.example.data.remote.dto.PrayerDayDto
import java.time.LocalDate
import java.time.Year

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val errors: List<String>) : ValidationResult
}

/**
 * Client-side mirror of data-pipeline/src/validator.py.
 * Ensures no corrupt, incomplete, or out-of-order prayer timetable is ever persisted into Room.
 */
object PrayerTimeValidator {
    private val timeRegex = Regex("^([01][0-9]|2[0-3]):([0-5][0-9])$")
    private val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

    fun parseMinutes(hhmm: String): Int? {
        val trimmed = hhmm.trim()
        val match = timeRegex.matchEntire(trimmed) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        return hour * 60 + minute
    }

    fun validateDay(day: PrayerDayDto): List<String> {
        val errors = mutableListOf<String>()
        if (!dateRegex.matches(day.date)) {
            errors += "Geçersiz tarih biçimi: ${day.date}"
        }
        if (day.hijriDate.isBlank()) {
            errors += "${day.date}: Hicri tarih boş olamaz"
        }

        val labels = listOf("imsak", "gunes", "ogle", "ikindi", "aksam", "yatsi")
        val rawTimes = listOf(day.imsak, day.gunes, day.ogle, day.ikindi, day.aksam, day.yatsi)
        val minutes = rawTimes.mapIndexed { idx, value ->
            val parsed = parseMinutes(value)
            if (parsed == null) {
                errors += "${day.date}.${labels[idx]}: geçersiz HH:MM biçimi ($value)"
            }
            parsed
        }

        if (minutes.all { it != null }) {
            val nonNull = minutes.filterNotNull()
            for (i in 0 until nonNull.lastIndex) {
                if (nonNull[i] >= nonNull[i + 1]) {
                    errors += "${day.date}: vakit sırası hatalı (${labels[i]}=${rawTimes[i]} >= ${labels[i + 1]}=${rawTimes[i + 1]})"
                }
            }
        }
        return errors
    }

    fun validateCityYear(payload: CityYearTimesDto): ValidationResult {
        val errors = mutableListOf<String>()
        if (payload.schemaVersion != 1) {
            errors += "Desteklenmeyen şema sürümü: ${payload.schemaVersion}"
        }
        if (payload.cityId <= 0) {
            errors += "Geçersiz cityId: ${payload.cityId}"
        }
        if (payload.year !in 2024..2100) {
            errors += "Geçersiz yıl: ${payload.year}"
            return ValidationResult.Invalid(errors)
        }

        val expectedCount = if (Year.isLeap(payload.year.toLong())) 366 else 365
        if (payload.days.size != expectedCount) {
            errors += "${payload.year} yılı için $expectedCount gün bekleniyor, ${payload.days.size} gün bulundu"
        }

        val seenDates = HashSet<String>(payload.days.size)
        var expectedDate = LocalDate.of(payload.year, 1, 1)

        payload.days.forEachIndexed { index, day ->
            errors += validateDay(day)
            if (!seenDates.add(day.date)) {
                errors += "Yinelenen tarih: ${day.date}"
            }
            if (index < expectedCount) {
                val expectedIso = expectedDate.toString()
                if (day.date != expectedIso) {
                    errors += "Beklenen tarih $expectedIso iken ${day.date} bulundu"
                }
                expectedDate = expectedDate.plusDays(1)
            }
        }

        return if (errors.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(errors)
    }
}
