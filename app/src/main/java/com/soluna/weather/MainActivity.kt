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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.soluna.weather.ui.SolunaViewModel
import com.soluna.weather.ui.components.FloatingGlassDock
import com.soluna.weather.ui.components.LiveAtmosphericCanvas
import com.soluna.weather.ui.screens.LunarCalendarScreen
import com.soluna.weather.ui.screens.SettingsScreen
import com.soluna.weather.ui.screens.WeatherScreen
import com.soluna.weather.ui.screens.WidgetStudioScreen
import com.soluna.weather.ui.theme.SolunaTheme
import com.soluna.weather.ui.theme.dynamicSkyBrush
import com.soluna.weather.widget.WidgetRenderer

class MainActivity : ComponentActivity() {

    private val viewModel: SolunaViewModel by viewModels()
    private var initialTabFromIntent by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentAction(intent)

        setContent {
            SolunaTheme {
                SolunaRoot(viewModel = viewModel, requestedTab = initialTabFromIntent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentAction(intent)
    }

    private fun handleIntentAction(intent: Intent?) {
        when (intent?.action) {
            "com.soluna.weather.ACTION_SHORTCUT_REFRESH" -> {
                initialTabFromIntent = 0
                viewModel.refreshWeather(force = true)
            }
            "com.soluna.weather.ACTION_SHORTCUT_LUNAR" -> {
                initialTabFromIntent = 1
            }
            "com.soluna.weather.ACTION_SHORTCUT_STUDIO" -> {
                initialTabFromIntent = 2
            }
            else -> {
                initialTabFromIntent = intent?.getIntExtra(WidgetRenderer.EXTRA_OPEN_TAB, 0) ?: 0
            }
        }
    }
}

@Composable
private fun SolunaRoot(
    viewModel: SolunaViewModel,
    requestedTab: Int
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var activeTab by rememberSaveable { mutableIntStateOf(requestedTab) }

    LaunchedEffect(requestedTab) {
        activeTab = requestedTab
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
    val skyBrush = dynamicSkyBrush(weatherCode = wCode, isDay = wIsDay)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(skyBrush)
    ) {
        // Subtle Real-Time Atmospheric Particles Canvas
        LiveAtmosphericCanvas(
            weatherCode = wCode,
            isDay = wIsDay,
            windSpeedKmh = state.weather?.windSpeedKmh ?: 8.0,
            enabled = state.settings.isLiveAtmosphereEnabled()
        )

        // Fluid Horizontal Slide + Fade Tab Transitions
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(260)) { it / 6 * direction } + fadeIn(tween(240)))
                    .togetherWith(slideOutHorizontally(tween(220)) { -it / 6 * direction } + fadeOut(tween(180)))
            },
            label = "solunaTabTransition"
        ) { tab ->
            when (tab) {
                0 -> WeatherScreen(
                    state = state,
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
                    events = state.settings.lunarEvents,
                    onAddEvent = viewModel::addLunarEvent,
                    onEditEvent = viewModel::updateLunarEvent,
                    onDeleteEvent = viewModel::deleteLunarEvent
                )

                2 -> WidgetStudioScreen(
                    state = state,
                    onUpdateStyle = viewModel::updateWidgetStyle,
                    onApplyWidgets = viewModel::applyWidgetsNow
                )

                else -> SettingsScreen(
                    settings = state.settings,
                    onUpdateSettings = viewModel::updateSettings,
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
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
