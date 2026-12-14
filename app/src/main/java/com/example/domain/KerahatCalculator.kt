package com.example.domain

import com.example.data.local.entity.DailyPrayerTimeEntity
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class KerahatType(
    val titleTr: String,
    val shortTitleTr: String,
    val noteTr: String,
) {
    SUNRISE(
        titleTr = "Güneş Doğuşu (İşrak)",
        shortTitleTr = "Güneş Doğuşu",
        noteTr = "Güneşin doğmasından itibaren yaklaşık 45 dakika sürer. Bu sürede nafile ve kaza namazı kılınmaz.",
    ),
    ZENITH(
        titleTr = "İstiva (Zeval) Vakti",
        shortTitleTr = "Öğle Öncesi",
        noteTr = "Güneş tepe noktasındayken öğle vaktine kadar olan yaklaşık 45 dakikadır. Bu vakitte namaz kılınmaz.",
    ),
    SUNSET(
        titleTr = "Akşam Öncesi (İsfirar)",
        shortTitleTr = "Akşam Öncesi",
        noteTr = "Akşam vaktinden önceki yaklaşık 45 dakikadır. Yalnızca o günün ikindi namazının farzı kılınabilir.",
    ),
}

data class KerahatWindow(
    val type: KerahatType,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val startFormatted: String,
    val endFormatted: String,
    val isActive: Boolean,
    val isPassed: Boolean,
    val progressFraction: Float,
    val remainingFormatted: String?,
)

data class KerahatSnapshot(
    val isCurrentlyKerahat: Boolean,
    val activeWindow: KerahatWindow?,
    val nextWindow: KerahatWindow?,
    val windows: List<KerahatWindow>,
    val statusTitleTr: String,
    val statusSubtitleTr: String,
)

/**
 * Computes the 3 daily Hanafi/Diyanet kerahat (makruh prayer) windows from daily prayer times:
 * 1. Sunrise (İşrak): Güneş .. Güneş + 45 dk
 * 2. Zenith (İstiva): Öğle - 45 dk .. Öğle
 * 3. Sunset (İsfirar): Akşam - 45 dk .. Akşam
 */
object KerahatCalculator {
    const val KERAHAT_WINDOW_MINUTES = 45L
    private val hmFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun calculate(
        today: DailyPrayerTimeEntity,
        now: LocalDateTime,
    ): KerahatSnapshot {
        val date = runCatching { LocalDate.parse(today.date) }.getOrElse { now.toLocalDate() }
        val gunesTime = parseLocalTime(today.gunes)
        val ogleTime = parseLocalTime(today.ogle)
        val aksamTime = parseLocalTime(today.aksam)

        val sunriseStart = LocalDateTime.of(date, gunesTime)
        val sunriseEnd = sunriseStart.plusMinutes(KERAHAT_WINDOW_MINUTES)

        val zenithEnd = LocalDateTime.of(date, ogleTime)
        val zenithStart = zenithEnd.minusMinutes(KERAHAT_WINDOW_MINUTES)

        val sunsetEnd = LocalDateTime.of(date, aksamTime)
        val sunsetStart = sunsetEnd.minusMinutes(KERAHAT_WINDOW_MINUTES)

        val specs = listOf(
            Triple(KerahatType.SUNRISE, sunriseStart, sunriseEnd),
            Triple(KerahatType.ZENITH, zenithStart, zenithEnd),
            Triple(KerahatType.SUNSET, sunsetStart, sunsetEnd),
        )

        val windows = specs.map { (type, start, end) ->
            val active = !now.isBefore(start) && now.isBefore(end)
            val passed = !now.isBefore(end)
            val totalSeconds = Duration.between(start, end).seconds.coerceAtLeast(1L)
            val remainingSeconds = if (active) {
                Duration.between(now, end).seconds.coerceAtLeast(0L)
            } else {
                0L
            }
            val elapsedSeconds = when {
                passed -> totalSeconds
                active -> (totalSeconds - remainingSeconds).coerceIn(0L, totalSeconds)
                else -> 0L
            }
            val progress = (elapsedSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

            KerahatWindow(
                type = type,
                start = start,
                end = end,
                startFormatted = start.format(hmFormatter),
                endFormatted = end.format(hmFormatter),
                isActive = active,
                isPassed = passed,
                progressFraction = progress,
                remainingFormatted = if (active) formatRemaining(remainingSeconds) else null,
            )
        }

        val activeWindow = windows.firstOrNull { it.isActive }
        val nextWindow = windows.firstOrNull { !it.isActive && !it.isPassed }

        val statusTitle: String
        val statusSubtitle: String
        when {
            activeWindow != null -> {
                statusTitle = "Kerahet Vakti: ${activeWindow.type.titleTr}"
                statusSubtitle = "Bitimine ${activeWindow.remainingFormatted} · ${activeWindow.type.noteTr}"
            }
            nextWindow != null -> {
                val minsUntil = Duration.between(now, nextWindow.start).toMinutes().coerceAtLeast(0L)
                val countdownHint = formatUntilHint(minsUntil)
                statusTitle = "Kerahet Vakti Dışında"
                statusSubtitle = "Sıradaki: ${nextWindow.type.shortTitleTr} (${nextWindow.startFormatted}–${nextWindow.endFormatted}, $countdownHint)"
            }
            else -> {
                statusTitle = "Kerahet Vakti Dışında"
                statusSubtitle = "Bugünkü kerahet vakitleri tamamlandı; namaz kılmaya uygun vakit."
            }
        }

        return KerahatSnapshot(
            isCurrentlyKerahat = activeWindow != null,
            activeWindow = activeWindow,
            nextWindow = nextWindow,
            windows = windows,
            statusTitleTr = statusTitle,
            statusSubtitleTr = statusSubtitle,
        )
    }

    private fun formatRemaining(totalSeconds: Long): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return "%02d:%02d".format(mins, secs)
    }

    private fun formatUntilHint(minutes: Long): String = when {
        minutes < 60 -> "$minutes dk sonra"
        else -> {
            val h = minutes / 60
            val m = minutes % 60
            if (m == 0L) "$h sa sonra" else "$h sa $m dk sonra"
        }
    }

    private fun parseLocalTime(hhmm: String): LocalTime {
        val parts = hhmm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return LocalTime.of(h, m)
    }
}
