package com.soluna.weather.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.HapticSplineChart
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.ui.components.RainRadarCard
import com.soluna.weather.ui.components.SunMoonArcCard
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun WeatherScreen(
    state: SolunaUiState,
    onRefresh: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectLocation: (Int) -> Unit,
    onAddLocation: (SavedLocation) -> Unit,
    onRemoveLocation: (Int) -> Unit,
    onDetectGps: () -> Unit,
    onOpenLunarTab: () -> Unit
) {
    val weather = state.weather
    val today = remember { LocalDate.now() }
    val lunarToday = remember(today) { LunarCalendarEngine.convertSolarToLunar(today) }
    val upcomingEvents = remember(today, state.settings.lunarEvents) {
        LunarCalendarEngine.findUpcomingLunarEvents(today, state.settings.lunarEvents, 7)
    }

    var showLocationDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Bar: Brand + Location Selector + Refresh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.clickable { showLocationDialog = true }) {
                    Text(
                        text = "Soluna",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${state.settings.currentLocation().name} ▾",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${lunarToday.shortLabel()} • Năm ${lunarToday.canChiYear}",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { onOpenLunarTab() }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showLocationDialog = true }) {
                        Icon(Icons.Rounded.AddLocationAlt, contentDescription = "Địa điểm", tint = Color.White)
                    }
                    IconButton(onClick = onRefresh) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = Color.White)
                        }
                    }
                }
            }
        }

        // Saved Location Quick Chips
        if (state.settings.savedLocations.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.settings.savedLocations.indices.toList()) { idx ->
                        val loc = state.settings.savedLocations[idx]
                        val selected = idx == state.settings.activeLocationIndex
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(
                                    if (selected) Color.White.copy(alpha = 0.34f)
                                    else Color.White.copy(alpha = 0.14f)
                                )
                                .clickable { onSelectLocation(idx) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = loc.name,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Hero Current Temperature
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val tempDisplay = weather?.let { "${it.currentTemp.roundToInt()}°" } ?: "--°"
                val desc = weather?.let { WeatherAnalyzer.weatherCodeToDescription(it.weatherCode) } ?: "Đang tải..."

                Text(
                    text = tempDisplay,
                    color = Color.White,
                    fontSize = 84.sp,
                    fontWeight = FontWeight.ExtraLight
                )
                Text(
                    text = desc,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                if (weather != null) {
                    Spacer(Modifier.height(6.dp))
                    val diff = WeatherAnalyzer.yesterdayDiffText(weather.currentTemp, weather.yesterdaySameHourTemp)
                    Text(
                        text = "Cảm nhận ${weather.feelsLike.roundToInt()}° • C:${weather.tempMaxToday.roundToInt()}° T:${weather.tempMinToday.roundToInt()}° • $diff",
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 13.sp
                    )
                }

                // Upcoming Lunar Event Pill
                upcomingEvents.firstOrNull()?.let { up ->
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0x44FFD45A))
                            .clickable { onOpenLunarTab() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        val countdown = if (up.daysRemaining == 0) "Hôm nay" else "Còn ${up.daysRemaining} ngày"
                        Text(
                            text = "★ $countdown: ${up.event.title} (${up.event.lunarDay}/${up.event.lunarMonth} ÂL)",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (weather != null) {
            // Commute Time Slots Card
            item {
                val commutes = WeatherAnalyzer.buildCommuteAdvices(weather, state.settings)
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Dự báo theo khung giờ ra đường",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            commutes.forEach { slot ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            if (slot.isWarning) Color(0x38FB923C)
                                            else Color.White.copy(alpha = 0.14f)
                                        )
                                        .padding(12.dp)
                                ) {
                                    Text(slot.slotLabel, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                                    Text(
                                        text = "${slot.temp.roundToInt()}° • Mưa ${slot.rainProbability}%",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = slot.badge,
                                        color = if (slot.isWarning) Color(0xFFFFE082) else Color(0xFF9BFFB8),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive 24h Haptic Spline Chart
            item {
                HapticSplineChart(hourly = WeatherAnalyzer.nextHourlyItems(weather, 24))
            }

            // AQI, PM2.5, UV & Nồm Ẩm Grid
            item {
                val (aqiLabel, aqiColor) = WeatherAnalyzer.aqiLabelAndColor(weather.airQuality.usAqi)
                val nom = WeatherAnalyzer.analyzeNomAm(weather.currentTemp, weather.humidity, weather.dewPoint)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassCard(modifier = Modifier.weight(1f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Chất lượng không khí", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(aqiColor))
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "AQI ${weather.airQuality.usAqi}",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(aqiLabel, color = Color(aqiColor), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "PM2.5: ${weather.airQuality.pm25.roundToInt()} • PM10: ${weather.airQuality.pm10.roundToInt()}",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.sp
                            )
                            Text(
                                text = weather.airQuality.source,
                                color = Color.White.copy(alpha = 0.58f),
                                fontSize = 10.sp
                            )
                        }
                    }

                    LiquidGlassCard(modifier = Modifier.weight(1f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Độ ẩm • Nồm ẩm • UV", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                            Text(
                                text = "${weather.humidity}%  •  UV ${weather.uvIndex.roundToInt()}",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = nom.levelLabel,
                                color = if (nom.isNomAmRisk) Color(0xFFFFD86B) else Color(0xFF9BFFB8),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Điểm sương ${weather.dewPoint.roundToInt()}°C • UV ${WeatherAnalyzer.uvLabel(weather.uvIndex)}",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.sp
                            )
                            Text(
                                text = "Gió ${weather.windSpeedKmh.roundToInt()} km/h",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Lifestyle & Commute Index Cards
            item {
                val indices = WeatherAnalyzer.buildLifestyleIndices(weather)
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Chỉ số đời sống & Khuyến nghị",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        indices.forEach { idx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.11f))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(idx.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(idx.advice, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = idx.level,
                                    color = if (idx.isAlert) Color(0xFFFFD86B) else Color(0xFF9BFFB8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 7-Day Forecast
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Dự báo 7 ngày tới",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        weather.daily7d.forEach { d ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = d.dayLabel,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.width(72.dp)
                                )
                                Image(
                                    painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(d.weatherCode, true)),
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = "${d.rainProbabilityMax}%",
                                    color = Color(0xFF9BDFFF),
                                    fontSize = 12.sp,
                                    modifier = Modifier.width(42.dp)
                                )
                                Text(
                                    text = "${d.tempMin.roundToInt()}° / ${d.tempMax.roundToInt()}°",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Sun Arc & Moon Phase
            item {
                SunMoonArcCard(
                    sunriseIso = weather.sunriseIso,
                    sunsetIso = weather.sunsetIso,
                    lunarDate = lunarToday
                )
            }

            // Live Rain Radar
            item {
                RainRadarCard(
                    latitude = weather.location.latitude,
                    longitude = weather.location.longitude,
                    locationName = weather.location.name,
                    isDark = !weather.isDay
                )
            }
        }
    }

    if (showLocationDialog) {
        LocationManagerDialog(
            state = state,
            onDismiss = { showLocationDialog = false },
            onSearch = onSearchCities,
            onAdd = {
                onAddLocation(it)
                showLocationDialog = false
            },
            onSelect = {
                onSelectLocation(it)
                showLocationDialog = false
            },
            onRemove = onRemoveLocation,
            onDetectGps = {
                onDetectGps()
                showLocationDialog = false
            }
        )
    }
}

@Composable
private fun LocationManagerDialog(
    state: SolunaUiState,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onAdd: (SavedLocation) -> Unit,
    onSelect: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onDetectGps: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quản lý địa điểm", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.length >= 2) onSearch(it)
                    },
                    label = { Text("Tìm quận/huyện, thành phố...") },
                    trailingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(onClick = onDetectGps) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Ghim vị trí GPS hiện tại")
                }

                if (state.searchResults.isNotEmpty()) {
                    Text("Kết quả tìm kiếm:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    state.searchResults.take(4).forEach { found ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAdd(found) }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(found.name, fontWeight = FontWeight.Medium)
                                Text(found.adminArea, fontSize = 11.sp, color = Color.Gray)
                            }
                            Text("+ Thêm", color = Color(0xFF53CCF8), fontSize = 12.sp)
                        }
                    }
                }

                Text("Đã lưu (chạm tên quận trên widget để xoay vòng):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                state.settings.savedLocations.forEachIndexed { idx, loc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(idx) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (idx == state.settings.activeLocationIndex) "● ${loc.name}" else loc.name,
                            fontWeight = if (idx == state.settings.activeLocationIndex) FontWeight.Bold else FontWeight.Normal
                        )
                        if (state.settings.savedLocations.size > 1) {
                            IconButton(onClick = { onRemove(idx) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Xóa", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}
