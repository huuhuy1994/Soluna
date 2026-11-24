package com.soluna.weather.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.R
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
    onUpdateSettings: ((SolunaSettings) -> SolunaSettings) -> Unit,
    onSwitchIcon: (AppIconVariant) -> Unit,
    onRequestLocationPerm: () -> Unit,
    onRequestNotificationPerm: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val context = LocalContext.current
    var waqiInput by remember(settings.waqiToken) { mutableStateOf(settings.waqiToken) }
    val checklist = ColorOsPermissionHelper.getChecklist(context)
    var showClockPicker by remember { mutableStateOf(false) }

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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Cài đặt & Tối ưu ColorOS",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Chỉnh tay giờ ra đường, bản tin sáng, hiệu ứng bầu trời và biểu tượng Soluna",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp
            )
        }

        // Commute Toggle + Manual Times + Quiet Hours + Refresh Frequency
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Lịch trình & Tiết kiệm pin", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    SettingSwitch(
                        title = "Bật dự báo Khung giờ ra đường",
                        subtitle = "Hiển thị 2 mốc Sáng/Chiều trên Trang chủ và Tầng 2 Widget (5×3, 4×3)",
                        checked = settings.isCommuteEnabled()
                    ) { c -> onUpdateSettings { it.copy(commuteEnabled = c) } }

                    if (settings.isCommuteEnabled()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimeSlotChip(
                                label = "Ra đường Sáng",
                                timeText = "%02d:%02d".format(settings.morningCommuteHour, settings.morningCommuteMinute),
                                modifier = Modifier.weight(1f)
                            ) {
                                openTimePicker(settings.morningCommuteHour, settings.morningCommuteMinute) { h, m ->
                                    onUpdateSettings { it.copy(morningCommuteHour = h, morningCommuteMinute = m) }
                                }
                            }

                            TimeSlotChip(
                                label = "Ra đường Chiều",
                                timeText = "%02d:%02d".format(settings.eveningCommuteHour, settings.eveningCommuteMinute),
                                modifier = Modifier.weight(1f)
                            ) {
                                openTimePicker(settings.eveningCommuteHour, settings.eveningCommuteMinute) { h, m ->
                                    onUpdateSettings { it.copy(eveningCommuteHour = h, eveningCommuteMinute = m) }
                                }
                            }
                        }
                    }

                    // Quiet Hours
                    SettingSwitch(
                        title = "Chế độ ngủ đêm (${"%02d:%02d".format(settings.quietStartHour, settings.quietStartMinute)} – ${"%02d:%02d".format(settings.quietEndHour, settings.quietEndMinute)})",
                        subtitle = "Tạm dừng đồng bộ mạng trong khung giờ ngủ để tiết kiệm pin",
                        checked = settings.quietHoursEnabled
                    ) { c -> onUpdateSettings { it.copy(quietHoursEnabled = c) } }

                    if (settings.quietHoursEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimeSlotChip(
                                label = "Bắt đầu ngủ",
                                timeText = "%02d:%02d".format(settings.quietStartHour, settings.quietStartMinute),
                                modifier = Modifier.weight(1f)
                            ) {
                                openTimePicker(settings.quietStartHour, settings.quietStartMinute) { h, m ->
                                    onUpdateSettings { it.copy(quietStartHour = h, quietStartMinute = m) }
                                }
                            }
                            TimeSlotChip(
                                label = "Kết thúc ngủ",
                                timeText = "%02d:%02d".format(settings.quietEndHour, settings.quietEndMinute),
                                modifier = Modifier.weight(1f)
                            ) {
                                openTimePicker(settings.quietEndHour, settings.quietEndMinute) { h, m ->
                                    onUpdateSettings { it.copy(quietEndHour = h, quietEndMinute = m) }
                                }
                            }
                        }
                    }

                    // Refresh Interval
                    Text("Tần suất tự động cập nhật nền", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    val intervals = listOf(15 to "15p", 30 to "30p", 60 to "1h", 120 to "2h", 180 to "3h")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        intervals.forEach { (mins, lbl) ->
                            val selected = settings.refreshIntervalMinutes == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (selected) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                                    .clickable { onUpdateSettings { it.copy(refreshIntervalMinutes = mins) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (selected) Color(0xFF0A1931) else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Morning Brief + Alerts + Display Units & Atmosphere
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Thông báo & Hiển thị", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    // Morning Brief Daily Summary
                    SettingSwitch(
                        title = "Tóm tắt sáng sớm (Morning Brief)",
                        subtitle = "Gửi 1 bản tin gọn gồm nhiệt độ, mưa, AQI & Mùng 1/Rằm/sự kiện âm lịch",
                        checked = settings.morningBriefEnabled
                    ) { c -> onUpdateSettings { it.copy(morningBriefEnabled = c) } }

                    if (settings.morningBriefEnabled) {
                        TimeSlotChip(
                            label = "Giờ gửi bản tin sáng mỗi ngày",
                            timeText = "%02d:%02d".format(settings.morningBriefHour, settings.morningBriefMinute),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            openTimePicker(settings.morningBriefHour, settings.morningBriefMinute) { h, m ->
                                onUpdateSettings { it.copy(morningBriefHour = h, morningBriefMinute = m) }
                            }
                        }
                    }

                    SettingSwitch(
                        title = "Cảnh báo mưa to, trở lạnh & AQI xấu sớm",
                        subtitle = "Thông báo cô đọng 1–2 dòng tối ưu cho màn hình khóa & đồng hồ",
                        checked = settings.earlyRainAqiAlerts
                    ) { c -> onUpdateSettings { it.copy(earlyRainAqiAlerts = c) } }

                    if (settings.earlyRainAqiAlerts) {
                        val rainVal = (settings.rainAlertThreshold.takeIf { it > 0 } ?: 65)
                        val aqiVal = (settings.aqiAlertThreshold.takeIf { it > 0 } ?: 150)
                        val coldVal = (settings.coldDropThreshold.takeIf { it > 0 } ?: 5)

                        Text("Ngưỡng báo sắp mưa: $rainVal%", color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp)
                        Slider(
                            value = rainVal.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(rainAlertThreshold = (v / 5f).roundToInt() * 5) } },
                            valueRange = 30f..90f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                        )

                        Text("Ngưỡng báo AQI xấu: $aqiVal", color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp)
                        Slider(
                            value = aqiVal.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(aqiAlertThreshold = (v / 10f).roundToInt() * 10) } },
                            valueRange = 100f..250f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFFFDBA74))
                        )

                        Text("Ngưỡng báo trở lạnh so với hôm qua: giảm ≥ ${coldVal}°C", color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp)
                        Slider(
                            value = coldVal.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(coldDropThreshold = v.roundToInt()) } },
                            valueRange = 3f..10f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF9BDFFF))
                        )
                    }

                    SettingSwitch(
                        title = "Ghim nhiệt độ trên thanh trạng thái",
                        subtitle = "Hiển thị thẻ tóm tắt nhiệt độ & AQI ngay trong khay thông báo",
                        checked = settings.statusBarTempEnabled
                    ) { c -> onUpdateSettings { it.copy(statusBarTempEnabled = c) } }

                    SettingSwitch(
                        title = "Hiệu ứng bầu trời sống động (Live Atmosphere)",
                        subtitle = "Ánh nắng, hạt mưa nghiêng theo gió, sương mờ và sao đêm nhẹ phía sau thẻ kính",
                        checked = settings.isLiveAtmosphereEnabled()
                    ) { c -> onUpdateSettings { it.copy(liveAtmosphereEnabled = c) } }

                    // Wind speed unit selector
                    Text("Đơn vị tốc độ gió", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "km/h", true to "m/s").forEach { (isMs, lbl) ->
                            val sel = settings.windUnitMs == isMs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                                    .clickable { onUpdateSettings { it.copy(windUnitMs = isMs) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }


        // Clock App Action when tapping Widget Clock
        item {
            val currentClockLabel = ClockAppHelper.getAppLabel(context, settings.preferredClockPackage)
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ứng dụng mở khi chạm vào Giờ trên Widget", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Đang chọn: $currentClockLabel",
                        color = Color(0xFF9BDFFF),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showClockPicker = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.24f))
                        ) {
                            Text("Chọn app Đồng hồ", color = Color.White, fontSize = 12.5.sp)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(ClockAppHelper.buildClockLaunchIntent(context, settings.preferredClockPackage))
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF53CCF8))
                        ) {
                            Text("Mở thử ngay", color = Color(0xFF0A1931), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        // 3 ColorOS 17 App Icon Variants (Halo-free 3D Liquid Glass)
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Biểu tượng ứng dụng (Chuẩn phác thảo ColorOS 17)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    AppIconVariant.entries.forEach { variant ->
                        val selected = settings.iconVariant == variant
                        val previewRes = when (variant) {
                            AppIconVariant.DEFAULT -> R.drawable.ic_launcher_art_default
                            AppIconVariant.DARK -> R.drawable.ic_launcher_art_dark
                            AppIconVariant.FROSTED -> R.drawable.ic_launcher_art_frosted
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
                                .clickable { onSwitchIcon(variant) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(previewRes),
                                    contentDescription = variant.label,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(variant.label, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            }
                            Text(if (selected) "Đang dùng" else "Chọn", color = Color(0xFF9BDFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // ColorOS Background Permission Checklist
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Kiểm tra quyền chạy nền ColorOS",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    checklist.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.11f))
                                .padding(12.dp),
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
                                Text(item.subtitle, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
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

        // Optional WAQI Ground Station Token (High-Contrast TextField)
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nguồn dữ liệu AQI (Mặc định: Open-Meteo)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Tùy chọn: nhập Token miễn phí từ aqicn.org (WAQI) để đọc trực tiếp trạm quan trắc mặt đất.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = waqiInput,
                        onValueChange = { waqiInput = it },
                        label = { Text("WAQI Token (để trống nếu dùng Open-Meteo)") },
                        singleLine = true,
                        colors = solunaGlassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateSettings { it.copy(waqiToken = waqiInput.trim()) } },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.25f))
                    ) {
                        Text("Lưu nguồn AQI", color = Color.White)
                    }
                }
            }
        }

        // Backup & Restore JSON
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sao lưu & Khôi phục (JSON)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Lưu toàn bộ sự kiện Lịch Âm, địa điểm, khung giờ ra đường và cấu hình Widget Studio.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.25f))
                        ) {
                            Text("Xuất file JSON", color = Color.White)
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

    if (showClockPicker) {
        val apps = remember { ClockAppHelper.getAvailableClockApps(context) }
        AlertDialog(
            onDismissRequest = { showClockPicker = false },
            containerColor = Color(0xFF13223D),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Chọn ứng dụng Đồng hồ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (settings.preferredClockPackage.isBlank()) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.09f))
                            .clickable {
                                onUpdateSettings { it.copy(preferredClockPackage = "") }
                                showClockPicker = false
                            }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tự động (Đồng hồ ColorOS / Android)", color = Color.White, fontSize = 13.sp)
                        if (settings.preferredClockPackage.isBlank()) Text("✓", color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold)
                    }
                    apps.forEach { app ->
                        val selected = settings.preferredClockPackage == app.packageName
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
private fun TimeSlotChip(
    label: String,
    timeText: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.9.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
        Text(timeText, color = Color(0xFF7AD7FF), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Chạm để chỉnh", color = Color.White.copy(alpha = 0.62f), fontSize = 10.sp)
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
