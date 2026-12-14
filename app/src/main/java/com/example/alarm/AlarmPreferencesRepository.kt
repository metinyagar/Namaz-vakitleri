package com.example.alarm

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.alarmSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "namaz_vakti_alarms",
)

class AlarmPreferencesRepository(private val context: Context) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(AlarmSettingsState::class.java)
    private val keyAlarmJson = stringPreferencesKey("alarm_settings_json_v1")

    val alarmSettingsFlow: Flow<AlarmSettingsState> = context.alarmSettingsDataStore.data.map { prefs ->
        val raw = prefs[keyAlarmJson]
        if (raw.isNullOrBlank()) {
            AlarmSettingsState()
        } else {
            runCatching { adapter.fromJson(raw) }.getOrNull() ?: AlarmSettingsState()
        }
    }

    suspend fun getSnapshot(): AlarmSettingsState = alarmSettingsFlow.first()

    suspend fun save(state: AlarmSettingsState) {
        val json = adapter.toJson(state)
        context.alarmSettingsDataStore.edit { prefs ->
            prefs[keyAlarmJson] = json
        }
    }

    suspend fun updateRule(updated: PrayerAlarmRule): AlarmSettingsState {
        val next = getSnapshot().withUpdatedRule(updated)
        save(next)
        return next
    }

    suspend fun updateFridayReminder(updated: FridayReminderRule): AlarmSettingsState {
        val next = getSnapshot().copy(fridayReminder = updated)
        save(next)
        return next
    }
}
