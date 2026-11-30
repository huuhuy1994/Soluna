package com.soluna.weather.ui.screens

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.HapticSplineChart
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.ui.components.SunMoonArcCard
import com.soluna.weather.ui.components.glassShimmer
import com.soluna.weather.ui.components.solunaGlassTextFieldColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    state: SolunaUiState,
    skyTopColor: Color = Color(0xFF14254D),
    onRefresh: () -> Unit,
    onPrefetchAllLocations: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectLocation: (Int) -> Unit,
    onAddLocation: (SavedLocation) -> Unit,
    onRemoveLocation: (Int) -> Unit,
    onDetectGps: () -> Unit,
    onUpdateSettings: ((SolunaSettings) -> SolunaSettings) -> Unit,
    onOpenLunarTab: () -> Unit
) {
    val context = LocalContext.current
    val weather = state.weather
    val today = remember { LocalDate.now() }
    val lunarToday = remember(today) { LunarCalendarEngine.convertSolarToLunar(today) }
    val upcomingEvents = remember(today, state.settings.safeLunarEvents()) {
        LunarCalendarEngine.findUpcomingLunarEvents(today, state.settings.safeLunarEvents(), 7)
    }
    val upcomingSolarEvents = remember(today, state.settings.safeSolarEvents()) {
        LunarCalendarEngine.findUpcomingSolarEvents(today, state.settings.safeSolarEvents(), 7)
    }

    val listState = rememberLazyListState()
    val showCollapsedHeader by remember {
        derivedStateOf { listState.firstVisibleItemIndex >= 2 }
    }

    var showLocationDialog by remember { mutableStateOf(false) }
    var expandedDayIndex by remember { mutableIntStateOf(-1) }

    fun pickCommuteTime(isMorning: Boolean) {
        val h = if (isMorning) state.settings.morningCommuteHour else state.settings.eveningCommuteHour
        val m = if (isMorning) state.settings.morningCommuteMinute else state.settings.eveningCommuteMinute
        TimePickerDialog(context, { _, pickedH, pickedM ->
            onUpdateSettings { s ->
                if (isMorning) s.copy(morningCommuteHour = pickedH, morningCommuteMinute = pickedM)
                else s.copy(eveningCommuteHour = pickedH, eveningCommuteMinute = pickedM)
            }
        }, h, m, true).show()
    }

    val updatedText = remember(weather?.fetchedAtMillis, state.isOfflineFallback) {
        if (weather == null) ""
        else {
            val dt = Instant.ofEpochMilli(weather.fetchedAtMillis).atZone(ZoneId.systemDefault())
            val hhmm = "%02d:%02d".format(dt.hour, dt.minute)
            if (state.isOfflineFallback) "Ngoại tuyến ($hhmm)" else "Cập nhật $hhmm"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 124.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).clickable { showLocationDialog = true }) {
                            Text(
                                text = "Soluna${if (updatedText.isNotBlank()) " · $updatedText" else ""}",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${state.settings.currentLocation().name} ▾",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${lunarToday.shortLabel()} · Năm ${lunarToday.canChiYear}",
                                color = Color.White.copy(alpha = 0.86f),
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { onOpenLunarTab() }
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showLocationDialog = true }) {
                                Icon(Icons.Rounded.AddLocationAlt, contentDescription = "Địa điểm", tint = Color.White)
                            }
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới", tint = Color.White)
                            }
                        }
                    }
                }

                if (state.settings.safeLocations().size > 1) {
                    item {
                        val locs = state.settings.safeLocations()
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(locs.indices.toList()) { idx ->
                                val loc = locs[idx]
                                val selected = idx == state.settings.activeLocationIndex
                                val cachedTemp = state.locationSnapshots[loc.id]?.currentTemp?.roundToInt()
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(
                                            if (selected) Color.White.copy(alpha = 0.32f)
                                            else Color.White.copy(alpha = 0.14f)
                                        )
                                        .clickable { onSelectLocation(idx) }
                                        .padding(horizontal = 13.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (cachedTemp != null) "${loc.name} · ${cachedTemp}°" else loc.name,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val tempDisplay = weather?.let { "${it.currentTemp.roundToInt()}°" } ?: "--°"
                        val desc = weather?.let { WeatherAnalyzer.weatherCodeToDescription(it.weatherCode) } ?: "Đang tải..."

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (weather != null) {
                                Image(
                                    painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(weather.weatherCode, weather.isDay)),
                                    contentDescription = desc,
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = tempDisplay,
                                color = Color.White,
                                fontSize = 80.sp,
                                fontWeight = FontWeight.ExtraLight
                            )
                        }
                        Text(
                            text = desc,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (weather != null) {
                            Spacer(Modifier.height(3.dp))
                            val diff = WeatherAnalyzer.yesterdayDiffText(weather.currentTemp, weather.yesterdaySameHourTemp)
                            Text(
                                text = "Cảm nhận ${weather.feelsLike.roundToInt()}° · C:${weather.tempMaxToday.roundToInt()}° T:${weather.tempMinToday.roundToInt()}° · $diff",
                                color = Color.White.copy(alpha = 0.86f),
                                fontSize = 12.5.sp
                            )

                            Spacer(Modifier.height(10.dp))
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth().glassShimmer(state.isLoading),
                                cornerRadius = 20.dp,
                                fillAlpha = 0.15f,
                                contentPadding = 12.dp
                            ) {
                                Text(
                                    text = WeatherAnalyzer.buildSmartDailyBrief(weather, lunarToday),
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        val upLunar = upcomingEvents.firstOrNull()
                        val upSolar = upcomingSolarEvents.firstOrNull()
                        val showSolarFirst = upSolar != null && (upLunar == null || upSolar.daysRemaining <= upLunar.daysRemaining)
                        if (showSolarFirst && upSolar != null) {
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color(0x3D53CCF8))
                                    .clickable { onOpenLunarTab() }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                val countdown = if (upSolar.daysRemaining == 0) "Hôm nay" else "Còn ${upSolar.daysRemaining} ngày"
                                Text(
                                    text = "$countdown: ${upSolar.event.title} (${upSolar.event.day}/${upSolar.event.month})",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (upLunar != null) {
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color(0x40FFD45A))
                                    .clickable { onOpenLunarTab() }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                val countdown = if (upLunar.daysRemaining == 0) "Hôm nay" else "Còn ${upLunar.daysRemaining} ngày"
                                Text(
                                    text = "$countdown: ${upLunar.event.title} (${upLunar.event.lunarDay}/${upLunar.event.lunarMonth} ÂL)",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (weather != null) {
                    if (state.settings.isCommuteEnabled()) {
                        item {
                            val commutes = WeatherAnalyzer.buildCommuteAdvices(weather, state.settings)
                            LiquidGlassCard(modifier = Modifier.fillMaxWidth().glassShimmer(state.isLoading), contentPadding = 14.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Khung giờ ra đường", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Chạm để đổi giờ", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        commutes.forEachIndexed { idx, slot ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(
                                                        if (slot.isWarning) Color(0x36FB923C)
                                                        else Color.White.copy(alpha = 0.13f)
                                                    )
                                                    .clickable { pickCommuteTime(idx == 0) }
                                                    .padding(11.dp)
                                            ) {
                                                Text(slot.slotLabel, color = Color.White.copy(alpha = 0.80f), fontSize = 11.5.sp)
                                                Text(
                                                    text = "${slot.temp.roundToInt()}° · Mưa ${slot.rainProbability}%",
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = slot.badge,
                                                    color = if (slot.isWarning) Color(0xFFFFE082) else Color(0xFF9BFFB8),
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        HapticSplineChart(
                            hourly = WeatherAnalyzer.nextHourlyItems(weather, 24),
                            windUnitMs = state.settings.windUnitMs,
                            isLoading = state.isLoading
                        )
                    }

                    // Compact 2x2 Bento Metrics Grid
                    item {
                        val (aqiLabel, aqiColor) = WeatherAnalyzer.aqiLabelAndColor(weather.airQuality.usAqi)
                        val nom = WeatherAnalyzer.analyzeNomAm(weather.currentTemp, weather.humidity, weather.dewPoint)

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LiquidGlassCard(modifier = Modifier.weight(1f).glassShimmer(state.isLoading), cornerRadius = 22.dp, contentPadding = 13.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Không khí (AQI)", color = Color.White.copy(alpha = 0.74f), fontSize = 11.5.sp)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(aqiColor)))
                                            Spacer(Modifier.width(6.dp))
                                            Text("${weather.airQuality.usAqi} · $aqiLabel", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text("PM2.5: ${weather.airQuality.pm25.roundToInt()} µg/m³", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                                    }
                                }

                                LiquidGlassCard(modifier = Modifier.weight(1f).glassShimmer(state.isLoading), cornerRadius = 22.dp, contentPadding = 13.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Độ ẩm & Nồm ẩm", color = Color.White.copy(alpha = 0.74f), fontSize = 11.5.sp)
                                        Text(
                                            text = "${weather.humidity}% · ${nom.levelLabel}",
                                            color = if (nom.isNomAmRisk) Color(0xFFFFD86B) else Color.White,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text("Điểm sương ${weather.dewPoint.roundToInt()}°C", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LiquidGlassCard(modifier = Modifier.weight(1f).glassShimmer(state.isLoading), cornerRadius = 22.dp, contentPadding = 13.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Chỉ số tia UV", color = Color.White.copy(alpha = 0.74f), fontSize = 11.5.sp)
                                        Text("UV ${weather.uvIndex.roundToInt()} · ${WeatherAnalyzer.uvLabel(weather.uvIndex)}", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text(if (weather.uvIndex >= 6.0) "Nên che nắng khi ra ngoài" else "Mức an toàn", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                                    }
                                }

                                LiquidGlassCard(modifier = Modifier.weight(1f).glassShimmer(state.isLoading), cornerRadius = 22.dp, contentPadding = 13.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Gió & Tầm nhìn", color = Color.White.copy(alpha = 0.74f), fontSize = 11.5.sp)
                                        Text(WeatherAnalyzer.formatWind(weather.windSpeedKmh, state.settings.windUnitMs), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text("Tầm nhìn ${weather.visibilityKm.roundToInt()} km", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        val indices = WeatherAnalyzer.buildLifestyleIndices(weather, state.settings.windUnitMs)
                        LiquidGlassCard(modifier = Modifier.fillMaxWidth().glassShimmer(state.isLoading), contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Gợi ý đời sống", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                indices.forEach { idx ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .padding(horizontal = 11.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(idx.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            Text(idx.advice, color = Color.White.copy(alpha = 0.76f), fontSize = 11.5.sp)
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

                    item {
                        val weekMin = weather.daily7d.minOfOrNull { it.tempMin } ?: 10.0
                        val weekMax = weather.daily7d.maxOfOrNull { it.tempMax } ?: 35.0
                        val weekSpan = (weekMax - weekMin).coerceAtLeast(1.0)
                        val isoFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

                        LiquidGlassCard(modifier = Modifier.fillMaxWidth().glassShimmer(state.isLoading), contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Dự báo 7 ngày tới", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Chạm ngày để mở rộng", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                                }

                                weather.daily7d.forEachIndexed { idx, d ->
                                    val expanded = expandedDayIndex == idx
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (expanded) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                                            .clickable { expandedDayIndex = if (expanded) -1 else idx }
                                            .padding(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = d.dayLabel,
                                                color = Color.White,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                                modifier = Modifier.width(64.dp)
                                            )
                                            Image(
                                                painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(d.weatherCode, true)),
                                                contentDescription = null,
                                                modifier = Modifier.size(25.dp)
                                            )
                                            Text(
                                                text = "${d.rainProbabilityMax}%",
                                                color = if (d.rainProbabilityMax >= 30) Color(0xFF9BDFFF) else Color.White.copy(alpha = 0.55f),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.width(36.dp),
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = "${d.tempMin.roundToInt()}°",
                                                color = Color.White.copy(alpha = 0.78f),
                                                fontSize = 13.sp,
                                                modifier = Modifier.width(30.dp),
                                                textAlign = TextAlign.End
                                            )
                                            Spacer(Modifier.width(8.dp))

                                            val startFrac = ((d.tempMin - weekMin) / weekSpan).toFloat().coerceIn(0f, 1f)
                                            val endFrac = ((d.tempMax - weekMin) / weekSpan).toFloat().coerceIn(startFrac + 0.08f, 1f)
                                            val curFrac = if (idx == 0) ((weather.currentTemp - weekMin) / weekSpan).toFloat().coerceIn(startFrac, endFrac) else null

                                            Canvas(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(10.dp)
                                            ) {
                                                val hBar = 6.dp.toPx()
                                                val yTop = (size.height - hBar) / 2f
                                                drawRoundRect(
                                                    color = Color.White.copy(alpha = 0.18f),
                                                    topLeft = Offset(0f, yTop),
                                                    size = Size(size.width, hBar),
                                                    cornerRadius = CornerRadius(hBar / 2f, hBar / 2f)
                                                )
                                                val xStart = startFrac * size.width
                                                val wSeg = ((endFrac - startFrac) * size.width).coerceAtLeast(hBar)
                                                drawRoundRect(
                                                    brush = Brush.horizontalGradient(
                                                        listOf(Color(0xFF60C8FF), Color(0xFFFFD86B), Color(0xFFFB923C))
                                                    ),
                                                    topLeft = Offset(xStart, yTop),
                                                    size = Size(wSeg, hBar),
                                                    cornerRadius = CornerRadius(hBar / 2f, hBar / 2f)
                                                )
                                                if (curFrac != null) {
                                                    val cx = curFrac * size.width
                                                    drawCircle(
                                                        color = Color.White,
                                                        radius = 5.dp.toPx(),
                                                        center = Offset(cx, size.height / 2f)
                                                    )
                                                }
                                            }

                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${d.tempMax.roundToInt()}°",
                                                color = Color.White,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.width(30.dp)
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = expanded,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            val sr = runCatching { LocalDateTime.parse(d.sunriseIso, isoFmt) }.getOrNull()
                                                ?.let { "%02d:%02d".format(it.hour, it.minute) } ?: "--:--"
                                            val ss = runCatching { LocalDateTime.parse(d.sunsetIso, isoFmt) }.getOrNull()
                                                ?.let { "%02d:%02d".format(it.hour, it.minute) } ?: "--:--"
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${WeatherAnalyzer.weatherCodeToDescription(d.weatherCode)} · UV ${d.uvIndexMax.roundToInt()}",
                                                    color = Color.White.copy(alpha = 0.86f),
                                                    fontSize = 11.5.sp
                                                )
                                                Text(
                                                    text = "Sáng $sr · Lặn $ss",
                                                    color = Color(0xFFFFE082),
                                                    fontSize = 11.5.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SunMoonArcCard(
                            sunriseIso = weather.sunriseIso,
                            sunsetIso = weather.sunsetIso,
                            lunarDate = lunarToday
                        )
                    }
                }
            }
        }

        // Anti-bleed Collapsing Sticky Glass Header with Top Sky Scrim
        AnimatedVisibility(
            visible = showCollapsedHeader && weather != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            if (weather != null) {
                val pillFill = lerp(skyTopColor, Color.White, 0.14f).copy(alpha = 0.96f)
                val pillShape = RoundedCornerShape(99.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to skyTopColor.copy(alpha = 0.98f),
                                0.72f to skyTopColor.copy(alpha = 0.90f),
                                1.0f to Color.Transparent
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(10.dp, pillShape, ambientColor = Color(0x55000000), spotColor = Color(0x77000000))
                            .clip(pillShape)
                            .background(pillFill)
                            .border(0.75.dp, Color.White.copy(alpha = 0.28f), pillShape)
                            .clickable { showLocationDialog = true }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Image(
                                painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(weather.weatherCode, weather.isDay)),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${weather.location.name}  ·  ${weather.currentTemp.roundToInt()}°  ·  ${WeatherAnalyzer.weatherCodeToDescription(weather.weatherCode)}",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Làm mới",
                            tint = Color(0xFF7AD7FF),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onRefresh() }
                        )
                    }
                }
            }
        }
    }

    if (showLocationDialog) {
        LaunchedEffect(Unit) { onPrefetchAllLocations() }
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
    val locs = state.settings.safeLocations()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF13223D),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Quản lý địa điểm", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.length >= 2) onSearch(it)
                    },
                    label = { Text("Tìm quận/huyện, thành phố...") },
                    trailingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    colors = solunaGlassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(onClick = onDetectGps) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color(0xFF7AD7FF))
                    Spacer(Modifier.width(6.dp))
                    Text("Ghim vị trí GPS hiện tại", color = Color(0xFF7AD7FF))
                }

                if (state.searchResults.isNotEmpty()) {
                    Text("Kết quả tìm kiếm:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9BDFFF))
                    state.searchResults.take(4).forEach { found ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { onAdd(found) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(found.name, fontWeight = FontWeight.Medium, color = Color.White)
                                Text(found.adminArea, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                            }
                            Text("+ Thêm", color = Color(0xFF53CCF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text("Địa điểm đã lưu (chạm tên quận trên widget để xoay vòng):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f))
                locs.forEachIndexed { idx, loc ->
                    val snap = state.locationSnapshots[loc.id]
                    val isActive = idx == state.settings.activeLocationIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.09f))
                            .clickable { onSelect(idx) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = loc.name,
                                color = Color.White,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.5.sp
                            )
                            Text(
                                text = if (snap != null) {
                                    val (aqiLbl, _) = WeatherAnalyzer.aqiLabelAndColor(snap.airQuality.usAqi)
                                    "AQI ${snap.airQuality.usAqi} ($aqiLbl) · ${WeatherAnalyzer.weatherCodeToDescription(snap.weatherCode)}"
                                } else "Đang tải dữ liệu...",
                                color = Color.White.copy(alpha = 0.74f),
                                fontSize = 11.sp
                            )
                        }
                        if (snap != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(snap.weatherCode, snap.isDay)),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${snap.currentTemp.roundToInt()}°",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (locs.size > 1) {
                            IconButton(onClick = { onRemove(idx) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng", color = Color(0xFF7AD7FF)) }
        }
    )
}
