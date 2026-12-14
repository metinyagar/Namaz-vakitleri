package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ibadet.IbadetTrackerRepository
import com.example.ibadet.KazaPrayerType
import com.example.ibadet.KazaReducer
import com.example.ibadet.KazaState
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IbadetUiState(
    val kaza: KazaState = KazaState(),
    val canUndoKaza: Boolean = false,
    val lastUndoLabel: String? = null,
    val feedbackMessage: String? = null,
)

class IbadetViewModel(
    private val repository: IbadetTrackerRepository,
) : ViewModel() {

    private val previousKazaSnapshot = MutableStateFlow<Pair<KazaState, String>?>(null)
    private val feedbackFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<IbadetUiState> = combine(
        repository.kazaFlow,
        previousKazaSnapshot,
        feedbackFlow,
    ) { kaza, undoPair, feedback ->
        IbadetUiState(
            kaza = kaza,
            canUndoKaza = undoPair != null,
            lastUndoLabel = undoPair?.second,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = IbadetUiState(),
    )

    fun onAdjustKaza(type: KazaPrayerType, delta: Int) {
        val current = uiState.value.kaza
        val updated = KazaReducer.adjustSingle(current, type, delta, LocalDate.now().toString())
        if (updated == current) return

        val actionLabel = if (delta < 0) {
            "${type.labelTr} kazası 1 azaltıldı"
        } else {
            "${type.labelTr} kazasına 1 eklendi"
        }
        previousKazaSnapshot.value = current to actionLabel
        viewModelScope.launch {
            repository.saveKazaState(updated)
        }
    }

    fun onSetDirectKaza(type: KazaPrayerType, newValue: Int) {
        val current = uiState.value.kaza
        val updated = KazaReducer.setDirect(current, type, newValue, LocalDate.now().toString())
        if (updated == current) return

        previousKazaSnapshot.value = current to "${type.labelTr} kazası güncellendi"
        viewModelScope.launch {
            repository.saveKazaState(updated)
        }
    }

    fun onAddBulkKaza(days: Int, months: Int, years: Int) {
        val addPerPrayer = KazaReducer.computeBulkDays(days, months, years)
        if (addPerPrayer <= 0) {
            feedbackFlow.value = "Toplu ekleme için en az 1 gün, ay veya yıl girin."
            return
        }
        val current = uiState.value.kaza
        val updated = KazaReducer.addBulk(current, days, months, years, LocalDate.now().toString())
        previousKazaSnapshot.value = current to "Tüm vakitlere +$addPerPrayer kaza eklendi"
        viewModelScope.launch {
            repository.saveKazaState(updated)
            feedbackFlow.value = "6 vaktin her birine +$addPerPrayer kaza eklendi."
        }
    }

    fun onUndoLastKaza() {
        val snapshot = previousKazaSnapshot.value ?: return
        previousKazaSnapshot.value = null
        viewModelScope.launch {
            repository.saveKazaState(snapshot.first)
            feedbackFlow.value = "Son kaza değişikliği geri alındı."
        }
    }

    fun onClearFeedback() {
        feedbackFlow.value = null
    }

    class Factory(
        private val repository: IbadetTrackerRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return IbadetViewModel(repository) as T
        }
    }
}
