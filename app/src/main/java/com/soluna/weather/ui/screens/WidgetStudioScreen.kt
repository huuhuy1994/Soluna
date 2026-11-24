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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.R
import com.soluna.weather.data.model.ClockFontStyle
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.GlassTintTone
import com.soluna.weather.data.model.WidgetForecastMode
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.widget.SolunaWidget2x1Provider
import com.soluna.weather.widget.SolunaWidget2x2Provider
import com.soluna.weather.widget.SolunaWidget4x2Provider
import com.soluna.weather.widget.SolunaWidget4x3Provider
import com.soluna.weather.widget.SolunaWidget5x3Provider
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
    val sizes = listOf("5×3 Flagship", "4×3 Đầy đủ", "4×2 Chuẩn", "2×2 Gọn", "2×1 Viên thuốc")

    val today = remember { LocalDate.now() }
    val lunar = remember(today) { LunarCalendarEngine.convertSolarToLunar(today) }
    val now = remember { LocalTime.now() }
    val use24 = style.use24HourClock != false
    val nowTime = remember(use24) {
        val h = if (use24) now.hour else ((now.hour % 12).let { if (it == 0) 12 else it })
        "%02d:%02d".format(h, now.minute)
    }

    val weather = state.weather
    val tempStr = weather?.let { "${it.currentTemp.roundToInt()}°" } ?: "19°"
    val locName = weather?.location?.name ?: state.settings.currentLocation().name
    val aqiVal = weather?.airQuality?.usAqi ?: 96
    val (_, aqiColor) = WeatherAnalyzer.aqiLabelAndColor(aqiVal)
    val iconRes = WeatherAnalyzer.weatherCodeToDrawable(weather?.weatherCode ?: 3, weather?.isDay ?: true)
    val wd = if (today.dayOfWeek.value == 7) "CN" else "Th ${today.dayOfWeek.value + 1}"
    val fontScale = style.fontScale.coerceIn(0.85f, 1.20f)
    val forecastMode = style.forecastMode ?: WidgetForecastMode.HOURLY
    val effectiveMode = WeatherAnalyzer.resolveEffectiveGlassMode(style, weather?.isDay ?: true)
    val tone = style.glassTintTone ?: GlassTintTone.NEUTRAL
    val clockFont = style.clockFontStyle ?: ClockFontStyle.MEDIUM
    val isLightSurface = effectiveMode == GlassSurfaceMode.FROSTED_LIGHT
    val isPureFloating = effectiveMode == GlassSurfaceMode.PURE_FLOATING

    val clockWeight = when (clockFont) {
        ClockFontStyle.LIGHT -> FontWeight.Light
        ClockFontStyle.MEDIUM -> FontWeight.Medium
        ClockFontStyle.BOLD -> FontWeight.Bold
    }

    val primaryInk = if (isLightSurface) Color(0xFF111827) else Color.White
    val secondaryInk = if (isLightSurface) Color(0xFF374151) else Color(0xE6F2FAFF)
    val mutedInk = if (isLightSurface) Color(0xFF6B7280) else Color(0xB3FFFFFF)
    val rainBrightInk = if (isLightSurface) Color(0xFF0284C7) else Color(0xFF7DD3FC)
    val rainDimInk = if (isLightSurface) Color(0x7A374151) else Color(0x75FFFFFF)

    val pillBg = when {
        isPureFloating -> Color.Transparent
        isLightSurface -> Color(0x14111827)
        else -> Color(0x26FFFFFF)
    }
    val commuteBg = when {
        isPureFloating -> Color.Transparent
        isLightSurface -> Color(0x12111827)
        else -> Color(0x29000000)
    }
    val dockBg = when {
        isPureFloating -> Color.Transparent
        isLightSurface -> Color(0x10111827)
        else -> Color(0x2E000000)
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
                text = "Widget Studio • Không viền ColorOS 17",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Kính lỏng không viền • Chạm khay dự báo để thử Giờ | Ngày",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp
            )
        }

        // Size Selector Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sizes.size) { idx ->
                    val selected = previewTab == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (selected) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.16f))
                            .clickable { previewTab = idx }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sizes[idx],
                            color = if (selected) Color(0xFF0A1931) else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Live Borderless Interactive Widget Preview Canvas
        item {
            val previewShape = if (previewTab == 4) RoundedCornerShape(99.dp) else RoundedCornerShape(style.cornerRadiusDp.dp)
            val previewBrush = when (effectiveMode) {
                GlassSurfaceMode.SMOKED -> {
                    val (c1, c2) = when (tone) {
                        GlassTintTone.NEUTRAL -> Color(0xFF1C1E24) to Color(0xFF0F1116)
                        GlassTintTone.WARM -> Color(0xFF261E1A) to Color(0xFF16100E)
                        GlassTintTone.COOL -> Color(0xFF141E30) to Color(0xFF0B111E)
                    }
                    Brush.linearGradient(
                        listOf(
                            c1.copy(alpha = (style.glassOpacity * 0.70f).coerceIn(0.32f, 0.86f)),
                            c2.copy(alpha = (style.glassOpacity * 0.82f).coerceIn(0.40f, 0.92f))
                        )
                    )
                }
                GlassSurfaceMode.ATMOSPHERIC -> Brush.linearGradient(
                    listOf(
                        Color(0xFF1E68BA).copy(alpha = style.glassOpacity),
                        Color(0xFF113880).copy(alpha = style.glassOpacity)
                    )
                )
                GlassSurfaceMode.FROSTED_LIGHT -> {
                    val (c1, c2) = when (tone) {
                        GlassTintTone.NEUTRAL -> Color(0xFFF8F9FB) to Color(0xFFE8ECF2)
                        GlassTintTone.WARM -> Color(0xFFFCF8F3) to Color(0xFFF0E8E0)
                        GlassTintTone.COOL -> Color(0xFFF4FAFF) to Color(0xFFDEECFA)
                    }
                    Brush.linearGradient(
                        listOf(
                            c1.copy(alpha = (style.glassOpacity * 0.90f).coerceIn(0.62f, 0.94f)),
                            c2.copy(alpha = (style.glassOpacity * 0.84f).coerceIn(0.58f, 0.90f))
                        )
                    )
                }
                GlassSurfaceMode.CRYSTAL -> Brush.linearGradient(
                    listOf(
                        Color(0xFF1E2026).copy(alpha = (style.glassOpacity * 0.40f).coerceIn(0.20f, 0.56f)),
                        Color(0xFF12141A).copy(alpha = (style.glassOpacity * 0.52f).coerceIn(0.26f, 0.66f))
                    )
                )
                GlassSurfaceMode.PURE_FLOATING -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFC89268), Color(0xFF7D8FA3), Color(0xFF3E4B59))
                        )
                    )
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (previewTab == 3) 0.58f else if (previewTab == 4) 0.84f else 1f)
                        .clip(previewShape)
                        .background(previewBrush)
                        .then(
                            if (style.showGlassBorder && !isPureFloating) Modifier.border(
                                width = 0.8.dp,
                                color = Color.White.copy(alpha = 0.35f),
                                shape = previewShape
                            ) else Modifier
                        )
                        .padding(13.dp)
                ) {
                    when (previewTab) {
                        0, 1, 2 -> {
                            val is5x3 = previewTab == 0
                            val hasLowerTiers = previewTab == 0 || previewTab == 1
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                // TIER 1: Hero
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = nowTime,
                                            color = primaryInk,
                                            fontSize = ((if (is5x3) 44f else 40f) * fontScale).sp,
                                            fontWeight = clockWeight,
                                            letterSpacing = (-1).sp
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("$wd, ${today.dayOfMonth}/${today.monthValue}", color = primaryInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            if (style.showLunarDate) {
                                                Spacer(Modifier.width(5.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(99.dp))
                                                        .background(pillBg)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(lunar.shortLabel(), color = primaryInk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.padding(top = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Image(
                                                painter = painterResource(if (isLightSurface) R.drawable.ic_pin_mono_dark else R.drawable.ic_pin_mono),
                                                contentDescription = null,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = if (style.showYesterdayDiff) "$locName · ↓5° hôm qua" else locName,
                                                color = secondaryInk,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(36.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text(tempStr, color = primaryInk, fontSize = ((if (is5x3) 36f else 33f) * fontScale).sp, fontWeight = FontWeight.Medium)
                                        }
                                        Text(
                                            text = "${WeatherAnalyzer.weatherCodeToDescription(weather?.weatherCode ?: 3)} · 18°/23°",
                                            color = primaryInk,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(modifier = Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (style.showAqiBadge) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(99.dp))
                                                        .background(if (isPureFloating) Color.Transparent else if (isLightSurface) Color(0xD9111827) else Color(0x47000000))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                ) {
                                                    Text("● AQI $aqiVal", color = Color(aqiColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(pillBg)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text("Ẩm ${weather?.humidity ?: 64}%", color = primaryInk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                // TIER 2: De-boxed Commute with Colored Dots
                                if (hasLowerTiers && state.settings.isCommuteEnabled() && style.showCommuteBanner) {
                                    val mStr = "%02d:%02d".format(state.settings.morningCommuteHour, state.settings.morningCommuteMinute)
                                    val eStr = "%02d:%02d".format(state.settings.eveningCommuteHour, state.settings.eveningCommuteMinute)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(commuteBg)
                                                .padding(horizontal = 8.dp, vertical = 4.5.dp)
                                        ) {
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(color = Color(0xFF6EE7B7))) { append("● ") }
                                                    append("Sáng $mStr · 20%")
                                                },
                                                color = primaryInk,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(commuteBg)
                                                .padding(horizontal = 8.dp, vertical = 4.5.dp)
                                        ) {
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(color = Color(0xFF6EE7B7))) { append("● ") }
                                                    append("Chiều $eStr · 2%")
                                                },
                                                color = primaryInk,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                // TIER 3: Borderless Unified Dock + Segmented Giờ | Ngày
                                if (hasLowerTiers) {
                                    val count = if (is5x3) 5 else 4
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(dockBg)
                                            .clickable {
                                                val next = if (forecastMode == WidgetForecastMode.HOURLY) WidgetForecastMode.DAILY else WidgetForecastMode.HOURLY
                                                onUpdateStyle { it.copy(forecastMode = next) }
                                            }
                                            .padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (style.showForecastHeader != false) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(99.dp))
                                                        .background(pillBg)
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    val isH = forecastMode == WidgetForecastMode.HOURLY
                                                    Text(
                                                        text = buildAnnotatedString {
                                                            withStyle(SpanStyle(color = if (isH) primaryInk else mutedInk)) { append("Giờ") }
                                                            withStyle(SpanStyle(color = mutedInk)) { append("  |  ") }
                                                            withStyle(SpanStyle(color = if (!isH) primaryInk else mutedInk)) { append("Ngày") }
                                                        },
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                        val demoSlots = if (forecastMode == WidgetForecastMode.HOURLY) {
                                            listOf(
                                                Triple("Hiện tại", "19°", 10),
                                                Triple("21h", "19°", 35),
                                                Triple("22h", "18°", 60),
                                                Triple("23h", "18°", 15),
                                                Triple("00h", "17°", 5)
                                            ).take(count)
                                        } else {
                                            listOf(
                                                Triple("H.nay", "23°/18°", 98),
                                                Triple("T4", "20°/16°", 31),
                                                Triple("T5", "23°/14°", 6),
                                                Triple("T6", "25°/17°", 2),
                                                Triple("T7", "27°/17°", 2)
                                            ).take(count)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            demoSlots.forEachIndexed { idx, (lbl, tmp, rain) ->
                                                val rColor = when {
                                                    rain >= 30 -> rainBrightInk
                                                    rain >= 15 -> mutedInk
                                                    else -> rainDimInk
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (idx == 0) pillBg else Color.Transparent)
                                                        .padding(vertical = 3.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(lbl, color = if (idx == 0) primaryInk else mutedInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                                    Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp))
                                                    if (tmp.contains("/")) {
                                                        val parts = tmp.split("/")
                                                        Text(
                                                            text = buildAnnotatedString {
                                                                withStyle(SpanStyle(color = primaryInk)) { append(parts[0]) }
                                                                withStyle(SpanStyle(color = mutedInk, fontSize = 9.5.sp)) { append("/${parts[1]}") }
                                                            },
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    } else {
                                                        Text(tmp, color = primaryInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    Text("$rain%", color = rColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(nowTime, color = primaryInk, fontSize = (24f * fontScale).sp, fontWeight = clockWeight)
                                    Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(26.dp))
                                }
                                Text(tempStr, color = primaryInk, fontSize = (30f * fontScale).sp, fontWeight = FontWeight.Medium)
                                Text(locName, color = primaryInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("${lunar.shortLabel()} · AQI $aqiVal", color = secondaryInk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        else -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tempStr, color = primaryInk, fontSize = (22f * fontScale).sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(lunar.shortLabel(), color = primaryInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("● AQI $aqiVal · $locName", color = if (isLightSurface) secondaryInk else Color(aqiColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Glass Material, Tint Tone, Clock Typography & Borderless Options
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Chất liệu Kính lỏng (5 chế độ)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    GlassSurfaceMode.entries.forEach { mode ->
                        val active = (style.glassSurfaceMode ?: GlassSurfaceMode.SMOKED) == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
                                .clickable {
                                    onUpdateStyle {
                                        it.copy(
                                            glassSurfaceMode = mode,
                                            useWallpaperGlass = mode == GlassSurfaceMode.CRYSTAL
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mode.label, color = Color.White, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                            Text(if (active) "Đang chọn" else "Chọn", color = Color(0xFF9BDFFF), fontSize = 12.sp)
                        }
                    }

                    // Glass Tint Tone (Neutral / Warm / Cool)
                    Text("Sắc độ kính hòa hình nền", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassTintTone.entries.forEach { t ->
                            val sel = tone == t
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                                    .clickable { onUpdateStyle { it.copy(glassTintTone = t) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(t.label, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // 3 Clock Font Styles
                    Text("Kiểu chữ Đồng hồ (ColorOS 17)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClockFontStyle.entries.forEach { cf ->
                            val sel = clockFont == cf
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                                    .clickable { onUpdateStyle { it.copy(clockFontStyle = cf) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(cf.label, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    StudioToggle("Hiển thị viền kính mảnh ngoài khung (Mặc định tắt)", style.showGlassBorder) { checked ->
                        onUpdateStyle { it.copy(showGlassBorder = checked) }
                    }

                    StudioToggle("Tự thích ứng Kính Ngày/Đêm (Auto Adaptive)", style.autoAdaptiveGlass) { checked ->
                        onUpdateStyle { it.copy(autoAdaptiveGlass = checked) }
                    }

                    // Forecast Mode Selector
                    Text("Khay dự báo mặc định (5×3 & 4×3)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetForecastMode.entries.forEach { fm ->
                            val sel = forecastMode == fm
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                                    .clickable { onUpdateStyle { it.copy(forecastMode = fm) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(fm.label, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    StudioToggle("Hiện nút Giờ | Ngày trên khay (chạm khay vẫn đổi)", style.showForecastHeader != false) { checked ->
                        onUpdateStyle { it.copy(showForecastHeader = checked) }
                    }

                    // Clock 24h / 12h Selector
                    Text("Định dạng đồng hồ trên Widget", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "24 giờ (20:13)", false to "12 giờ (08:13)").forEach { (is24, lbl) ->
                            val sel = use24 == is24
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                                    .clickable { onUpdateStyle { it.copy(use24HourClock = is24) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text("Cỡ chữ đồng hồ & nhiệt độ: ${(fontScale * 100).roundToInt()}%", color = Color.White.copy(alpha = 0.90f), fontSize = 12.sp)
                    Slider(
                        value = fontScale,
                        onValueChange = { v -> onUpdateStyle { it.copy(fontScale = v) } },
                        valueRange = 0.85f..1.20f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                    )

                    Text("Độ đậm nền kính: ${(style.glassOpacity * 100).roundToInt()}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = style.glassOpacity,
                        onValueChange = { v -> onUpdateStyle { it.copy(glassOpacity = v) } },
                        valueRange = 0.30f..0.95f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                    )

                    Text("Độ đậm bóng chữ / nền nổi: ${(style.textShadowStrength * 100).roundToInt()}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = style.textShadowStrength.coerceIn(0f, 1f),
                        onValueChange = { v -> onUpdateStyle { it.copy(textShadowStrength = v) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                    )

                    Text("Độ bo góc: ${style.cornerRadiusDp}dp", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = style.cornerRadiusDp.toFloat(),
                        onValueChange = { v -> onUpdateStyle { it.copy(cornerRadiusDp = v.roundToInt()) } },
                        valueRange = 14f..34f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
                    )

                    StudioToggle("Hiển thị Lịch Âm & Sự kiện", style.showLunarDate) { checked ->
                        onUpdateStyle { it.copy(showLunarDate = checked) }
                    }
                    StudioToggle("Hiển thị nhãn AQI & Bụi mịn", style.showAqiBadge) { checked ->
                        onUpdateStyle { it.copy(showAqiBadge = checked) }
                    }
                    StudioToggle("So sánh nhiệt độ với hôm qua", style.showYesterdayDiff) { checked ->
                        onUpdateStyle { it.copy(showYesterdayDiff = checked) }
                    }
                    StudioToggle("Hiện Tầng 2: Khung giờ ra đường (5×3 & 4×3)", style.showCommuteBanner) { checked ->
                        onUpdateStyle { it.copy(showCommuteBanner = checked) }
                    }
                    StudioToggle("Hiển thị chỉ số tia UV khi cao", style.showUvIndex) { checked ->
                        onUpdateStyle { it.copy(showUvIndex = checked) }
                    }
                }
            }
        }

        // Action Buttons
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
                            0 -> SolunaWidget5x3Provider::class.java
                            1 -> SolunaWidget4x3Provider::class.java
                            2 -> SolunaWidget4x2Provider::class.java
                            3 -> SolunaWidget2x2Provider::class.java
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
