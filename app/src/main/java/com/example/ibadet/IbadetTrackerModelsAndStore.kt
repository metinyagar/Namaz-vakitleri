package com.example.ibadet

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ibadetTrackerDataStore by preferencesDataStore(name = "ibadet_tracker_prefs")

enum class KazaPrayerType(val key: String, val labelTr: String) {
    SABAH("sabah", "Sabah"),
    OGLE("ogle", "Öğle"),
    IKINDI("ikindi", "İkindi"),
    AKSAM("aksam", "Akşam"),
    YATSI("yatsi", "Yatsı"),
    VITIR("vitir", "Vitir"),
}

data class KazaState(
    val counts: Map<KazaPrayerType, Int> = KazaPrayerType.entries.associateWith { 0 },
    val completedToday: Int = 0,
    val todayDateIso: String = LocalDate.now().toString(),
    val lastUpdatedDateIso: String? = null,
) {
    val totalRemaining: Int
        get() = counts.values.sum()

    fun countOf(type: KazaPrayerType): Int = counts[type] ?: 0
}

object KazaReducer {
    const val MAX_COUNT_PER_SLOT = 999_999

    fun adjustSingle(
        state: KazaState,
        type: KazaPrayerType,
        delta: Int,
        todayIso: String,
    ): KazaState {
        val current = state.countOf(type)
        val updated = (current + delta).coerceIn(0, MAX_COUNT_PER_SLOT)
        if (updated == current) return state

        val baseCompletedToday = if (state.todayDateIso == todayIso) state.completedToday else 0
        val completedIncrement = if (delta < 0 && updated < current) current - updated else 0
        val newCounts = state.counts.toMutableMap().apply { put(type, updated) }

        return state.copy(
            counts = newCounts,
            completedToday = baseCompletedToday + completedIncrement,
            todayDateIso = todayIso,
            lastUpdatedDateIso = todayIso,
        )
    }

    fun setDirect(
        state: KazaState,
        type: KazaPrayerType,
        newValue: Int,
        todayIso: String,
    ): KazaState {
        val clamped = newValue.coerceIn(0, MAX_COUNT_PER_SLOT)
        val newCounts = state.counts.toMutableMap().apply { put(type, clamped) }
        return state.copy(
            counts = newCounts,
            lastUpdatedDateIso = todayIso,
        )
    }

    fun computeBulkDays(days: Int, months: Int, years: Int): Int {
        val safeDays = days.coerceAtLeast(0).toLong()
        val safeMonths = months.coerceAtLeast(0).toLong() * 30L
        val safeYears = years.coerceAtLeast(0).toLong() * 365L
        return (safeDays + safeMonths + safeYears).coerceIn(0L, MAX_COUNT_PER_SLOT.toLong()).toInt()
    }

    fun addBulk(
        state: KazaState,
        days: Int,
        months: Int,
        years: Int,
        todayIso: String,
    ): KazaState {
        val addPerPrayer = computeBulkDays(days, months, years)
        if (addPerPrayer <= 0) return state
        val newCounts = KazaPrayerType.entries.associateWith { type ->
            (state.countOf(type) + addPerPrayer).coerceIn(0, MAX_COUNT_PER_SLOT)
        }
        return state.copy(
            counts = newCounts,
            lastUpdatedDateIso = todayIso,
        )
    }
}

/**
 * Strictly on-device DataStore persistence for Kaza Namazı tracker.
 * Zero network calls, zero tracking, zero external sync.
 */
class IbadetTrackerRepository(private val context: Context) {

    private object Keys {
        val KAZA_SABAH = intPreferencesKey("kaza_sabah")
        val KAZA_OGLE = intPreferencesKey("kaza_ogle")
        val KAZA_IKINDI = intPreferencesKey("kaza_ikindi")
        val KAZA_AKSAM = intPreferencesKey("kaza_aksam")
        val KAZA_YATSI = intPreferencesKey("kaza_yatsi")
        val KAZA_VITIR = intPreferencesKey("kaza_vitir")
        val KAZA_COMPLETED_TODAY = intPreferencesKey("kaza_completed_today")
        val KAZA_TODAY_DATE = stringPreferencesKey("kaza_today_date")
        val KAZA_LAST_UPDATED = stringPreferencesKey("kaza_last_updated")
    }

    val kazaFlow: Flow<KazaState> = context.ibadetTrackerDataStore.data.map { prefs ->
        val today = LocalDate.now().toString()
        val storedDate = prefs[Keys.KAZA_TODAY_DATE] ?: today
        KazaState(
            counts = mapOf(
                KazaPrayerType.SABAH to (prefs[Keys.KAZA_SABAH] ?: 0).coerceAtLeast(0),
                KazaPrayerType.OGLE to (prefs[Keys.KAZA_OGLE] ?: 0).coerceAtLeast(0),
                KazaPrayerType.IKINDI to (prefs[Keys.KAZA_IKINDI] ?: 0).coerceAtLeast(0),
                KazaPrayerType.AKSAM to (prefs[Keys.KAZA_AKSAM] ?: 0).coerceAtLeast(0),
                KazaPrayerType.YATSI to (prefs[Keys.KAZA_YATSI] ?: 0).coerceAtLeast(0),
                KazaPrayerType.VITIR to (prefs[Keys.KAZA_VITIR] ?: 0).coerceAtLeast(0),
            ),
            completedToday = if (storedDate == today) (prefs[Keys.KAZA_COMPLETED_TODAY] ?: 0) else 0,
            todayDateIso = today,
            lastUpdatedDateIso = prefs[Keys.KAZA_LAST_UPDATED],
        )
    }

    suspend fun saveKazaState(state: KazaState) {
        context.ibadetTrackerDataStore.edit { prefs ->
            prefs[Keys.KAZA_SABAH] = state.countOf(KazaPrayerType.SABAH)
            prefs[Keys.KAZA_OGLE] = state.countOf(KazaPrayerType.OGLE)
            prefs[Keys.KAZA_IKINDI] = state.countOf(KazaPrayerType.IKINDI)
            prefs[Keys.KAZA_AKSAM] = state.countOf(KazaPrayerType.AKSAM)
            prefs[Keys.KAZA_YATSI] = state.countOf(KazaPrayerType.YATSI)
            prefs[Keys.KAZA_VITIR] = state.countOf(KazaPrayerType.VITIR)
            prefs[Keys.KAZA_COMPLETED_TODAY] = state.completedToday
            prefs[Keys.KAZA_TODAY_DATE] = state.todayDateIso
            if (state.lastUpdatedDateIso != null) {
                prefs[Keys.KAZA_LAST_UPDATED] = state.lastUpdatedDateIso
            }
        }
    }
}
