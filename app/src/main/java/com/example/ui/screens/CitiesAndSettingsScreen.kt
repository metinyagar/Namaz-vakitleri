package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePalette
import com.example.ui.MainUiState
import com.example.ui.components.ThemeModeSelectorRow
import com.example.ui.components.ThemePaletteGrid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CitiesAndSettingsScreen(
    uiState: MainUiState,
    onSearchQueryChanged: (String) -> Unit,
    onSelectCity: (Int) -> Unit,
    onRemoveSavedCity: (Int) -> Unit,
    onLocationResolved: (Double, Double) -> Unit,
    onLocationError: (String) -> Unit,
    onSyncNow: () -> Unit,
    onToggleAlAdhanConsent: (Boolean) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onThemePaletteChanged: (ThemePalette) -> Unit,
    onLargeFontToggled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            resolveCoarseLocationOnDevice(context, onLocationResolved, onLocationError)
        } else {
            onLocationError("Konum izni verilmedi. Şehrinizi listeden elle seçebilirsiniz.")
        }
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
                .testTag("cities_settings_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Saved Cities multi-city chips
            item(key = "saved_cities") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cities_saved_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.savedCities.forEach { city ->
                                InputChip(
                                    selected = city.isSelected,
                                    onClick = { onSelectCity(city.cityId) },
                                    label = {
                                        Text(
                                            if (city.cityName == city.stateName) city.cityName
                                            else "${city.cityName}, ${city.stateName}",
                                        )
                                    },
                                    trailingIcon = if (!city.isSelected) {
                                        {
                                            IconButton(
                                                onClick = { onRemoveSavedCity(city.cityId) },
                                                modifier = Modifier.size(20.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.cd_remove_city),
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.testTag("saved_city_chip_${city.cityId}"),
                                )
                            }
                        }

                        // On-device GPS button
                        OutlinedButton(
                            onClick = {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPermission) {
                                    resolveCoarseLocationOnDevice(context, onLocationResolved, onLocationError)
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gps_find_city_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = stringResource(R.string.cd_gps_find),
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(18.dp),
                            )
                            Text(stringResource(R.string.cities_gps_button))
                        }
                        Text(
                            text = stringResource(R.string.cities_gps_privacy_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 2. On-Device Local Storage & Automatic Monthly Diyanet Sync
            item(key = "data_source_settings") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.cities_source_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.cities_storage_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                        if (uiState.lastUpdatedLabel.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.last_updated_prefix)} ${uiState.lastUpdatedLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.primary,
                            )
                        }
                        Button(
                            onClick = onSyncNow,
                            enabled = !uiState.isRefreshing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_diyanet_now_button"),
                        ) {
                            Text(
                                if (uiState.isRefreshing) "Diyanet vakitleri eşitleniyor…"
                                else stringResource(R.string.cities_sync_now),
                            )
                        }
                    }
                }
            }

            // 3. Appearance & Accessibility
            item(key = "appearance_settings") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.cities_appearance_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )
                        }

                        Text(
                            text = stringResource(R.string.theme_mode_section_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurfaceVariant,
                        )
                        ThemeModeSelectorRow(
                            selectedMode = uiState.settings.themeMode,
                            onThemeModeChanged = onThemeModeChanged,
                        )

                        Text(
                            text = stringResource(R.string.theme_palette_section_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurfaceVariant,
                        )
                        ThemePaletteGrid(
                            selectedPalette = uiState.settings.themePalette,
                            themeMode = uiState.settings.themeMode,
                            onPaletteSelected = onThemePaletteChanged,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = stringResource(R.string.large_font_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = stringResource(R.string.large_font_desc),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = uiState.settings.largeFontEnabled,
                                onCheckedChange = onLargeFontToggled,
                                modifier = Modifier.testTag("large_font_switch"),
                            )
                        }
                    }
                }
            }

            // 4. Search & Select from all Turkish provinces/districts
            item(key = "city_search_field") {
                OutlinedTextField(
                    value = uiState.citySearchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = { Text(stringResource(R.string.cities_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("city_search_input"),
                )
            }

            items(items = uiState.filteredCities, key = { it.cityId }) { city ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (city.isSelected) colorScheme.primaryContainer.copy(alpha = 0.6f) else colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (city.isSelected) colorScheme.primary.copy(alpha = 0.5f) else colorScheme.outline.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCity(city.cityId) }
                        .testTag("city_item_${city.cityId}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = city.cityName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )
                            if (city.stateName != city.cityName) {
                                Text(
                                    text = city.stateName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (city.isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Seçili şehir",
                                tint = colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun resolveCoarseLocationOnDevice(
    context: Context,
    onResolved: (Double, Double) -> Unit,
    onError: (String) -> Unit,
) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (manager == null) {
        onError("Konum servisine erişilemedi.")
        return
    }
    val providers = listOf(
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    var bestLast: Location? = null
    for (provider in providers) {
        val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        if (loc != null && (bestLast == null || loc.time > bestLast.time)) {
            bestLast = loc
        }
    }
    if (bestLast != null) {
        onResolved(bestLast.latitude, bestLast.longitude)
        return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val activeProvider = providers.firstOrNull {
            runCatching { manager.isProviderEnabled(it) }.getOrDefault(false)
        }
        if (activeProvider != null) {
            runCatching {
                manager.getCurrentLocation(activeProvider, null, context.mainExecutor) { location ->
                    if (location != null) {
                        onResolved(location.latitude, location.longitude)
                    } else {
                        onError("Anlık konum alınamadı; lütfen şehri listeden seçin.")
                    }
                }
            }.onFailure {
                onError("Konum alınamadı; lütfen şehri listeden seçin.")
            }
            return
        }
    }
    onError("Cihazda kayıtlı konum bulunamadı; konum servisini açın veya listeden şehir seçin.")
}
