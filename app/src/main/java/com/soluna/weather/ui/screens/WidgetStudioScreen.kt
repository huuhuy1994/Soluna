package com.soluna.weather.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.widget.SolunaWidget2x1Provider
import com.soluna.weather.widget.SolunaWidget2x2Provider
import com.soluna.weather.widget.SolunaWidget4x2Provider
import com.soluna.weather.widget.SolunaWidget4x3Provider
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

@Composable
fun WidgetStudioScreen(
    state: SolunaUiState,
    onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit,
    onApplyWidgets: () -> Unit
) {
    val context = LocalContext.current
    val style = state.settings.widgetStyle
    var previewTab by remember { mutableIntStateOf(0) }
    val sizes = listOf("4×2 Chuẩn", "4×3 Đầy đủ", "2×2 Gọn", "2×1 Viên thuốc")

    val today = remember { LocalDate.now() }
    val lunar = remember(today) { LunarCalendarEngine.convertSolarToLunar(today) }
    val nowTime = remember { "%02d:%02d".format(LocalTime.now().hour, LocalTime.now().minute) }

    val weather = state.weather
    val tempStr = weather?.let { "${it.currentTemp.roundToInt()}°" } ?: "24°"
    val locName = weather?.location?.name ?: state.settings.currentLocation().name
    val aqiVal = weather?.airQuality?.usAqi ?: 42
    val (aqiLabel, aqiColor) = WeatherAnalyzer.aqiLabelAndColor(aqiVal)
    val iconRes = WeatherAnalyzer.weatherCodeToDrawable(weather?.weatherCode ?: 1, weather?.isDay ?: true)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Widget Studio • Xem trước trực tiếp",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Tùy biến kính lỏng ColorOS 17 rồi ghim thẳng ra màn hình chính",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp
            )
        }

        // Size Selector Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sizes.forEachIndexed { idx, label ->
                    val selected = previewTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.14f))
                            .clickable { previewTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Live Widget Preview Canvas
        item {
            val previewShape = if (previewTab == 3) RoundedCornerShape(99.dp) else RoundedCornerShape(style.cornerRadiusDp.dp)
            val previewBrush = if (style.useWallpaperGlass) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = style.glassOpacity * 0.45f),
                        Color(0xFFB5D8FF).copy(alpha = style.glassOpacity * 0.35f)
                    )
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        Color(0xFF47B3F5).copy(alpha = style.glassOpacity),
                        Color(0xFF1A58B8).copy(alpha = style.glassOpacity)
                    )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0x33000000))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (previewTab == 2) 0.56f else if (previewTab == 3) 0.78f else 1f)
                        .clip(previewShape)
                        .background(previewBrush)
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.18f))
                            ),
                            shape = previewShape
                        )
                        .padding(14.dp)
                ) {
                    when (previewTab) {
                        0, 1 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Text(nowTime, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Light)
                                        val wd = if (today.dayOfWeek.value == 7) "CN" else "Th ${today.dayOfWeek.value + 1}"; Text("$wd, ${today.dayOfMonth}/${today.monthValue}", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        if (style.showLunarDate) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(Color.White.copy(alpha = 0.24f))
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(lunar.shortLabel(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (style.showAqiBadge) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(Color(0x33000000))
                                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                                            ) {
                                                Text("● AQI $aqiVal • $aqiLabel", color = Color(aqiColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(30.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tempStr, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("$locName • ${WeatherAnalyzer.weatherCodeToDescription(weather?.weatherCode ?: 1)}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        if (style.showYesterdayDiff || style.showUvIndex) {
                                            Text(
                                                text = listOfNotNull(
                                                    if (style.showYesterdayDiff) "Tương đương hôm qua" else null,
                                                    if (style.showUvIndex) "UV ${(weather?.uvIndex ?: 4.0).roundToInt()}" else null
                                                ).joinToString(" • "),
                                                color = Color.White.copy(alpha = 0.85f),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }

                                if (previewTab == 1) {
                                    if (style.showCommuteBanner) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.White.copy(alpha = 0.16f))
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text("Ra đường: 07:30 (10%) • 17:30 (20%) • Thuận lợi", color = Color.White, fontSize = 10.sp)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("15:00" to "25°", "16:00" to "24°", "17:00" to "23°", "18:00" to "21°").forEach { (h, t) ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color.White.copy(alpha = 0.14f))
                                                    .padding(6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(h, color = Color.White.copy(alpha = 0.78f), fontSize = 9.sp)
                                                Text(t, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(nowTime, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(24.dp))
                                }
                                Text(tempStr, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
                                Text(locName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("${lunar.shortLabel()} • AQI $aqiVal", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                            }
                        }

                        else -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tempStr, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(lunar.shortLabel(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("● AQI $aqiVal • $locName", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sliders & Toggles
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chất liệu Kính lỏng (Liquid Glass)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    Text("Độ đậm kính: ${(style.glassOpacity * 100).roundToInt()}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = style.glassOpacity,
                        onValueChange = { v -> onUpdateStyle { it.copy(glassOpacity = v) } },
                        valueRange = 0.22f..0.95f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                    )

                    Text("Ánh phản chiếu kính mờ: ${style.blurRadius}", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = style.blurRadius.toFloat(),
                        onValueChange = { v -> onUpdateStyle { it.copy(blurRadius = v.roundToInt()) } },
                        valueRange = 4f..32f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                    )

                    Text("Độ bo góc: ${style.cornerRadiusDp}dp", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = style.cornerRadiusDp.toFloat(),
                        onValueChange = { v -> onUpdateStyle { it.copy(cornerRadiusDp = v.roundToInt()) } },
                        valueRange = 14f..34f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                    )

                    StudioToggle("Giả lập kính mờ trong suốt theo ảnh nền", style.useWallpaperGlass) { checked ->
                        onUpdateStyle { it.copy(useWallpaperGlass = checked) }
                    }
                    StudioToggle("Hiển thị Lịch Âm & Sự kiện", style.showLunarDate) { checked ->
                        onUpdateStyle { it.copy(showLunarDate = checked) }
                    }
                    StudioToggle("Hiển thị nhãn AQI & Bụi mịn", style.showAqiBadge) { checked ->
                        onUpdateStyle { it.copy(showAqiBadge = checked) }
                    }
                    StudioToggle("So sánh nhiệt độ với hôm qua", style.showYesterdayDiff) { checked ->
                        onUpdateStyle { it.copy(showYesterdayDiff = checked) }
                    }
                    StudioToggle("Dải nhắc giờ ra đường (Widget 4×3)", style.showCommuteBanner) { checked ->
                        onUpdateStyle { it.copy(showCommuteBanner = checked) }
                    }
                    StudioToggle("Hiển thị chỉ số tia UV", style.showUvIndex) { checked ->
                        onUpdateStyle { it.copy(showUvIndex = checked) }
                    }
                }
            }
        }

        // Action Buttons: Apply + Pin directly to Home Screen
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onApplyWidgets,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.28f))
                ) {
                    Text("Áp dụng ngay", color = Color.White, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        onApplyWidgets()
                        val mgr = AppWidgetManager.getInstance(context)
                        val cls = when (previewTab) {
                            0 -> SolunaWidget4x2Provider::class.java
                            1 -> SolunaWidget4x3Provider::class.java
                            2 -> SolunaWidget2x2Provider::class.java
                            else -> SolunaWidget2x1Provider::class.java
                        }
                        if (mgr.isRequestPinAppWidgetSupported) {
                            mgr.requestPinAppWidget(ComponentName(context, cls), null, null)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF53CCF8))
                ) {
                    Text("Ghim ra Home", color = Color(0xFF0A1931), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StudioToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
