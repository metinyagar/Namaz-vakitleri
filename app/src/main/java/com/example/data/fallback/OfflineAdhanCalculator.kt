package com.example.data.fallback

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.data.remote.dto.CityYearTimesDto
import com.example.data.remote.dto.PrayerDayDto
import com.example.domain.model.DataSourceType
import com.example.domain.validation.PrayerTimeValidator
import com.example.domain.validation.ValidationResult
import java.time.Instant
import java.time.LocalDate
import java.time.Year
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.util.Date

/**
 * 100% offline astronomical prayer time calculator backed by the MIT-licensed
 * Batoul Apps Adhan library (CalculationMethod.TURKEY — Fajr 18°, Isha 17°).
 *
 * Results are always tagged with DataSourceType.OFFLINE_ADHAN_FALLBACK so the UI
 * clearly warns the user that these are approximate times and NOT official Diyanet data.
 */
object OfflineAdhanCalculator {
    private val istanbulZone: ZoneId = ZoneId.of("Europe/Istanbul")
    private val hhmmFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    val turkishHijriMonths = listOf(
        "Muharrem",
        "Safer",
        "Rebiülevvel",
        "Rebiülahir",
        "Cemaziyelevvel",
        "Cemaziyelahir",
        "Recep",
        "Şaban",
        "Ramazan",
        "Şevval",
        "Zilkade",
        "Zilhicce",
    )

    fun formatTurkishHijri(day: Int, monthNumber: Int, year: Int): String {
        val monthName = turkishHijriMonths.getOrElse(monthNumber - 1) { "$monthNumber. Ay" }
        return "$day $monthName $year"
    }

    fun formatHijriForGregorian(date: LocalDate): Triple<Int, Int, Int> {
        val hijrah = HijrahDate.from(date)
        val hDay = hijrah.get(ChronoField.DAY_OF_MONTH)
        val hMonth = hijrah.get(ChronoField.MONTH_OF_YEAR)
        val hYear = hijrah.get(ChronoField.YEAR_OF_ERA)
        return Triple(hDay, hMonth, hYear)
    }

    fun calculateYearDtos(
        cityId: Int,
        cityName: String,
        stateName: String,
        latitude: Double,
        longitude: Double,
        year: Int,
        generatedAtUtc: String = Instant.now().toString(),
    ): CityYearTimesDto {
        val coordinates = Coordinates(latitude, longitude)
        // Turkey (Diyanet) solar depression angles: Fajr 18°, Isha 17°, standard shadow factor (Shafi)
        val params = CalculationMethod.OTHER.parameters.apply {
            fajrAngle = 18.0
            ishaAngle = 17.0
            madhab = com.batoulapps.adhan.Madhab.SHAFI
        }
        val totalDays = if (Year.isLeap(year.toLong())) 366 else 365
        val start = LocalDate.of(year, 1, 1)

        val days = (0 until totalDays).map { offset ->
            val current = start.plusDays(offset.toLong())
            val dateComponents = DateComponents(current.year, current.monthValue, current.dayOfMonth)
            val times = PrayerTimes(coordinates, dateComponents, params)
            val (hDay, hMonth, hYear) = formatHijriForGregorian(current)

            PrayerDayDto(
                date = current.toString(),
                hijriDate = formatTurkishHijri(hDay, hMonth, hYear),
                hijriDay = hDay,
                hijriMonth = hMonth,
                hijriYear = hYear,
                imsak = formatInstant(times.fajr),
                gunes = formatInstant(times.sunrise),
                ogle = formatInstant(times.dhuhr),
                ikindi = formatInstant(times.asr),
                aksam = formatInstant(times.maghrib),
                yatsi = formatInstant(times.isha),
            )
        }

        val dto = CityYearTimesDto(
            schemaVersion = 1,
            source = DataSourceType.OFFLINE_ADHAN_FALLBACK.key,
            cityId = cityId,
            cityName = cityName,
            stateName = stateName,
            year = year,
            timezone = "Europe/Istanbul",
            generatedAtUtc = generatedAtUtc,
            sha256 = "0".repeat(64),
            days = days,
        )

        val validation = PrayerTimeValidator.validateCityYear(dto)
        check(validation is ValidationResult.Valid) {
            "Çevrimdışı Adhan hesabı doğrulamadan geçemedi: ${(validation as ValidationResult.Invalid).errors.firstOrNull()}"
        }
        return dto
    }

    fun calculateYearEntities(
        cityId: Int,
        cityName: String,
        stateName: String,
        latitude: Double,
        longitude: Double,
        year: Int,
    ): List<DailyPrayerTimeEntity> {
        val nowUtc = Instant.now().toString()
        val dto = calculateYearDtos(
            cityId = cityId,
            cityName = cityName,
            stateName = stateName,
            latitude = latitude,
            longitude = longitude,
            year = year,
            generatedAtUtc = nowUtc,
        )
        return dto.days.map { day ->
            DailyPrayerTimeEntity(
                cityId = cityId,
                year = year,
                date = day.date,
                hijriDate = day.hijriDate,
                hijriDay = day.hijriDay,
                hijriMonth = day.hijriMonth,
                hijriYear = day.hijriYear,
                imsak = day.imsak,
                gunes = day.gunes,
                ogle = day.ogle,
                ikindi = day.ikindi,
                aksam = day.aksam,
                yatsi = day.yatsi,
                qiblaTime = day.qiblaTime,
                sourceKey = DataSourceType.OFFLINE_ADHAN_FALLBACK.key,
                updatedAtUtc = nowUtc,
            )
        }
    }

    private fun formatInstant(date: Date): String =
        date.toInstant().atZone(istanbulZone).toLocalTime().format(hhmmFormatter)
}
