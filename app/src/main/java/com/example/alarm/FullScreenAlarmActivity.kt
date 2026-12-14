package com.example.alarm

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.NamazVaktiTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class FullScreenAlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLockscreenDisplay()
        enableEdgeToEdge()

        val title = intent.getStringExtra(AlarmExtras.EXTRA_TITLE) ?: "Namaz Vakti"
        val subtitle = intent.getStringExtra(AlarmExtras.EXTRA_SUBTITLE) ?: "Vakit girdi"
        val snoozeMinutes = intent.getIntExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, 10)
        val soundSource = intent.getStringExtra(AlarmExtras.EXTRA_SOUND_SOURCE)
            ?: AlarmSoundSource.SYSTEM_ALARM.name
        val customUri = intent.getStringExtra(AlarmExtras.EXTRA_CUSTOM_URI)
        val gradualVolume = intent.getBooleanExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, true)
        val vibrate = intent.getBooleanExtra(AlarmExtras.EXTRA_VIBRATE, true)
        val currentTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

        setContent {
            val activePlayback by AlarmRuntimeState.activePlayback.collectAsStateWithLifecycle()
            var sawActivePlayback by remember { mutableStateOf(false) }
            LaunchedEffect(activePlayback) {
                if (activePlayback != null) {
                    sawActivePlayback = true
                } else if (sawActivePlayback) {
                    finish()
                }
            }

            NamazVaktiTheme(darkTheme = true) {
                FullScreenAlarmContent(
                    timeText = currentTime,
                    title = title,
                    subtitle = subtitle,
                    snoozeMinutes = snoozeMinutes,
                    onDismiss = {
                        sendBroadcast(
                            Intent(this, AlarmActionReceiver::class.java).apply {
                                action = AlarmActionReceiver.ACTION_DISMISS
                            },
                        )
                        finish()
                    },
                    onSnooze = {
                        sendBroadcast(
                            Intent(this, AlarmActionReceiver::class.java).apply {
                                action = AlarmActionReceiver.ACTION_SNOOZE
                                putExtra(AlarmExtras.EXTRA_TITLE, title)
                                putExtra(AlarmExtras.EXTRA_SUBTITLE, subtitle)
                                putExtra(AlarmExtras.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                                putExtra(AlarmExtras.EXTRA_SOUND_SOURCE, soundSource)
                                putExtra(AlarmExtras.EXTRA_CUSTOM_URI, customUri)
                                putExtra(AlarmExtras.EXTRA_GRADUAL_VOLUME, gradualVolume)
                                putExtra(AlarmExtras.EXTRA_VIBRATE, vibrate)
                            },
                        )
                        finish()
                    },
                )
            }
        }
    }

    private fun enableLockscreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun FullScreenAlarmContent(
    timeText: String,
    title: String,
    subtitle: String,
    snoozeMinutes: Int,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.primaryContainer.copy(alpha = 0.45f),
                            colorScheme.background,
                            colorScheme.surface,
                        ),
                    ),
                )
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier
                            .padding(22.dp)
                            .size(44.dp),
                    )
                }

                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge,
                    color = colorScheme.onBackground,
                )

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colorScheme.primary,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("fullscreen_alarm_dismiss_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AlarmOff,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                    Text("Alarmı Kapat", style = MaterialTheme.typography.titleMedium)
                }

                OutlinedButton(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("fullscreen_alarm_snooze_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Snooze,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                    Text("Ertele (+$snoozeMinutes dk)", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
