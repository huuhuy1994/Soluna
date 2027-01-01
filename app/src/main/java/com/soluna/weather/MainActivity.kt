package com.soluna.weather

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.blur
import com.soluna.weather.ui.components.GlassScene
import com.soluna.weather.ui.components.LocalSky
import com.soluna.weather.ui.components.SkyRibbonLayer
import com.soluna.weather.ui.components.openSheets
import com.soluna.weather.ui.icons.SolunaIcons
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.soluna.weather.core.update.AutoUpdate
import com.soluna.weather.ui.components.ConfirmDialog
import com.soluna.weather.ui.components.liquidBackdrop
import com.soluna.weather.ui.components.rememberLiquidBackdrop
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.SolunaViewModel
import com.soluna.weather.ui.components.FloatingGlassDock
import com.soluna.weather.ui.components.RadarScreen
import com.soluna.weather.ui.components.SkyCanvas
import com.soluna.weather.ui.components.StatusBanner
import com.soluna.weather.ui.components.rememberNow
import com.soluna.weather.ui.screens.CalendarActions
import com.soluna.weather.ui.screens.LunarCalendarScreen
import com.soluna.weather.ui.screens.SettingsActions
import com.soluna.weather.ui.screens.SettingsScreen
import com.soluna.weather.ui.screens.WeatherActions
import com.soluna.weather.ui.screens.WeatherScreen
import com.soluna.weather.ui.screens.WidgetStudioScreen
import com.soluna.weather.ui.theme.SkyPalette
import com.soluna.weather.ui.theme.SolunaTheme
import com.soluna.weather.widget.WidgetRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: SolunaViewModel by viewModels()

    /** Tab được yêu cầu từ widget, lối tắt hoặc thông báo; số thứ hai đổi mỗi lần để nhận ra yêu cầu mới. */
    private var tabRequest by mutableStateOf<Pair<Int, Int>?>(null)
    private var resumeCount by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Nền luôn là bầu trời tối hoặc xanh đậm, nên biểu tượng hệ thống luôn để màu trắng
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // Xoay máy tạo lại Activity với intent cũ; không xử lý lại để người dùng không bị đẩy về tab khác
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            SolunaTheme { SolunaRoot(viewModel, tabRequest, resumeCount) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForeground()
    }

    /** Hộp thoại xin quyền chỉ tạm dừng app, không qua onStart, nên phải đếm ở đây thì danh sách quyền mới cập nhật. */
    override fun onResume() {
        super.onResume()
        resumeCount++
    }

    private fun handleIntent(intent: Intent?) {
        val nonce = (System.currentTimeMillis() and 0x7fffffff).toInt()
        when (intent?.action) {
            "com.soluna.weather.ACTION_SHORTCUT_REFRESH" -> {
                tabRequest = 0 to nonce
                viewModel.refreshWeather()
            }
            "com.soluna.weather.ACTION_SHORTCUT_LUNAR" -> tabRequest = 1 to nonce
            "com.soluna.weather.ACTION_SHORTCUT_STUDIO" -> tabRequest = 2 to nonce
            else -> if (intent?.hasExtra(WidgetRenderer.EXTRA_OPEN_TAB) == true) {
                tabRequest = intent.getIntExtra(WidgetRenderer.EXTRA_OPEN_TAB, 0).coerceIn(0, 3) to nonce
            }
        }
    }
}

@Composable
private fun SolunaRoot(viewModel: SolunaViewModel, tabRequest: Pair<Int, Int>?, resumeCount: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsState()
    val now by rememberNow(resumeCount)
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var handledRequest by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(tabRequest) {
        if (tabRequest != null && tabRequest.second != handledRequest) {
            handledRequest = tabRequest.second
            activeTab = tabRequest.first
        }
    }
    LaunchedEffect(now) { viewModel.onMinuteTick() }

    var showRadar by rememberSaveable { mutableStateOf(false) }

    // Nút Quay lại đưa về trang Thời tiết trước, rồi mới thoát
    BackHandler(enabled = activeTab != 0) { activeTab = 0 }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) viewModel.detectGpsLocation()
        else viewModel.notify("Chưa có quyền vị trí. Bạn vẫn có thể tìm địa điểm theo tên.")
    }
    val calendarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.isNotEmpty() && granted.values.all { it }) {
            viewModel.updateSettings { it.copy(googleCalendarSyncEnabled = true) }
            viewModel.syncGoogleCalendarNow()
        } else {
            viewModel.notify("Chưa có quyền Lịch nên chưa thể đồng bộ với Google.")
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) viewModel.notify("Thông báo đang tắt. Bạn có thể bật lại trong Cài đặt của máy.")
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(viewModel.exportBackupJson().toByteArray(Charsets.UTF_8))
                    }
                }.isSuccess
            }
            viewModel.notify(if (saved) "Đã lưu bản sao lưu" else "Chưa ghi được tệp. Thử chọn thư mục khác.")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val json = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { it.bufferedReader(Charsets.UTF_8).readText() }
                }.getOrNull()
            }
            if (json != null) viewModel.importBackupJson(json) else viewModel.notify("Không đọc được tệp này.")
        }
    }

    fun askLocation() = locationLauncher.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    )

    fun askCalendar() = calendarLauncher.launch(
        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
    )

    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun syncCalendar() {
        if (GoogleCalendarSyncManager.hasCalendarPermissions(context)) {
            viewModel.updateSettings { if (it.googleCalendarSyncEnabled) it else it.copy(googleCalendarSyncEnabled = true) }
            viewModel.syncGoogleCalendarNow()
        } else {
            askCalendar()
        }
    }

    val weather = state.weather
    val target = remember(weather, now) {
        if (weather != null) {
            val local = now.atZone(weather.zone()).toLocalDateTime()
            SkyPalette.resolve(
                weather.weatherCode, weather.isDay,
                WeatherAnalyzer.sunProgress(weather.sunriseIso, weather.sunsetIso, local)
            )
        } else {
            // Chưa có số liệu: đoán ngày hay đêm theo giờ máy để màn hình đầu tiên không lạc lõng
            val hour = now.atZone(java.time.ZoneId.systemDefault()).hour
            SkyPalette.resolve(3, hour in 6..17, null)
        }
    }
    val skyTop by animateColorAsState(target.top, tween(900), label = "skyTop")
    val skyMiddle by animateColorAsState(target.middle, tween(900), label = "skyMiddle")
    val skyBottom by animateColorAsState(target.bottom, tween(900), label = "skyBottom")
    val sky = target.copy(top = skyTop, middle = skyMiddle, bottom = skyBottom)

    CompositionLocalProvider(LocalSky provides target) {

    // Hỏi đúng một lần; lần sau bật trong Cài đặt, ô Tự cập nhật
    var askUpdate by rememberSaveable { mutableStateOf(AutoUpdate.shouldAsk(context)) }
    if (askUpdate) ConfirmDialog(
        title = "Để Soluna tự lên bản mới",
        message = "Chỉ cần làm một lần. Sự kiện, widget và cài đặt giữ nguyên.",
        confirmLabel = "Mở cài đặt",
        onConfirm = { askUpdate = false; AutoUpdate.markAsked(context); AutoUpdate.openPermission(context) },
        onDismiss = { askUpdate = false; AutoUpdate.markAsked(context) },
        steps = listOf("Chạm Mở cài đặt", "Bật “Cho phép từ nguồn này”"),
        danger = false
    )

    // Yêu cầu từ giọt nắng cạnh dock; mỗi lần chạm tăng một số để trang nhận ra
    var addRequest by rememberSaveable { mutableIntStateOf(0) }
    var pinRequest by rememberSaveable { mutableIntStateOf(0) }

    val backdrop = rememberLiquidBackdrop()
    GlassScene(target)
    val blur by animateDpAsState(if (openSheets > 0) 22.dp else 0.dp, tween(260), label = "blur")
    Box(modifier = Modifier.fillMaxSize().then(if (blur > 0.dp) Modifier.blur(blur) else Modifier)) {
      Box(modifier = Modifier.fillMaxSize().liquidBackdrop(backdrop).background(Brush.verticalGradient(sky.colors))) {
        SkyRibbonLayer()
        SkyCanvas(
            sky = target,
            windSpeedKmh = weather?.windSpeedKmh ?: 8.0,
            enabled = state.settings.isLiveAtmosphereEnabled() && openSheets == 0
        )

        // Giữ vị trí cuộn và trạng thái của từng tab khi chuyển qua lại
        val stateHolder = rememberSaveableStateHolder()
        AnimatedContent(
            targetState = activeTab,
            // Giữ nội dung thành một ảnh: bầu trời động ở dưới không bắt mọi tấm kính phải vẽ lại từng khung
            modifier = Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(260)) { it / 8 * direction } + fadeIn(tween(220)))
                    .togetherWith(slideOutHorizontally(tween(200)) { -it / 8 * direction } + fadeOut(tween(140)))
            },
            label = "tab"
        ) { tab ->
            stateHolder.SaveableStateProvider(tab) {
                when (tab) {
                    0 -> WeatherScreen(
                        state = state,
                        sky = sky,
                        now = now,
                        actions = WeatherActions(
                            onRefresh = viewModel::refreshWeather,
                            onPrefetchAllLocations = viewModel::prefetchAllLocations,
                            onSearchCities = viewModel::searchCities,
                            onSelectLocation = viewModel::selectLocationIndex,
                            onAddLocation = viewModel::addAndSelectLocation,
                            onRemoveLocation = viewModel::removeLocation,
                            onDetectGps = ::askLocation,
                            onUpdateSettings = viewModel::updateSettings,
                            onOpenLunarTab = { activeTab = 1 },
                            onOpenRadar = { showRadar = true }
                        )
                    )

                    1 -> LunarCalendarScreen(
                        state = state,
                        now = now,
                        addRequest = addRequest,
                        actions = CalendarActions(
                            onSyncGoogle = ::syncCalendar,
                            onToggleHolidays = { on -> viewModel.updateSettings { it.copy(showVietnameseSolarHolidays = on) } },
                            onImportGoogleAsSolar = viewModel::importGoogleEventAsSolar,
                            onAddLunar = viewModel::addLunarEvent,
                            onEditLunar = viewModel::updateLunarEvent,
                            onDeleteLunar = viewModel::deleteLunarEvent,
                            onAddSolar = { title, day, month, year, recurrence, allDay, hour, minute, remind, note ->
                                viewModel.addSolarEvent(title, day, month, year, recurrence, allDay, hour, minute, remind, note, null)
                            },
                            onEditSolar = viewModel::updateSolarEvent,
                            onDeleteSolar = viewModel::deleteSolarEvent,
                            onRemoveLunarLabels = viewModel::removeLunarDateLabels
                        )
                    )

                    2 -> WidgetStudioScreen(
                        state = state,
                        pinRequest = pinRequest,
                        onUpdateStyle = viewModel::updateWidgetStyle,
                        onNotify = viewModel::notify
                    )

                    else -> SettingsScreen(
                        state = state,
                        resumeKey = resumeCount,
                        actions = SettingsActions(
                            onUpdateSettings = viewModel::updateSettings,
                            onRefreshWeather = viewModel::refreshWeather,
                            onSwitchIcon = viewModel::switchAppIcon,
                            onSyncGoogle = ::syncCalendar,
                            onRefreshGoogle = viewModel::refreshGoogleCalendarState,
                            onToggleCalendar = viewModel::toggleSelectedGoogleCalendar,
                            onCleanupGoogle = viewModel::cleanupAllSolunaGoogleEvents,
                            onRequestLocation = ::askLocation,
                            onRequestNotifications = ::askNotifications,
                            onExportBackup = { exportLauncher.launch("soluna_backup.json") },
                            onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                            onNotify = viewModel::notify
                        )
                    )
                }
            }
        }

        // Dải mờ dưới cùng nằm trong phần nền để dock nhìn xuyên qua được
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, sky.bottom.copy(alpha = 0.72f))))
        )
      }

        FloatingGlassDock(
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            sky = sky,
            backdrop = backdrop,
            actionIcon = if (activeTab == 2) SolunaIcons.Pin else SolunaIcons.Add,
            actionLabel = if (activeTab == 2) "Ghim widget ra màn hình chính" else "Thêm sự kiện",
            onAction = { if (activeTab == 2) pinRequest++ else { activeTab = 1; addRequest++ } },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        // Vẽ thẳng trong màn hình chính thay vì mở cửa sổ riêng: trên ColorOS cửa sổ riêng bị đẩy xuống và mất phần đáy
        AnimatedVisibility(
            visible = showRadar && weather != null,
            enter = fadeIn(tween(200)) + scaleIn(tween(260), initialScale = 0.94f),
            exit = fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 0.96f)
        ) {
            if (weather != null) {
                BackHandler { showRadar = false }
                RadarScreen(
                    placeName = weather.location.name,
                    latitude = weather.location.latitude,
                    longitude = weather.location.longitude,
                    sky = target,
                    refreshKey = now.epochSecond / 600,
                    onClose = { showRadar = false }
                )
            }
        }
        StatusBanner(
            message = state.statusMessage,
            onShown = viewModel::clearStatusMessage,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp)
        )
    }
    }
}
