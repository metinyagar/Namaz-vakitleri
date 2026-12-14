package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.data.local.entity.EidTimeEntity
import com.example.data.local.entity.ReligiousDayEntity
import com.example.domain.PrayerCountdownCalculator
import com.example.ui.MainUiState
import java.time.LocalDate

@Composable
fun CalendarScreen(
    uiState: MainUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val todayIso = LocalDate.now().toString()
    val hasRamadanDays = uiState.monthDays.any { it.hijriMonth == 9 }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("calendar_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "calendar_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.calendar_imsakiye_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = colorScheme.onBackground,
                            )
                        }
                        TextButton(
                            onClick = onJumpToday,
                            modifier = Modifier.testTag("calendar_jump_today_button"),
                        ) {
                            Text("Bugün")
                        }
                    }

                    // Month navigator
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(
                                onClick = onPrevMonth,
                                modifier = Modifier.testTag("calendar_prev_month_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.cd_prev_month),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = PrayerCountdownCalculator.formatMonthYearTr(uiState.selectedMonth),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colorScheme.onSurface,
                                    modifier = Modifier.testTag("calendar_month_label"),
                                )
                                if (hasRamadanDays) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colorScheme.primaryContainer,
                                        modifier = Modifier.padding(top = 4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.calendar_ramadan_badge),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = onNextMonth,
                                modifier = Modifier.testTag("calendar_next_month_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.cd_next_month),
                                )
                            }
                        }
                    }

                    if (uiState.dataSourceType.isEstimatedFallback) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    RoundedCornerShape(12.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.estimated_warning_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            // Table Header
            item(key = "table_header") {
                Card(
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TableCellHeader("Gün", modifier = Modifier.weight(1.2f), alignStart = true)
                        TableCellHeader("İms", modifier = Modifier.weight(1f))
                        TableCellHeader("Gün", modifier = Modifier.weight(1f))
                        TableCellHeader("Öğl", modifier = Modifier.weight(1f))
                        TableCellHeader("İkn", modifier = Modifier.weight(1f))
                        TableCellHeader("Akş", modifier = Modifier.weight(1f))
                        TableCellHeader("Yat", modifier = Modifier.weight(1f))
                    }
                }
            }

            // Monthly Rows
            items(items = uiState.monthDays, key = { it.date }) { day ->
                MonthlyDayRow(day = day, isToday = day.date == todayIso)
            }

            // Eid Prayer Times Card
            item(key = "eid_card") {
                EidTimesSectionCard(eidTimes = uiState.eidTimes)
            }

            // Religious Days Card
            item(key = "religious_days_card") {
                ReligiousDaysSectionCard(
                    year = uiState.selectedMonth.year,
                    days = uiState.religiousDays,
                )
            }
        }
    }
}

@Composable
private fun TableCellHeader(text: String, modifier: Modifier, alignStart: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun MonthlyDayRow(day: DailyPrayerTimeEntity, isToday: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    val dayNumber = day.date.takeLast(2).trimStart('0').ifEmpty { day.date.takeLast(2) }
    val bgColor = if (isToday) colorScheme.primaryContainer.copy(alpha = 0.72f) else colorScheme.surface
    val fgColor = if (isToday) colorScheme.onPrimaryContainer else colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = if (isToday) BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.5f)) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1.2f)) {
                Text(
                    text = dayNumber,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold,
                    color = fgColor,
                )
                if (day.hijriDay != null) {
                    Text(
                        text = "${day.hijriDay}H",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
            TimeCell(day.imsak, fgColor, Modifier.weight(1f))
            TimeCell(day.gunes, fgColor, Modifier.weight(1f))
            TimeCell(day.ogle, fgColor, Modifier.weight(1f))
            TimeCell(day.ikindi, fgColor, Modifier.weight(1f))
            TimeCell(day.aksam, fgColor, Modifier.weight(1f))
            TimeCell(day.yatsi, fgColor, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TimeCell(value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Text(
        text = value,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun EidTimesSectionCard(eidTimes: EidTimeEntity?) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("eid_times_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Celebration,
                    contentDescription = null,
                    tint = colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.calendar_eid_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                )
            }

            if (eidTimes == null || (eidTimes.ramadanEidTime == null && eidTimes.sacrificeEidTime == null)) {
                Text(
                    text = stringResource(R.string.calendar_eid_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            } else {
                eidTimes.ramadanEidTime?.let { time ->
                    EidRow(
                        label = stringResource(R.string.calendar_eid_ramadan),
                        date = eidTimes.ramadanEidDate.orEmpty(),
                        time = time,
                    )
                }
                eidTimes.sacrificeEidTime?.let { time ->
                    HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.2f))
                    EidRow(
                        label = stringResource(R.string.calendar_eid_sacrifice),
                        date = eidTimes.sacrificeEidDate.orEmpty(),
                        time = time,
                    )
                }
            }
        }
    }
}

@Composable
private fun EidRow(label: String, date: String, time: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (date.isNotBlank()) {
                Text(text = date, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            text = time,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ReligiousDaysSectionCard(year: Int, days: List<ReligiousDayEntity>) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("religious_days_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.EventNote,
                    contentDescription = null,
                    tint = colorScheme.primary,
                )
                Text(
                    text = "${stringResource(R.string.calendar_religious_title)} ($year)",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                )
            }

            if (days.isEmpty()) {
                Text(
                    text = stringResource(R.string.calendar_religious_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            } else {
                days.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.2f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = item.hijriDate,
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = item.date,
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
