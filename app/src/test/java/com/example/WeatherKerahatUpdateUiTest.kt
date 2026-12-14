package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.domain.KerahatCalculator
import com.example.domain.PrayerCountdownCalculator
import com.example.ui.AppUpdateUiState
import com.example.ui.MainUiState
import com.example.ui.WeatherUiState
import com.example.ui.screens.CitiesAndSettingsScreen
import com.example.ui.screens.TodayPrayerScreen
import com.example.ui.theme.NamazVaktiTheme
import com.example.update.AppReleaseInfo
import com.example.weather.CityWeatherSnapshot
import java.time.LocalDateTime
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherKerahatUpdateUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todayPrayerScreen_displaysWeatherCardAndActiveKerahatIndicator() {
        val day = DailyPrayerTimeEntity(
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
        val now = LocalDateTime.of(2026, 12, 14, 12, 30, 0)
        val countdown = PrayerCountdownCalculator.calculate(day, null, now)
        val kerahat = KerahatCalculator.calculate(day, now)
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
        val weather = CityWeatherSnapshot(
            cityId = 9541,
            cityName = "İstanbul",
            temperatureC = 14.0,
            apparentTemperatureC = 12.0,
            minTempC = 8.0,
            maxTempC = 16.0,
            humidityPercent = 68,
            windSpeedKmh = 12.0,
            weatherCode = 2,
            isDay = true,
            conditionTr = "Parçalı Bulutlu",
            fetchedAtEpochMs = 0L,
        )

        val state = MainUiState(
            isLoading = false,
            selectedCity = istanbul,
            savedCities = listOf(istanbul),
            todayEntity = day,
            countdown = countdown,
            kerahat = kerahat,
            weatherState = WeatherUiState.Success(weather),
        )

        // TodayPrayerScreen uses infiniteRepeatable animations; drive the clock manually.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            NamazVaktiTheme {
                TodayPrayerScreen(
                    uiState = state,
                    onSelectCity = {},
                    onOpenCitiesTab = {},
                    onRefresh = {},
                    onThemeModeChanged = {},
                    onThemePaletteChanged = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(200)

        composeRule.onNodeWithTag("weather_summary_card").assertIsDisplayed()
        composeRule.onNodeWithText("14°C").assertIsDisplayed()
        composeRule.onNodeWithTag("today_prayer_list").performScrollToKey("kerahat_indicator")
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("kerahat_indicator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("kerahat_active_progress").assertIsDisplayed()
    }

    @Test
    fun citiesScreen_showsUpdateAvailableAndDownloadButton() {
        var downloadTriggered = false
        val release = AppReleaseInfo(
            tagName = "v9.9",
            versionName = "9.9",
            title = "Namaz Vakti v9.9",
            releaseNotes = "Yeni özellikler",
            htmlUrl = "https://github.com/metinyagar/Namaz-vakitleri/releases/tag/v9.9",
            apkDownloadUrl = "https://example.com/app.apk",
            apkFileName = "app.apk",
            apkSizeBytes = 10_485_760L,
        )

        val state = MainUiState(
            isLoading = false,
            appUpdateState = AppUpdateUiState.UpdateAvailable(release),
        )

        composeRule.setContent {
            NamazVaktiTheme {
                CitiesAndSettingsScreen(
                    uiState = state,
                    onSearchQueryChanged = {},
                    onSelectCity = {},
                    onRemoveSavedCity = {},
                    onLocationResolved = { _, _ -> },
                    onLocationError = {},
                    onSyncNow = {},
                    onToggleAlAdhanConsent = {},
                    onThemeModeChanged = {},
                    onThemePaletteChanged = {},
                    onLargeFontToggled = {},
                    onDownloadUpdate = { _, _ -> downloadTriggered = true },
                )
            }
        }

        composeRule.onNodeWithTag("app_update_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_install_update_button").performScrollTo().performClick()
        assertTrue(downloadTriggered)
    }
}
