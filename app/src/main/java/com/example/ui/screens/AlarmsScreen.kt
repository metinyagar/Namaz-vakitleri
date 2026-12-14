package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.ActiveAlarmPlayback
import com.example.alarm.AlarmHealthSnapshot
import com.example.alarm.AlarmScheduleCalculator
import com.example.alarm.AlarmSoundSource
import com.example.alarm.AlarmType
import com.example.alarm.FridayReminderRule
import com.example.alarm.PendingTestAlarm
import com.example.alarm.PrayerAlarmRule
import com.example.domain.PrayerSlot
import com.example.ui.AlarmUiState
import java.time.DayOfWeek
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmsScreen(
    uiState: AlarmUiState,
    onTogglePrayer: (PrayerSlot, Boolean) -> Unit,
    onSavePrayerRule: (PrayerAlarmRule) -> Unit,
    onUpdateFridayReminder: (FridayReminderRule) -> Unit,
    onTestAlarmOneMinute: () -> Unit,
    onCancelTestAlarm: () -> Unit,
    onDismissActiveAlarm: () -> Unit,
    onSnoozeActiveAlarm: () -> Unit,
    onSyncPendingTestAlarm: () -> Unit = {},
    onOpenAlarmHealth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var editingSlot by remember { mutableStateOf<PrayerSlot?>(null) }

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
                .testTag("alarms_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Alarm Health Summary Card
            item(key = "health_summary") {
                AlarmHealthSummaryBanner(
                    health = uiState.health,
                    onClick = onOpenAlarmHealth,
                )
            }

            // 2. 1-Minute Test Alarm Card
            item(key = "test_alarm_card") {
                TestAlarmCard(
                    pendingTestAlarm = uiState.pendingTestAlarm,
                    activeAlarm = uiState.activeAlarm,
                    onStartTest = onTestAlarmOneMinute,
                    onCancelTest = onCancelTestAlarm,
                    onDismissActive = onDismissActiveAlarm,
                    onSnoozeActive = onSnoozeActiveAlarm,
                    onSyncPending = onSyncPendingTestAlarm,
                )
            }

            // 3. Per-Prayer Alarm Rules (6 slots)
            items(items = PrayerSlot.entries, key = { it.name }) { slot ->
                val rule = uiState.settings.ruleFor(slot)
                val nextLabel = uiState.nextTriggerLabels[AlarmScheduleCalculator.requestCodeFor(slot)]
                PrayerAlarmRuleCard(
                    rule = rule,
                    nextTriggerLabel = nextLabel,
                    onToggle = { enabled -> onTogglePrayer(slot, enabled) },
                    onEdit = { editingSlot = slot },
                )
            }

            // 4. Friday Reminder Card
            item(key = "friday_reminder") {
                FridayReminderCard(
                    rule = uiState.settings.fridayReminder,
                    nextTriggerLabel = uiState.nextTriggerLabels[AlarmScheduleCalculator.REQUEST_CODE_FRIDAY],
                    onUpdate = onUpdateFridayReminder,
                )
            }
        }
    }

    val activeEditSlot = editingSlot
    if (activeEditSlot != null) {
        val currentRule = uiState.settings.ruleFor(activeEditSlot)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingSlot = null },
            sheetState = sheetState,
            containerColor = colorScheme.surface,
        ) {
            PrayerAlarmEditorSheet(
                initialRule = currentRule,
                onSave = { updated ->
                    onSavePrayerRule(updated)
                    editingSlot = null
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestAlarmCard(
    pendingTestAlarm: PendingTestAlarm?,
    activeAlarm: ActiveAlarmPlayback?,
    onStartTest: () -> Unit,
    onCancelTest: () -> Unit,
    onDismissActive: () -> Unit,
    onSnoozeActive: () -> Unit,
    onSyncPending: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var nowMillis by remember(pendingTestAlarm?.triggerAtMillis) {
        mutableLongStateOf(System.currentTimeMillis())
    }

    LaunchedEffect(pendingTestAlarm?.triggerAtMillis) {
        val target = pendingTestAlarm?.triggerAtMillis ?: return@LaunchedEffect
        while (true) {
            val current = System.currentTimeMillis()
            nowMillis = current
            if (current > target + 3_000L) {
                onSyncPending()
                break
            }
            delay(1_000L)
        }
    }

    val containerColor = when {
        activeAlarm != null -> colorScheme.errorContainer.copy(alpha = 0.45f)
        pendingTestAlarm != null -> colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> colorScheme.surface
    }
    val borderColor = when {
        activeAlarm != null -> colorScheme.error.copy(alpha = 0.65f)
        pendingTestAlarm != null -> colorScheme.primary.copy(alpha = 0.55f)
        else -> colorScheme.outline.copy(alpha = 0.35f)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.testTag("test_alarm_card"),
    ) {
        when {
            activeAlarm != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${activeAlarm.title} Çalıyor",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = activeAlarm.subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onDismissActive,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.error,
                                contentColor = colorScheme.onError,
                            ),
                            modifier = Modifier.testTag("test_alarm_stop_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AlarmOff,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                            Text(stringResource(R.string.alarm_stop_cta))
                        }
                        OutlinedButton(
                            onClick = onSnoozeActive,
                            modifier = Modifier.testTag("test_alarm_snooze_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Snooze,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                            Text("Ertele (+${activeAlarm.snoozeMinutes} dk)")
                        }
                    }
                }
            }
            pendingTestAlarm != null -> {
                val remainingSec = ((pendingTestAlarm.triggerAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Test Alarmı Kurulu · ${pendingTestAlarm.formattedTime}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = if (remainingSec > 0) {
                                    "$remainingSec sn sonra çalacak. Ekranı kilitleyip test edebilir veya iptal edebilirsiniz."
                                } else {
                                    "Test alarmı başlatılıyor…"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelTest,
                            modifier = Modifier.testTag("cancel_test_alarm_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                            Text(stringResource(R.string.alarm_test_cancel_cta))
                        }
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.alarm_test_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.alarm_test_desc),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = onStartTest,
                        modifier = Modifier.testTag("test_alarm_1min_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(18.dp),
                        )
                        Text(stringResource(R.string.alarm_test_cta))
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmHealthSummaryBanner(
    health: AlarmHealthSnapshot?,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val ready = health?.allCriticalReady == true
    val bgColor = if (ready) colorScheme.tertiaryContainer.copy(alpha = 0.7f) else colorScheme.primaryContainer
    val fgColor = if (ready) colorScheme.onTertiaryContainer else colorScheme.onPrimaryContainer

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("alarm_health_banner"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (ready) Icons.Rounded.HealthAndSafety else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(28.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.alarm_health_title) +
                        if (health != null) " · ${health.scoreCount}/4" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = fgColor,
                )
                Text(
                    text = if (ready) {
                        "Kritik alarm izinleri açık. Pil ve üretici yönergelerini inceleyin."
                    } else {
                        "Kesin alarm veya bildirim izni eksik. Düzenlemek için dokunun."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor.copy(alpha = 0.9f),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Alarm sağlığı ekranını aç",
                tint = fgColor,
            )
        }
    }
}

@Composable
private fun PrayerAlarmRuleCard(
    rule: PrayerAlarmRule,
    nextTriggerLabel: String?,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("alarm_card_${rule.slot.name.lowercase()}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (rule.enabled) colorScheme.surface else colorScheme.surface.copy(alpha = 0.65f),
        ),
        border = BorderStroke(
            1.dp,
            if (rule.enabled) colorScheme.primary.copy(alpha = 0.45f) else colorScheme.outline.copy(alpha = 0.25f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = when (rule.type) {
                        AlarmType.SILENT_NOTIFICATION -> Icons.Rounded.NotificationsOff
                        AlarmType.SOUND_NOTIFICATION -> Icons.Rounded.NotificationsActive
                        AlarmType.FULL_SCREEN_ALARM -> Icons.Rounded.Alarm
                    },
                    contentDescription = null,
                    tint = if (rule.enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = rule.slot.displayNameTr,
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "${rule.offsetSummaryTr()} · ${rule.type.labelTr}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                    if (rule.enabled && !nextTriggerLabel.isNullOrBlank()) {
                        Text(
                            text = "Sıradaki: $nextTriggerLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.primary,
                        )
                    }
                }
            }

            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("alarm_switch_${rule.slot.name.lowercase()}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FridayReminderCard(
    rule: FridayReminderRule,
    nextTriggerLabel: String?,
    onUpdate: (FridayReminderRule) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friday_reminder_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.alarm_friday_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (rule.enabled && !nextTriggerLabel.isNullOrBlank()) {
                                "Sıradaki: $nextTriggerLabel"
                            } else {
                                "Cuma günleri öğleden ${rule.minutesBeforeOgle} dk önce"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { onUpdate(rule.copy(enabled = it)) },
                    modifier = Modifier.testTag("friday_reminder_switch"),
                )
            }

            if (rule.enabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(30, 45, 60, 90).forEach { mins ->
                        FilterChip(
                            selected = rule.minutesBeforeOgle == mins,
                            onClick = { onUpdate(rule.copy(minutesBeforeOgle = mins)) },
                            label = { Text("$mins dk önce") },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrayerAlarmEditorSheet(
    initialRule: PrayerAlarmRule,
    onSave: (PrayerAlarmRule) -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    var draft by remember(initialRule) { mutableStateOf(initialRule) }

    // Zero-permission Storage Access Framework audio picker (Google Play compliant)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val displayName = resolveDocumentName(context, uri) ?: "Seçili ses dosyası"
            draft = draft.copy(
                soundSource = AlarmSoundSource.CUSTOM_FILE,
                customSoundUri = uri.toString(),
                customSoundLabel = displayName,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "${draft.slot.displayNameTr} Alarm Ayarları",
            style = MaterialTheme.typography.headlineSmall,
            color = colorScheme.onSurface,
        )

        // Offset adjuster (-90 .. +60 minutes)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Vakit Ofseti (${draft.offsetSummaryTr()})", style = MaterialTheme.typography.titleMedium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(
                    onClick = {
                        draft = draft.copy(
                            offsetMinutes = (draft.offsetMinutes - 5).coerceAtLeast(PrayerAlarmRule.MIN_OFFSET_MINUTES),
                        )
                    },
                    modifier = Modifier.testTag("offset_minus_button"),
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "5 dakika azalt")
                }
                Text(
                    text = "${draft.offsetMinutes} dk",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = {
                        draft = draft.copy(
                            offsetMinutes = (draft.offsetMinutes + 5).coerceAtMost(PrayerAlarmRule.MAX_OFFSET_MINUTES),
                        )
                    },
                    modifier = Modifier.testTag("offset_plus_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "5 dakika artır")
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(-45, -30, -15, 0, 15).forEach { preset ->
                    FilterChip(
                        selected = draft.offsetMinutes == preset,
                        onClick = { draft = draft.copy(offsetMinutes = preset) },
                        label = {
                            Text(
                                when {
                                    preset == 0 -> "Tam vakit"
                                    preset < 0 -> "${-preset} dk önce"
                                    else -> "$preset dk sonra"
                                },
                            )
                        },
                    )
                }
            }
        }

        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.25f))

        // Alarm type
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Uyarı Türü", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AlarmType.entries.forEach { type ->
                    FilterChip(
                        selected = draft.type == type,
                        onClick = { draft = draft.copy(type = type) },
                        label = { Text(type.labelTr) },
                    )
                }
            }
        }

        // Weekday selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Haftanın Günleri", style = MaterialTheme.typography.titleMedium)
            val dayLabels = listOf(
                DayOfWeek.MONDAY to "Pt",
                DayOfWeek.TUESDAY to "Sa",
                DayOfWeek.WEDNESDAY to "Ça",
                DayOfWeek.THURSDAY to "Pe",
                DayOfWeek.FRIDAY to "Cu",
                DayOfWeek.SATURDAY to "Ct",
                DayOfWeek.SUNDAY to "Pz",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                dayLabels.forEach { (day, short) ->
                    val active = draft.isDayEnabled(day)
                    Surface(
                        shape = CircleShape,
                        color = if (active) colorScheme.primary else colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { draft = draft.toggleDay(day) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = short,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Sound source
        if (draft.type != AlarmType.SILENT_NOTIFICATION) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ses Kaynağı", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = draft.soundSource == AlarmSoundSource.SYSTEM_ALARM,
                        onClick = { draft = draft.copy(soundSource = AlarmSoundSource.SYSTEM_ALARM) },
                        label = { Text(AlarmSoundSource.SYSTEM_ALARM.labelTr) },
                    )
                    FilterChip(
                        selected = draft.soundSource == AlarmSoundSource.SYSTEM_NOTIFICATION,
                        onClick = { draft = draft.copy(soundSource = AlarmSoundSource.SYSTEM_NOTIFICATION) },
                        label = { Text(AlarmSoundSource.SYSTEM_NOTIFICATION.labelTr) },
                    )
                }
                OutlinedButton(
                    onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(
                        if (draft.soundSource == AlarmSoundSource.CUSTOM_FILE && !draft.customSoundLabel.isNullOrBlank()) {
                            "Dosya: ${draft.customSoundLabel}"
                        } else {
                            "Cihazdan Ses Dosyası Seç"
                        },
                    )
                }
            }
        }

        // Snooze + Gradual Volume + Vibrate
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Erteleme Süresi", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15).forEach { mins ->
                    FilterChip(
                        selected = draft.snoozeMinutes == mins,
                        onClick = { draft = draft.copy(snoozeMinutes = mins) },
                        label = { Text("$mins dk") },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Kademeli Ses Artışı", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = draft.gradualVolume,
                    onCheckedChange = { draft = draft.copy(gradualVolume = it) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Titreşim", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = draft.vibrate,
                    onCheckedChange = { draft = draft.copy(vibrate = it) },
                )
            }
        }

        Button(
            onClick = { onSave(draft.copy(enabled = true)) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_alarm_rule_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text("Kaydet ve Etkinleştir")
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun resolveDocumentName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
