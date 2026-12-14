package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ibadet.KazaPrayerType
import com.example.ibadet.KazaReducer
import com.example.ibadet.KazaState

@Composable
fun KazaTrackerView(
    state: KazaState,
    canUndo: Boolean,
    lastUndoLabel: String?,
    onAdjust: (KazaPrayerType, Int) -> Unit,
    onSetDirect: (KazaPrayerType, Int) -> Unit,
    onAddBulk: (days: Int, months: Int, years: Int) -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var showBulkDialog by rememberSaveable { mutableStateOf(false) }
    var editingSlotKey by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("kaza_tracker_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Total summary hero card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
            border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Toplam Kalan Kaza",
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "${state.totalRemaining} vakit",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("kaza_total_remaining"),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Bugün Kılınan",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Text(
                            text = "${state.completedToday}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                        )
                    }
                }

                if (!state.lastUpdatedDateIso.isNullOrBlank()) {
                    Text(
                        text = "Son güncelleme: ${state.lastUpdatedDateIso}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }

                Button(
                    onClick = { showBulkDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kaza_bulk_add_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text("Toplu Ekle (Gün / Ay / Yıl)")
                }
            }
        }

        // Undo banner after last change
        if (canUndo && !lastUndoLabel.isNullOrBlank()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = lastUndoLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = onUndo,
                        modifier = Modifier.testTag("kaza_undo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(16.dp),
                        )
                        Text("Geri Al")
                    }
                }
            }
        }

        // Six prayer category cards
        KazaPrayerType.entries.forEach { prayerType ->
            val count = state.countOf(prayerType)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("kaza_row_${prayerType.key}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { editingSlotKey = prayerType.key },
                    ) {
                        Text(
                            text = prayerType.labelTr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "Düzenlemek için sayıya dokunun",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledIconButton(
                            onClick = { onAdjust(prayerType, -1) },
                            enabled = count > 0,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("kaza_minus_${prayerType.key}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "${prayerType.labelTr} kazasını 1 azalt",
                            )
                        }

                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .clickable { editingSlotKey = prayerType.key }
                                .padding(horizontal = 6.dp)
                                .testTag("kaza_count_${prayerType.key}"),
                        )

                        FilledTonalIconButton(
                            onClick = { onAdjust(prayerType, +1) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("kaza_plus_${prayerType.key}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "${prayerType.labelTr} kazasına 1 ekle",
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.kaza_privacy_note),
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (showBulkDialog) {
        BulkAddKazaDialog(
            onDismiss = { showBulkDialog = false },
            onConfirm = { d, m, y ->
                onAddBulk(d, m, y)
                showBulkDialog = false
            },
        )
    }

    val activeEditSlot = editingSlotKey?.let { key ->
        KazaPrayerType.entries.firstOrNull { it.key == key }
    }
    if (activeEditSlot != null) {
        DirectEditKazaDialog(
            prayerType = activeEditSlot,
            currentCount = state.countOf(activeEditSlot),
            onDismiss = { editingSlotKey = null },
            onConfirm = { newVal ->
                onSetDirect(activeEditSlot, newVal)
                editingSlotKey = null
            },
        )
    }
}

@Composable
private fun BulkAddKazaDialog(
    onDismiss: () -> Unit,
    onConfirm: (days: Int, months: Int, years: Int) -> Unit,
) {
    var yearsText by rememberSaveable { mutableStateOf("") }
    var monthsText by rememberSaveable { mutableStateOf("") }
    var daysText by rememberSaveable { mutableStateOf("") }

    val y = yearsText.toIntOrNull() ?: 0
    val m = monthsText.toIntOrNull() ?: 0
    val d = daysText.toIntOrNull() ?: 0
    val previewPerPrayer = KazaReducer.computeBulkDays(d, m, y)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Toplu Kaza Namazı Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Girdiğiniz süre kadar (1 ay = 30 gün, 1 yıl = 365 gün) 6 vaktin tamamına borç eklenir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = yearsText,
                    onValueChange = { yearsText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Yıl") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = monthsText,
                    onValueChange = { monthsText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Ay") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { daysText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Gün") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (previewPerPrayer > 0) {
                    Text(
                        text = "Her 6 vakte +$previewPerPrayer (toplam +${previewPerPrayer * 6}) eklenecek.",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(d, m, y) },
                enabled = previewPerPrayer > 0,
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        },
    )
}

@Composable
private fun DirectEditKazaDialog(
    prayerType: KazaPrayerType,
    currentCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var valueText by rememberSaveable(prayerType.key) { mutableStateOf(currentCount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${prayerType.labelTr} Kazasını Düzenle") },
        text = {
            OutlinedTextField(
                value = valueText,
                onValueChange = { valueText = it.filter(Char::isDigit).take(6) },
                label = { Text("Kalan Adet") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(valueText.toIntOrNull() ?: 0) }) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        },
    )
}
