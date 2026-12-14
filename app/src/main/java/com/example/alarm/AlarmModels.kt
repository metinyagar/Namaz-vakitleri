package com.example.alarm

import com.example.domain.PrayerSlot
import com.squareup.moshi.JsonClass
import java.time.DayOfWeek

enum class AlarmType(val labelTr: String) {
    SILENT_NOTIFICATION("Sessiz bildirim"),
    SOUND_NOTIFICATION("Sesli bildirim"),
    FULL_SCREEN_ALARM("Tam ekran alarm"),
}

enum class AlarmSoundSource(val labelTr: String) {
    SYSTEM_ALARM("Sistem alarm sesi"),
    SYSTEM_NOTIFICATION("Sistem bildirim sesi"),
    CUSTOM_FILE("Seçili ses dosyası"),
}

@JsonClass(generateAdapter = true)
data class PrayerAlarmRule(
    val slotName: String,
    val enabled: Boolean = false,
    /** Negative = before prayer (e.g. -45 for Sahur), Positive = after prayer */
    val offsetMinutes: Int = 0,
    val type: AlarmType = AlarmType.SOUND_NOTIFICATION,
    /** 7-bit mask: bit 0 = Monday .. bit 6 = Sunday; 127 = every day */
    val daysMask: Int = ALL_DAYS_MASK,
    val soundSource: AlarmSoundSource = AlarmSoundSource.SYSTEM_ALARM,
    val customSoundUri: String? = null,
    val customSoundLabel: String? = null,
    val snoozeMinutes: Int = 10,
    val gradualVolume: Boolean = true,
    val vibrate: Boolean = true,
) {
    val slot: PrayerSlot
        get() = PrayerSlot.entries.firstOrNull { it.name == slotName } ?: PrayerSlot.IMSAK

    fun isDayEnabled(dayOfWeek: DayOfWeek): Boolean {
        val bit = 1 shl (dayOfWeek.value - 1)
        return (daysMask and bit) != 0
    }

    fun toggleDay(dayOfWeek: DayOfWeek): PrayerAlarmRule {
        val bit = 1 shl (dayOfWeek.value - 1)
        val nextMask = daysMask xor bit
        // Prevent completely empty week mask while enabled
        return if (nextMask == 0) this else copy(daysMask = nextMask)
    }

    fun offsetSummaryTr(): String = when {
        offsetMinutes == 0 -> "Tam vaktinde"
        offsetMinutes < 0 -> "${-offsetMinutes} dk önce"
        else -> "$offsetMinutes dk sonra"
    }

    companion object {
        const val ALL_DAYS_MASK = 0b1111111
        const val MIN_OFFSET_MINUTES = -90
        const val MAX_OFFSET_MINUTES = 60

        fun defaultFor(slot: PrayerSlot): PrayerAlarmRule = PrayerAlarmRule(
            slotName = slot.name,
            enabled = false,
            offsetMinutes = when (slot) {
                PrayerSlot.IMSAK -> 0
                PrayerSlot.GUNES -> -30
                else -> 0
            },
            type = if (slot == PrayerSlot.IMSAK || slot == PrayerSlot.GUNES) {
                AlarmType.FULL_SCREEN_ALARM
            } else {
                AlarmType.SOUND_NOTIFICATION
            },
        )
    }
}

@JsonClass(generateAdapter = true)
data class FridayReminderRule(
    val enabled: Boolean = false,
    /** Minutes before Friday Öğle prayer (default 45 min before) */
    val minutesBeforeOgle: Int = 45,
    val type: AlarmType = AlarmType.SOUND_NOTIFICATION,
    val soundSource: AlarmSoundSource = AlarmSoundSource.SYSTEM_NOTIFICATION,
    val customSoundUri: String? = null,
    val customSoundLabel: String? = null,
    val snoozeMinutes: Int = 10,
    val gradualVolume: Boolean = false,
    val vibrate: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class AlarmSettingsState(
    val rules: List<PrayerAlarmRule> = PrayerSlot.entries.map { PrayerAlarmRule.defaultFor(it) },
    val fridayReminder: FridayReminderRule = FridayReminderRule(),
) {
    fun ruleFor(slot: PrayerSlot): PrayerAlarmRule =
        rules.firstOrNull { it.slotName == slot.name } ?: PrayerAlarmRule.defaultFor(slot)

    fun withUpdatedRule(updated: PrayerAlarmRule): AlarmSettingsState {
        val updatedList = PrayerSlot.entries.map { slot ->
            if (slot.name == updated.slotName) updated else ruleFor(slot)
        }
        return copy(rules = updatedList)
    }
}
