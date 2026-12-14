package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.TurkishTextNormalizer
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.IlmihalEntryEntity
import com.example.data.local.entity.ReligiousDayEntity
import com.example.data.repository.PrayerTimesRepository
import com.example.ilmihal.IlmihalPackParseResult
import com.example.ilmihal.IlmihalRepository
import com.example.mosques.NearbyMosque
import com.example.mosques.NearbyMosquesFetchResult
import com.example.mosques.NearbyMosquesRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UpcomingReligiousDay(
    val entity: ReligiousDayEntity,
    val daysRemaining: Long,
)

sealed interface NearbyMosquesState {
    data object Idle : NearbyMosquesState
    data object Loading : NearbyMosquesState
    data class Success(
        val mosques: List<NearbyMosque>,
        val originLat: Double,
        val originLon: Double,
        val sourceLabel: String,
    ) : NearbyMosquesState
    data class Error(val message: String) : NearbyMosquesState
}

data class GuideUiState(
    val selectedCity: CityEntity? = null,
    val ilmihalEntries: List<IlmihalEntryEntity> = emptyList(),
    val searchQuery: String = "",
    val bookmarksOnly: Boolean = false,
    val readerFontSizeSp: Int = 16,
    val activeReaderEntry: IlmihalEntryEntity? = null,
    val religiousDays: List<ReligiousDayEntity> = emptyList(),
    val nextReligiousDay: UpcomingReligiousDay? = null,
    val mosqueRadiusMeters: Int = 2000,
    val nearbyMosquesState: NearbyMosquesState = NearbyMosquesState.Idle,
    val feedbackMessage: String? = null,
)

class GuideViewModel(
    private val prayerTimesRepository: PrayerTimesRepository,
    private val ilmihalRepository: IlmihalRepository,
    private val preferences: UserPreferencesRepository,
    private val nearbyMosquesRepository: NearbyMosquesRepository,
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val bookmarksOnlyFlow = MutableStateFlow(false)
    private val activeEntryIdFlow = MutableStateFlow<String?>(null)
    private val mosqueRadiusFlow = MutableStateFlow(2000)
    private val nearbyMosquesStateFlow = MutableStateFlow<NearbyMosquesState>(NearbyMosquesState.Idle)
    private val feedbackFlow = MutableStateFlow<String?>(null)

    private var lastMosqueSearchOrigin: Triple<Double, Double, String>? = null
    private var mosqueSearchJob: Job? = null

    private val currentYear = LocalDate.now().year

    private val filterSliceFlow = combine(
        ilmihalRepository.allEntriesFlow,
        searchQueryFlow,
        bookmarksOnlyFlow,
        activeEntryIdFlow,
    ) { entries, query, bookmarksOnly, activeId ->
        val normQuery = TurkishTextNormalizer.normalize(query)
        val filtered = entries.filter { entry ->
            val matchesBookmark = !bookmarksOnly || entry.isBookmarked
            val matchesQuery = normQuery.isBlank() ||
                TurkishTextNormalizer.normalize(entry.title).contains(normQuery) ||
                TurkishTextNormalizer.normalize(entry.sourceName).contains(normQuery) ||
                entry.offlineContent?.let { TurkishTextNormalizer.normalize(it).contains(normQuery) } == true
            matchesBookmark && matchesQuery
        }
        val activeEntry = activeId?.let { id -> entries.firstOrNull { it.id == id } }
        FilterSlice(filtered, query, bookmarksOnly, activeEntry)
    }

    private val mosqueSliceFlow = combine(
        mosqueRadiusFlow,
        nearbyMosquesStateFlow,
        ::Pair,
    )

    val uiState: StateFlow<GuideUiState> = combine(
        prayerTimesRepository.selectedCityFlow,
        filterSliceFlow,
        preferences.settingsFlow,
        prayerTimesRepository.observeReligiousDays(currentYear),
        combine(mosqueSliceFlow, feedbackFlow, ::Pair),
    ) { city, filter, settings, religiousDays, mosqueAndFeedback ->
        val today = LocalDate.now()
        val nextUpcoming = religiousDays
            .mapNotNull { item ->
                val d = runCatching { LocalDate.parse(item.date) }.getOrNull() ?: return@mapNotNull null
                val diff = ChronoUnit.DAYS.between(today, d)
                if (diff >= 0L) UpcomingReligiousDay(item, diff) else null
            }
            .minByOrNull { it.daysRemaining }

        GuideUiState(
            selectedCity = city,
            ilmihalEntries = filter.entries,
            searchQuery = filter.query,
            bookmarksOnly = filter.bookmarksOnly,
            readerFontSizeSp = settings.ilmihalFontSizeSp,
            activeReaderEntry = filter.activeEntry,
            religiousDays = religiousDays,
            nextReligiousDay = nextUpcoming,
            mosqueRadiusMeters = mosqueAndFeedback.first.first,
            nearbyMosquesState = mosqueAndFeedback.first.second,
            feedbackMessage = mosqueAndFeedback.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GuideUiState(),
    )

    init {
        viewModelScope.launch {
            ilmihalRepository.ensureStarterCatalogSeeded()
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryFlow.value = query
    }

    fun onToggleBookmarksOnly(only: Boolean) {
        bookmarksOnlyFlow.value = only
    }

    fun onToggleBookmark(entry: IlmihalEntryEntity) {
        viewModelScope.launch {
            ilmihalRepository.setBookmarked(entry.id, !entry.isBookmarked)
        }
    }

    fun onAdjustReaderFontSize(deltaSp: Int) {
        viewModelScope.launch {
            val current = preferences.getSnapshot().ilmihalFontSizeSp
            preferences.setIlmihalFontSizeSp(current + deltaSp)
        }
    }

    fun onOpenReaderEntry(entryId: String) {
        activeEntryIdFlow.value = entryId
    }

    fun onCloseReaderEntry() {
        activeEntryIdFlow.value = null
    }

    fun onImportLicensedPack(rawJson: String) {
        viewModelScope.launch {
            when (val result = ilmihalRepository.importLicensedJsonPack(rawJson)) {
                is IlmihalPackParseResult.Valid -> {
                    feedbackFlow.value = "İzinli ilmihal paketi yüklendi (${result.entries.size} başlık)."
                }
                is IlmihalPackParseResult.Invalid -> {
                    feedbackFlow.value = "Paket yüklenemedi: ${result.reason}"
                }
            }
        }
    }

    fun onSelectMosqueRadius(radiusMeters: Int) {
        if (mosqueRadiusFlow.value == radiusMeters) return
        mosqueRadiusFlow.value = radiusMeters
        val last = lastMosqueSearchOrigin
        if (last != null) {
            onSearchNearbyMosques(last.first, last.second, last.third)
        }
    }

    fun onSearchNearbyMosques(latitude: Double, longitude: Double, sourceLabel: String) {
        lastMosqueSearchOrigin = Triple(latitude, longitude, sourceLabel)
        val radius = mosqueRadiusFlow.value
        mosqueSearchJob?.cancel()
        mosqueSearchJob = viewModelScope.launch {
            nearbyMosquesStateFlow.value = NearbyMosquesState.Loading
            when (val result = nearbyMosquesRepository.findNearbyMosques(latitude, longitude, radius)) {
                is NearbyMosquesFetchResult.Success -> {
                    nearbyMosquesStateFlow.value = NearbyMosquesState.Success(
                        mosques = result.mosques,
                        originLat = latitude,
                        originLon = longitude,
                        sourceLabel = sourceLabel,
                    )
                }
                is NearbyMosquesFetchResult.Error -> {
                    nearbyMosquesStateFlow.value = NearbyMosquesState.Error(result.message)
                }
            }
        }
    }

    fun onSearchMosquesNearSelectedCity() {
        val city = uiState.value.selectedCity
        val lat = city?.latitude
        val lon = city?.longitude
        if (city != null && lat != null && lon != null) {
            onSearchNearbyMosques(lat, lon, "${city.cityName} merkezi")
        } else {
            nearbyMosquesStateFlow.value = NearbyMosquesState.Error(
                "Seçili şehir koordinatı bulunamadı. Lütfen Şehirler sekmesinden şehir seçin.",
            )
        }
    }

    fun onRetryLastMosqueSearch() {
        val last = lastMosqueSearchOrigin
        if (last != null) {
            onSearchNearbyMosques(last.first, last.second, last.third)
        } else {
            onSearchMosquesNearSelectedCity()
        }
    }

    fun onShowMosqueFeedback(message: String) {
        feedbackFlow.value = message
    }

    fun onClearFeedback() {
        feedbackFlow.value = null
    }

    private data class FilterSlice(
        val entries: List<IlmihalEntryEntity>,
        val query: String,
        val bookmarksOnly: Boolean,
        val activeEntry: IlmihalEntryEntity?,
    )

    class Factory(
        private val prayerTimesRepository: PrayerTimesRepository,
        private val ilmihalRepository: IlmihalRepository,
        private val preferences: UserPreferencesRepository,
        private val nearbyMosquesRepository: NearbyMosquesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GuideViewModel(
                prayerTimesRepository = prayerTimesRepository,
                ilmihalRepository = ilmihalRepository,
                preferences = preferences,
                nearbyMosquesRepository = nearbyMosquesRepository,
            ) as T
        }
    }
}
