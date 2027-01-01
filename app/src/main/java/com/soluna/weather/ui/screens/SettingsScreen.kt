package com.soluna.weather.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soluna.weather.R
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.model.AppIconVariant
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.ActionRow
import com.soluna.weather.ui.components.ButtonTone
import com.soluna.weather.core.update.AutoUpdate
import com.soluna.weather.ui.components.GlassTiles
import com.soluna.weather.ui.components.CardHeader
import com.soluna.weather.ui.components.TileSpec
import com.soluna.weather.ui.components.ConfirmDialog
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.InnerShape
import com.soluna.weather.ui.components.SegmentedPicker
import com.soluna.weather.ui.components.fadeTop
import com.soluna.weather.ui.components.SolunaButton
import com.soluna.weather.ui.components.SolunaSheet
import com.soluna.weather.ui.components.SolunaTimePicker
import com.soluna.weather.ui.components.ToggleRow
import com.soluna.weather.ui.components.insetGlass
import com.soluna.weather.ui.components.LiquidSlider
import com.soluna.weather.ui.components.solunaTextFieldColors
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import com.soluna.weather.util.ClockAppHelper
import com.soluna.weather.util.ColorOsPermissionHelper
import kotlin.math.roundToInt

class SettingsActions(
    val onUpdateSettings: ((SolunaSettings) -> SolunaSettings) -> Unit,
    val onRefreshWeather: () -> Unit,
    val onSwitchIcon: (AppIconVariant) -> Unit,
    val onSyncGoogle: () -> Unit,
    val onRefreshGoogle: () -> Unit,
    val onToggleCalendar: (Long) -> Unit,
    val onCleanupGoogle: () -> Unit,
    val onRequestLocation: () -> Unit,
    val onRequestNotifications: () -> Unit,
    val onExportBackup: () -> Unit,
    val onImportBackup: () -> Unit,
    val onNotify: (String) -> Unit
)

/** Một yêu cầu chọn giờ đang mở. */
private class TimeRequest(val title: String, val hour: Int, val minute: Int, val apply: SolunaSettings.(Int, Int) -> SolunaSettings)

private fun clock(h: Int, m: Int) = "%02d:%02d".format(h, m)

@Composable
fun SettingsScreen(state: SolunaUiState, resumeKey: Int, actions: SettingsActions) {
    val settings = state.settings
    var timeRequest by remember { mutableStateOf<TimeRequest?>(null) }
    var showClockPicker by rememberSaveable { mutableStateOf(false) }
    var showCleanup by rememberSaveable { mutableStateOf(false) }
    val update = actions.onUpdateSettings

    /** Bật một loại thông báo thì xin quyền ngay lúc đó, khi lý do đã rõ ràng. */
    fun enableNotice(on: Boolean, change: (SolunaSettings) -> SolunaSettings) {
        update(change)
        if (on) actions.onRequestNotifications()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().fadeTop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text("Cài đặt", style = SolunaType.Screen, modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)) }
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            val granted = remember(resumeKey) { ColorOsPermissionHelper.getChecklist(context).let { list -> list.count { it.isGranted == true } to list.size } }
            var updateText by remember { mutableStateOf<String?>(null) }
            val updateStatus = remember(resumeKey, updateText) { AutoUpdate.status(context) }
            val noticesOn = listOf(settings.isEventReminderEnabled(), settings.isFullMoonReminderEnabled(), settings.morningBriefEnabled).count { it }
            var autoUpdate by remember(resumeKey) { mutableStateOf(AutoUpdate.enabled(context)) }
            val tiles = listOf(
                TileSpec("update", "Tự cập nhật", SolunaIcons.Refresh, if (AutoUpdate.canInstall(context)) SolunaColors.Lunar else SolunaColors.Warn, updateText ?: updateStatus,
                    switch = autoUpdate to { on: Boolean -> autoUpdate = on; AutoUpdate.setEnabled(context, on) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Tự tải và tự cài khi bạn không mở Soluna. Sự kiện, widget và cài đặt giữ nguyên.", style = SolunaType.Body, color = SolunaColors.TextSoft)
                        if (AutoUpdate.canInstall(context)) SolunaButton("Cập nhật ngay", {
                            AutoUpdate.checkNow(context) { state, _, text -> updateText = if (state == AutoUpdate.LATEST) null else text }
                        }, modifier = Modifier.fillMaxWidth())
                        else SolunaButton("Cho phép cài bản mới", { AutoUpdate.openPermission(context) }, modifier = Modifier.fillMaxWidth())
                    }
                },
                TileSpec("perm", "Để widget luôn chạy", SolunaIcons.Battery, if (granted.first == granted.second) SolunaColors.Lunar else SolunaColors.Warn, "${granted.first}/${granted.second} quyền đã cấp", value = if (granted.first < granted.second) "Cấp nốt" else null) { PermissionsCard(resumeKey, actions) },
                TileSpec("remind", "Nhắc nhở", SolunaIcons.Bell, SolunaColors.Lunar, "Đang bật $noticesOn/3") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        CardHeader("Nhắc nhở", icon = SolunaIcons.Bell)
                        ToggleRow(
                            "Nhắc sự kiện", settings.isEventReminderEnabled(),
                            { on -> enableNotice(on) { it.copy(eventReminderEnabled = on) } },
                            subtitle = "Ngày giỗ, sinh nhật, lịch hẹn trong Soluna"
                        )
                        ToggleRow(
                            "Nhắc Rằm và mùng 1", settings.isFullMoonReminderEnabled(),
                            { on -> enableNotice(on) { it.copy(fullMoonReminderEnabled = on) } },
                            subtitle = "Báo trước một ngày để kịp chuẩn bị"
                        )
                        if (settings.isEventReminderEnabled() || settings.isFullMoonReminderEnabled()) {
                            ActionRow("Giờ nhắc", {
                                timeRequest = TimeRequest("Giờ nhắc sự kiện", settings.safeReminderHour(), settings.safeReminderMinute()) { h, m ->
                                    copy(eventReminderHour = h, eventReminderMinute = m)
                                }
                            }, value = clock(settings.safeReminderHour(), settings.safeReminderMinute()))
                        }
                        ToggleRow(
                            "Bản tin buổi sáng", settings.morningBriefEnabled,
                            { on -> enableNotice(on) { it.copy(morningBriefEnabled = on) } },
                            subtitle = "Thời tiết và lịch trong ngày, mỗi sáng một lần"
                        )
                        if (settings.morningBriefEnabled) {
                            ActionRow("Giờ gửi bản tin", {
                                timeRequest = TimeRequest("Giờ gửi bản tin", settings.safeBriefHour(), settings.safeBriefMinute()) { h, m ->
                                    copy(morningBriefHour = h, morningBriefMinute = m)
                                }
                            }, value = clock(settings.safeBriefHour(), settings.safeBriefMinute()))
                        }
                    }
                },
                TileSpec("alert", "Cảnh báo thời tiết", SolunaIcons.Umbrella, SolunaColors.Lunar, "Mưa, không khí xấu, trời lạnh",
                    switch = settings.earlyRainAqiAlerts to { on: Boolean -> enableNotice(on) { it.copy(earlyRainAqiAlerts = on) } }) { AlertsCard(settings, update, ::enableNotice) },
                TileSpec("day", "Lịch trình trong ngày", SolunaIcons.Schedule, SolunaColors.Lunar, "Tải số liệu mỗi ${if (settings.refreshIntervalMinutes >= 60) "${settings.refreshIntervalMinutes / 60} giờ" else "${settings.refreshIntervalMinutes} phút"}") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        CardHeader("Lịch trình trong ngày", icon = SolunaIcons.Schedule)
                        ToggleRow(
                            "Giờ ra đường", settings.isCommuteEnabled(), { on -> update { it.copy(commuteEnabled = on) } },
                            subtitle = "Dự báo riêng cho lúc đi làm và lúc về"
                        )
                        if (settings.isCommuteEnabled()) {
                            ActionRow("Buổi sáng", {
                                timeRequest = TimeRequest("Giờ ra đường buổi sáng", settings.morningCommuteHour, settings.morningCommuteMinute) { h, m ->
                                    copy(morningCommuteHour = h, morningCommuteMinute = m)
                                }
                            }, value = clock(settings.morningCommuteHour, settings.morningCommuteMinute))
                            ActionRow("Buổi chiều", {
                                timeRequest = TimeRequest("Giờ ra đường buổi chiều", settings.eveningCommuteHour, settings.eveningCommuteMinute) { h, m ->
                                    copy(eveningCommuteHour = h, eveningCommuteMinute = m)
                                }
                            }, value = clock(settings.eveningCommuteHour, settings.eveningCommuteMinute))
                        }
                        ToggleRow(
                            "Giờ yên lặng", settings.quietHoursEnabled, { on -> update { it.copy(quietHoursEnabled = on) } },
                            subtitle = "Không cảnh báo, không tải số liệu ngầm"
                        )
                        if (settings.quietHoursEnabled) {
                            ActionRow("Bắt đầu", {
                                timeRequest = TimeRequest("Giờ yên lặng bắt đầu", settings.quietStartHour, settings.quietStartMinute) { h, m ->
                                    copy(quietStartHour = h, quietStartMinute = m)
                                }
                            }, value = clock(settings.quietStartHour, settings.quietStartMinute))
                            ActionRow("Kết thúc", {
                                timeRequest = TimeRequest("Giờ yên lặng kết thúc", settings.quietEndHour, settings.quietEndMinute) { h, m ->
                                    copy(quietEndHour = h, quietEndMinute = m)
                                }
                            }, value = clock(settings.quietEndHour, settings.quietEndMinute))
                        }
                        Text("Tự cập nhật ngầm mỗi", style = SolunaType.Label, color = SolunaColors.TextSoft)
                        SegmentedPicker(
                            listOf(15 to "15 phút", 30 to "30 phút", 60 to "1 giờ", 120 to "2 giờ", 180 to "3 giờ"),
                            settings.refreshIntervalMinutes, { mins -> update { it.copy(refreshIntervalMinutes = mins) } }
                        )
                    }
                },
                TileSpec("google", "Lịch Google", SolunaIcons.Sync, SolunaColors.Lunar, "Đồng bộ sự kiện và ngày Âm") { GoogleCalendarCard(state, resumeKey, actions, onCleanup = { showCleanup = true }) },
                TileSpec("look", "Hiển thị", SolunaIcons.Palette, SolunaColors.Lunar, "Đơn vị gió, đồng hồ") { AppearanceCard(settings, actions, onPickClock = { showClockPicker = true }) },
                TileSpec("data", "Dữ liệu", SolunaIcons.Download, SolunaColors.Lunar, "Sao lưu và khôi phục") { DataCard(settings, actions) },
                TileSpec("about", "Giới thiệu", SolunaIcons.Info, SolunaColors.Lunar, "Phiên bản ${AutoUpdate.version(context)}") { AboutCard() }
            )
            var opened by rememberSaveable { mutableStateOf("") }
            val set = opened.split(",").filter { it.isNotEmpty() }.toSet()
            val toggle = { id: String -> opened = (if (id in set) set - id else set + id).joinToString(",") }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                GlassTiles(tiles.take(2), set, toggle)
                GlassTiles(tiles.drop(2), set, toggle)
            }
        }
    }

    timeRequest?.let { request ->
        SolunaTimePicker(request.title, request.hour, request.minute, onDismiss = { timeRequest = null }) { h, m ->
            update { request.apply(it, h, m) }
            timeRequest = null
        }
    }
    if (showCleanup) {
        ConfirmDialog(
            title = "Xoá sự kiện Soluna trên Google?",
            message = "Mọi sự kiện mà Soluna đã đưa lên Lịch Google sẽ bị xoá. Sự kiện trong Soluna và lịch riêng của bạn trên Google vẫn còn.",
            confirmLabel = "Xoá trên Google",
            onConfirm = { showCleanup = false; actions.onCleanupGoogle() },
            onDismiss = { showCleanup = false }
        )
    }
    if (showClockPicker) {
        ClockAppSheet(settings.safeClockPackage(), onDismiss = { showClockPicker = false }) { pkg ->
            update { it.copy(preferredClockPackage = pkg) }
            showClockPicker = false
        }
    }
}

@Composable
private fun PermissionsCard(resumeKey: Int, actions: SettingsActions) {
    val context = LocalContext.current
    val items = remember(resumeKey) { ColorOsPermissionHelper.getChecklist(context) }
    val missing = items.count { it.isGranted == false }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Để widget luôn chạy", icon = SolunaIcons.Battery) {
            if (missing == 0) Icon(SolunaIcons.CheckCircle, contentDescription = "Đã đủ quyền", tint = SolunaColors.Good, modifier = Modifier.size(22.dp))
        }
        items.forEach { item ->
            Row(modifier = Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = SolunaType.Body)
                    Text(item.subtitle, style = SolunaType.Label, color = SolunaColors.TextFaint)
                }
                Spacer(Modifier.width(12.dp))
                if (item.isGranted == true) {
                    Icon(SolunaIcons.Check, contentDescription = "Đã cấp", tint = SolunaColors.Good, modifier = Modifier.size(24.dp))
                } else {
                    SolunaButton(item.actionLabel, {
                        when (item.id) {
                            "battery" -> ColorOsPermissionHelper.openBatteryOptimizationSettings(context)
                            "autolaunch" -> ColorOsPermissionHelper.openColorOsAutoLaunch(context)
                            "location" -> actions.onRequestLocation()
                            "notification" -> actions.onRequestNotifications()
                        }
                    }, tone = if (item.isGranted == false) ButtonTone.PRIMARY else ButtonTone.GLASS)
                }
            }
        }
    }
}

@Composable
private fun AlertsCard(
    settings: SolunaSettings,
    update: ((SolunaSettings) -> SolunaSettings) -> Unit,
    enableNotice: (Boolean, (SolunaSettings) -> SolunaSettings) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Cảnh báo thời tiết", icon = SolunaIcons.Umbrella)
        AnimatedVisibility(settings.earlyRainAqiAlerts) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ThresholdSlider("Báo mưa khi khả năng từ", settings.rainAlertThreshold.takeIf { it > 0 } ?: 65, "%", 30f..90f, 5) { v ->
                    update { it.copy(rainAlertThreshold = v) }
                }
                ThresholdSlider("Báo không khí khi AQI từ", settings.aqiAlertThreshold.takeIf { it > 0 } ?: 150, "", 100f..250f, 10) { v ->
                    update { it.copy(aqiAlertThreshold = v) }
                }
                ThresholdSlider("Báo lạnh khi giảm từ", settings.coldDropThreshold.takeIf { it > 0 } ?: 5, "°", 3f..10f, 1) { v ->
                    update { it.copy(coldDropThreshold = v) }
                }
            }
        }
        ToggleRow(
            "Nhiệt độ trên thanh trạng thái", settings.statusBarTempEnabled,
            { on -> enableNotice(on) { it.copy(statusBarTempEnabled = on) } },
            subtitle = "Hiện con số ngay cạnh đồng hồ của máy"
        )
    }
}

@Composable
private fun ThresholdSlider(
    label: String,
    value: Int,
    unit: String,
    range: ClosedFloatingPointRange<Float>,
    step: Int,
    onChange: (Int) -> Unit
) {
    Column {
        Row {
            Text(label, style = SolunaType.Body, modifier = Modifier.weight(1f))
            Text("$value$unit", style = SolunaType.BodyStrong)
        }
        LiquidSlider(
            value = value.toFloat().coerceIn(range),
            onValueChange = { raw ->
                val snapped = (raw / step).roundToInt() * step
                if (snapped != value) onChange(snapped)
            },
            valueRange = range
        )
    }
}

@Composable
private fun GoogleCalendarCard(state: SolunaUiState, resumeKey: Int, actions: SettingsActions, onCleanup: () -> Unit) {
    val context = LocalContext.current
    val settings = state.settings
    val update = actions.onUpdateSettings
    val granted = remember(resumeKey) { GoogleCalendarSyncManager.hasCalendarPermissions(context) }
    val focus = LocalFocusManager.current
    var keyword by rememberSaveable { mutableStateOf(settings.safeCalendarFilterKeyword()) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Lịch Google", icon = SolunaIcons.Sync)
        ToggleRow(
            "Đồng bộ hai chiều", settings.googleCalendarSyncEnabled,
            { on -> if (on) actions.onSyncGoogle() else update { it.copy(googleCalendarSyncEnabled = false) } },
            subtitle = if (granted) "Dùng lịch đã đăng nhập trên máy" else "Cần quyền đọc và ghi Lịch"
        )
        if (settings.googleCalendarSyncEnabled) {
            ToggleRow("Đưa sự kiện Âm lịch lên Google", settings.googleCalendarPushLunar, { on -> update { it.copy(googleCalendarPushLunar = on) } })
            ToggleRow("Đưa sự kiện Dương lịch lên Google", settings.isPushSolarEnabled(), { on -> update { it.copy(googleCalendarPushSolar = on) } })
            ToggleRow("Lấy lịch hẹn 45 ngày tới", settings.googleCalendarPullEvents, { on ->
                update { it.copy(googleCalendarPullEvents = on) }
                actions.onRefreshGoogle()
            })
            if (state.googleCalendars.isNotEmpty()) {
                val selected = settings.safeSelectedCalendarIds().toSet()
                Text("Lịch dùng để đồng bộ", style = SolunaType.Label, color = SolunaColors.TextSoft)
                state.googleCalendars.forEach { cal ->
                    val active = cal.id in selected
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).insetGlass(active = active)
                            .clickable { actions.onToggleCalendar(cal.id) }.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(cal.displayName, style = SolunaType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (cal.isWritable) cal.accountName else "Chỉ đọc", style = SolunaType.Label,
                                color = SolunaColors.TextFaint, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (active) Icon(SolunaIcons.Check, contentDescription = "Đang chọn", modifier = Modifier.size(22.dp))
                    }
                }
            }
            OutlinedTextField(
                value = keyword, onValueChange = { keyword = it },
                label = { Text("Chỉ lấy lịch có chứa từ") },
                supportingText = { Text("Để trống để lấy tất cả", style = SolunaType.Caption, color = SolunaColors.TextFaint) },
                singleLine = true, textStyle = SolunaType.Body, shape = InnerShape, colors = solunaTextFieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    update { it.copy(googleCalendarFilterKeyword = keyword.trim()) }
                    actions.onRefreshGoogle()
                    focus.clearFocus()
                }),
                modifier = Modifier.fillMaxWidth()
            )
            SolunaButton(
                if (state.isSyncingCalendar) "Đang đồng bộ" else "Đồng bộ ngay",
                {
                    if (keyword.trim() != settings.safeCalendarFilterKeyword()) update { it.copy(googleCalendarFilterKeyword = keyword.trim()) }
                    actions.onSyncGoogle()
                },
                enabled = !state.isSyncingCalendar, modifier = Modifier.fillMaxWidth()
            )
        }
        if (granted) ActionRow("Xoá sự kiện Soluna trên Google", onCleanup)
    }
}

@Composable
private fun AppearanceCard(settings: SolunaSettings, actions: SettingsActions, onPickClock: () -> Unit) {
    val context = LocalContext.current
    val update = actions.onUpdateSettings
    val clockLabel = remember(settings.preferredClockPackage) { ClockAppHelper.getAppLabel(context, settings.safeClockPackage()) }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Hiển thị", icon = SolunaIcons.Palette)
        ToggleRow(
            "Bầu trời chuyển động", settings.isLiveAtmosphereEnabled(), { on -> update { it.copy(liveAtmosphereEnabled = on) } },
            subtitle = "Mưa, sao, mây trôi theo thời tiết thật"
        )
        ToggleRow("Hiện ngày lễ Việt Nam", settings.isSolarHolidaysShown(), { on -> update { it.copy(showVietnameseSolarHolidays = on) } })
        Text("Tuần bắt đầu từ", style = SolunaType.Label, color = SolunaColors.TextSoft)
        SegmentedPicker(listOf(false to "Thứ Hai", true to "Chủ Nhật"), settings.weekStartsSunday, { v -> update { it.copy(weekStartsSunday = v) } })
        Text("Đơn vị gió", style = SolunaType.Label, color = SolunaColors.TextSoft)
        SegmentedPicker(listOf(false to "km/h", true to "m/s"), settings.windUnitMs, { v -> update { it.copy(windUnitMs = v) } })
        ActionRow("Chạm đồng hồ trên widget để mở", onPickClock, subtitle = clockLabel, icon = SolunaIcons.Alarm)

        Text("Biểu tượng app", style = SolunaType.Label, color = SolunaColors.TextSoft)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple(AppIconVariant.DEFAULT, R.drawable.ic_launcher_art_default, "Xanh"),
                Triple(AppIconVariant.DARK, R.drawable.ic_launcher_art_dark, "Tối"),
                Triple(AppIconVariant.FROSTED, R.drawable.ic_launcher_art_frosted, "Sáng")
            ).forEach { (variant, art, name) ->
                val active = settings.safeIconVariant() == variant
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .insetGlass(active = active)
                        .then(if (active) Modifier.border(1.5.dp, Color.White, InnerShape) else Modifier)
                        .clickable { actions.onSwitchIcon(variant) }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(painterResource(art), contentDescription = null, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)))
                    Text(name, style = SolunaType.Label)
                }
            }
        }
    }
}

@Composable
private fun DataCard(settings: SolunaSettings, actions: SettingsActions) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var token by rememberSaveable { mutableStateOf(settings.safeWaqiToken()) }
    val focus = LocalFocusManager.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Dữ liệu", icon = SolunaIcons.Download)
        Text("Bản sao lưu gồm cài đặt, địa điểm và toàn bộ sự kiện.", style = SolunaType.Body, color = SolunaColors.TextSoft)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SolunaButton("Sao lưu", actions.onExportBackup, icon = SolunaIcons.Upload, modifier = Modifier.weight(1f))
            SolunaButton("Khôi phục", actions.onImportBackup, tone = ButtonTone.GLASS, icon = SolunaIcons.Download, modifier = Modifier.weight(1f))
        }
        ActionRow(
            "Dùng trạm đo không khí WAQI", { expanded = !expanded },
            subtitle = if (settings.safeWaqiToken().isBlank()) "Đang dùng Open-Meteo, không cần mã" else "Đã gắn mã riêng",
            icon = SolunaIcons.Key
        )
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Số đo từ trạm mặt đất gần bạn, chính xác hơn mô hình. Xin mã miễn phí tại aqicn.org/data-platform/token.",
                    style = SolunaType.Label, color = SolunaColors.TextSoft
                )
                OutlinedTextField(
                    value = token, onValueChange = { token = it }, label = { Text("Mã WAQI") }, singleLine = true,
                    textStyle = SolunaType.Body, shape = InnerShape, colors = solunaTextFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                SolunaButton("Lưu mã", {
                    actions.onUpdateSettings { it.copy(waqiToken = token.trim()) }
                    actions.onRefreshWeather()
                    focus.clearFocus()
                    actions.onNotify(if (token.isBlank()) "Đã chuyển về Open-Meteo" else "Đã lưu mã, đang tải lại số liệu không khí")
                }, tone = ButtonTone.GLASS, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CardHeader("Soluna $version", icon = SolunaIcons.Info)
        Text(
            "Thời tiết: Open-Meteo (CC BY 4.0), WAQI. Radar: RainViewer. Bản đồ: Natural Earth, GeoNames (CC BY 4.0). " +
                "Phông chữ Be Vietnam Pro (OFL). Biểu tượng Material Icons (Apache 2.0). " +
                "Âm lịch tính ngay trên máy theo múi giờ Việt Nam, không cần mạng.",
            style = SolunaType.Label, color = SolunaColors.TextSoft
        )
    }
}

@Composable
private fun ClockAppSheet(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val apps = remember { ClockAppHelper.getAvailableClockApps(context) }
    SolunaSheet(title = "Mở app nào khi chạm đồng hồ", onDismiss = onDismiss) {
        (listOf("" to "Tự chọn đồng hồ của máy") + apps.map { it.packageName to it.label }).forEach { (pkg, label) ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).insetGlass(active = pkg == current)
                    .clickable { onPick(pkg) }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = SolunaType.Body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (pkg == current) Icon(SolunaIcons.Check, contentDescription = "Đang chọn", modifier = Modifier.size(22.dp))
            }
        }
    }
}
