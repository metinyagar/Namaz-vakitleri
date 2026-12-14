package com.example.data.remote

import com.example.data.fallback.OfflineAdhanCalculator
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.model.DataSourceType
import com.squareup.moshi.Moshi
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Pure JVM-safe Moshi parser & strict validator for ezanvakti.imsakiyem.com Diyanet JSON responses.
 * Supports both nested (`times.{imsak..yatsi}`, `hijri_date.{full_date, day, month, year}`)
 * and flat day object schemas, and enforces strict chronological order for every day.
 */
object ImsakiyemResponseMapper {
    private val moshi: Moshi = Moshi.Builder().build()
    private val anyAdapter = moshi.adapter(Any::class.java)
    private val dmyDotFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    @Suppress("UNCHECKED_CAST")
    fun parseAndValidate(
        cityId: Int,
        rawJson: String,
        updatedAtUtc: String,
    ): List<DailyPrayerTimeEntity> {
        val root = runCatching { anyAdapter.fromJson(rawJson) }.getOrNull() ?: return emptyList()
        val items: List<Map<String, Any?>> = when (root) {
            is Map<*, *> -> (root["data"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            is List<*> -> root.mapNotNull { it as? Map<String, Any?> }
            else -> emptyList()
        }

        val valid = mutableListOf<DailyPrayerTimeEntity>()
        val seenDates = HashSet<String>()

        for (item in items) {
            val rawDate = firstNonBlank(
                item["date"] as? String,
                item["tarih"] as? String,
                item["MiladiTarihKisa"] as? String,
            ) ?: continue

            val parsedDate = parseFlexibleDate(rawDate) ?: continue
            val isoDate = parsedDate.toString()
            if (!seenDates.add(isoDate)) continue

            val timesMap = (item["times"] as? Map<*, *>)?.entries
                ?.associate { (k, v) -> k.toString().lowercase() to v?.toString() }
                ?: item.entries.associate { (k, v) -> k.lowercase() to v?.toString() }

            val imsak = normalizeHhMm(timesMap["imsak"] ?: timesMap["fajr"]) ?: continue
            val gunes = normalizeHhMm(timesMap["gunes"] ?: timesMap["güneş"] ?: timesMap["sunrise"]) ?: continue
            val ogle = normalizeHhMm(timesMap["ogle"] ?: timesMap["öğle"] ?: timesMap["dhuhr"]) ?: continue
            val ikindi = normalizeHhMm(timesMap["ikindi"] ?: timesMap["asr"]) ?: continue
            val aksam = normalizeHhMm(timesMap["aksam"] ?: timesMap["akşam"] ?: timesMap["maghrib"]) ?: continue
            val yatsi = normalizeHhMm(timesMap["yatsi"] ?: timesMap["yatsı"] ?: timesMap["isha"]) ?: continue

            val parsedTimes = listOf(imsak, gunes, ogle, ikindi, aksam, yatsi).map { LocalTime.parse(it) }
            val strictlyOrdered = (0 until parsedTimes.lastIndex).all { idx ->
                parsedTimes[idx].isBefore(parsedTimes[idx + 1])
            }
            if (!strictlyOrdered) continue

            val hijriRaw = item["hijri_date"] ?: item["hijriDate"]
            val (hijriText, hDay, hMonth, hYear) = extractHijri(hijriRaw, parsedDate)

            valid += DailyPrayerTimeEntity(
                cityId = cityId,
                year = parsedDate.year,
                date = isoDate,
                hijriDate = hijriText,
                hijriDay = hDay,
                hijriMonth = hMonth,
                hijriYear = hYear,
                imsak = imsak,
                gunes = gunes,
                ogle = ogle,
                ikindi = ikindi,
                aksam = aksam,
                yatsi = yatsi,
                qiblaTime = normalizeHhMm(timesMap["kible"] ?: timesMap["qibla"]),
                sourceKey = DataSourceType.DIYANET_STATIC.key,
                updatedAtUtc = updatedAtUtc,
            )
        }
        return valid.sortedBy { it.date }
    }

    private data class HijriInfo(
        val fullText: String,
        val day: Int?,
        val month: Int?,
        val year: Int?,
    )

    private fun extractHijri(raw: Any?, fallbackGregorian: LocalDate): HijriInfo {
        if (raw is Map<*, *>) {
            val day = (raw["day"] as? Number)?.toInt() ?: (raw["day"] as? String)?.toIntOrNull()
            val month = (raw["month"] as? Number)?.toInt() ?: (raw["month"] as? String)?.toIntOrNull()
            val year = (raw["year"] as? Number)?.toInt() ?: (raw["year"] as? String)?.toIntOrNull()
            val fullDate = (raw["full_date"] as? String)?.trim()
                ?: (raw["fullDate"] as? String)?.trim()
            val text = when {
                !fullDate.isNullOrBlank() -> fullDate
                day != null && month != null && year != null ->
                    OfflineAdhanCalculator.formatTurkishHijri(day, month, year)
                else -> defaultHijriText(fallbackGregorian)
            }
            return HijriInfo(text, day, month, year)
        }
        if (raw is String && raw.isNotBlank()) {
            val (d, m, y) = OfflineAdhanCalculator.formatHijriForGregorian(fallbackGregorian)
            return HijriInfo(raw.trim(), d, m, y)
        }
        val (d, m, y) = OfflineAdhanCalculator.formatHijriForGregorian(fallbackGregorian)
        return HijriInfo(OfflineAdhanCalculator.formatTurkishHijri(d, m, y), d, m, y)
    }

    private fun defaultHijriText(date: LocalDate): String {
        val (d, m, y) = OfflineAdhanCalculator.formatHijriForGregorian(date)
        return OfflineAdhanCalculator.formatTurkishHijri(d, m, y)
    }

    private fun parseFlexibleDate(raw: String): LocalDate? {
        val trimmed = raw.trim()
        // ISO prefix: 2026-12-14 or 2026-12-14T00:00:00.000Z
        if (trimmed.length >= 10 && trimmed[4] == '-' && trimmed[7] == '-') {
            return runCatching { LocalDate.parse(trimmed.substring(0, 10)) }.getOrNull()
        }
        // Turkish dd.MM.yyyy
        return runCatching { LocalDate.parse(trimmed.take(10), dmyDotFormatter) }.getOrNull()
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

    private fun firstNonBlank(vararg candidates: String?): String? =
        candidates.firstOrNull { !it.isNullOrBlank() }?.trim()
}
