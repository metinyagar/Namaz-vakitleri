package com.example.domain

import com.example.data.local.entity.DailyPrayerTimeEntity
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class PrayerSlot(val displayNameTr: String) {
    IMSAK("İmsak"),
    GUNES("Güneş"),
    OGLE("Öğle"),
    IKINDI("İkindi"),
    AKSAM("Akşam"),
    YATSI("Yatsı"),
}

data class PrayerRowItem(
    val slot: PrayerSlot,
    val time: String,
    val isCurrent: Boolean,
    val isNext: Boolean,
    val isPassed: Boolean,
)

data class PrayerCountdownSnapshot(
    val currentSlot: PrayerSlot,
    val nextSlot: PrayerSlot,
    val nextTimeFormatted: String,
    val countdownFormatted: String,
    val progressFraction: Float,
    val rows: List<PrayerRowItem>,
    val gregorianDateTr: String,
    val hijriDateTr: String,
)

object PrayerCountdownCalculator {
    private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")
    private val gregorianFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", turkishLocale)
    private val monthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", turkishLocale)

    fun formatGregorianTr(date: LocalDate): String =
        date.format(gregorianFormatter).replaceFirstChar { it.titlecase(turkishLocale) }

    fun formatMonthYearTr(yearMonth: YearMonth): String =
        yearMonth.atDay(1).format(monthYearFormatter).replaceFirstChar { it.titlecase(turkishLocale) }

    fun calculate(
        today: DailyPrayerTimeEntity,
        tomorrow: DailyPrayerTimeEntity?,
        now: LocalDateTime,
    ): PrayerCountdownSnapshot {
        val todayDate = LocalDate.parse(today.date)
        val todayPairs = listOf(
            PrayerSlot.IMSAK to parseLocalTime(today.imsak),
            PrayerSlot.GUNES to parseLocalTime(today.gunes),
            PrayerSlot.OGLE to parseLocalTime(today.ogle),
            PrayerSlot.IKINDI to parseLocalTime(today.ikindi),
            PrayerSlot.AKSAM to parseLocalTime(today.aksam),
            PrayerSlot.YATSI to parseLocalTime(today.yatsi),
        )
        val todayDateTimes = todayPairs.map { (slot, time) -> slot to LocalDateTime.of(todayDate, time) }

        // Find first prayer time strictly after `now`
        val nextIdx = todayDateTimes.indexOfFirst { (_, dt) -> dt.isAfter(now) }

        val currentSlot: PrayerSlot
        val nextSlot: PrayerSlot
        val windowStart: LocalDateTime
        val windowEnd: LocalDateTime

        when {
            nextIdx == 0 -> {
                // Before today's İmsak -> currently in Yatsı window from yesterday
                currentSlot = PrayerSlot.YATSI
                nextSlot = PrayerSlot.IMSAK
                windowEnd = todayDateTimes[0].second
                windowStart = LocalDateTime.of(todayDate.minusDays(1), todayPairs.last().second)
            }
            nextIdx in 1..todayDateTimes.lastIndex -> {
                currentSlot = todayDateTimes[nextIdx - 1].first
                nextSlot = todayDateTimes[nextIdx].first
                windowStart = todayDateTimes[nextIdx - 1].second
                windowEnd = todayDateTimes[nextIdx].second
            }
            else -> {
                // After today's Yatsı -> count down to tomorrow's İmsak
                currentSlot = PrayerSlot.YATSI
                nextSlot = PrayerSlot.IMSAK
                windowStart = todayDateTimes.last().second
                val tomorrowImsak = tomorrow?.let { parseLocalTime(it.imsak) } ?: todayPairs.first().second
                windowEnd = LocalDateTime.of(todayDate.plusDays(1), tomorrowImsak)
            }
        }

        val remainingSeconds = Duration.between(now, windowEnd).seconds.coerceAtLeast(0L)
        val totalWindowSeconds = Duration.between(windowStart, windowEnd).seconds.coerceAtLeast(1L)
        val elapsedSeconds = (totalWindowSeconds - remainingSeconds).coerceIn(0L, totalWindowSeconds)
        val progress = (elapsedSeconds.toFloat() / totalWindowSeconds.toFloat()).coerceIn(0f, 1f)

        val rows = todayPairs.mapIndexed { idx, (slot, _) ->
            val rawTime = when (slot) {
                PrayerSlot.IMSAK -> today.imsak
                PrayerSlot.GUNES -> today.gunes
                PrayerSlot.OGLE -> today.ogle
                PrayerSlot.IKINDI -> today.ikindi
                PrayerSlot.AKSAM -> today.aksam
                PrayerSlot.YATSI -> today.yatsi
            }
            val isPassed = nextIdx == -1 || idx < nextIdx
            PrayerRowItem(
                slot = slot,
                time = rawTime,
                isCurrent = slot == currentSlot && (nextIdx != 0 || slot == PrayerSlot.YATSI),
                isNext = slot == nextSlot && (nextIdx != -1 || slot == PrayerSlot.IMSAK),
                isPassed = isPassed && slot != currentSlot,
            )
        }

        return PrayerCountdownSnapshot(
            currentSlot = currentSlot,
            nextSlot = nextSlot,
            nextTimeFormatted = "%02d:%02d".format(windowEnd.hour, windowEnd.minute),
            countdownFormatted = formatDurationHms(remainingSeconds),
            progressFraction = progress,
            rows = rows,
            gregorianDateTr = formatGregorianTr(todayDate),
            hijriDateTr = today.hijriDate,
        )
    }

    private fun parseLocalTime(hhmm: String): LocalTime {
        val parts = hhmm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return LocalTime.of(h, m)
    }

    private fun formatDurationHms(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d:%02d".format(hours, minutes, seconds)
    }
}
