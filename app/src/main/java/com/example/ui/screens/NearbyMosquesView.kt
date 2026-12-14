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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.entity.CityEntity
import com.example.mosques.NearbyMosque
import com.example.ui.NearbyMosquesState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NearbyMosquesView(
    state: NearbyMosquesState,
    radiusMeters: Int,
    selectedCity: CityEntity?,
    onSelectRadius: (Int) -> Unit,
    onSearchByCoordinates: (Double, Double, String) -> Unit,
    onSearchInSelectedCity: () -> Unit,
    onRetryLastSearch: () -> Unit,
    onLocationMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val cityName = selectedCity?.cityName ?: "İstanbul"
    val fallbackLat = selectedCity?.latitude ?: 41.0082
    val fallbackLon = selectedCity?.longitude ?: 28.9784

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            resolveLocationForMosques(
                context = context,
                onResolved = { lat, lon -> onSearchByCoordinates(lat, lon, "Cihaz konumu") },
                onError = onLocationMessage,
            )
        } else {
            onLocationMessage("Konum izni verilmedi. Dilerseniz seçili şehir merkezinde arayabilirsiniz.")
        }
    }

    val requestDeviceSearch = {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            resolveLocationForMosques(
                context = context,
                onResolved = { lat, lon -> onSearchByCoordinates(lat, lon, "Cihaz konumu") },
                onError = onLocationMessage,
            )
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nearby_mosques_view"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Controls & Radius Card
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mosque,
                        contentDescription = null,
                        tint = colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.mosques_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.mosques_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Radius selector
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(1000 to "1 km", 2000 to "2 km", 5000 to "5 km").forEach { (meters, label) ->
                        FilterChip(
                            selected = radiusMeters == meters,
                            onClick = { onSelectRadius(meters) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("mosque_radius_$meters"),
                        )
                    }
                }

                Button(
                    onClick = requestDeviceSearch,
                    enabled = state !is NearbyMosquesState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_mosques_gps_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(stringResource(R.string.mosques_find_gps_cta))
                }

                OutlinedButton(
                    onClick = onSearchInSelectedCity,
                    enabled = state !is NearbyMosquesState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_mosques_city_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationCity,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text("$cityName Merkezinde Ara")
                }

                Text(
                    text = stringResource(R.string.mosques_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        // 4-State Results Area
        when (state) {
            NearbyMosquesState.Idle -> {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.testTag("mosques_idle_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Çevrenizdeki camileri ve mescitleri mesafeye göre sıralı görüntüleyin.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                        )
                        TextButton(
                            onClick = { openMosqueSearchInMaps(context, fallbackLat, fallbackLon) },
                            modifier = Modifier.testTag("mosques_open_maps_idle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                            Text("Harita Uygulamasında Camileri Aç")
                        }
                    }
                }
            }

            NearbyMosquesState.Loading -> {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier.testTag("mosques_loading_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Yakındaki camiler aranıyor…",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.primary,
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        repeat(3) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                            ) {}
                        }
                    }
                }
            }

            is NearbyMosquesState.Error -> {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.errorContainer.copy(alpha = 0.4f)),
                    border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("mosques_error_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colorScheme.error,
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurface,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Button(
                                onClick = onRetryLastSearch,
                                modifier = Modifier.testTag("mosques_retry_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(18.dp),
                                )
                                Text("Tekrar Dene")
                            }
                            OutlinedButton(
                                onClick = { openMosqueSearchInMaps(context, fallbackLat, fallbackLon) },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Map,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(18.dp),
                                )
                                Text("Haritada Ara")
                            }
                        }
                    }
                }
            }

            is NearbyMosquesState.Success -> {
                if (state.mosques.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("mosques_empty_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "${radiusMeters / 1000} km yarıçapında kayıtlı cami bulunamadı.",
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = "Arama yarıçapını büyütebilir veya harita uygulamasında arayabilirsiniz.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (radiusMeters < 5000) {
                                    Button(onClick = { onSelectRadius(5000) }) {
                                        Text("5 km'de Ara")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { openMosqueSearchInMaps(context, state.originLat, state.originLon) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Map,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(18.dp),
                                    )
                                    Text("Haritada Aç")
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${state.mosques.size} cami bulundu · ${state.sourceLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { openMosqueSearchInMaps(context, state.originLat, state.originLon) },
                        ) {
                            Text("Haritada Gör")
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("mosques_results_list"),
                    ) {
                        state.mosques.forEach { mosque ->
                            NearbyMosqueCard(
                                mosque = mosque,
                                onDirectionsClick = {
                                    openDirectionsToMosque(context, mosque)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyMosqueCard(
    mosque: NearbyMosque,
    onDirectionsClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mosque_item_${mosque.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = mosque.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    if (!mosque.address.isNullOrBlank()) {
                        Text(
                            text = mosque.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.primaryContainer,
                ) {
                    Text(
                        text = mosque.formattedDistance,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.18f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsWalk,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "~${mosque.walkingMinutesEstimate} dk yürüyüş",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NearMe,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${mosque.compassDirectionTr} yönü",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onDirectionsClick,
                    modifier = Modifier.testTag("mosque_directions_${mosque.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Directions,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(18.dp),
                    )
                    Text("Yol Tarifi")
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun resolveLocationForMosques(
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
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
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
                        onError("Anlık konum alınamadı; seçili şehir merkezinde arayabilirsiniz.")
                    }
                }
            }.onFailure {
                onError("Konum alınamadı; seçili şehir merkezinde arayabilirsiniz.")
            }
            return
        }
    }
    onError("Cihazda konum bulunamadı; konum servisini açın veya şehir merkezinde arayın.")
}

private fun openDirectionsToMosque(context: Context, mosque: NearbyMosque) {
    val label = Uri.encode(mosque.name)
    val geoUri = Uri.parse("geo:${mosque.latitude},${mosque.longitude}?q=${mosque.latitude},${mosque.longitude}($label)")
    val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
    runCatching { context.startActivity(geoIntent) }.onFailure {
        val osmUri = Uri.parse("https://www.openstreetmap.org/?mlat=${mosque.latitude}&mlon=${mosque.longitude}#map=18/${mosque.latitude}/${mosque.longitude}")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, osmUri)) }
    }
}

private fun openMosqueSearchInMaps(context: Context, latitude: Double, longitude: Double) {
    val geoUri = Uri.parse("geo:$latitude,$longitude?q=cami")
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }.onFailure {
        val osmUri = Uri.parse("https://www.openstreetmap.org/#map=15/$latitude/$longitude")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, osmUri)) }
    }
}
