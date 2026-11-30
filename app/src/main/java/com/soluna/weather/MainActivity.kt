package com.soluna.weather

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.ui.SolunaViewModel
import com.soluna.weather.ui.components.FloatingGlassDock
import com.soluna.weather.ui.components.LiveAtmosphericCanvas
import com.soluna.weather.ui.screens.LunarCalendarScreen
import com.soluna.weather.ui.screens.SettingsScreen
import com.soluna.weather.ui.screens.WeatherScreen
import com.soluna.weather.ui.screens.WidgetStudioScreen
import com.soluna.weather.ui.theme.SolunaTheme
import com.soluna.weather.ui.theme.dynamicSkyColors
import com.soluna.weather.widget.WidgetRenderer

class MainActivity : ComponentActivity() {

    private val viewModel: SolunaViewModel by viewModels()
    private var tabRequest by mutableStateOf(0 to 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentAction(intent)

        setContent {
            SolunaTheme {
                SolunaRoot(viewModel = viewModel, tabRequest = tabRequest)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentAction(intent)
    }

    private fun handleIntentAction(intent: Intent?) {
        val nextNonce = tabRequest.second + 1
        when (intent?.action) {
            "com.soluna.weather.ACTION_SHORTCUT_REFRESH" -> {
                tabRequest = 0 to nextNonce
                viewModel.refreshWeather(force = true)
            }
            "com.soluna.weather.ACTION_SHORTCUT_LUNAR" -> {
                tabRequest = 1 to nextNonce
            }
            "com.soluna.weather.ACTION_SHORTCUT_STUDIO" -> {
                tabRequest = 2 to nextNonce
            }
            else -> {
                val tab = intent?.getIntExtra(WidgetRenderer.EXTRA_OPEN_TAB, 0) ?: 0
                tabRequest = tab to nextNonce
            }
        }
    }
}

@Composable
private fun SolunaRoot(
    viewModel: SolunaViewModel,
    tabRequest: Pair<Int, Int>
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var activeTab by rememberSaveable { mutableIntStateOf(tabRequest.first) }

    LaunchedEffect(tabRequest) {
        activeTab = tabRequest.first
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.any { it }) {
            viewModel.detectGpsLocation()
        }
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.all { it }) {
            viewModel.syncGoogleCalendarNow()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.exportBackupJson().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Đã xuất file sao lưu Soluna!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val json = input.bufferedReader(Charsets.UTF_8).readText()
                    viewModel.importBackupJson(json)
                }
            }
        }
    }

    val wCode = state.weather?.weatherCode ?: 1
    val wIsDay = state.weather?.isDay ?: true
    val skyColors = dynamicSkyColors(weatherCode = wCode, isDay = wIsDay)
    val skyBrush = Brush.verticalGradient(skyColors)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(skyBrush)
    ) {
        LiveAtmosphericCanvas(
            weatherCode = wCode,
            isDay = wIsDay,
            windSpeedKmh = state.weather?.windSpeedKmh ?: 8.0,
            enabled = state.settings.isLiveAtmosphereEnabled()
        )

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(240)) { it / 6 * direction } + fadeIn(tween(220)))
                    .togetherWith(slideOutHorizontally(tween(200)) { -it / 6 * direction } + fadeOut(tween(160)))
            },
            label = "solunaTabTransition"
        ) { tab ->
            when (tab) {
                0 -> WeatherScreen(
                    state = state,
                    skyTopColor = skyColors.first(),
                    onRefresh = { viewModel.refreshWeather(force = true) },
                    onPrefetchAllLocations = viewModel::prefetchAllLocations,
                    onSearchCities = viewModel::searchCities,
                    onSelectLocation = viewModel::selectLocationIndex,
                    onAddLocation = viewModel::addAndSelectLocation,
                    onRemoveLocation = viewModel::removeLocation,
                    onDetectGps = {
                        locationPermLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onUpdateSettings = viewModel::updateSettings,
                    onOpenLunarTab = { activeTab = 1 }
                )

                1 -> LunarCalendarScreen(
                    events = state.settings.safeLunarEvents(),
                    solarEvents = state.settings.safeSolarEvents(),
                    showVietnameseSolarHolidays = state.settings.isSolarHolidaysShown(),
                    weekStartsSunday = state.settings.weekStartsSunday,
                    googleSyncEnabled = state.settings.googleCalendarSyncEnabled,
                    googleUpcomingEvents = state.googleUpcomingEvents,
                    isSyncingCalendar = state.isSyncingCalendar,
                    onToggleShowSolarHolidays = { enabled ->
                        viewModel.updateSettings { it.copy(showVietnameseSolarHolidays = enabled) }
                    },
                    onSyncGoogleCalendar = {
                        if (GoogleCalendarSyncManager.hasCalendarPermissions(context)) {
                            viewModel.syncGoogleCalendarNow()
                        } else {
                            calendarPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALENDAR,
                                    Manifest.permission.WRITE_CALENDAR
                                )
                            )
                        }
                    },
                    onImportGoogleAsSolar = viewModel::importGoogleEventAsSolar,
                    onAddEvent = viewModel::addLunarEvent,
                    onEditEvent = viewModel::updateLunarEvent,
                    onDeleteEvent = viewModel::deleteLunarEvent,
                    onAddSolarEvent = { title, day, month, year, recurring, allDay, hour, minute, remind, note ->
                        viewModel.addSolarEvent(title, day, month, year, recurring, allDay, hour, minute, remind, note, null)
                    },
                    onEditSolarEvent = viewModel::updateSolarEvent,
                    onDeleteSolarEvent = viewModel::deleteSolarEvent
                )

                2 -> WidgetStudioScreen(
                    state = state,
                    onUpdateStyle = viewModel::updateWidgetStyle,
                    onApplyWidgets = viewModel::applyWidgetsNow
                )

                else -> SettingsScreen(
                    settings = state.settings,
                    googleCalendars = state.googleCalendars,
                    isSyncingCalendar = state.isSyncingCalendar,
                    onRefreshGoogleCalendars = viewModel::refreshGoogleCalendarState,
                    onToggleGoogleCalendarId = viewModel::toggleSelectedGoogleCalendar,
                    onCleanupSolunaGoogleEvents = viewModel::cleanupAllSolunaGoogleEvents,
                    onSyncGoogleCalendarNow = {
                        if (GoogleCalendarSyncManager.hasCalendarPermissions(context)) {
                            viewModel.syncGoogleCalendarNow()
                        } else {
                            calendarPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALENDAR,
                                    Manifest.permission.WRITE_CALENDAR
                                )
                            )
                        }
                    },
                    onRequestCalendarPerm = {
                        calendarPermLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CALENDAR,
                                Manifest.permission.WRITE_CALENDAR
                            )
                        )
                    },
                    onUpdateSettings = viewModel::updateSettings,
                    onRefreshWeather = { viewModel.refreshWeather(force = true) },
                    onSwitchIcon = viewModel::switchAppIcon,
                    onRequestLocationPerm = {
                        locationPermLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onRequestNotificationPerm = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onExportBackup = { exportLauncher.launch("soluna_backup.json") },
                    onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain")) }
                )
            }
        }

        FloatingGlassDock(
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            skyBottomColor = skyColors.last(),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
