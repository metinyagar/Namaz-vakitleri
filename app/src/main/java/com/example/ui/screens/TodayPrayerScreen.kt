package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbShade
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePalette
import com.example.domain.KerahatSnapshot
import com.example.domain.KerahatWindow
import com.example.domain.PrayerCountdownSnapshot
import com.example.domain.PrayerRowItem
import com.example.domain.PrayerSlot
import com.example.domain.model.DataSourceType
import com.example.ui.AppUpdateUiState
import com.example.ui.MainUiState
import com.example.ui.WeatherUiState
import com.example.ui.components.CelestialSanctuaryHeroCard
import com.example.ui.components.QuickThemePickerSheet
import com.example.weather.CityWeatherSnapshot
import kotlin.math.roundToInt

@Composable
fun TodayPrayerScreen(
    uiState: MainUiState,
    onSelectCity: (Int) -> Unit,
    onOpenCitiesTab: () -> Unit,
    onRefresh: () -> Unit,
    onRetryWeather: () -> Unit = {},
    onOpenUpdateSettings: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onThemeModeChanged: (ThemeMode) -> Unit,
    onThemePaletteChanged: (ThemePalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var showCityMenu by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }

    if (showThemeSheet) {
        QuickThemePickerSheet(
            themeMode = uiState.settings.themeMode,
            themePalette = uiState.settings.themePalette,
            onThemeModeChanged = onThemeModeChanged,
            onThemePaletteChanged = onThemePaletteChanged,
            onDismiss = { showThemeSheet = false },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colorScheme.background, colorScheme.surface.copy(alpha = 0.65f), colorScheme.background),
                ),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading || uiState.countdown == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colorScheme.primary)
            }
            return@Box
        }

        val countdown = uiState.countdown
        val city = uiState.selectedCity

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("today_prayer_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Saved city switcher + Refresh
            item(key = "top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.surface,
                            border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    if (uiState.savedCities.size > 1) {
                                        showCityMenu = true
                                    } else {
                                        onOpenCitiesTab()
                                    }
                                }
                                .testTag("city_switcher_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = stringResource(R.string.cd_city_picker),
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = city?.let {
                                        if (it.cityName == it.stateName) it.cityName else "${it.cityName}, ${it.stateName}"
                                    }.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showCityMenu,
                            onDismissRequest = { showCityMenu = false },
                        ) {
                            uiState.savedCities.forEach { saved ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (saved.cityName == saved.stateName) saved.cityName else "${saved.cityName}, ${saved.stateName}",
                                            fontWeight = if (saved.isSelected) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        showCityMenu = false
                                        onSelectCity(saved.cityId)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Şehir Ekle veya Değiştir…", color = colorScheme.primary) },
                                onClick = {
                                    showCityMenu = false
                                    onOpenCitiesTab()
                                },
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showThemeSheet = true },
                            modifier = Modifier.testTag("quick_theme_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = stringResource(R.string.cd_theme_picker),
                                tint = colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            enabled = !uiState.isRefreshing,
                            modifier = Modifier.testTag("refresh_button"),
                        ) {
                            if (uiState.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    tint = colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Optional subtle update available banner (when a newer GitHub release is detected)
            val updateAvail = uiState.appUpdateState as? AppUpdateUiState.UpdateAvailable
            if (updateAvail != null && !uiState.updateBannerDismissed) {
                item(key = "update_available_banner") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_available_banner"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
                        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Yeni sürüm ${updateAvail.release.tagName} hazır",
                                style = MaterialTheme.typography.labelLarge,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onOpenUpdateSettings) {
                                Text("Güncelle")
                            }
                            TextButton(onClick = onDismissUpdateBanner) {
                                Text("Gizle")
                            }
                        }
                    }
                }
            }

            // Weather Strip for Selected City
            if (uiState.weatherState != WeatherUiState.Idle) {
                item(key = "weather_card") {
                    WeatherSummaryCard(
                        weatherState = uiState.weatherState,
                        onRetry = onRetryWeather,
                    )
                }
            }

            // Explicit estimated fallback warning banner (mandatory whenever not official Diyanet static JSON)
            if (uiState.dataSourceType.isEstimatedFallback) {
                item(key = "estimated_warning") {
                    EstimatedFallbackBanner()
                }
            }

            // End-of-year missing next year data warning
            val nextYearWarning = uiState.settings.nextYearWarning
            if (!nextYearWarning.isNullOrBlank()) {
                item(key = "next_year_warning") {
                    NextYearWarningBanner(message = nextYearWarning, onRetry = onRefresh)
                }
            }

            // Hero Countdown Card
            item(key = "hero_card") {
                HeroCountdownCard(countdown = countdown)
            }

            // Kerahat Times Indicator Card
            val kerahat = uiState.kerahat
            if (kerahat != null) {
                item(key = "kerahat_indicator") {
                    KerahatIndicatorCard(kerahat = kerahat)
                }
            }

            // 6 Daily Prayer Rows
            items(items = countdown.rows, key = { it.slot.name }) { row ->
                PrayerTimeRowCard(row = row)
            }

            // Data source + last updated footer
            item(key = "source_footer") {
                SourceMetadataFooter(
                    sourceType = uiState.dataSourceType,
                    lastUpdated = uiState.lastUpdatedLabel,
                )
            }
        }
    }
}

@Composable
private fun EstimatedFallbackBanner() {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("estimated_warning_banner"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.estimated_warning_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = stringResource(R.string.estimated_warning_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun NextYearWarningBanner(message: String, onRetry: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("next_year_warning_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("Dene")
            }
        }
    }
}

@Composable
private fun HeroCountdownCard(countdown: PrayerCountdownSnapshot) {
    val colorScheme = MaterialTheme.colorScheme
    val cardGradient = Brush.linearGradient(
        colors = listOf(
            colorScheme.primaryContainer.copy(alpha = 0.72f),
            colorScheme.surface,
        ),
    )

    val animatedProgress by animateFloatAsState(
        targetValue = countdown.progressFraction,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "countdown_progress",
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_countdown_card"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.30f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Interactive 3D Celestial Sanctuary (drag to rotate, tap icon for full-screen 3D)
            CelestialSanctuaryHeroCard(
                currentSlot = countdown.currentSlot,
                progressFraction = countdown.progressFraction,
            )

            // Dates + current slot pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = countdown.gregorianDateTr,
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.testTag("gregorian_date_text"),
                    )
                    Text(
                        text = countdown.hijriDateTr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("hijri_date_text"),
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = countdown.currentSlot.displayNameTr,
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Countdown centerpiece
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription =
                            "Sıradaki vakit ${countdown.nextSlot.displayNameTr}, saat ${countdown.nextTimeFormatted}, kalan süre ${countdown.countdownFormatted}"
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.next_prayer_prefix)}: ${countdown.nextSlot.displayNameTr} · ${countdown.nextTimeFormatted}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurfaceVariant,
                )
                Text(
                    text = countdown.countdownFormatted,
                    style = MaterialTheme.typography.displayLarge,
                    color = colorScheme.onSurface,
                    modifier = Modifier.testTag("countdown_text"),
                )
                Text(
                    text = stringResource(R.string.remaining_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = colorScheme.primary,
                trackColor = colorScheme.outline.copy(alpha = 0.28f),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun PrayerTimeRowCard(row: PrayerRowItem) {
    val colorScheme = MaterialTheme.colorScheme
    val pulseTransition = rememberInfiniteTransition(label = "next_slot_pulse")
    val nextBorderAlpha by pulseTransition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "next_border_alpha",
    )

    val containerColor = when {
        row.isCurrent -> colorScheme.primaryContainer.copy(alpha = 0.65f)
        row.isNext -> colorScheme.surface
        else -> colorScheme.surface.copy(alpha = 0.72f)
    }
    val borderColor = when {
        row.isCurrent -> colorScheme.primary.copy(alpha = 0.55f)
        row.isNext -> colorScheme.primary.copy(alpha = nextBorderAlpha)
        else -> colorScheme.outline.copy(alpha = 0.25f)
    }
    val textColor = when {
        row.isCurrent -> colorScheme.onPrimaryContainer
        row.isPassed -> colorScheme.onSurfaceVariant
        else -> colorScheme.onSurface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prayer_row_${row.slot.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (row.isNext) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = iconForPrayerSlot(row.slot),
                    contentDescription = null,
                    tint = if (row.isCurrent || row.isNext) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        text = row.slot.displayNameTr,
                        style = MaterialTheme.typography.titleMedium,
                        color = textColor,
                    )
                    AnimatedVisibility(visible = row.isCurrent || row.isNext) {
                        Text(
                            text = if (row.isCurrent) "Aktif vakit" else "Sıradaki vakit",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.primary,
                        )
                    }
                }
            }

            Text(
                text = row.time,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = if (row.isCurrent || row.isNext) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
            )
        }
    }
}

@Composable
private fun SourceMetadataFooter(
    sourceType: DataSourceType,
    lastUpdated: String,
) {
    val colorScheme = MaterialTheme.colorScheme
    val sourceText = when (sourceType) {
        DataSourceType.DIYANET_STATIC -> stringResource(R.string.source_diyanet_static)
        DataSourceType.ALADHAN_FALLBACK -> stringResource(R.string.source_aladhan)
        DataSourceType.OFFLINE_ADHAN_FALLBACK -> stringResource(R.string.source_offline_adhan)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 12.dp)
            .testTag("source_metadata_footer"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = sourceText,
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "${stringResource(R.string.last_updated_prefix)} $lastUpdated",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.not_official_disclaimer),
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeatherSummaryCard(
    weatherState: WeatherUiState,
    onRetry: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_summary_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.30f)),
    ) {
        when (weatherState) {
            WeatherUiState.Idle -> Unit
            WeatherUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.primary,
                    )
                    Text(
                        text = "Hava durumu yükleniyor…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
            is WeatherUiState.Error -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = weatherState.message,
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("weather_retry_button"),
                    ) {
                        Text("Yenile")
                    }
                }
            }
            is WeatherUiState.Success -> {
                val w = weatherState.weather
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = iconForWeather(w),
                            contentDescription = w.conditionTr,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${w.temperatureC.roundToInt()}°C",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                    modifier = Modifier.testTag("weather_temp_text"),
                                )
                                Text(
                                    text = w.conditionTr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Hissedilen ${w.apparentTemperatureC.roundToInt()}°",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                                if (w.minTempC != null && w.maxTempC != null) {
                                    Text(
                                        text = "${w.minTempC.roundToInt()}° / ${w.maxTempC.roundToInt()}°",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "%${w.humidityPercent} nem",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${w.windSpeedKmh.roundToInt()} km/s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KerahatIndicatorCard(kerahat: KerahatSnapshot) {
    val colorScheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    val active = kerahat.activeWindow
    val containerColor = if (kerahat.isCurrentlyKerahat) {
        colorScheme.errorContainer.copy(alpha = 0.55f)
    } else {
        colorScheme.surface
    }
    val borderColor = if (kerahat.isCurrentlyKerahat) {
        colorScheme.error.copy(alpha = 0.65f)
    } else {
        colorScheme.outline.copy(alpha = 0.30f)
    }
    val accentColor = if (kerahat.isCurrentlyKerahat) colorScheme.error else colorScheme.tertiary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("kerahat_indicator_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
    ) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (kerahat.isCurrentlyKerahat) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = kerahat.statusTitleTr,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.testTag("kerahat_status_title"),
                        )
                        Text(
                            text = kerahat.statusSubtitleTr,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("kerahat_status_subtitle"),
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Kerahet vakti detayları",
                    tint = colorScheme.onSurfaceVariant,
                )
            }

            if (active != null) {
                LinearProgressIndicator(
                    progress = { active.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .testTag("kerahat_active_progress"),
                    color = colorScheme.error,
                    trackColor = colorScheme.outline.copy(alpha = 0.25f),
                    strokeCap = StrokeCap.Round,
                )
            }

            // 3 daily kerahat windows visual strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                kerahat.windows.forEach { window ->
                    KerahatWindowPill(
                        window = window,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    kerahat.windows.forEach { window ->
                        Text(
                            text = "• ${window.type.titleTr} (${window.startFormatted}–${window.endFormatted}): ${window.type.noteTr}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KerahatWindowPill(
    window: KerahatWindow,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val bgColor = when {
        window.isActive -> colorScheme.error.copy(alpha = 0.16f)
        window.isPassed -> colorScheme.surfaceVariant.copy(alpha = 0.45f)
        else -> colorScheme.surfaceVariant.copy(alpha = 0.8f)
    }
    val borderColor = when {
        window.isActive -> colorScheme.error.copy(alpha = 0.7f)
        else -> colorScheme.outline.copy(alpha = 0.22f)
    }
    val textColor = when {
        window.isActive -> colorScheme.error
        window.isPassed -> colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        else -> colorScheme.onSurface
    }

    Surface(
        modifier = modifier.testTag("kerahat_window_${window.type.name.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = window.type.shortTitleTr,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${window.startFormatted}–${window.endFormatted}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (window.isActive) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

private fun iconForWeather(weather: CityWeatherSnapshot): ImageVector = when (weather.weatherCode) {
    0 -> if (weather.isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    1, 2, 3 -> Icons.Rounded.Cloud
    45, 48 -> Icons.Rounded.Air
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.WaterDrop
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> if (weather.isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
}

private fun iconForPrayerSlot(slot: PrayerSlot): ImageVector = when (slot) {
    PrayerSlot.IMSAK -> Icons.Rounded.WbTwilight
    PrayerSlot.GUNES -> Icons.Rounded.WbSunny
    PrayerSlot.OGLE -> Icons.Rounded.LightMode
    PrayerSlot.IKINDI -> Icons.Rounded.WbShade
    PrayerSlot.AKSAM -> Icons.Rounded.NightsStay
    PrayerSlot.YATSI -> Icons.Rounded.Bedtime
}
