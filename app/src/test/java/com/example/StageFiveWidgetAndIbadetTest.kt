package com.example

import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.model.DataSourceType
import com.example.ibadet.KazaPrayerType
import com.example.ibadet.KazaReducer
import com.example.ibadet.KazaState
import com.example.widget.WidgetSnapshotBuilder
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StageFiveWidgetAndIbadetTest {

    private fun sampleDay(date: String, sourceKey: String) = DailyPrayerTimeEntity(
        cityId = 9541,
        year = 2026,
        date = date,
        hijriDate = "10 Şaban 1447",
        imsak = "06:15",
        gunes = "07:45",
        ogle = "13:15",
        ikindi = "16:10",
        aksam = "18:35",
        yatsi = "19:55",
        sourceKey = sourceKey,
        updatedAtUtc = "2026-02-01T00:00:00Z",
    )

    @Test
    fun widgetSnapshotBuilder_marksFallbackEstimatedAndComputesCompactRemaining() {
        val today = sampleDay("2026-02-01", DataSourceType.OFFLINE_ADHAN_FALLBACK.key)
        val tomorrow = sampleDay("2026-02-02", DataSourceType.OFFLINE_ADHAN_FALLBACK.key)
        val now = LocalDateTime.of(2026, 2, 1, 11, 0, 0)

        val state = WidgetSnapshotBuilder.build("İstanbul", today, tomorrow, now)
        assertEquals("İstanbul", state.cityName)
        assertEquals("Öğle", state.nextPrayerLabel)
        assertEquals("13:15", state.nextPrayerTime)
        assertEquals("2 sa 15 dk", state.remainingShortTr)
        assertTrue(state.isEstimated)
        assertEquals(6, state.slots.size)

        val verifiedDay = sampleDay("2026-02-01", DataSourceType.DIYANET_STATIC.key)
        val verifiedState = WidgetSnapshotBuilder.build("Ankara", verifiedDay, tomorrow, now)
        assertFalse(verifiedState.isEstimated)

        assertEquals("14 dk", WidgetSnapshotBuilder.formatRemainingCompactTr("00:14:55"))
        assertEquals("< 1 dk", WidgetSnapshotBuilder.formatRemainingCompactTr("00:00:42"))
        assertEquals("3 sa", WidgetSnapshotBuilder.formatRemainingCompactTr("03:00:00"))
    }

    @Test
    fun kazaReducer_preventsNegativesAndComputesBulkDaysMonthsYearsAccurately() {
        val initial = KazaState(todayDateIso = "2026-05-02")

        // Cannot drop below 0
        val stillZero = KazaReducer.adjustSingle(initial, KazaPrayerType.SABAH, -1, "2026-05-02")
        assertEquals(0, stillZero.countOf(KazaPrayerType.SABAH))
        assertEquals(0, stillZero.completedToday)

        // Bulk add: 1 year (365) + 2 months (60) + 5 days = 430 per prayer
        val afterBulk = KazaReducer.addBulk(initial, days = 5, months = 2, years = 1, todayIso = "2026-05-02")
        KazaPrayerType.entries.forEach { slot ->
            assertEquals(430, afterBulk.countOf(slot))
        }
        assertEquals(430 * 6, afterBulk.totalRemaining)

        // Completing 1 Sabah kaza decrements Sabah to 429 and increments completedToday
        val afterOneDone = KazaReducer.adjustSingle(afterBulk, KazaPrayerType.SABAH, -1, "2026-05-02")
        assertEquals(429, afterOneDone.countOf(KazaPrayerType.SABAH))
        assertEquals(1, afterOneDone.completedToday)
        assertEquals(430 * 6 - 1, afterOneDone.totalRemaining)

        // Direct set clamps negative to 0
        val afterDirect = KazaReducer.setDirect(afterOneDone, KazaPrayerType.VITIR, -50, "2026-05-02")
        assertEquals(0, afterDirect.countOf(KazaPrayerType.VITIR))
    }

    @Test
    fun diyanetResponseMappers_parseOfficialFormatsAndRejectInvalidOrder() {
        val imsakiyemJson = """
            {
              "data": [
                {
                  "date": "2026-12-14T00:00:00.000Z",
                  "hijri_date": {
                    "day": 5,
                    "month": 7,
                    "year": 1448,
                    "full_date": "5 Recep 1448"
                  },
                  "times": {
                    "imsak": "06:42",
                    "gunes": "08:14",
                    "ogle": "13:04",
                    "ikindi": "15:25",
                    "aksam": "17:44",
                    "yatsi": "19:10"
                  }
                },
                {
                  "date": "2026-12-15T00:00:00.000Z",
                  "times": {
                    "imsak": "09:00",
                    "gunes": "08:14",
                    "ogle": "13:04",
                    "ikindi": "15:25",
                    "aksam": "17:44",
                    "yatsi": "19:10"
                  }
                }
              ]
            }
        """.trimIndent()

        val mappedImsakiyem = com.example.data.remote.ImsakiyemResponseMapper.parseAndValidate(
            cityId = 9541,
            rawJson = imsakiyemJson,
            updatedAtUtc = "2026-12-14T00:00:00Z",
        )
        assertEquals(1, mappedImsakiyem.size)
        assertEquals("2026-12-14", mappedImsakiyem.first().date)
        assertEquals("06:42", mappedImsakiyem.first().imsak)
        assertEquals("5 Recep 1448", mappedImsakiyem.first().hijriDate)
        assertEquals(DataSourceType.DIYANET_STATIC.key, mappedImsakiyem.first().sourceKey)

        val mappedEmushaf = com.example.data.remote.EzanVaktiResponseMapper.mapAndValidate(
            cityId = 9541,
            rawDays = listOf(
                com.example.data.remote.EzanVaktiDayDto(
                    miladiTarihKisa = "14.12.2026",
                    hicriTarihUzun = "5 Recep 1448",
                    imsak = "06:42",
                    gunes = "08:14",
                    ogle = "13:04",
                    ikindi = "15:25",
                    aksam = "17:44",
                    yatsi = "19:10",
                    kibleSaati = "12:15",
                ),
            ),
            updatedAtUtc = "2026-12-14T00:00:00Z",
        )
        assertEquals(1, mappedEmushaf.size)
        assertEquals("2026-12-14", mappedEmushaf.first().date)
        assertEquals(DataSourceType.DIYANET_STATIC.key, mappedEmushaf.first().sourceKey)
    }
}
