package com.example

import com.example.alarm.ActiveAlarmPlayback
import com.example.alarm.AlarmRuntimeState
import com.example.alarm.AlarmSoundSource
import com.example.alarm.PendingTestAlarm
import com.example.mosques.NearbyMosqueParser
import com.example.mosques.compassDirectionTr
import com.example.mosques.formatDistanceTr
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyMosquesAndAlarmStateTest {

    @After
    fun tearDown() {
        AlarmRuntimeState.onPlaybackStopped()
        AlarmRuntimeState.onTestAlarmCleared()
    }

    @Test
    fun alarmRuntimeState_clearsPendingTestWhenTestAlarmStartsPlaying() {
        AlarmRuntimeState.onTestAlarmScheduled(
            PendingTestAlarm(
                triggerAtMillis = System.currentTimeMillis() + 60_000L,
                formattedTime = "14:30:00",
                exactPermitted = true,
            ),
        )
        assertNotNull(AlarmRuntimeState.pendingTestAlarm.value)

        AlarmRuntimeState.onPlaybackStarted(
            ActiveAlarmPlayback(
                title = "Test Alarmı",
                subtitle = "1 dakikalık test",
                snoozeMinutes = 5,
                soundSource = AlarmSoundSource.SYSTEM_ALARM,
                customSoundUri = null,
                gradualVolume = true,
                vibrate = true,
                isTest = true,
            ),
        )

        assertNull(AlarmRuntimeState.pendingTestAlarm.value)
        assertNotNull(AlarmRuntimeState.activePlayback.value)

        AlarmRuntimeState.onPlaybackStopped()
        assertNull(AlarmRuntimeState.activePlayback.value)
    }

    @Test
    fun buildOverpassQuery_usesDotDecimalsEvenUnderTurkishLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val query = NearbyMosqueParser.buildOverpassQuery(41.0082, 28.9784, 2000)
            assertTrue(query.contains("around:2000,41.008200,28.978400"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun parseOverpassJson_parsesDeduplicatesAndSortsByDistance() {
        val rawJson = """
            {
              "elements": [
                {
                  "type": "way",
                  "id": 200,
                  "center": { "lat": 41.0151, "lon": 28.9795 },
                  "tags": {
                    "amenity": "place_of_worship",
                    "religion": "muslim",
                    "name": "Yeni Cami",
                    "addr:district": "Fatih"
                  }
                },
                {
                  "type": "node",
                  "id": 100,
                  "lat": 41.0054,
                  "lon": 28.9768,
                  "tags": {
                    "amenity": "place_of_worship",
                    "religion": "muslim",
                    "name:tr": "Sultanahmet Camii",
                    "addr:street": "At Meydanı Cd",
                    "addr:neighbourhood": "Sultanahmet"
                  }
                },
                {
                  "type": "way",
                  "id": 101,
                  "center": { "lat": 41.00545, "lon": 28.97685 },
                  "tags": {
                    "building": "mosque"
                  }
                }
              ]
            }
        """.trimIndent()

        // Origin right next to Sultanahmet (41.0050, 28.9765)
        val mosques = NearbyMosqueParser.parseOverpassJson(rawJson, 41.0050, 28.9765)
        assertEquals(2, mosques.size)
        assertEquals("Sultanahmet Camii", mosques[0].name)
        assertEquals("At Meydanı Cd, Sultanahmet", mosques[0].address)
        assertEquals("Yeni Cami", mosques[1].name)
        assertTrue(mosques[0].distanceMeters < mosques[1].distanceMeters)
    }

    @Test
    fun distanceAndCompassHelpers_formatTurkishLabelsCorrectly() {
        assertEquals("240 m", formatDistanceTr(240.2))
        val km = formatDistanceTr(1450.0)
        assertTrue(km == "1,5 km" || km == "1,4 km" || km.startsWith("1,"))
        assertEquals("K", compassDirectionTr(0.0))
        assertEquals("KD", compassDirectionTr(45.0))
        assertEquals("D", compassDirectionTr(90.0))
        assertEquals("G", compassDirectionTr(180.0))
        assertEquals("KB", compassDirectionTr(315.0))
    }
}
