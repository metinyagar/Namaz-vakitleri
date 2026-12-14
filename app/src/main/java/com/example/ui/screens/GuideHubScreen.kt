package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.IlmihalEntryEntity
import com.example.ibadet.KazaPrayerType
import com.example.ui.GuideUiState
import com.example.ui.IbadetUiState

private enum class GuideSection(val labelTr: String, val icon: ImageVector) {
    QIBLA("Kıble", Icons.Rounded.Explore),
    NEARBY_MOSQUES("Yakındaki Camiler", Icons.Rounded.Mosque),
    ILMIHAL("İlmihal", Icons.AutoMirrored.Rounded.MenuBook),
    KAZA("Kaza", Icons.Rounded.FormatListNumbered),
    RELIGIOUS_DAYS("Dinî Günler", Icons.AutoMirrored.Rounded.EventNote),
}

@Composable
fun GuideHubScreen(
    uiState: GuideUiState,
    ibadetUiState: IbadetUiState,
    onSearchChanged: (String) -> Unit,
    onToggleBookmarksOnly: (Boolean) -> Unit,
    onToggleBookmark: (IlmihalEntryEntity) -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onOpenReader: (String) -> Unit,
    onCloseReader: () -> Unit,
    onImportPackJson: (String) -> Unit,
    onSelectMosqueRadius: (Int) -> Unit,
    onSearchNearbyMosques: (Double, Double, String) -> Unit,
    onSearchMosquesInCity: () -> Unit,
    onRetryMosqueSearch: () -> Unit,
    onMosqueLocationMessage: (String) -> Unit,
    onAdjustKaza: (KazaPrayerType, Int) -> Unit,
    onSetDirectKaza: (KazaPrayerType, Int) -> Unit,
    onAddBulkKaza: (Int, Int, Int) -> Unit,
    onUndoKaza: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedSection by rememberSaveable { mutableStateOf(GuideSection.QIBLA) }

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
                .testTag("guide_hub_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "section_selector") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("guide_section_switcher"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GuideSection.entries.forEach { section ->
                        FilterChip(
                            selected = selectedSection == section,
                            onClick = {
                                if (selectedSection != section) {
                                    onCloseReader()
                                    selectedSection = section
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = section.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = { Text(section.labelTr) },
                            modifier = Modifier.testTag("guide_tab_${section.name.lowercase()}"),
                        )
                    }
                }
            }

            item(key = "section_content") {
                when (selectedSection) {
                    GuideSection.QIBLA -> QiblaCompassView(
                        selectedCity = uiState.selectedCity,
                    )
                    GuideSection.NEARBY_MOSQUES -> NearbyMosquesView(
                        state = uiState.nearbyMosquesState,
                        radiusMeters = uiState.mosqueRadiusMeters,
                        selectedCity = uiState.selectedCity,
                        onSelectRadius = onSelectMosqueRadius,
                        onSearchByCoordinates = onSearchNearbyMosques,
                        onSearchInSelectedCity = onSearchMosquesInCity,
                        onRetryLastSearch = onRetryMosqueSearch,
                        onLocationMessage = onMosqueLocationMessage,
                    )
                    GuideSection.ILMIHAL -> IlmihalView(
                        uiState = uiState,
                        onSearchChanged = onSearchChanged,
                        onToggleBookmarksOnly = onToggleBookmarksOnly,
                        onToggleBookmark = onToggleBookmark,
                        onAdjustFontSize = onAdjustFontSize,
                        onOpenReader = onOpenReader,
                        onCloseReader = onCloseReader,
                        onImportPackJson = onImportPackJson,
                    )
                    GuideSection.KAZA -> KazaTrackerView(
                        state = ibadetUiState.kaza,
                        canUndo = ibadetUiState.canUndoKaza,
                        lastUndoLabel = ibadetUiState.lastUndoLabel,
                        onAdjust = onAdjustKaza,
                        onSetDirect = onSetDirectKaza,
                        onAddBulk = onAddBulkKaza,
                        onUndo = onUndoKaza,
                    )
                    GuideSection.RELIGIOUS_DAYS -> ReligiousDaysGuideView(uiState = uiState)
                }
            }
        }
    }
}

@Composable
private fun ReligiousDaysGuideView(uiState: GuideUiState) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_religious_days_view"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val next = uiState.nextReligiousDay
        if (next != null) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Yaklaşan Dinî Gün",
                                style = MaterialTheme.typography.labelLarge,
                                color = colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = next.entity.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "${next.entity.date} · ${next.entity.hijriDate}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                    Text(
                        text = if (next.daysRemaining == 0L) "Bugün" else "${next.daysRemaining} gün",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary,
                    )
                }
            }
        }

        Card(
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
                        text = stringResource(R.string.calendar_religious_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                if (uiState.religiousDays.isEmpty()) {
                    Text(
                        text = stringResource(R.string.calendar_religious_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                } else {
                    uiState.religiousDays.forEachIndexed { idx, item ->
                        if (idx > 0) {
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
}
