package com.soluna.weather.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.model.AppIconVariant
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.util.ColorOsPermissionHelper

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
                text = "Giữ widget mượt, tiết kiệm pin và cá nhân hóa biểu tượng Soluna",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp
            )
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

        // 3 ColorOS 17 App Icon Variants
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Biểu tượng ứng dụng (ColorOS 17)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    AppIconVariant.entries.forEach { variant ->
                        val selected = settings.iconVariant == variant
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
                                .clickable { onSwitchIcon(variant) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(variant.label, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            Text(if (selected) "Đang dùng" else "Chọn", color = Color(0xFF9BDFFF), fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Commute Hours + Alerts + Quiet Hours
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Lịch trình & Tiết kiệm pin", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Khung giờ ra đường: ${"%02d:%02d".format(settings.morningCommuteHour, settings.morningCommuteMinute)} & ${"%02d:%02d".format(settings.eveningCommuteHour, settings.eveningCommuteMinute)}",
                            color = Color.White,
                            fontSize = 13.sp
                        )
                        TextButton(onClick = {
                            onUpdateSettings { s ->
                                val nextM = if (s.morningCommuteHour == 7) 8 else 7
                                val nextE = if (s.eveningCommuteHour == 17) 18 else 17
                                s.copy(morningCommuteHour = nextM, eveningCommuteHour = nextE)
                            }
                        }) {
                            Text("Đổi giờ", color = Color(0xFF7AD7FF))
                        }
                    }

                    SettingSwitch(
                        title = "Chế độ ngủ đêm (23:00 – 05:00)",
                        subtitle = "Tạm dừng đồng bộ mạng ban đêm để tiết kiệm pin, đồng hồ vẫn chạy chuẩn",
                        checked = settings.quietHoursEnabled
                    ) { c -> onUpdateSettings { it.copy(quietHoursEnabled = c) } }

                    SettingSwitch(
                        title = "Cảnh báo mưa to, trở lạnh & AQI xấu sớm",
                        subtitle = "Thông báo ngắn gọn 1–2 dòng tối ưu cho màn hình khóa & đồng hồ",
                        checked = settings.earlyRainAqiAlerts
                    ) { c -> onUpdateSettings { it.copy(earlyRainAqiAlerts = c) } }

                    SettingSwitch(
                        title = "Ghim nhiệt độ trên thanh trạng thái",
                        subtitle = "Hiển thị thẻ tóm tắt nhiệt độ & AQI ngay trong khay thông báo",
                        checked = settings.statusBarTempEnabled
                    ) { c -> onUpdateSettings { it.copy(statusBarTempEnabled = c) } }
                }
            }
        }

        // Optional WAQI Ground Station Token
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
