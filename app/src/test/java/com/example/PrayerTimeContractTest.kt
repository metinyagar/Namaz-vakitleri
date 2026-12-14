package com.example

import com.example.data.remote.dto.CityYearTimesDto
import com.example.data.remote.dto.PrayerDayDto
import com.example.data.remote.dto.StaticManifestDto
import com.example.domain.validation.PrayerTimeValidator
import com.example.domain.validation.ValidationResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.time.LocalDate
import java.time.Year
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerTimeContractTest {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private fun buildValidYear(year: Int): CityYearTimesDto {
        val total = if (Year.isLeap(year.toLong())) 366 else 365
        val start = LocalDate.of(year, 1, 1)
        val days = (0 until total).map { offset ->
            PrayerDayDto(
                date = start.plusDays(offset.toLong()).toString(),
                hijriDate = "${(offset % 29) + 1} Ramazan 1448",
                hijriDay = (offset % 29) + 1,
                hijriMonth = 9,
                hijriYear = 1448,
                imsak = "05:10",
                gunes = "06:40",
                ogle = "13:05",
                ikindi = "16:25",
                aksam = "19:20",
                yatsi = "20:45",
            )
        }
        return CityYearTimesDto(
            schemaVersion = 1,
            source = "diyanet_awqat_salah",
            cityId = 9541,
            cityName = "İstanbul",
            stateName = "İstanbul",
            year = year,
            timezone = "Europe/Istanbul",
            generatedAtUtc = "2026-12-14T00:00:00Z",
            sha256 = "0".repeat(64),
            days = days,
        )
    }

    @Test
    fun manifestJsonParsesCleanly() {
        val json = """
            {
              "schemaVersion": 1,
              "source": "diyanet_awqat_salah",
              "generatedAtUtc": "2026-12-14T00:00:00Z",
              "availableYears": [2026, 2027],
              "placesPath": "places/tr.json",
              "placesSha256": "${"a".repeat(64)}",
              "religiousDaysPaths": {"2026": "religious_days/2026.json"},
              "cityCount": 973,
              "nextYearStatus": "ready"
            }
        """.trimIndent()

        val adapter = moshi.adapter(StaticManifestDto::class.java)
        val parsed = adapter.fromJson(json)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.schemaVersion)
        assertEquals(listOf(2026, 2027), parsed.availableYears)
        assertEquals("ready", parsed.nextYearStatus)
    }

    @Test
    fun validatorAcceptsCompleteRegularAndLeapYears() {
        assertEquals(ValidationResult.Valid, PrayerTimeValidator.validateCityYear(buildValidYear(2026)))
        assertEquals(ValidationResult.Valid, PrayerTimeValidator.validateCityYear(buildValidYear(2028)))
    }

    @Test
    fun validatorRejectsMissingDay() {
        val payload = buildValidYear(2026)
        val incomplete = payload.copy(days = payload.days.dropLast(1))
        val result = PrayerTimeValidator.validateCityYear(incomplete)
        assertTrue(result is ValidationResult.Invalid)
    }

    @Test
    fun validatorRejectsOutOfOrderPrayerTimes() {
        val payload = buildValidYear(2026)
        val brokenDay = payload.days[5].copy(ogle = "16:30", ikindi = "16:25")
        val mutated = payload.days.toMutableList().apply { set(5, brokenDay) }
        val result = PrayerTimeValidator.validateCityYear(payload.copy(days = mutated))
        assertTrue(result is ValidationResult.Invalid)
        val invalid = result as ValidationResult.Invalid
        assertTrue(invalid.errors.any { it.contains("vakit sırası hatalı") })
    }

    @Test
    fun validatorRejectsMalformedTimeString() {
        val payload = buildValidYear(2026)
        val brokenDay = payload.days[0].copy(imsak = "25:99")
        val mutated = payload.days.toMutableList().apply { set(0, brokenDay) }
        val result = PrayerTimeValidator.validateCityYear(payload.copy(days = mutated))
        assertTrue(result is ValidationResult.Invalid)
    }
}
