package com.example.widget

import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.PrayerCountdownCalculator
import com.example.domain.PrayerSlot
import com.example.domain.model.DataSourceType
import java.time.LocalDateTime

data class WidgetSlotItem(
    val labelShort: String,
    val time: String,
    val isNext: Boolean,
    val isCurrent: Boolean,
)

data class WidgetPrayerState(
    val cityName: String,
    val nextPrayerLabel: String,
    val nextPrayerTime: String,
    val remainingShortTr: String,
    val isEstimated: Boolean,
    val hijriDate: String,
    val slots: List<WidgetSlotItem>,
)

object WidgetSnapshotBuilder {

    fun build(
        cityName: String,
        today: DailyPrayerTimeEntity,
        tomorrow: DailyPrayerTimeEntity?,
        now: LocalDateTime = LocalDateTime.now(),
    ): WidgetPrayerState {
        val snapshot = PrayerCountdownCalculator.calculate(
            today = today,
            tomorrow = tomorrow,
            now = now,
        )
        val remainingShort = formatRemainingCompactTr(snapshot.countdownFormatted)
        val isEstimated = DataSourceType.fromKey(today.sourceKey).isEstimatedFallback

        val compactSlots = snapshot.rows.map { row ->
            WidgetSlotItem(
                labelShort = shortSlotLabel(row.slot),
                time = row.time,
                isNext = row.isNext,
                isCurrent = row.isCurrent,
            )
        }

        return WidgetPrayerState(
            cityName = cityName,
            nextPrayerLabel = snapshot.nextSlot.displayNameTr,
            nextPrayerTime = snapshot.nextTimeFormatted,
            remainingShortTr = remainingShort,
            isEstimated = isEstimated,
            hijriDate = snapshot.hijriDateTr,
            slots = compactSlots,
        )
    }

    /**
     * Converts HH:mm:ss countdown into a crisp Turkish home-screen label (e.g. "2 sa 15 dk", "14 dk", "< 1 dk").
     */
    fun formatRemainingCompactTr(hms: String): String {
        val parts = hms.split(":")
        val hours = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val minutes = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return when {
            hours > 0 && minutes > 0 -> "$hours sa $minutes dk"
            hours > 0 -> "$hours sa"
            minutes > 0 -> "$minutes dk"
            else -> "< 1 dk"
        }
    }

    private fun shortSlotLabel(slot: PrayerSlot): String = when (slot) {
        PrayerSlot.IMSAK -> "İms"
        PrayerSlot.GUNES -> "Gün"
        PrayerSlot.OGLE -> "Öğl"
        PrayerSlot.IKINDI -> "İkn"
        PrayerSlot.AKSAM -> "Akş"
        PrayerSlot.YATSI -> "Yat"
    }
}
