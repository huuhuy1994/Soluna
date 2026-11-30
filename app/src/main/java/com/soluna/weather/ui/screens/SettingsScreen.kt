package com.soluna.weather.ui.screens

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.soluna.weather.R
import com.soluna.weather.data.calendar.GoogleCalendarInfo
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.model.AppIconVariant
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.ui.components.solunaGlassTextFieldColors
import com.soluna.weather.util.ClockAppHelper
import com.soluna.weather.util.ColorOsPermissionHelper
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: SolunaSettings,
    googleCalendars: List<GoogleCalendarInfo> = emptyList(),
    isSyncingCalendar: Boolean = false,
    onRefreshGoogleCalendars: () -> Unit = {},
    onToggleGoogleCalendarId: (Long) -> Unit = {},
    onCleanupSolunaGoogleEvents: () -> Unit = {},
    onSyncGoogleCalendarNow: () -> Unit = {},
    onRequestCalendarPerm: () -> Unit = {},
    onUpdateSettings: ((SolunaSettings) -> SolunaSettings) -> Unit,
    onRefreshWeather: () -> Unit,
    onSwitchIcon: (AppIconVariant) -> Unit,
    onRequestLocationPerm: () -> Unit,
    onRequestNotificationPerm: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var waqiInput by remember(settings.safeWaqiToken()) { mutableStateOf(settings.safeWaqiToken()) }
    var filterKwInput by remember(settings.safeCalendarFilterKeyword()) { mutableStateOf(settings.safeCalendarFilterKeyword()) }
    var resumeTrigger by remember { mutableIntStateOf(0) }
    var showClockPicker by remember { mutableStateOf(false) }
    var showCleanupConfirm by remember { mutableStateOf(false) }
    var expandAlertThresholds by remember { mutableStateOf(false) }
    var expandWaqiBox by remember { mutableStateOf(settings.safeWaqiToken().isNotBlank()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTrigger++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(resumeTrigger) {
        if (GoogleCalendarSyncManager.hasCalendarPermissions(context)) {
            onRefreshGoogleCalendars()
        }
    }

    val checklist = remember(resumeTrigger) { ColorOsPermissionHelper.getChecklist(context) }
    val hasCalPerm = remember(resumeTrigger) { GoogleCalendarSyncManager.hasCalendarPermissions(context) }

    fun openTimePicker(initHour: Int, initMinute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(h, m) },
            initHour.coerceIn(0, 23),
            initMinute.coerceIn(0, 59),
            true
        ).show()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Cài đặt Soluna", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text("Gọn gàng, tiết kiệm pin và tối ưu chạy nền trên ColorOS 17", color = Color.White.copy(alpha = 0.74f), fontSize = 12.sp)
        }

        // Card 1: Lịch trình & Thông báo
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Lịch trình & Thông báo", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    SettingSwitch(
                        title = "Khung giờ ra đường",
                        subtitle = "Hiển thị Sáng/Chiều trên Trang chủ & Widget",
                        checked = settings.isCommuteEnabled()
                    ) { c -> onUpdateSettings { it.copy(commuteEnabled = c) } }

                    if (settings.isCommuteEnabled()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimeSlotChip("Sáng", "%02d:%02d".format(settings.morningCommuteHour, settings.morningCommuteMinute), Modifier.weight(1f)) {
                                openTimePicker(settings.morningCommuteHour, settings.morningCommuteMinute) { h, m ->
                                    onUpdateSettings { it.copy(morningCommuteHour = h, morningCommuteMinute = m) }
                                }
                            }
                            TimeSlotChip("Chiều", "%02d:%02d".format(settings.eveningCommuteHour, settings.eveningCommuteMinute), Modifier.weight(1f)) {
                                openTimePicker(settings.eveningCommuteHour, settings.eveningCommuteMinute) { h, m ->
                                    onUpdateSettings { it.copy(eveningCommuteHour = h, eveningCommuteMinute = m) }
                                }
                            }
                        }
                    }

                    SettingSwitch(
                        title = "Chế độ ngủ đêm",
                        subtitle = "Tạm dừng đồng bộ mạng từ ${"%02d:%02d".format(settings.quietStartHour, settings.quietStartMinute)} đến ${"%02d:%02d".format(settings.quietEndHour, settings.quietEndMinute)}",
                        checked = settings.quietHoursEnabled
                    ) { c -> onUpdateSettings { it.copy(quietHoursEnabled = c) } }

                    if (settings.quietHoursEnabled) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimeSlotChip("Bắt đầu", "%02d:%02d".format(settings.quietStartHour, settings.quietStartMinute), Modifier.weight(1f)) {
                                openTimePicker(settings.quietStartHour, settings.quietStartMinute) { h, m ->
                                    onUpdateSettings { it.copy(quietStartHour = h, quietStartMinute = m) }
                                }
                            }
                            TimeSlotChip("Kết thúc", "%02d:%02d".format(settings.quietEndHour, settings.quietEndMinute), Modifier.weight(1f)) {
                                openTimePicker(settings.quietEndHour, settings.quietEndMinute) { h, m ->
                                    onUpdateSettings { it.copy(quietEndHour = h, quietEndMinute = m) }
                                }
                            }
                        }
                    }

                    SettingSwitch(
                        title = "Tóm tắt sáng sớm (Morning Brief)",
                        subtitle = "Gửi 1 bản tin gọn lúc ${"%02d:%02d".format(settings.safeBriefHour(), settings.safeBriefMinute())}",
                        checked = settings.morningBriefEnabled
                    ) { c -> onUpdateSettings { it.copy(morningBriefEnabled = c) } }

                    if (settings.morningBriefEnabled) {
                        TimeSlotChip("Giờ gửi bản tin sáng", "%02d:%02d".format(settings.safeBriefHour(), settings.safeBriefMinute()), Modifier.fillMaxWidth()) {
                            openTimePicker(settings.safeBriefHour(), settings.safeBriefMinute()) { h, m ->
                                onUpdateSettings { it.copy(morningBriefHour = h, morningBriefMinute = m) }
                            }
                        }
                    }

                    SettingSwitch(
                        title = "Cảnh báo mưa, trở lạnh & AQI xấu",
                        subtitle = "Nhắc sớm 1–2 dòng tối ưu cho màn hình khóa & đồng hồ",
                        checked = settings.earlyRainAqiAlerts
                    ) { c -> onUpdateSettings { it.copy(earlyRainAqiAlerts = c) } }

                    if (settings.earlyRainAqiAlerts) {
                        Text(
                            text = if (expandAlertThresholds) "Thu gọn ngưỡng cảnh báo ▴" else "Tùy chỉnh ngưỡng cảnh báo ▾",
                            color = Color(0xFF7AD7FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { expandAlertThresholds = !expandAlertThresholds }
                        )
                        AnimatedVisibility(visible = expandAlertThresholds) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val rainVal = settings.rainAlertThreshold.takeIf { it > 0 } ?: 65
                                val aqiVal = settings.aqiAlertThreshold.takeIf { it > 0 } ?: 150
                                val coldVal = settings.coldDropThreshold.takeIf { it > 0 } ?: 5
                                Text("Báo sắp mưa: ≥ $rainVal%", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp)
                                Slider(value = rainVal.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(rainAlertThreshold = (v / 5f).roundToInt() * 5) } }, valueRange = 30f..90f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8)))
                                Text("Báo AQI xấu: ≥ $aqiVal", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp)
                                Slider(value = aqiVal.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(aqiAlertThreshold = (v / 10f).roundToInt() * 10) } }, valueRange = 100f..250f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFFFDBA74)))
                                Text("Báo trở lạnh: giảm ≥ ${coldVal}°C", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp)
                                Slider(value = coldVal.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(coldDropThreshold = v.roundToInt()) } }, valueRange = 3f..10f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF9BDFFF)))
                            }
                        }
                    }

                    SettingSwitch(
                        title = "Ghim nhiệt độ trên thanh trạng thái",
                        subtitle = "Hiển thị thẻ tóm tắt nhiệt độ & AQI trong khay thông báo",
                        checked = settings.statusBarTempEnabled
                    ) { c -> onUpdateSettings { it.copy(statusBarTempEnabled = c) } }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15 to "15p", 30 to "30p", 60 to "1h", 120 to "2h", 180 to "3h").forEach { (mins, lbl) ->
                            val selected = settings.refreshIntervalMinutes == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (selected) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.12f))
                                    .clickable { onUpdateSettings { it.copy(refreshIntervalMinutes = mins) } }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (selected) Color(0xFF0A1931) else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Đồng bộ Lịch Google (2-way + Multi-calendar + Filter + Cleanup)
        item {
            val selectedCalIds = settings.safeSelectedCalendarIds().toSet()
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Đồng bộ Lịch Google", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    SettingSwitch(
                        title = "Bật đồng bộ 2 chiều với Lịch Google",
                        subtitle = if (hasCalPerm) "Tự đồng bộ khi thêm/sửa/xóa sự kiện Âm lịch" else "Chạm để cấp quyền đọc/ghi Lịch trên thiết bị",
                        checked = settings.googleCalendarSyncEnabled
                    ) { c ->
                        if (c && !hasCalPerm) onRequestCalendarPerm()
                        onUpdateSettings { it.copy(googleCalendarSyncEnabled = c) }
                        if (c && hasCalPerm) onSyncGoogleCalendarNow()
                    }

                    if (settings.googleCalendarSyncEnabled) {
                        SettingSwitch(
                            title = "Đẩy sự kiện Âm lịch lên Google",
                            subtitle = "Tự tạo sự kiện Âm lịch & nhắc trước vào lịch đã chọn",
                            checked = settings.googleCalendarPushLunar
                        ) { c -> onUpdateSettings { it.copy(googleCalendarPushLunar = c) } }

                        SettingSwitch(
                            title = "Đẩy sự kiện Dương lịch lên Google",
                            subtitle = "Đồng bộ sinh nhật, kỷ niệm & lịch hẹn Dương lịch sang Google",
                            checked = settings.isPushSolarEnabled()
                        ) { c -> onUpdateSettings { it.copy(googleCalendarPushSolar = c) } }

                        SettingSwitch(
                            title = "Đọc lịch Google sắp tới (45 ngày)",
                            subtitle = "Hiện chấm xanh trên Lịch tháng & danh sách trong tab Lịch Âm",
                            checked = settings.googleCalendarPullEvents
                        ) { c -> onUpdateSettings { it.copy(googleCalendarPullEvents = c) } }

                        if (googleCalendars.isNotEmpty()) {
                            Text("Chọn các lịch muốn đồng bộ (chạm để bật/tắt nhiều lịch):", color = Color.White.copy(alpha = 0.80f), fontSize = 11.5.sp)
                            googleCalendars.take(6).forEach { cal ->
                                val activeCal = cal.id in selectedCalIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (activeCal) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                                        .clickable { onToggleGoogleCalendarId(cal.id) }
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cal.displayName, color = Color.White, fontSize = 12.5.sp, fontWeight = if (activeCal) FontWeight.Bold else FontWeight.Normal)
                                        if (cal.accountName.isNotBlank()) {
                                            Text(cal.accountName, color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
                                        }
                                    }
                                    Text(
                                        text = if (activeCal) "✓ Bật" else "Ẩn",
                                        color = if (activeCal) Color(0xFF7AD7FF) else Color.White.copy(alpha = 0.45f),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = filterKwInput,
                            onValueChange = {
                                filterKwInput = it
                                onUpdateSettings { s -> s.copy(googleCalendarFilterKeyword = it) }
                            },
                            label = { Text("Lọc lịch Google theo từ khóa (để trống = lấy hết)") },
                            singleLine = true,
                            colors = solunaGlassTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (hasCalPerm) onSyncGoogleCalendarNow() else onRequestCalendarPerm()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(99.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF53CCF8))
                            ) {
                                Text(
                                    text = if (isSyncingCalendar) "Đang đồng bộ..." else "Đồng bộ ngay",
                                    color = Color(0xFF0A1931),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            Button(
                                onClick = { showCleanupConfirm = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(99.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.20f))
                            ) {
                                Text("Dọn sự kiện", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Card 3: Đồng hồ, Lịch & Hiển thị
        item {
            val currentClockLabel = ClockAppHelper.getAppLabel(context, settings.safeClockPackage())
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Đồng hồ, Lịch & Hiển thị", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { showClockPicker = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App mở khi bấm vào Giờ", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(currentClockLabel, color = Color(0xFF9BDFFF), fontSize = 11.5.sp)
                        }
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(ClockAppHelper.buildClockLaunchIntent(context, settings.safeClockPackage()))
                            }
                        }) {
                            Text("Mở thử", color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold)
                        }
                    }

                    SettingSwitch(
                        title = "Ngày lễ Dương lịch Việt Nam",
                        subtitle = "Hiển thị 8/3, 30/4, 1/5, 2/9, 20/10, 20/11... trên Lịch & Morning Brief",
                        checked = settings.isSolarHolidaysShown()
                    ) { c -> onUpdateSettings { it.copy(showVietnameseSolarHolidays = c) } }

                    // First day of week selector (Monday / Sunday)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "Đầu tuần: Thứ 2", true to "Đầu tuần: Chủ Nhật").forEach { (isSun, lbl) ->
                            val sel = settings.weekStartsSunday == isSun
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.12f))
                                    .clickable { onUpdateSettings { it.copy(weekStartsSunday = isSun) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    SettingSwitch(
                        title = "Hiệu ứng bầu trời sống động",
                        subtitle = "Ánh nắng, hạt mưa nghiêng theo gió, sương và sao đêm nhẹ",
                        checked = settings.isLiveAtmosphereEnabled()
                    ) { c -> onUpdateSettings { it.copy(liveAtmosphereEnabled = c) } }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "Gió: km/h", true to "Gió: m/s").forEach { (isMs, lbl) ->
                            val sel = settings.windUnitMs == isMs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.12f))
                                    .clickable { onUpdateSettings { it.copy(windUnitMs = isMs) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppIconVariant.entries.forEach { variant ->
                            val selected = settings.safeIconVariant() == variant
                            val previewRes = when (variant) {
                                AppIconVariant.DEFAULT -> R.drawable.ic_launcher_art_default
                                AppIconVariant.DARK -> R.drawable.ic_launcher_art_dark
                                AppIconVariant.FROSTED -> R.drawable.ic_launcher_art_frosted
                            }
                            val shortName = when (variant) {
                                AppIconVariant.DEFAULT -> "Azure"
                                AppIconVariant.DARK -> "Obsidian"
                                AppIconVariant.FROSTED -> "Frosted"
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.09f))
                                    .clickable { onSwitchIcon(variant) }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Image(painter = painterResource(previewRes), contentDescription = shortName, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)))
                                Text(shortName, color = Color.White, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        }

        // Card 4: Quyền chạy nền ColorOS
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quyền chạy nền ColorOS", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    checklist.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (item.isGranted) "✓ " else "• "}${item.title}",
                                    color = if (item.isGranted) Color(0xFF9BFFB8) else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(item.subtitle, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = {
                                when (item.id) {
                                    "battery" -> ColorOsPermissionHelper.openBatteryOptimizationSettings(context)
                                    "autolaunch" -> ColorOsPermissionHelper.openColorOsAutoLaunch(context)
                                    "location" -> onRequestLocationPerm()
                                    "notification" -> onRequestNotificationPerm()
                                }
                            }) {
                                Text(item.actionLabel, color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Card 5: Dữ liệu & Sao lưu
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dữ liệu & Sao lưu", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    Text(
                        text = if (expandWaqiBox) "Ẩn cấu hình trạm WAQI ▴" else "Tùy chọn: Gắn Token trạm quan trắc WAQI ▾",
                        color = Color(0xFF7AD7FF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { expandWaqiBox = !expandWaqiBox }
                    )
                    AnimatedVisibility(visible = expandWaqiBox) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = waqiInput,
                                onValueChange = { waqiInput = it },
                                label = { Text("WAQI Token (để trống dùng Open-Meteo)") },
                                singleLine = true,
                                colors = solunaGlassTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onUpdateSettings { it.copy(waqiToken = waqiInput.trim()) }
                                    onRefreshWeather()
                                },
                                shape = RoundedCornerShape(99.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.24f))
                            ) {
                                Text("Lưu & Tải lại AQI", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.24f))
                        ) {
                            Text("Xuất JSON", color = Color.White)
                        }
                        Button(
                            onClick = onImportBackup,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF53CCF8))
                        ) {
                            Text("Khôi phục", color = Color(0xFF0A1931), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showCleanupConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanupConfirm = false },
            containerColor = Color(0xFF13223D),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Xóa sự kiện Soluna trên Google?") },
            text = {
                Text(
                    "Thao tác này sẽ xóa toàn bộ các sự kiện mang thẻ [SolunaLunar] và [SolunaSolar] mà Soluna đã đẩy lên Lịch Google của bạn. Sự kiện lưu trong Soluna và các lịch cá nhân khác trên Google vẫn được giữ nguyên.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showCleanupConfirm = false
                    onCleanupSolunaGoogleEvents()
                }) { Text("Xóa ngay", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCleanupConfirm = false }) { Text("Hủy", color = Color.White.copy(alpha = 0.8f)) }
            }
        )
    }

    if (showClockPicker) {
        val apps = remember { ClockAppHelper.getAvailableClockApps(context) }
        AlertDialog(
            onDismissRequest = { showClockPicker = false },
            containerColor = Color(0xFF13223D),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Chọn ứng dụng Đồng hồ") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (settings.safeClockPackage().isBlank()) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.09f))
                            .clickable {
                                onUpdateSettings { it.copy(preferredClockPackage = "") }
                                showClockPicker = false
                            }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tự động (Đồng hồ ColorOS / Android)", color = Color.White, fontSize = 13.sp)
                        if (settings.safeClockPackage().isBlank()) Text("✓", color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold)
                    }
                    apps.forEach { app ->
                        val selected = settings.safeClockPackage() == app.packageName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.09f))
                                .clickable {
                                    onUpdateSettings { it.copy(preferredClockPackage = app.packageName) }
                                    showClockPicker = false
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(app.packageName, color = Color.White.copy(alpha = 0.6f), fontSize = 10.5.sp)
                            }
                            if (selected) Text("✓", color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showClockPicker = false }) { Text("Đóng", color = Color(0xFF7AD7FF)) }
            }
        )
    }
}

@Composable
private fun TimeSlotChip(label: String, timeText: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White.copy(alpha = 0.80f), fontSize = 12.sp)
        Text(timeText, color = Color(0xFF7AD7FF), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(alpha = 0.70f), fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
