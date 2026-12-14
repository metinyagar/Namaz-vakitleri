package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

object AlarmNotificationHelper {
    const val CHANNEL_SILENT = "namaz_vakti_silent_v1"
    const val CHANNEL_SOUND = "namaz_vakti_sound_v1"
    const val CHANNEL_FULLSCREEN_ALARM = "namaz_vakti_alarm_v1"

    const val NOTIFICATION_ID_ACTIVE_ALARM = 7001
    const val NOTIFICATION_ID_PRAYER_BASE = 7100

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val silentChannel = NotificationChannel(
            CHANNEL_SILENT,
            "Sessiz Namaz Bildirimleri",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Sessiz namaz vakti hatırlatma bildirimleri"
            setSound(null, null)
            enableVibration(false)
        }

        val soundChannel = NotificationChannel(
            CHANNEL_SOUND,
            "Sesli Namaz Bildirimleri",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Sesli ve titreşimli namaz vakti bildirimleri"
            val notifSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            setSound(
                notifSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_FULLSCREEN_ALARM,
            "Tam Ekran Namaz Alarmları",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Kilitli ekranda çalan namaz vakti ve sahur alarmları"
            // Audio & gradual volume ramp are played by AlarmPlaybackService via USAGE_ALARM
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }

        manager.createNotificationChannel(silentChannel)
        manager.createNotificationChannel(soundChannel)
        manager.createNotificationChannel(alarmChannel)
    }

    fun resolveSoundUri(soundSource: AlarmSoundSource, customUri: String?): Uri {
        return when (soundSource) {
            AlarmSoundSource.CUSTOM_FILE -> customUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
                ?: defaultAlarmUri()
            AlarmSoundSource.SYSTEM_NOTIFICATION ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: defaultAlarmUri()
            AlarmSoundSource.SYSTEM_ALARM -> defaultAlarmUri()
        }
    }

    fun defaultAlarmUri(): Uri =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

    fun buildSimplePrayerNotification(
        context: Context,
        title: String,
        subtitle: String,
        silent: Boolean,
        vibrate: Boolean,
    ): Notification {
        ensureChannels(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(
            context,
            if (silent) CHANNEL_SILENT else CHANNEL_SOUND,
        )
            .setSmallIcon(R.drawable.ic_stat_namaz_vakti)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setPriority(if (silent) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setSilent(silent)
            .apply {
                if (!silent && !vibrate) {
                    setVibrate(longArrayOf(0L))
                }
            }
            .setContentIntent(openAppIntent)
            .build()
    }

    fun buildActiveAlarmNotification(
        context: Context,
        title: String,
        subtitle: String,
        snoozeMinutes: Int,
        soundSource: AlarmSoundSource,
        customSoundUri: String?,
        gradualVolume: Boolean,
        vibrate: Boolean,
    ): Notification {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val fullScreenAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.canUseFullScreenIntent()
        } else {
            true
        }

        val fullScreenIntent = Intent(context, FullScreenAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmExtras.EXTRA_TITLE, title)
            putExtra(AlarmExtras.EXTRA_SUBTITLE, subtitle)
            putExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmExtras.EXTRA_SOUND_SOURCE, soundSource.name)
            putExtra(AlarmExtras.EXTRA_CUSTOM_URI, customSoundUri)
            putExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, gradualVolume)
            putExtra(AlarmExtras.EXTRA_VIBRATE, vibrate)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_ACTIVE_ALARM,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID_ACTIVE_ALARM + 1,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_DISMISS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID_ACTIVE_ALARM + 2,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_SNOOZE
                putExtra(AlarmExtras.EXTRA_TITLE, title)
                putExtra(AlarmExtras.EXTRA_SUBTITLE, subtitle)
                putExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                putExtra(AlarmExtras.EXTRA_SOUND_SOURCE, soundSource.name)
                putExtra(AlarmExtras.EXTRA_CUSTOM_URI, customSoundUri)
                putExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, gradualVolume)
                putExtra(AlarmExtras.EXTRA_VIBRATE, vibrate)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_FULLSCREEN_ALARM)
            .setSmallIcon(R.drawable.ic_stat_namaz_vakti)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(0, "Kapat", dismissPendingIntent)
            .addAction(0, "Ertele (+$snoozeMinutes dk)", snoozePendingIntent)

        // Android 14+ policy: attach full-screen intent ONLY when permitted; otherwise degrade cleanly to high-priority notification.
        if (fullScreenAllowed) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        return builder.build()
    }
}

object AlarmExtras {
    const val EXTRA_REQUEST_CODE = "extra_request_code"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_SUBTITLE = "extra_subtitle"
    const val EXTRA_ALARM_TYPE = "extra_alarm_type"
    const val EXTRA_SOUND_SOURCE = "extra_sound_source"
    const val EXTRA_CUSTOM_URI = "extra_custom_uri"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_GRADUAL_VOLUME = "extra_gradual_volume"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_IS_TEST = "extra_is_test"
}
