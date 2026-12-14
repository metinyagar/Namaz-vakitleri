package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.ActiveAlarmPlayback
import com.example.data.local.ThemeMode
import com.example.ui.AlarmUiState
import com.example.ui.AlarmViewModel
import com.example.ui.GuideUiState
import com.example.ui.GuideViewModel
import com.example.ui.IbadetUiState
import com.example.ui.IbadetViewModel
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.screens.AlarmHealthScreen
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CitiesAndSettingsScreen
import com.example.ui.screens.GuideHubScreen
import com.example.ui.screens.TodayPrayerScreen
import com.example.ui.theme.NamazVaktiTheme
import com.example.widget.NamazVaktiWidgetUpdater

enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    TODAY("today", R.string.nav_today, Icons.Rounded.AccessTimeFilled, Icons.Outlined.AccessTime),
    ALARMS("alarms", R.string.nav_alarms, Icons.Rounded.Alarm, Icons.Outlined.Alarm),
    GUIDE("guide", R.string.nav_guide, Icons.Rounded.Explore, Icons.Outlined.Explore),
    CALENDAR("calendar", R.string.nav_calendar, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    CITIES("cities", R.string.nav_cities, Icons.Rounded.LocationCity, Icons.Outlined.LocationCity),
}

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels {
        val app = application as NamazVaktiApplication
        MainViewModel.Factory(
            repository = app.prayerTimesRepository,
            preferences = app.preferencesRepository,
            weatherRepository = app.weatherRepository,
            appUpdateRepository = app.appUpdateRepository,
        )
    }

    private val alarmViewModel: AlarmViewModel by viewModels {
        val app = application as NamazVaktiApplication
        AlarmViewModel.Factory(
            appContext = app,
            alarmPreferences = app.alarmPreferencesRepository,
            scheduler = app.prayerAlarmScheduler,
        )
    }

    private val guideViewModel: GuideViewModel by viewModels {
        val app = application as NamazVaktiApplication
        GuideViewModel.Factory(
            prayerTimesRepository = app.prayerTimesRepository,
            ilmihalRepository = app.ilmihalRepository,
            preferences = app.preferencesRepository,
            nearbyMosquesRepository = app.nearbyMosquesRepository,
        )
    }

    private val ibadetViewModel: IbadetViewModel by viewModels {
        val app = application as NamazVaktiApplication
        IbadetViewModel.Factory(app.ibadetTrackerRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val alarmUiState by alarmViewModel.uiState.collectAsStateWithLifecycle()
            val guideUiState by guideViewModel.uiState.collectAsStateWithLifecycle()
            val ibadetUiState by ibadetViewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val baseDensity = LocalDensity.current
            val effectiveDensity = remember(baseDensity, uiState.settings.largeFontEnabled) {
                if (uiState.settings.largeFontEnabled) {
                    Density(baseDensity.density, baseDensity.fontScale * 1.18f)
                } else {
                    baseDensity
                }
            }

            CompositionLocalProvider(LocalDensity provides effectiveDensity) {
                NamazVaktiTheme(
                    darkTheme = darkTheme,
                    palette = uiState.settings.themePalette,
                ) {
                    NamazVaktiAppShell(
                        uiState = uiState,
                        alarmUiState = alarmUiState,
                        guideUiState = guideUiState,
                        ibadetUiState = ibadetUiState,
                        mainViewModel = mainViewModel,
                        alarmViewModel = alarmViewModel,
                        guideViewModel = guideViewModel,
                        ibadetViewModel = ibadetViewModel,
                    )
                }
            }
        }
    }
}

@Composable
private fun NamazVaktiAppShell(
    uiState: MainUiState,
    alarmUiState: AlarmUiState,
    guideUiState: GuideUiState,
    ibadetUiState: IbadetUiState,
    mainViewModel: MainViewModel,
    alarmViewModel: AlarmViewModel,
    guideViewModel: GuideViewModel,
    ibadetViewModel: IbadetViewModel,
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(AppDestination.TODAY) }
    var showAlarmHealth by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Re-check alarm permissions & reschedule whenever returning from Android System Settings
    LifecycleResumeEffect(Unit) {
        alarmViewModel.refreshHealthAndReschedule(silent = true)
        onPauseOrDispose { }
    }

    // Re-schedule exact alarms & refresh home screen widget whenever active city or timetable updates
    LaunchedEffect(uiState.selectedCity?.cityId, uiState.todayEntity?.updatedAtUtc) {
        if (uiState.selectedCity != null && uiState.todayEntity != null) {
            alarmViewModel.refreshHealthAndReschedule(silent = true)
            NamazVaktiWidgetUpdater.updateAll(context)
        }
    }

    BackHandler(
        enabled = !showAlarmHealth &&
            guideUiState.activeReaderEntry == null &&
            currentTab != AppDestination.TODAY,
    ) {
        currentTab = AppDestination.TODAY
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.onClearStatusMessage()
        }
    }

    LaunchedEffect(alarmUiState.feedbackMessage) {
        val msg = alarmUiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            alarmViewModel.onClearFeedback()
        }
    }

    LaunchedEffect(guideUiState.feedbackMessage) {
        val msg = guideUiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            guideViewModel.onClearFeedback()
        }
    }

    LaunchedEffect(ibadetUiState.feedbackMessage) {
        val msg = ibadetUiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            ibadetViewModel.onClearFeedback()
        }
    }

    if (uiState.showAlAdhanConsentDialog) {
        AlertDialog(
            onDismissRequest = mainViewModel::onDismissAlAdhanConsent,
            title = { Text(stringResource(R.string.aladhan_dialog_title)) },
            text = { Text(stringResource(R.string.aladhan_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = { mainViewModel.onAlAdhanConsentResponded(true) },
                    modifier = Modifier.testTag("aladhan_consent_allow_button"),
                ) {
                    Text(stringResource(R.string.aladhan_dialog_allow))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { mainViewModel.onAlAdhanConsentResponded(false) },
                    modifier = Modifier.testTag("aladhan_consent_deny_button"),
                ) {
                    Text(stringResource(R.string.aladhan_dialog_deny))
                }
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail && !showAlarmHealth) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_item_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val activeAlarm = alarmUiState.activeAlarm
                if (activeAlarm != null) {
                    GlobalActiveAlarmBanner(
                        activeAlarm = activeAlarm,
                        onDismiss = alarmViewModel::onDismissActiveAlarm,
                        onSnooze = alarmViewModel::onSnoozeActiveAlarm,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                if (useNavigationRail && !showAlarmHealth) {
                    NavigationRail {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${dest.route}"),
                            )
                        }
                    }
                }

                if (showAlarmHealth) {
                    AlarmHealthScreen(
                        health = alarmUiState.health,
                        onBack = { showAlarmHealth = false },
                        onRefreshStatus = { alarmViewModel.refreshHealthAndReschedule(silent = false) },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 14 * dir })
                                .togetherWith(fadeOut(tween(150)))
                        },
                        modifier = Modifier.weight(1f),
                        label = "tab_content_transition",
                    ) { destination ->
                        when (destination) {
                            AppDestination.TODAY -> TodayPrayerScreen(
                                uiState = uiState,
                                onSelectCity = mainViewModel::onSelectCity,
                                onOpenCitiesTab = { currentTab = AppDestination.CITIES },
                                onRefresh = mainViewModel::onRefreshRequested,
                                onRetryWeather = mainViewModel::onRefreshWeatherRequested,
                                onOpenUpdateSettings = { currentTab = AppDestination.CITIES },
                                onDismissUpdateBanner = mainViewModel::onDismissUpdateBanner,
                                onThemeModeChanged = mainViewModel::onThemeModeChanged,
                                onThemePaletteChanged = mainViewModel::onThemePaletteChanged,
                                modifier = Modifier.fillMaxSize(),
                            )
                            AppDestination.ALARMS -> AlarmsScreen(
                                uiState = alarmUiState,
                                onTogglePrayer = alarmViewModel::onTogglePrayerAlarm,
                                onSavePrayerRule = alarmViewModel::onSavePrayerRule,
                                onUpdateFridayReminder = alarmViewModel::onUpdateFridayReminder,
                                onTestAlarmOneMinute = alarmViewModel::onScheduleOneMinuteTestAlarm,
                                onCancelTestAlarm = alarmViewModel::onCancelTestAlarm,
                                onDismissActiveAlarm = alarmViewModel::onDismissActiveAlarm,
                                onSnoozeActiveAlarm = alarmViewModel::onSnoozeActiveAlarm,
                                onSyncPendingTestAlarm = alarmViewModel::onSyncPendingTestAlarm,
                                onOpenAlarmHealth = { showAlarmHealth = true },
                                modifier = Modifier.fillMaxSize(),
                            )
                            AppDestination.GUIDE -> GuideHubScreen(
                                uiState = guideUiState,
                                ibadetUiState = ibadetUiState,
                                onSearchChanged = guideViewModel::onSearchQueryChanged,
                                onToggleBookmarksOnly = guideViewModel::onToggleBookmarksOnly,
                                onToggleBookmark = guideViewModel::onToggleBookmark,
                                onAdjustFontSize = guideViewModel::onAdjustReaderFontSize,
                                onOpenReader = guideViewModel::onOpenReaderEntry,
                                onCloseReader = guideViewModel::onCloseReaderEntry,
                                onImportPackJson = guideViewModel::onImportLicensedPack,
                                onSelectMosqueRadius = guideViewModel::onSelectMosqueRadius,
                                onSearchNearbyMosques = guideViewModel::onSearchNearbyMosques,
                                onSearchMosquesInCity = guideViewModel::onSearchMosquesNearSelectedCity,
                                onRetryMosqueSearch = guideViewModel::onRetryLastMosqueSearch,
                                onMosqueLocationMessage = guideViewModel::onShowMosqueFeedback,
                                onAdjustKaza = ibadetViewModel::onAdjustKaza,
                                onSetDirectKaza = ibadetViewModel::onSetDirectKaza,
                                onAddBulkKaza = ibadetViewModel::onAddBulkKaza,
                                onUndoKaza = ibadetViewModel::onUndoLastKaza,
                                modifier = Modifier.fillMaxSize(),
                            )
                            AppDestination.CALENDAR -> CalendarScreen(
                                uiState = uiState,
                                onPrevMonth = { mainViewModel.onChangeMonth(-1) },
                                onNextMonth = { mainViewModel.onChangeMonth(1) },
                                onJumpToday = mainViewModel::onJumpToCurrentMonth,
                                modifier = Modifier.fillMaxSize(),
                            )
                            AppDestination.CITIES -> CitiesAndSettingsScreen(
                                uiState = uiState,
                                onSearchQueryChanged = mainViewModel::onSearchQueryChanged,
                                onSelectCity = { cityId ->
                                    mainViewModel.onSelectCity(cityId)
                                    currentTab = AppDestination.TODAY
                                },
                                onRemoveSavedCity = mainViewModel::onRemoveSavedCity,
                                onLocationResolved = { lat, lon ->
                                    mainViewModel.onLocationResolved(lat, lon)
                                    currentTab = AppDestination.TODAY
                                },
                                onLocationError = mainViewModel::onShowStatusMessage,
                                onSyncNow = mainViewModel::onRefreshRequested,
                                onToggleAlAdhanConsent = mainViewModel::onAlAdhanConsentResponded,
                                onThemeModeChanged = mainViewModel::onThemeModeChanged,
                                onThemePaletteChanged = mainViewModel::onThemePaletteChanged,
                                onLargeFontToggled = mainViewModel::onLargeFontToggled,
                                onCheckForUpdates = mainViewModel::onCheckForUpdates,
                                onDownloadUpdate = { cacheDir, onReady ->
                                    mainViewModel.onDownloadUpdate(cacheDir, onReady)
                                },
                                onStatusMessage = mainViewModel::onShowStatusMessage,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlobalActiveAlarmBanner(
    activeAlarm: ActiveAlarmPlayback,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("global_active_alarm_banner"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.errorContainer),
        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = colorScheme.onErrorContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${activeAlarm.title} Çalıyor",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onErrorContainer,
                    )
                    Text(
                        text = activeAlarm.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onErrorContainer.copy(alpha = 0.9f),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("global_active_alarm_dismiss_button"),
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
                    onClick = onSnooze,
                    modifier = Modifier.testTag("global_active_alarm_snooze_button"),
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
}
