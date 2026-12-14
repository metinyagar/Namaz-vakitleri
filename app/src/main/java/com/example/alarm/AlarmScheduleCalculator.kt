package com.example.alarm

import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.PrayerSlot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class ScheduledAlarmInstance(
    val requestCode: Int,
    val title: String,
    val subtitle: String,
    val triggerAtMillis: Long,
    val triggerDateTime: ZonedDateTime,
    val alarmType: AlarmType,
    val soundSource: AlarmSoundSource,
    val customSoundUri: String?,
    val snoozeMinutes: Int,
    val gradualVolume: Boolean,
    val vibrate: Boolean,
    val isTest: Boolean = false,
)

/**
 * Pure Kotlin deterministic alarm trigger calculator.
 * Computes exact next trigger instants from offline Room daily timetables + offset + weekday mask.
 */
object AlarmScheduleCalculator {
    const val REQUEST_CODE_BASE_PRAYER = 3100
    const val REQUEST_CODE_FRIDAY = 3200
    const val REQUEST_CODE_TEST = 3900
    const val REQUEST_CODE_SNOOZE = 3950

    fun requestCodeFor(slot: PrayerSlot): Int = REQUEST_CODE_BASE_PRAYER + slot.ordinal

    fun computeNextPrayerTrigger(
        slot: PrayerSlot,
        rule: PrayerAlarmRule,
        upcomingDays: List<DailyPrayerTimeEntity>,
        now: ZonedDateTime,
        zoneId: ZoneId = now.zone,
    ): ScheduledAlarmInstance? {
        if (!rule.enabled) return null

        val sortedDays = upcomingDays.sortedBy { it.date }
        for (day in sortedDays) {
            val date = runCatching { LocalDate.parse(day.date) }.getOrNull() ?: continue
            if (!rule.isDayEnabled(date.dayOfWeek)) continue

            val prayerTime = parseLocalTime(timeForSlot(day, slot)) ?: continue
            val prayerDateTime = LocalDateTime.of(date, prayerTime)
            val targetDateTime = prayerDateTime.plusMinutes(rule.offsetMinutes.toLong())
            val zonedTarget = targetDateTime.atZone(zoneId)

            // Must be strictly in the future (at least 5 seconds ahead to avoid double-firing)
            if (zonedTarget.isAfter(now.plusSeconds(5))) {
                val subtitle = when {
                    rule.offsetMinutes == 0 -> "${slot.displayNameTr} vakti girdi (${timeForSlot(day, slot)})"
                    rule.offsetMinutes < 0 -> "${slot.displayNameTr} vaktine ${-rule.offsetMinutes} dk kaldı (${timeForSlot(day, slot)})"
                    else -> "${slot.displayNameTr} vaktinden ${rule.offsetMinutes} dk sonra (${timeForSlot(day, slot)})"
                }
                return ScheduledAlarmInstance(
                    requestCode = requestCodeFor(slot),
                    title = "${slot.displayNameTr} Vakti",
                    subtitle = subtitle,
                    triggerAtMillis = zonedTarget.toInstant().toEpochMilli(),
                    triggerDateTime = zonedTarget,
                    alarmType = rule.type,
                    soundSource = rule.soundSource,
                    customSoundUri = rule.customSoundUri,
                    snoozeMinutes = rule.snoozeMinutes,
                    gradualVolume = rule.gradualVolume,
                    vibrate = rule.vibrate,
                )
            }
        }
        return null
    }

    fun computeNextFridayTrigger(
        rule: FridayReminderRule,
        upcomingDays: List<DailyPrayerTimeEntity>,
        now: ZonedDateTime,
        zoneId: ZoneId = now.zone,
    ): ScheduledAlarmInstance? {
        if (!rule.enabled) return null

        val sortedDays = upcomingDays.sortedBy { it.date }
        for (day in sortedDays) {
            val date = runCatching { LocalDate.parse(day.date) }.getOrNull() ?: continue
            if (date.dayOfWeek != DayOfWeek.FRIDAY) continue

            val ogleTime = parseLocalTime(day.ogle) ?: continue
            val targetDateTime = LocalDateTime.of(date, ogleTime)
                .minusMinutes(rule.minutesBeforeOgle.toLong().coerceAtLeast(0L))
            val zonedTarget = targetDateTime.atZone(zoneId)

            if (zonedTarget.isAfter(now.plusSeconds(5))) {
                return ScheduledAlarmInstance(
                    requestCode = REQUEST_CODE_FRIDAY,
                    title = "Cuma Namazı Hatırlatması",
                    subtitle = "Cuma (Öğle) vaktine ${rule.minutesBeforeOgle} dk kaldı (${day.ogle})",
                    triggerAtMillis = zonedTarget.toInstant().toEpochMilli(),
                    triggerDateTime = zonedTarget,
                    alarmType = rule.type,
                    soundSource = rule.soundSource,
                    customSoundUri = rule.customSoundUri,
                    snoozeMinutes = rule.snoozeMinutes,
                    gradualVolume = rule.gradualVolume,
                    vibrate = rule.vibrate,
                )
            }
        }
        return null
    }

    fun computeSnoozeTriggerMillis(now: ZonedDateTime, snoozeMinutes: Int): Long =
        now.plusMinutes(snoozeMinutes.coerceIn(1, 60).toLong()).toInstant().toEpochMilli()

    fun computeTestAlarmTriggerMillis(now: ZonedDateTime, delaySeconds: Long = 60L): Long =
        now.plusSeconds(delaySeconds.coerceAtLeast(10L)).toInstant().toEpochMilli()

    private fun timeForSlot(day: DailyPrayerTimeEntity, slot: PrayerSlot): String = when (slot) {
        PrayerSlot.IMSAK -> day.imsak
        PrayerSlot.GUNES -> day.gunes
        PrayerSlot.OGLE -> day.ogle
        PrayerSlot.IKINDI -> day.ikindi
        PrayerSlot.AKSAM -> day.aksam
        PrayerSlot.YATSI -> day.yatsi
    }

    private fun parseLocalTime(hhmm: String): LocalTime? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }
}
