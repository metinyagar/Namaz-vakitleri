package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.alarm.ActiveAlarmPlayback
import com.example.alarm.AlarmHealthChecker
import com.example.alarm.AlarmHealthSnapshot
import com.example.alarm.AlarmPlaybackService
import com.example.alarm.AlarmPreferencesRepository
import com.example.alarm.AlarmRuntimeState
import com.example.alarm.AlarmSettingsState
import com.example.alarm.FridayReminderRule
import com.example.alarm.PendingTestAlarm
import com.example.alarm.PrayerAlarmRule
import com.example.alarm.PrayerAlarmScheduler
import com.example.alarm.ScheduledAlarmInstance
import com.example.domain.PrayerSlot
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlarmUiState(
    val settings: AlarmSettingsState = AlarmSettingsState(),
    val health: AlarmHealthSnapshot? = null,
    val nextTriggerLabels: Map<Int, String> = emptyMap(),
    val pendingTestAlarm: PendingTestAlarm? = null,
    val activeAlarm: ActiveAlarmPlayback? = null,
    val feedbackMessage: String? = null,
)

class AlarmViewModel(
    private val appContext: Context,
    private val alarmPreferences: AlarmPreferencesRepository,
    private val scheduler: PrayerAlarmScheduler,
) : ViewModel() {

    private val healthFlow = MutableStateFlow(AlarmHealthChecker.inspect(appContext))
    private val nextTriggerLabelsFlow = MutableStateFlow<Map<Int, String>>(emptyMap())
    private val feedbackFlow = MutableStateFlow<String?>(null)

    private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")
    private val triggerFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE HH:mm", turkishLocale)

    private val runtimeSliceFlow = combine(
        AlarmRuntimeState.pendingTestAlarm,
        AlarmRuntimeState.activePlayback,
        ::Pair,
    )

    val uiState: StateFlow<AlarmUiState> = combine(
        alarmPreferences.alarmSettingsFlow,
        healthFlow,
        nextTriggerLabelsFlow,
        runtimeSliceFlow,
        feedbackFlow,
    ) { settings, health, triggers, runtime, feedback ->
        AlarmUiState(
            settings = settings,
            health = health,
            nextTriggerLabels = triggers,
            pendingTestAlarm = runtime.first,
            activeAlarm = runtime.second,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AlarmUiState(health = AlarmHealthChecker.inspect(appContext)),
    )

    init {
        refreshHealthAndReschedule(silent = true)
    }

    fun refreshHealthAndReschedule(silent: Boolean = true) {
        healthFlow.value = AlarmHealthChecker.inspect(appContext)
        viewModelScope.launch {
            val report = scheduler.rescheduleAll()
            nextTriggerLabelsFlow.value = report.scheduledInstances.associate { instance ->
                instance.requestCode to formatTrigger(instance)
            }
            if (!silent) {
                feedbackFlow.value = if (report.exactAlarmPermitted) {
                    "${report.scheduledInstances.size} alarm kesin zamanlamayla kuruldu."
                } else {
                    "Kesin alarm izni kapalı; lütfen Alarm Sağlığı ekranından etkinleştirin."
                }
            }
        }
    }

    fun onTogglePrayerAlarm(slot: PrayerSlot, enabled: Boolean) {
        viewModelScope.launch {
            val current = alarmPreferences.getSnapshot().ruleFor(slot)
            alarmPreferences.updateRule(current.copy(enabled = enabled))
            val report = scheduler.rescheduleAll()
            nextTriggerLabelsFlow.value = report.scheduledInstances.associate {
                it.requestCode to formatTrigger(it)
            }
            if (enabled && !report.exactAlarmPermitted) {
                feedbackFlow.value = "Tam zamanında çalması için Alarm Sağlığı'ndan Kesin Alarm iznini açın."
            }
        }
    }

    fun onSavePrayerRule(rule: PrayerAlarmRule) {
        viewModelScope.launch {
            alarmPreferences.updateRule(rule)
            val report = scheduler.rescheduleAll()
            nextTriggerLabelsFlow.value = report.scheduledInstances.associate {
                it.requestCode to formatTrigger(it)
            }
            feedbackFlow.value = "${rule.slot.displayNameTr} alarmı kaydedildi."
        }
    }

    fun onUpdateFridayReminder(rule: FridayReminderRule) {
        viewModelScope.launch {
            alarmPreferences.updateFridayReminder(rule)
            val report = scheduler.rescheduleAll()
            nextTriggerLabelsFlow.value = report.scheduledInstances.associate {
                it.requestCode to formatTrigger(it)
            }
            feedbackFlow.value = if (rule.enabled) {
                "Cuma hatırlatması güncellendi (Öğleden ${rule.minutesBeforeOgle} dk önce)."
            } else {
                "Cuma hatırlatması kapatıldı."
            }
        }
    }

    fun onScheduleOneMinuteTestAlarm() {
        val currentHealth = AlarmHealthChecker.inspect(appContext)
        healthFlow.value = currentHealth
        val (instance, exactOk) = scheduler.scheduleTestAlarmInOneMinute()
        val timeText = instance.triggerDateTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        feedbackFlow.value = if (exactOk) {
            "1 dakika sonra ($timeText) test alarmı kuruldu. Ekranı kilitleyip test edebilirsiniz."
        } else {
            "Test alarmı ($timeText) kuruldu ancak Kesin Alarm izni kapalı olduğu için gecikme olabilir."
        }
    }

    fun onCancelTestAlarm() {
        scheduler.cancelTestAlarm()
        if (AlarmRuntimeState.activePlayback.value?.isTest == true) {
            AlarmPlaybackService.stop(appContext)
        }
        feedbackFlow.value = "Test alarmı iptal edildi."
    }

    fun onSyncPendingTestAlarm() {
        AlarmRuntimeState.syncPendingTestAlarm(appContext)
    }

    fun onDismissActiveAlarm() {
        AlarmPlaybackService.stop(appContext)
        feedbackFlow.value = "Alarm kapatıldı."
    }

    fun onSnoozeActiveAlarm() {
        val active = AlarmRuntimeState.activePlayback.value ?: return
        AlarmPlaybackService.stop(appContext)
        scheduler.scheduleSnooze(
            title = active.title,
            subtitle = active.subtitle,
            snoozeMinutes = active.snoozeMinutes,
            soundSource = active.soundSource,
            customSoundUri = active.customSoundUri,
            gradualVolume = active.gradualVolume,
            vibrate = active.vibrate,
        )
        feedbackFlow.value = "Alarm ${active.snoozeMinutes} dakika ertelendi."
    }

    fun onClearFeedback() {
        feedbackFlow.value = null
    }

    private fun formatTrigger(instance: ScheduledAlarmInstance): String =
        instance.triggerDateTime.format(triggerFormatter)
            .replaceFirstChar { it.titlecase(turkishLocale) }

    class Factory(
        private val appContext: Context,
        private val alarmPreferences: AlarmPreferencesRepository,
        private val scheduler: PrayerAlarmScheduler,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AlarmViewModel(appContext, alarmPreferences, scheduler) as T
        }
    }
}
