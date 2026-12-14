package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmHealthSnapshot
import com.example.alarm.OemFamily

@Composable
fun AlarmHealthScreen(
    health: AlarmHealthSnapshot?,
    onBack: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    BackHandler(onBack = onBack)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onRefreshStatus()
    }

    val orderedOems = buildList {
        val detected = health?.detectedOem ?: OemFamily.GENERIC
        add(detected)
        OemFamily.entries.filter { it != detected }.forEach { add(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("alarm_health_screen_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "health_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("alarm_health_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri",
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.alarm_health_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Cihaz: ${health?.manufacturerName ?: "Android"} · Durum: ${health?.scoreCount ?: 0}/4",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "check_exact") {
                HealthCheckCard(
                    title = "1. Kesin Alarm İzni (SCHEDULE_EXACT_ALARM)",
                    description = "Android 14+ sürümlerinde varsayılan olarak kapalıdır. Vakit alarmlarının Doze modunda tam dakikasında çalması için gereklidir.",
                    isOk = health?.canScheduleExactAlarms == true,
                    actionLabel = "Kesin Alarm Ayarını Aç",
                    tag = "health_exact_alarm_button",
                    onAction = { openExactAlarmSettings(context) },
                )
            }

            item(key = "check_notif") {
                HealthCheckCard(
                    title = "2. Bildirim İzni (POST_NOTIFICATIONS)",
                    description = "Android 13+ cihazlarda namaz bildirimlerinin ve alarm kontrollerinin görünmesi için gereklidir.",
                    isOk = health?.hasNotificationPermission == true,
                    actionLabel = "Bildirim İzni Ver",
                    tag = "health_notif_button",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppNotificationSettings(context)
                        }
                    },
                )
            }

            item(key = "check_fullscreen") {
                HealthCheckCard(
                    title = "3. Tam Ekran Alarm İzni (USE_FULL_SCREEN_INTENT)",
                    description = "Ekran kilitliyken alarm penceresinin tam ekran açılmasını sağlar. Kapalıysa uygulama normal yüksek öncelikli bildirime düşer.",
                    isOk = health?.canUseFullScreenIntent == true,
                    actionLabel = "Tam Ekran Alarm Ayarını Aç",
                    tag = "health_fullscreen_button",
                    onAction = { openFullScreenIntentSettings(context) },
                )
            }

            item(key = "check_battery") {
                HealthCheckCard(
                    title = "4. Pil Optimizasyonu Muafiyeti",
                    description = "Telefon uzun süre uyku (Doze) modundayken alarm servisinin arka planda kapatılmasını önler.",
                    isOk = health?.isIgnoringBatteryOptimizations == true,
                    actionLabel = "Pil Ayarlarını Aç",
                    tag = "health_battery_button",
                    onAction = { openBatterySettings(context) },
                )
            }

            item(key = "oem_heading") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryAlert,
                        contentDescription = null,
                        tint = colorScheme.primary,
                    )
                    Text(
                        text = "Üreticiye Özel Pil ve Arka Plan Yönergeleri",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            items(items = orderedOems, key = { it.name }) { oem ->
                val isDetected = oem == health?.detectedOem
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDetected) colorScheme.primaryContainer.copy(alpha = 0.55f) else colorScheme.surface,
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isDetected) colorScheme.primary.copy(alpha = 0.45f) else colorScheme.outline.copy(alpha = 0.3f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isDetected) "${oem.displayName} (Cihazınız)" else oem.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        oem.steps.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            item(key = "refresh_health_button") {
                OutlinedButton(
                    onClick = onRefreshStatus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("health_recheck_button"),
                ) {
                    Text("İzin Durumunu Yeniden Denetle")
                }
            }
        }
    }
}

@Composable
private fun HealthCheckCard(
    title: String,
    description: String,
    isOk: Boolean,
    actionLabel: String,
    tag: String,
    onAction: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isOk) colorScheme.tertiary.copy(alpha = 0.45f) else colorScheme.primary.copy(alpha = 0.5f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = if (isOk) "Açık" else "Eksik",
                    tint = if (isOk) colorScheme.tertiary else colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
            if (!isOk) {
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(tag),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

private fun openExactAlarmSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
    runCatching { context.startActivity(intent) }
}

private fun openFullScreenIntentSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    } else {
        openAppDetailsIntent(context)
    }
    runCatching { context.startActivity(intent) }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(intent) }
}

private fun openBatterySettings(context: Context) {
    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching { context.startActivity(openAppDetailsIntent(context)) }
    }
}

private fun openAppDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
    }
