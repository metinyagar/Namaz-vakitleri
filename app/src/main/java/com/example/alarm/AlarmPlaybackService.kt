package com.example.alarm

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground mediaPlayback service that reliably plays alarm audio with optional
 * gradual volume ramp and vibration, plus Dismiss/Snooze notification actions.
 */
class AlarmPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var rampJob: Job? = null
    private var timeoutJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(AlarmExtras.EXTRA_TITLE) ?: "Namaz Vakti"
        val subtitle = intent?.getStringExtra(AlarmExtras.EXTRA_SUBTITLE) ?: "Vakit girdi"
        val snoozeMinutes = intent?.getIntExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, 10) ?: 10
        val soundSource = intent?.getStringExtra(AlarmExtras.EXTRA_SOUND_SOURCE)
            ?.let { name -> AlarmSoundSource.entries.firstOrNull { it.name == name } }
            ?: AlarmSoundSource.SYSTEM_ALARM
        val customUri = intent?.getStringExtra(AlarmExtras.EXTRA_CUSTOM_URI)
        val gradualVolume = intent?.getBooleanExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, true) ?: true
        val vibrate = intent?.getBooleanExtra(AlarmExtras.EXTRA_VIBRATE, true) ?: true
        val isTest = intent?.getBooleanExtra(AlarmExtras.EXTRA_IS_TEST, false) ?: false

        AlarmRuntimeState.onPlaybackStarted(
            ActiveAlarmPlayback(
                title = title,
                subtitle = subtitle,
                snoozeMinutes = snoozeMinutes,
                soundSource = soundSource,
                customSoundUri = customUri,
                gradualVolume = gradualVolume,
                vibrate = vibrate,
                isTest = isTest,
            ),
        )

        val notification = AlarmNotificationHelper.buildActiveAlarmNotification(
            context = this,
            title = title,
            subtitle = subtitle,
            snoozeMinutes = snoozeMinutes,
            soundSource = soundSource,
            customSoundUri = customUri,
            gradualVolume = gradualVolume,
            vibrate = vibrate,
        )

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            AlarmNotificationHelper.NOTIFICATION_ID_ACTIVE_ALARM,
            notification,
            fgsType,
        )

        startPlayback(
            uri = AlarmNotificationHelper.resolveSoundUri(soundSource, customUri),
            gradualVolume = gradualVolume,
        )
        if (vibrate) {
            startVibration()
        }

        // Safety auto-stop after 3 minutes so an unattended phone never drains battery
        timeoutJob?.cancel()
        timeoutJob = serviceScope.launch {
            delay(AUTO_STOP_TIMEOUT_MS)
            stopAlarmAndSelf()
        }

        return START_NOT_STICKY
    }

    private fun startPlayback(uri: Uri, gradualVolume: Boolean) {
        releasePlayer()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val player = tryPreparePlayer(uri, attributes)
            ?: tryPreparePlayer(AlarmNotificationHelper.defaultAlarmUri(), attributes)
            ?: return

        mediaPlayer = player
        player.isLooping = true
        val initialVolume = if (gradualVolume) 0.15f else 1.0f
        player.setVolume(initialVolume, initialVolume)
        player.start()

        if (gradualVolume) {
            rampJob?.cancel()
            rampJob = serviceScope.launch {
                val steps = 17
                val stepDelayMs = 900L
                for (step in 1..steps) {
                    if (!isActive) break
                    delay(stepDelayMs)
                    val vol = (0.15f + (0.85f * step / steps)).coerceAtMost(1.0f)
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                }
            }
        }
    }

    private fun tryPreparePlayer(uri: Uri, attributes: AudioAttributes): MediaPlayer? {
        return runCatching {
            MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(this@AlarmPlaybackService, uri)
                prepare()
            }
        }.getOrNull()
    }

    private fun startVibration() {
        stopVibration()
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = vib
        if (vib.hasVibrator()) {
            val pattern = longArrayOf(0L, 600L, 450L, 600L, 900L)
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopVibration() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun releasePlayer() {
        rampJob?.cancel()
        rampJob = null
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopAlarmAndSelf() {
        timeoutJob?.cancel()
        releasePlayer()
        stopVibration()
        AlarmRuntimeState.onPlaybackStopped()
        (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
            ?.cancel(AlarmNotificationHelper.NOTIFICATION_ID_ACTIVE_ALARM)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        timeoutJob?.cancel()
        releasePlayer()
        stopVibration()
        AlarmRuntimeState.onPlaybackStopped()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.alarm.ACTION_STOP_PLAYBACK"
        private const val AUTO_STOP_TIMEOUT_MS = 3 * 60 * 1000L

        fun stop(context: Context) {
            AlarmRuntimeState.onPlaybackStopped()
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.cancel(AlarmNotificationHelper.NOTIFICATION_ID_ACTIVE_ALARM)
            context.stopService(Intent(context, AlarmPlaybackService::class.java))
        }
    }
}
