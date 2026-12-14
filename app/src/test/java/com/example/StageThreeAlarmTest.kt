package com.example

import com.example.alarm.AlarmHealthChecker
import com.example.alarm.AlarmScheduleCalculator
import com.example.alarm.AlarmType
import com.example.alarm.FridayReminderRule
import com.example.alarm.OemFamily
import com.example.alarm.PrayerAlarmRule
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.PrayerSlot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class StageThreeAlarmTest {
    private val zone = ZoneId.of("Europe/Istanbul")

    private fun buildWeekStarting(start: LocalDate): List<DailyPrayerTimeEntity> =
        (0L..7L).map { offset ->
            val d = start.plusDays(offset)
            DailyPrayerTimeEntity(
                cityId = 9541,
                year = d.year,
                date = d.toString(),
                hijriDate = "4 Recep 1448",
                hijriDay = 4,
                hijriMonth = 7,
                hijriYear = 1448,
                imsak = "06:45",
                gunes = "08:15",
                ogle = "13:05",
                ikindi = "15:25",
                aksam = "17:40",
                yatsi = "19:05",
                sourceKey = "diyanet_awqat_salah",
                updatedAtUtc = "2026-12-14T00:00:00Z",
            )
        }

    @Test
    fun sahurNegativeOffsetComputes45MinutesBeforeImsak() {
        val monday = LocalDate.of(2026, 12, 14) // Monday
        val days = buildWeekStarting(monday)
        val rule = PrayerAlarmRule(
            slotName = PrayerSlot.IMSAK.name,
            enabled = true,
            offsetMinutes = -45,
            type = AlarmType.FULL_SCREEN_ALARM,
        )
        val now = ZonedDateTime.of(2026, 12, 14, 5, 30, 0, 0, zone)

        val scheduled = AlarmScheduleCalculator.computeNextPrayerTrigger(
            slot = PrayerSlot.IMSAK,
            rule = rule,
            upcomingDays = days,
            now = now,
        )
        assertNotNull(scheduled)
        assertEquals(6, scheduled!!.triggerDateTime.hour)
        assertEquals(0, scheduled.triggerDateTime.minute)
        assertEquals(monday, scheduled.triggerDateTime.toLocalDate())
    }

    @Test
    fun weekdayMaskSkipsDisabledDaysAndPicksNextEnabledDay() {
        val monday = LocalDate.of(2026, 12, 14)
        val days = buildWeekStarting(monday)
        // Enable ONLY Wednesday (bit 2 -> 1 shl 2 = 4)
        val wednesdayOnlyMask = 1 shl (DayOfWeek.WEDNESDAY.value - 1)
        val rule = PrayerAlarmRule(
            slotName = PrayerSlot.GUNES.name,
            enabled = true,
            offsetMinutes = -30, // 07:45
            type = AlarmType.FULL_SCREEN_ALARM,
            daysMask = wednesdayOnlyMask,
        )
        val now = ZonedDateTime.of(2026, 12, 14, 6, 0, 0, 0, zone)

        val scheduled = AlarmScheduleCalculator.computeNextPrayerTrigger(
            slot = PrayerSlot.GUNES,
            rule = rule,
            upcomingDays = days,
            now = now,
        )
        assertNotNull(scheduled)
        assertEquals(DayOfWeek.WEDNESDAY, scheduled!!.triggerDateTime.dayOfWeek)
        assertEquals(7, scheduled.triggerDateTime.hour)
        assertEquals(45, scheduled.triggerDateTime.minute)
    }

    @Test
    fun fridayReminderTargetsOnlyFridayBeforeOgle() {
        val monday = LocalDate.of(2026, 12, 14)
        val days = buildWeekStarting(monday)
        val rule = FridayReminderRule(enabled = true, minutesBeforeOgle = 45)
        val now = ZonedDateTime.of(2026, 12, 14, 10, 0, 0, 0, zone)

        val scheduled = AlarmScheduleCalculator.computeNextFridayTrigger(
            rule = rule,
            upcomingDays = days,
            now = now,
        )
        assertNotNull(scheduled)
        assertEquals(DayOfWeek.FRIDAY, scheduled!!.triggerDateTime.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 18), scheduled.triggerDateTime.toLocalDate())
        assertEquals(12, scheduled.triggerDateTime.hour)
        assertEquals(20, scheduled.triggerDateTime.minute)
    }

    @Test
    fun oemManufacturerDetectionMapsXiaomiSamsungHuaweiAndGeneric() {
        assertEquals(OemFamily.XIAOMI, AlarmHealthChecker.detectOemGuide("Xiaomi"))
        assertEquals(OemFamily.XIAOMI, AlarmHealthChecker.detectOemGuide("POCO"))
        assertEquals(OemFamily.SAMSUNG, AlarmHealthChecker.detectOemGuide("samsung"))
        assertEquals(OemFamily.HUAWEI, AlarmHealthChecker.detectOemGuide("HUAWEI"))
        assertEquals(OemFamily.HUAWEI, AlarmHealthChecker.detectOemGuide("HONOR"))
        assertEquals(OemFamily.GENERIC, AlarmHealthChecker.detectOemGuide("Google"))
    }
}
