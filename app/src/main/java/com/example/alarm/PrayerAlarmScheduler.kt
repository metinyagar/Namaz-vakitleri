package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.NamazVaktiDatabase
import com.example.domain.PrayerSlot
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RescheduleReport(
    val scheduledInstances: List<ScheduledAlarmInstance>,
    val exactAlarmPermitted: Boolean,
)

/**
 * Reliable exact alarm scheduler using AlarmManager.setAlarmClock (for full-screen alarms)
 * and AlarmManager.setExactAndAllowWhileIdle (for notification alarms).
 * NEVER delegates alarm triggering to WorkManager.
 */
class PrayerAlarmScheduler(
    private val context: Context,
    private val database: NamazVaktiDatabase,
    private val alarmPreferences: AlarmPreferencesRepository,
) {
    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun rescheduleAll(): RescheduleReport = withContext(Dispatchers.IO) {
        val settings = alarmPreferences.getSnapshot()
        val selectedCity = database.cityDao().getSelectedCitySnapshot()

        // Cancel existing slots first so disabled prayers never fire spuriously
        PrayerSlot.entries.forEach { slot ->
            cancelRequestCode(AlarmScheduleCalculator.requestCodeFor(slot))
        }
        cancelRequestCode(AlarmScheduleCalculator.REQUEST_CODE_FRIDAY)

        val exactPermitted = canScheduleExact()
        if (selectedCity == null) {
            return@withContext RescheduleReport(emptyList(), exactPermitted)
        }

        val today = LocalDate.now()
        val upcomingDays = database.prayerTimeDao().getDateRangeSnapshot(
            cityId = selectedCity.cityId,
            startDate = today.toString(),
            endDate = today.plusDays(8).toString(),
        )
        val now = ZonedDateTime.now()

        val scheduled = mutableListOf<ScheduledAlarmInstance>()

        for (slot in PrayerSlot.entries) {
            val rule = settings.ruleFor(slot)
            val next = AlarmScheduleCalculator.computeNextPrayerTrigger(
                slot = slot,
                rule = rule,
                upcomingDays = upcomingDays,
                now = now,
            )
            if (next != null) {
                scheduleInstance(next, exactPermitted)
                scheduled += next
            }
        }

        val fridayNext = AlarmScheduleCalculator.computeNextFridayTrigger(
            rule = settings.fridayReminder,
            upcomingDays = upcomingDays,
            now = now,
        )
        if (fridayNext != null) {
            scheduleInstance(fridayNext, exactPermitted)
            scheduled += fridayNext
        }

        AlarmRuntimeState.syncPendingTestAlarm(context)
        RescheduleReport(scheduled, exactPermitted)
    }

    fun scheduleTestAlarmInOneMinute(
        soundSource: AlarmSoundSource = AlarmSoundSource.SYSTEM_ALARM,
        customSoundUri: String? = null,
        gradualVolume: Boolean = true,
        vibrate: Boolean = true,
    ): Pair<ScheduledAlarmInstance, Boolean> {
        val now = ZonedDateTime.now()
        val triggerDateTime = now.plusSeconds(60)
        val instance = ScheduledAlarmInstance(
            requestCode = AlarmScheduleCalculator.REQUEST_CODE_TEST,
            title = "Test Alarmı",
            subtitle = "1 dakikalık namaz alarmı güvenilirlik testi",
            triggerAtMillis = AlarmScheduleCalculator.computeTestAlarmTriggerMillis(now, 60L),
            triggerDateTime = triggerDateTime,
            alarmType = AlarmType.FULL_SCREEN_ALARM,
            soundSource = soundSource,
            customSoundUri = customSoundUri,
            snoozeMinutes = 5,
            gradualVolume = gradualVolume,
            vibrate = vibrate,
            isTest = true,
        )
        val exactPermitted = canScheduleExact()
        scheduleInstance(instance, exactPermitted)
        AlarmRuntimeState.onTestAlarmScheduled(
            PendingTestAlarm(
                triggerAtMillis = instance.triggerAtMillis,
                formattedTime = triggerDateTime.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                exactPermitted = exactPermitted,
            ),
        )
        return instance to exactPermitted
    }

    fun cancelTestAlarm() {
        cancelRequestCode(AlarmScheduleCalculator.REQUEST_CODE_TEST)
        AlarmRuntimeState.onTestAlarmCleared()
    }

    fun scheduleSnooze(
        title: String,
        subtitle: String,
        snoozeMinutes: Int,
        soundSource: AlarmSoundSource,
        customSoundUri: String?,
        gradualVolume: Boolean,
        vibrate: Boolean,
    ) {
        val now = ZonedDateTime.now()
        val triggerMs = AlarmScheduleCalculator.computeSnoozeTriggerMillis(now, snoozeMinutes)
        val instance = ScheduledAlarmInstance(
            requestCode = AlarmScheduleCalculator.REQUEST_CODE_SNOOZE,
            title = "$title (Erteleme)",
            subtitle = subtitle,
            triggerAtMillis = triggerMs,
            triggerDateTime = now.plusMinutes(snoozeMinutes.toLong()),
            alarmType = AlarmType.FULL_SCREEN_ALARM,
            soundSource = soundSource,
            customSoundUri = customSoundUri,
            snoozeMinutes = snoozeMinutes,
            gradualVolume = gradualVolume,
            vibrate = vibrate,
            isTest = false,
        )
        scheduleInstance(instance, canScheduleExact())
    }

    private fun canScheduleExact(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

    private fun scheduleInstance(instance: ScheduledAlarmInstance, exactPermitted: Boolean) {
        val triggerIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            putExtra(AlarmExtras.EXTRA_REQUEST_CODE, instance.requestCode)
            putExtra(AlarmExtras.EXTRA_TITLE, instance.title)
            putExtra(AlarmExtras.EXTRA_SUBTITLE, instance.subtitle)
            putExtra(AlarmExtras.EXTRA_ALARM_TYPE, instance.alarmType.name)
            putExtra(AlarmExtras.EXTRA_SOUND_SOURCE, instance.soundSource.name)
            putExtra(AlarmExtras.EXTRA_CUSTOM_URI, instance.customSoundUri)
            putExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, instance.snoozeMinutes)
            putExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, instance.gradualVolume)
            putExtra(AlarmExtras.EXTRA_VIBRATE, instance.vibrate)
            putExtra(AlarmExtras.EXTRA_IS_TEST, instance.isTest)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            instance.requestCode,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (!exactPermitted) {
            // Safe fallback if user has not granted SCHEDULE_EXACT_ALARM yet on Android 14+
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                instance.triggerAtMillis,
                pendingIntent,
            )
            return
        }

        try {
            if (instance.alarmType == AlarmType.FULL_SCREEN_ALARM) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    instance.requestCode,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(instance.triggerAtMillis, showIntent),
                    pendingIntent,
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    instance.triggerAtMillis,
                    pendingIntent,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                instance.triggerAtMillis,
                pendingIntent,
            )
        }
    }

    private fun cancelRequestCode(requestCode: Int) {
        val intent = Intent(context, AlarmTriggerReceiver::class.java)
        val existing = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }
}
