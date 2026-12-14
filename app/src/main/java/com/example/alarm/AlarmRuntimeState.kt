package com.example.alarm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveAlarmPlayback(
    val title: String,
    val subtitle: String,
    val snoozeMinutes: Int,
    val soundSource: AlarmSoundSource,
    val customSoundUri: String?,
    val gradualVolume: Boolean,
    val vibrate: Boolean,
    val isTest: Boolean,
)

data class PendingTestAlarm(
    val triggerAtMillis: Long,
    val formattedTime: String,
    val exactPermitted: Boolean,
)

/**
 * Process-wide reactive state for scheduled test alarms and actively playing alarms.
 * Keeps AlarmsScreen, MainActivity's active-alarm banner, AlarmPlaybackService,
 * and FullScreenAlarmActivity synchronized.
 */
object AlarmRuntimeState {
    private val _activePlayback = MutableStateFlow<ActiveAlarmPlayback?>(null)
    val activePlayback: StateFlow<ActiveAlarmPlayback?> = _activePlayback.asStateFlow()

    private val _pendingTestAlarm = MutableStateFlow<PendingTestAlarm?>(null)
    val pendingTestAlarm: StateFlow<PendingTestAlarm?> = _pendingTestAlarm.asStateFlow()

    fun onPlaybackStarted(playback: ActiveAlarmPlayback) {
        _activePlayback.value = playback
        if (playback.isTest) {
            _pendingTestAlarm.value = null
        }
    }

    fun onPlaybackStopped() {
        _activePlayback.value = null
    }

    fun onTestAlarmScheduled(pending: PendingTestAlarm) {
        _pendingTestAlarm.value = pending
    }

    fun onTestAlarmCleared() {
        _pendingTestAlarm.value = null
    }

    fun syncPendingTestAlarm(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val pending = _pendingTestAlarm.value ?: return
        if (nowMillis > pending.triggerAtMillis + 3_000L) {
            _pendingTestAlarm.value = null
            return
        }
        val existing = PendingIntent.getBroadcast(
            context,
            AlarmScheduleCalculator.REQUEST_CODE_TEST,
            Intent(context, AlarmTriggerReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing == null) {
            _pendingTestAlarm.value = null
        }
    }
}
