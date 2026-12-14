package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.BuildConfig
import com.example.R
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePalette
import com.example.ui.AppUpdateUiState
import com.example.ui.MainUiState
import com.example.ui.components.ThemeModeSelectorRow
import com.example.ui.components.ThemePaletteGrid
import com.example.update.ApkInstaller
import com.example.update.AppUpdateParser
import java.io.File
import java.util.Locale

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
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: (File, (File) -> Unit) -> Unit = { _, _ -> },
    onStatusMessage: (String) -> Unit = {},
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

            // 2b. In-App GitHub Release Self-Updater
            item(key = "app_update_card") {
                AppUpdateCard(
                    updateState = uiState.appUpdateState,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadAndInstall = {
                        onDownloadUpdate(context.cacheDir) { apkFile ->
                            if (ApkInstaller.canInstallPackages(context)) {
                                if (!ApkInstaller.launchApkInstall(context, apkFile)) {
                                    onStatusMessage("APK kurulum ekranı açılamadı.")
                                }
                            } else {
                                onStatusMessage("Kurulum için 'Bu kaynaktan uygulamalara izin ver' ayarını açın.")
                                ApkInstaller.openInstallPermissionSettings(context)
                            }
                        }
                    },
                    onInstallFile = { apkFile ->
                        if (ApkInstaller.canInstallPackages(context)) {
                            if (!ApkInstaller.launchApkInstall(context, apkFile)) {
                                onStatusMessage("APK kurulum ekranı açılamadı.")
                            }
                        } else {
                            onStatusMessage("Kurulum için 'Bu kaynaktan uygulamalara izin ver' ayarını açın.")
                            ApkInstaller.openInstallPermissionSettings(context)
                        }
                    },
                    onOpenGitHubUrl = { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppUpdateCard(
    updateState: AppUpdateUiState,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onInstallFile: (File) -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.testTag("app_update_card"),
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
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = colorScheme.primary,
                )
                Column {
                    Text(
                        text = "Uygulama Güncellemesi (GitHub)",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "Mevcut sürüm: v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            when (updateState) {
                AppUpdateUiState.Idle -> {
                    Text(
                        text = "Yeni sürüm ve APK güncellemelerini doğrudan GitHub Releases üzerinden denetleyin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_update_button"),
                    ) {
                        Text("Güncellemeleri Denetle")
                    }
                }

                AppUpdateUiState.Checking -> {
                    Text(
                        text = "GitHub sürümü kontrol ediliyor…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.primary,
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                is AppUpdateUiState.UpToDate -> {
                    Text(
                        text = "Uygulamanız güncel (v${updateState.currentVersion}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.tertiary,
                    )
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_update_button"),
                    ) {
                        Text("Tekrar Denetle")
                    }
                }

                is AppUpdateUiState.UpdateAvailable -> {
                    val release = updateState.release
                    Text(
                        text = "Yeni sürüm mevcut: ${release.tagName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary,
                    )
                    if (release.releaseNotes.isNotBlank()) {
                        Text(
                            text = release.releaseNotes.take(240),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    if (release.apkSizeBytes > 0L) {
                        val sizeMb = String.format(
                            Locale.forLanguageTag("tr-TR"),
                            "%.1f MB",
                            release.apkSizeBytes / (1024.0 * 1024.0),
                        )
                        Text(
                            text = "APK boyutu: $sizeMb",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Button(
                            onClick = onDownloadAndInstall,
                            modifier = Modifier.testTag("download_install_update_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                            Text("İndir ve Kur")
                        }
                        TextButton(onClick = { onOpenGitHubUrl(release.htmlUrl) }) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(16.dp),
                            )
                            Text("GitHub'da Aç")
                        }
                    }
                }

                is AppUpdateUiState.Downloading -> {
                    Text(
                        text = "${updateState.release.tagName} indiriliyor… %${updateState.progressPercent}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.primary,
                    )
                    LinearProgressIndicator(
                        progress = { (updateState.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is AppUpdateUiState.ReadyToInstall -> {
                    Text(
                        text = "${updateState.release.tagName} APK indirildi. Kurulumu başlatabilirsiniz.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.primary,
                    )
                    Button(
                        onClick = { onInstallFile(updateState.apkFile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("install_downloaded_apk_button"),
                    ) {
                        Text("Kurulumu Başlat")
                    }
                }

                is AppUpdateUiState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.error,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCheckForUpdates,
                            modifier = Modifier.testTag("check_update_button"),
                        ) {
                            Text("Tekrar Dene")
                        }
                        TextButton(
                            onClick = {
                                onOpenGitHubUrl(
                                    updateState.fallbackUrl.ifBlank { AppUpdateParser.GITHUB_RELEASES_WEB_URL },
                                )
                            },
                        ) {
                            Text("GitHub Releases")
                        }
                    }
                }
            }
        }
    }
}
