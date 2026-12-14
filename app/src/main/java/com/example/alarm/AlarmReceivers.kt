package com.example.alarm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.NamazVaktiApplication
import com.example.widget.NamazVaktiWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives exact alarms from AlarmManager, delivers notification or starts full-screen
 * playback service, and immediately chains scheduling for the next day's occurrence.
 */
class AlarmTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(AlarmExtras.EXTRA_TITLE) ?: "Namaz Vakti"
        val subtitle = intent.getStringExtra(AlarmExtras.EXTRA_SUBTITLE) ?: "Vakit girdi"
        val alarmType = intent.getStringExtra(AlarmExtras.EXTRA_ALARM_TYPE)
            ?.let { name -> AlarmType.entries.firstOrNull { it.name == name } }
            ?: AlarmType.SOUND_NOTIFICATION
        val soundSource = intent.getStringExtra(AlarmExtras.EXTRA_SOUND_SOURCE)
            ?.let { name -> AlarmSoundSource.entries.firstOrNull { it.name == name } }
            ?: AlarmSoundSource.SYSTEM_ALARM
        val customUri = intent.getStringExtra(AlarmExtras.EXTRA_CUSTOM_URI)
        val snoozeMinutes = intent.getIntExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, 10)
        val gradualVolume = intent.getBooleanExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, true)
        val vibrate = intent.getBooleanExtra(AlarmExtras.EXTRA_VIBRATE, true)
        val requestCode = intent.getIntExtra(AlarmExtras.EXTRA_REQUEST_CODE, 0)
        val isTest = intent.getBooleanExtra(AlarmExtras.EXTRA_IS_TEST, false)

        if (alarmType == AlarmType.FULL_SCREEN_ALARM) {
            val serviceIntent = Intent(context, AlarmPlaybackService::class.java).apply {
                putExtra(AlarmExtras.EXTRA_TITLE, title)
                putExtra(AlarmExtras.EXTRA_SUBTITLE, subtitle)
                putExtra(AlarmExtras.EXTRA_SOUND_SOURCE, soundSource.name)
                putExtra(AlarmExtras.EXTRA_CUSTOM_URI, customUri)
                putExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                putExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, gradualVolume)
                putExtra(AlarmExtras.EXTRA_VIBRATE, vibrate)
            }
            runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
        } else {
            val notification = AlarmNotificationHelper.buildSimplePrayerNotification(
                context = context,
                title = title,
                subtitle = subtitle,
                silent = alarmType == AlarmType.SILENT_NOTIFICATION,
                vibrate = vibrate,
            )
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(AlarmNotificationHelper.NOTIFICATION_ID_PRAYER_BASE + (requestCode % 50), notification)
        }

        // Chain-schedule next day's alarms if this was a regular prayer/Friday alarm
        if (!isTest) {
            val app = context.applicationContext as? NamazVaktiApplication ?: return
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    app.prayerAlarmScheduler.rescheduleAll()
                    NamazVaktiWidgetUpdater.updateAll(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

/**
 * Handles Dismiss and Snooze actions from the active alarm notification or FullScreenAlarmActivity.
 */
class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DISMISS -> {
                AlarmPlaybackService.stop(context)
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.cancel(AlarmNotificationHelper.NOTIFICATION_ID_ACTIVE_ALARM)
            }
            ACTION_SNOOZE -> {
                AlarmPlaybackService.stop(context)
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.cancel(AlarmNotificationHelper.NOTIFICATION_ID_ACTIVE_ALARM)

                val app = context.applicationContext as? NamazVaktiApplication ?: return
                val title = intent.getStringExtra(AlarmExtras.EXTRA_TITLE) ?: "Namaz Vakti"
                val subtitle = intent.getStringExtra(AlarmExtras.EXTRA_SUBTITLE) ?: "Erteleme alarmı"
                val snoozeMinutes = intent.getIntExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, 10)
                val soundSource = intent.getStringExtra(AlarmExtras.EXTRA_SOUND_SOURCE)
                    ?.let { name -> AlarmSoundSource.entries.firstOrNull { it.name == name } }
                    ?: AlarmSoundSource.SYSTEM_ALARM
                val customUri = intent.getStringExtra(AlarmExtras.EXTRA_CUSTOM_URI)
                val gradualVolume = intent.getBooleanExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, true)
                val vibrate = intent.getBooleanExtra(AlarmExtras.EXTRA_VIBRATE, true)

                app.prayerAlarmScheduler.scheduleSnooze(
                    title = title,
                    subtitle = subtitle,
                    snoozeMinutes = snoozeMinutes,
                    soundSource = soundSource,
                    customSoundUri = customUri,
                    gradualVolume = gradualVolume,
                    vibrate = vibrate,
                )
            }
        }
    }

    companion object {
        const val ACTION_DISMISS = "com.example.alarm.ACTION_DISMISS"
        const val ACTION_SNOOZE = "com.example.alarm.ACTION_SNOOZE"
    }
}

/**
 * Reschedules all exact prayer alarms after device reboot, time/timezone change,
 * app update, or exact alarm permission grant.
 */
class AlarmRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val supported = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        if (action !in supported) return

        val app = context.applicationContext as? NamazVaktiApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.prayerAlarmScheduler.rescheduleAll()
                NamazVaktiWidgetUpdater.updateAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
