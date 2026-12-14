package com.example

import com.example.data.fallback.OfflineAdhanCalculator
import com.example.data.local.GeoDistance
import com.example.data.local.TurkeyCityCatalog
import com.example.data.local.TurkishTextNormalizer
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.PrayerCountdownCalculator
import com.example.domain.PrayerSlot
import com.example.domain.validation.PrayerTimeValidator
import com.example.domain.validation.ValidationResult
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StageTwoLogicTest {

    @Test
    fun offlineAdhanTurkeyGeneratesValidFullYearForIstanbulAndAnkara() {
        val istanbul2026 = OfflineAdhanCalculator.calculateYearDtos(
            cityId = 9541,
            cityName = "İstanbul",
            stateName = "İstanbul",
            latitude = 41.0082,
            longitude = 28.9784,
            year = 2026,
        )
        assertEquals(365, istanbul2026.days.size)
        assertEquals(ValidationResult.Valid, PrayerTimeValidator.validateCityYear(istanbul2026))
        assertTrue(istanbul2026.days.first().hijriDate.isNotBlank())

        val ankaraLeap2028 = OfflineAdhanCalculator.calculateYearDtos(
            cityId = 9206,
            cityName = "Ankara",
            stateName = "Ankara",
            latitude = 39.9334,
            longitude = 32.8597,
            year = 2028,
        )
        assertEquals(366, ankaraLeap2028.days.size)
        assertEquals(ValidationResult.Valid, PrayerTimeValidator.validateCityYear(ankaraLeap2028))
    }

    @Test
    fun countdownHandlesMiddayAndPostYatsiNextDayImsak() {
        val today = DailyPrayerTimeEntity(
            cityId = 9541,
            year = 2026,
            date = "2026-12-14",
            hijriDate = "4 Recep 1448",
            hijriDay = 4,
            hijriMonth = 7,
            hijriYear = 1448,
            imsak = "06:44",
            gunes = "08:16",
            ogle = "13:04",
            ikindi = "15:24",
            aksam = "17:42",
            yatsi = "19:08",
            sourceKey = "offline_adhan_turkey",
            updatedAtUtc = "2026-12-14T00:00:00Z",
        )
        val tomorrow = today.copy(date = "2026-12-15", imsak = "06:45")

        val midday = PrayerCountdownCalculator.calculate(
            today = today,
            tomorrow = tomorrow,
            now = LocalDateTime.of(2026, 12, 14, 14, 0, 0),
        )
        assertEquals(PrayerSlot.OGLE, midday.currentSlot)
        assertEquals(PrayerSlot.IKINDI, midday.nextSlot)
        assertEquals("01:24:00", midday.countdownFormatted)

        val lateNight = PrayerCountdownCalculator.calculate(
            today = today,
            tomorrow = tomorrow,
            now = LocalDateTime.of(2026, 12, 14, 23, 55, 0),
        )
        assertEquals(PrayerSlot.YATSI, lateNight.currentSlot)
        assertEquals(PrayerSlot.IMSAK, lateNight.nextSlot)
        assertEquals("06:45", lateNight.nextTimeFormatted)
        assertEquals("06:50:00", lateNight.countdownFormatted)
    }

    @Test
    fun turkishNormalizationAndOnDeviceNearestCityMatchingWork() {
        assertEquals("sanliurfa", TurkishTextNormalizer.normalize("Şanlıurfa"))
        assertEquals("istanbul", TurkishTextNormalizer.normalize("İSTANBUL"))
        assertEquals("igdir", TurkishTextNormalizer.normalize("Iğdır"))

        val cities = TurkeyCityCatalog.seedEntities()
        assertEquals(81, cities.size)

        val nearIzmir = GeoDistance.findNearestCity(38.41, 27.13, cities)
        assertNotNull(nearIzmir)
        assertEquals("İzmir", nearIzmir!!.cityName)

        val nearAnkara = GeoDistance.findNearestCity(39.92, 32.85, cities)
        assertNotNull(nearAnkara)
        assertEquals("Ankara", nearAnkara!!.cityName)
    }
}
