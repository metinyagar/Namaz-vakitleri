package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePalette
import com.example.data.local.TurkishTextNormalizer
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.data.local.entity.EidTimeEntity
import com.example.data.local.entity.ReligiousDayEntity
import com.example.data.repository.PrayerTimesRepository
import com.example.data.repository.SyncOutcome
import com.example.domain.PrayerCountdownCalculator
import com.example.domain.PrayerCountdownSnapshot
import com.example.domain.model.DataSourceType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MainUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val selectedCity: CityEntity? = null,
    val savedCities: List<CityEntity> = emptyList(),
    val filteredCities: List<CityEntity> = emptyList(),
    val citySearchQuery: String = "",
    val todayEntity: DailyPrayerTimeEntity? = null,
    val countdown: PrayerCountdownSnapshot? = null,
    val dataSourceType: DataSourceType = DataSourceType.OFFLINE_ADHAN_FALLBACK,
    val lastUpdatedLabel: String = "",
    val selectedMonth: YearMonth = YearMonth.now(),
    val monthDays: List<DailyPrayerTimeEntity> = emptyList(),
    val eidTimes: EidTimeEntity? = null,
    val religiousDays: List<ReligiousDayEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val showAlAdhanConsentDialog: Boolean = false,
    val statusMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: PrayerTimesRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    private val nowTicker = MutableStateFlow(LocalDateTime.now())
    private val selectedMonthFlow = MutableStateFlow(YearMonth.now())
    private val searchQueryFlow = MutableStateFlow("")
    private val isRefreshingFlow = MutableStateFlow(false)
    private val showConsentFlow = MutableStateFlow(false)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")
    private val updatedFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", turkishLocale)

    private val todayEntityFlow = combine(repository.selectedCityFlow, nowTicker) { city, now ->
        city?.cityId to now.toLocalDate()
    }.flatMapLatest { (cityId, date) ->
        if (cityId == null) flowOf(null) else repository.observeDay(cityId, date)
    }

    private val tomorrowEntityFlow = combine(repository.selectedCityFlow, nowTicker) { city, now ->
        city?.cityId to now.toLocalDate().plusDays(1)
    }.flatMapLatest { (cityId, date) ->
        if (cityId == null) flowOf(null) else repository.observeDay(cityId, date)
    }

    private val monthDaysFlow = combine(repository.selectedCityFlow, selectedMonthFlow) { city, ym ->
        city?.cityId to ym
    }.flatMapLatest { (cityId, ym) ->
        if (cityId == null) flowOf(emptyList()) else repository.observeMonth(cityId, ym)
    }

    private val eidTimesFlow = combine(repository.selectedCityFlow, selectedMonthFlow) { city, ym ->
        city?.cityId to ym.year
    }.flatMapLatest { (cityId, year) ->
        if (cityId == null) flowOf(null) else repository.observeEidTimes(cityId, year)
    }

    private val religiousDaysFlow = selectedMonthFlow.flatMapLatest { ym ->
        repository.observeReligiousDays(ym.year)
    }

    private val filteredCitiesFlow = combine(repository.allCitiesFlow, searchQueryFlow) { cities, query ->
        if (query.isBlank()) {
            cities
        } else {
            val normalizedQuery = TurkishTextNormalizer.normalize(query)
            cities.filter { city ->
                city.normalizedName.contains(normalizedQuery) ||
                    TurkishTextNormalizer.normalize(city.stateName).contains(normalizedQuery)
            }
        }
    }

    private val primaryDataFlow = combine(
        repository.selectedCityFlow,
        repository.savedCitiesFlow,
        todayEntityFlow,
        tomorrowEntityFlow,
        nowTicker,
    ) { city, saved, today, tomorrow, now ->
        PrimarySlice(city, saved, today, tomorrow, now)
    }

    private val calendarDataFlow = combine(
        selectedMonthFlow,
        monthDaysFlow,
        eidTimesFlow,
        religiousDaysFlow,
    ) { month, days, eid, religious ->
        CalendarSlice(month, days, eid, religious)
    }

    private val auxStateFlow = combine(
        repository.settingsFlow,
        filteredCitiesFlow,
        searchQueryFlow,
        isRefreshingFlow,
        showConsentFlow,
    ) { settings, filtered, query, refreshing, consent ->
        AuxSlice(settings, filtered, query, refreshing, consent)
    }

    val uiState: StateFlow<MainUiState> = combine(
        primaryDataFlow,
        calendarDataFlow,
        auxStateFlow,
        statusMessageFlow,
    ) { primary, calendar, aux, statusMessage ->
        val countdown = primary.today?.let { today ->
            PrayerCountdownCalculator.calculate(today, primary.tomorrow, primary.now)
        }
        val sourceType = primary.today?.sourceKey?.let { DataSourceType.fromKey(it) }
            ?: DataSourceType.OFFLINE_ADHAN_FALLBACK
        val updatedLabel = formatLastUpdated(primary.today?.updatedAtUtc, aux.settings.lastSyncEpochMs)

        MainUiState(
            isLoading = primary.selectedCity == null || primary.today == null,
            isRefreshing = aux.isRefreshing,
            selectedCity = primary.selectedCity,
            savedCities = primary.savedCities,
            filteredCities = aux.filteredCities,
            citySearchQuery = aux.searchQuery,
            todayEntity = primary.today,
            countdown = countdown,
            dataSourceType = sourceType,
            lastUpdatedLabel = updatedLabel,
            selectedMonth = calendar.month,
            monthDays = calendar.days,
            eidTimes = calendar.eid,
            religiousDays = calendar.religious,
            settings = aux.settings,
            showAlAdhanConsentDialog = aux.showConsent,
            statusMessage = statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            repository.initializeIfNeeded()
        }
        viewModelScope.launch {
            while (isActive) {
                nowTicker.value = LocalDateTime.now()
                delay(1_000L)
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryFlow.value = query
    }

    fun onSelectCity(cityId: Int) {
        viewModelScope.launch {
            isRefreshingFlow.value = true
            handleSyncOutcome(repository.selectCity(cityId))
            isRefreshingFlow.value = false
        }
    }

    fun onRemoveSavedCity(cityId: Int) {
        viewModelScope.launch {
            repository.removeSavedCity(cityId)
        }
    }

    fun onLocationResolved(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            isRefreshingFlow.value = true
            val matched = repository.selectNearestCityByCoordinates(latitude, longitude)
            isRefreshingFlow.value = false
            statusMessageFlow.value = if (matched != null) {
                "En yakın şehir cihaz içinde bulundu: ${matched.cityName}"
            } else {
                "Konuma uygun şehir eşleştirilemedi."
            }
        }
    }

    fun onRefreshRequested() {
        viewModelScope.launch {
            isRefreshingFlow.value = true
            handleSyncOutcome(repository.refreshActiveCity(selectedMonthFlow.value.year))
            isRefreshingFlow.value = false
        }
    }

    fun onAlAdhanConsentResponded(granted: Boolean) {
        showConsentFlow.value = false
        viewModelScope.launch {
            isRefreshingFlow.value = true
            handleSyncOutcome(repository.respondToAlAdhanConsent(granted))
            isRefreshingFlow.value = false
        }
    }

    fun onPromptAlAdhanConsent() {
        showConsentFlow.value = true
    }

    fun onDismissAlAdhanConsent() {
        showConsentFlow.value = false
    }

    fun onChangeMonth(deltaMonths: Long) {
        val nextMonth = selectedMonthFlow.value.plusMonths(deltaMonths)
        selectedMonthFlow.value = nextMonth
        viewModelScope.launch {
            val city = uiState.value.selectedCity ?: return@launch
            repository.ensureYearDataAvailable(city, nextMonth.year, forceRemoteRefresh = false)
        }
    }

    fun onJumpToCurrentMonth() {
        selectedMonthFlow.value = YearMonth.now()
    }

    fun onThemeModeChanged(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun onThemePaletteChanged(palette: ThemePalette) {
        viewModelScope.launch {
            preferences.setThemePalette(palette)
        }
    }

    fun onLargeFontToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLargeFontEnabled(enabled)
        }
    }

    fun onShowStatusMessage(message: String) {
        statusMessageFlow.value = message
    }

    fun onClearStatusMessage() {
        statusMessageFlow.value = null
    }

    private fun handleSyncOutcome(outcome: SyncOutcome) {
        when (outcome) {
            is SyncOutcome.Success -> statusMessageFlow.value = outcome.message
            is SyncOutcome.NeedsAlAdhanConsent -> showConsentFlow.value = true
            is SyncOutcome.Failure -> statusMessageFlow.value = outcome.message
        }
    }

    private fun formatLastUpdated(updatedAtUtc: String?, lastSyncEpochMs: Long): String {
        val instant = runCatching {
            if (!updatedAtUtc.isNullOrBlank()) Instant.parse(updatedAtUtc)
            else if (lastSyncEpochMs > 0L) Instant.ofEpochMilli(lastSyncEpochMs)
            else null
        }.getOrNull() ?: return "Güncel"
        return instant.atZone(ZoneId.systemDefault()).format(updatedFormatter)
    }

    private data class PrimarySlice(
        val selectedCity: CityEntity?,
        val savedCities: List<CityEntity>,
        val today: DailyPrayerTimeEntity?,
        val tomorrow: DailyPrayerTimeEntity?,
        val now: LocalDateTime,
    )

    private data class CalendarSlice(
        val month: YearMonth,
        val days: List<DailyPrayerTimeEntity>,
        val eid: EidTimeEntity?,
        val religious: List<ReligiousDayEntity>,
    )

    private data class AuxSlice(
        val settings: UserSettings,
        val filteredCities: List<CityEntity>,
        val searchQuery: String,
        val isRefreshing: Boolean,
        val showConsent: Boolean,
    )

    class Factory(
        private val repository: PrayerTimesRepository,
        private val preferences: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, preferences) as T
        }
    }
}
