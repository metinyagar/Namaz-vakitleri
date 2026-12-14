package com.example

import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.KerahatCalculator
import com.example.domain.KerahatType
import com.example.update.AppUpdateParser
import com.example.weather.WeatherParser
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherKerahatAndUpdateTest {

    private fun sampleDay(): DailyPrayerTimeEntity = DailyPrayerTimeEntity(
        cityId = 9541,
        year = 2026,
        date = "2026-12-14",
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

    @Test
    fun kerahatCalculator_detectsActiveSunriseZenithAndSunsetWindows() {
        val day = sampleDay()

        // 08:30 -> Inside sunrise kerahat (08:15 - 09:00)
        val sunriseNow = LocalDateTime.of(2026, 12, 14, 8, 30, 0)
        val sunriseSnap = KerahatCalculator.calculate(day, sunriseNow)
        assertTrue(sunriseSnap.isCurrentlyKerahat)
        assertEquals(KerahatType.SUNRISE, sunriseSnap.activeWindow?.type)
        assertEquals("08:15", sunriseSnap.activeWindow?.startFormatted)
        assertEquals("09:00", sunriseSnap.activeWindow?.endFormatted)
        assertEquals("30:00", sunriseSnap.activeWindow?.remainingFormatted)

        // 10:00 -> Outside kerahat, next is İstiva (12:20 - 13:05)
        val safeNow = LocalDateTime.of(2026, 12, 14, 10, 0, 0)
        val safeSnap = KerahatCalculator.calculate(day, safeNow)
        assertFalse(safeSnap.isCurrentlyKerahat)
        assertNull(safeSnap.activeWindow)
        assertEquals(KerahatType.ZENITH, safeSnap.nextWindow?.type)
        assertEquals("12:20", safeSnap.nextWindow?.startFormatted)
        assertEquals("13:05", safeSnap.nextWindow?.endFormatted)

        // 12:30 -> Inside zenith kerahat (12:20 - 13:05)
        val zenithNow = LocalDateTime.of(2026, 12, 14, 12, 30, 0)
        val zenithSnap = KerahatCalculator.calculate(day, zenithNow)
        assertTrue(zenithSnap.isCurrentlyKerahat)
        assertEquals(KerahatType.ZENITH, zenithSnap.activeWindow?.type)

        // 17:10 -> Inside sunset kerahat (16:55 - 17:40)
        val sunsetNow = LocalDateTime.of(2026, 12, 14, 17, 10, 0)
        val sunsetSnap = KerahatCalculator.calculate(day, sunsetNow)
        assertTrue(sunsetSnap.isCurrentlyKerahat)
        assertEquals(KerahatType.SUNSET, sunsetSnap.activeWindow?.type)
        assertEquals("16:55", sunsetSnap.activeWindow?.startFormatted)
        assertEquals("17:40", sunsetSnap.activeWindow?.endFormatted)
    }

    @Test
    fun weatherParser_parsesOpenMeteoResponseAccurately() {
        val rawJson = """
            {
              "current": {
                "temperature_2m": 13.6,
                "relative_humidity_2m": 72,
                "apparent_temperature": 11.8,
                "weather_code": 2,
                "wind_speed_10m": 14.5,
                "is_day": 1
              },
              "daily": {
                "temperature_2m_max": [16.2],
                "temperature_2m_min": [8.4]
              }
            }
        """.trimIndent()

        val snapshot = WeatherParser.parseOpenMeteoJson(rawJson, 9541, "İstanbul")
        assertNotNull(snapshot)
        assertEquals(13.6, snapshot!!.temperatureC, 0.01)
        assertEquals(11.8, snapshot.apparentTemperatureC, 0.01)
        assertEquals(72, snapshot.humidityPercent)
        assertEquals(14.5, snapshot.windSpeedKmh, 0.01)
        assertEquals(8.4, snapshot.minTempC!!, 0.01)
        assertEquals(16.2, snapshot.maxTempC!!, 0.01)
        assertEquals("Parçalı Bulutlu", snapshot.conditionTr)
        assertTrue(snapshot.isDay)
    }

    @Test
    fun appUpdateParser_comparesVersionsAndExtractsApkAsset() {
        assertTrue(AppUpdateParser.compareVersions("v1.1", "1.0") > 0)
        assertTrue(AppUpdateParser.compareVersions("v1.2.0", "1.1") > 0)
        assertEquals(0, AppUpdateParser.compareVersions("v1.1.0", "1.1"))
        assertTrue(AppUpdateParser.compareVersions("v1.0", "1.1") < 0)

        val releaseJson = """
            {
              "tag_name": "v1.2",
              "name": "Namaz Vakti v1.2",
              "body": "Yakındaki camiler ve hava durumu eklendi.",
              "html_url": "https://github.com/metinyagar/Namaz-vakitleri/releases/tag/v1.2",
              "draft": false,
              "assets": [
                {
                  "name": "namaz-vakti-v1.2.apk",
                  "browser_download_url": "https://github.com/metinyagar/Namaz-vakitleri/releases/download/v1.2/namaz-vakti-v1.2.apk",
                  "size": 12582912
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateParser.parseReleaseJson(releaseJson)
        assertNotNull(release)
        assertEquals("v1.2", release!!.tagName)
        assertEquals("1.2", release.versionName)
        assertEquals("namaz-vakti-v1.2.apk", release.apkFileName)
        assertEquals(12582912L, release.apkSizeBytes)
        assertTrue(release.apkDownloadUrl!!.endsWith(".apk"))
    }
}
