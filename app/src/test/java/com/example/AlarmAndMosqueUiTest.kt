package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.ActiveAlarmPlayback
import com.example.alarm.AlarmRuntimeState
import com.example.alarm.AlarmSoundSource
import com.example.alarm.PendingTestAlarm
import com.example.alarm.PrayerAlarmScheduler
import com.example.data.local.NamazVaktiDatabase
import com.example.data.local.entity.CityEntity
import com.example.mosques.NearbyMosque
import com.example.ui.AlarmUiState
import com.example.ui.AlarmViewModel
import com.example.ui.NearbyMosquesState
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.NearbyMosquesView
import com.example.ui.theme.NamazVaktiTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AlarmAndMosqueUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        AlarmRuntimeState.onPlaybackStopped()
        AlarmRuntimeState.onTestAlarmCleared()
    }

    @Test
    fun alarmsScreen_showsCancelButtonWhenTestPending_andStopButtonWhenRinging() {
        var cancelledCount = 0
        var dismissedCount = 0
        var snoozedCount = 0

        val pendingState = AlarmUiState(
            pendingTestAlarm = PendingTestAlarm(
                triggerAtMillis = System.currentTimeMillis() + 55_000L,
                formattedTime = "14:25:00",
                exactPermitted = true,
            ),
        )
        val ringingState = AlarmUiState(
            activeAlarm = ActiveAlarmPlayback(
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

        var currentState by mutableStateOf(pendingState)

        composeRule.setContent {
            NamazVaktiTheme {
                AlarmsScreen(
                    uiState = currentState,
                    onTogglePrayer = { _, _ -> },
                    onSavePrayerRule = {},
                    onUpdateFridayReminder = {},
                    onTestAlarmOneMinute = {},
                    onCancelTestAlarm = { cancelledCount++ },
                    onDismissActiveAlarm = { dismissedCount++ },
                    onSnoozeActiveAlarm = { snoozedCount++ },
                    onOpenAlarmHealth = {},
                )
            }
        }

        composeRule.onNodeWithTag("cancel_test_alarm_button").assertIsDisplayed().performClick()
        assertEquals(1, cancelledCount)

        composeRule.runOnIdle {
            currentState = ringingState
        }

        composeRule.onNodeWithTag("test_alarm_stop_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("test_alarm_snooze_button").assertIsDisplayed().performClick()
        assertEquals(1, dismissedCount)
        assertEquals(1, snoozedCount)
    }

    @Test
    fun alarmViewModel_scheduleAndCancelTestAlarm_updatesRuntimeState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NamazVaktiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val app = context as NamazVaktiApplication
        val vm = AlarmViewModel(
            appContext = context,
            alarmPreferences = app.alarmPreferencesRepository,
            scheduler = PrayerAlarmScheduler(
                context = context,
                database = db,
                alarmPreferences = app.alarmPreferencesRepository,
            ),
        )

        vm.onScheduleOneMinuteTestAlarm()
        assertNotNull(AlarmRuntimeState.pendingTestAlarm.value)

        vm.onCancelTestAlarm()
        assertNull(AlarmRuntimeState.pendingTestAlarm.value)
        db.close()
    }

    @Test
    fun nearbyMosquesView_displaysResultsAndHandlesRadiusAndRetry() {
        var selectedRadius = 2000
        var citySearchCalled = false
        var retryCalled = false
        val istanbul = CityEntity(
            cityId = 9541,
            stateId = 34,
            stateName = "İstanbul",
            cityName = "İstanbul",
            normalizedName = "istanbul",
            latitude = 41.0082,
            longitude = 28.9784,
            isSelected = true,
        )

        val successState = NearbyMosquesState.Success(
            mosques = listOf(
                NearbyMosque(
                    id = "node_1",
                    name = "Ayasofya-i Kebir Cami-i Şerifi",
                    address = "Sultanahmet, Fatih",
                    latitude = 41.0086,
                    longitude = 28.9802,
                    distanceMeters = 180.0,
                    bearingDegrees = 42.0,
                ),
            ),
            originLat = 41.0082,
            originLon = 28.9784,
            sourceLabel = "İstanbul merkezi",
        )

        var currentMosqueState by mutableStateOf<NearbyMosquesState>(successState)

        composeRule.setContent {
            NamazVaktiTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NearbyMosquesView(
                        state = currentMosqueState,
                        radiusMeters = 2000,
                        selectedCity = istanbul,
                        onSelectRadius = { selectedRadius = it },
                        onSearchByCoordinates = { _, _, _ -> },
                        onSearchInSelectedCity = { citySearchCalled = true },
                        onRetryLastSearch = { retryCalled = true },
                        onLocationMessage = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Ayasofya-i Kebir Cami-i Şerifi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mosque_directions_node_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mosque_radius_5000").performScrollTo().performClick()
        composeRule.onNodeWithTag("find_mosques_city_button").performScrollTo().performClick()

        assertEquals(5000, selectedRadius)
        assertTrue(citySearchCalled)

        composeRule.runOnIdle {
            currentMosqueState = NearbyMosquesState.Error("Bağlantı hatası")
        }

        composeRule.onNodeWithTag("mosques_retry_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(retryCalled)
    }
}
