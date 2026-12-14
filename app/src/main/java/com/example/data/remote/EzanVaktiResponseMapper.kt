package com.example.data.remote

import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.model.DataSourceType
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Pure parser and strict validator for EzanVaktiApi (ezanvakti.emushaf.net) Diyanet responses.
 * Rejects any day that fails ISO date parsing, HH:mm parsing, or strict chronological ordering
 * (imsak < gunes < ogle < ikindi < aksam < yatsi).
 */
object EzanVaktiResponseMapper {
    private val dmyDotFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun mapAndValidate(
        cityId: Int,
        rawDays: List<EzanVaktiDayDto>,
        updatedAtUtc: String,
    ): List<DailyPrayerTimeEntity> {
        val valid = mutableListOf<DailyPrayerTimeEntity>()
        val seenDates = HashSet<String>()

        for (dto in rawDays) {
            val rawDate = dto.miladiTarihKisa?.trim().orEmpty()
            val parsedDate = runCatching { LocalDate.parse(rawDate, dmyDotFormatter) }.getOrNull()
                ?: continue
            val isoDate = parsedDate.toString()
            if (!seenDates.add(isoDate)) continue

            val imsak = normalizeHhMm(dto.imsak) ?: continue
            val gunes = normalizeHhMm(dto.gunes) ?: continue
            val ogle = normalizeHhMm(dto.ogle) ?: continue
            val ikindi = normalizeHhMm(dto.ikindi) ?: continue
            val aksam = normalizeHhMm(dto.aksam) ?: continue
            val yatsi = normalizeHhMm(dto.yatsi) ?: continue

            val times = listOf(imsak, gunes, ogle, ikindi, aksam, yatsi).map { LocalTime.parse(it) }
            val strictlyOrdered = (0 until times.lastIndex).all { idx -> times[idx].isBefore(times[idx + 1]) }
            if (!strictlyOrdered) continue

            val hijriText = dto.hicriTarihUzun?.trim().takeIf { !it.isNullOrBlank() }
                ?: dto.hicriTarihKisa?.trim().orEmpty()

            valid += DailyPrayerTimeEntity(
                cityId = cityId,
                year = parsedDate.year,
                date = isoDate,
                hijriDate = hijriText,
                imsak = imsak,
                gunes = gunes,
                ogle = ogle,
                ikindi = ikindi,
                aksam = aksam,
                yatsi = yatsi,
                qiblaTime = normalizeHhMm(dto.kibleSaati),
                sourceKey = DataSourceType.DIYANET_STATIC.key,
                updatedAtUtc = updatedAtUtc,
            )
        }
        return valid.sortedBy { it.date }
    }

    private fun normalizeHhMm(raw: String?): String? {
        val cleaned = raw?.trim()?.substringBefore(" ") ?: return null
        val parts = cleaned.split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return "%02d:%02d".format(h, m)
    }
}
