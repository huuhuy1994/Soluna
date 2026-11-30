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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.soluna.weather.widget.SolunaLunarWidget2x2Provider
import com.soluna.weather.widget.SolunaLunarWidget4x2Provider
import com.soluna.weather.widget.SolunaMonthWidget4x3Provider
import com.soluna.weather.widget.SolunaMonthWidget5x3Provider
import com.soluna.weather.widget.SolunaWidget5x3Provider
import java.time.YearMonth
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
    val style = state.settings.safeWidgetStyle()
    var previewTab by remember { mutableIntStateOf(0) }
    var studioSubTab by remember { mutableIntStateOf(0) }
    val sizes = listOf("5×3", "4×3", "4×2", "2×2", "2×1", "ÂL 2×2", "ÂL 4×2", "Tháng 4×3", "Tháng 5×3")
    val subTabs = listOf("Kính", "Chữ & Icon", "Nội dung")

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

    val isMultiTier = previewTab == 0 || previewTab == 1
    val hasCommute = isMultiTier && state.settings.isCommuteEnabled() && style.showCommuteBanner
    val hasForecast = isMultiTier && style.isForecastDockShown()
    val balanced = style.computeBalancedMetrics(isMultiTier, hasCommute, hasForecast)

    val cScale = balanced.clockScale
    val wScale = balanced.weatherScale
    val mScale = balanced.metaScale
    val fScale = balanced.forecastScale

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Widget Studio", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApplyWidgets,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.24f))
                ) {
                    Text("Áp dụng", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                            4 -> SolunaWidget2x1Provider::class.java
                            5 -> SolunaLunarWidget2x2Provider::class.java
                            6 -> SolunaLunarWidget4x2Provider::class.java
                            7 -> SolunaMonthWidget4x3Provider::class.java
                            else -> SolunaMonthWidget5x3Provider::class.java
                        }
                        if (mgr.isRequestPinAppWidgetSupported) {
                            mgr.requestPinAppWidget(ComponentName(context, cls), null, null)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF53CCF8))
                ) {
                    Text("Ghim Home", color = Color(0xFF0A1931), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(sizes.indices.toList()) { idx ->
                val label = sizes[idx]
                val selected = previewTab == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (selected) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                        .clickable { previewTab = idx }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color(0xFF0A1931) else Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        val previewShape = if (previewTab == 4) RoundedCornerShape(99.dp) else RoundedCornerShape(style.safeCornerDp().dp)
        val opacity = style.safeOpacity()
        val previewBrush = when (effectiveMode) {
            GlassSurfaceMode.SMOKED -> {
                val (c1, c2) = when (tone) {
                    GlassTintTone.NEUTRAL -> Color(0xFF1C1E24) to Color(0xFF0F1116)
                    GlassTintTone.WARM -> Color(0xFF261E1A) to Color(0xFF16100E)
                    GlassTintTone.COOL -> Color(0xFF141E30) to Color(0xFF0B111E)
                }
                Brush.linearGradient(
                    listOf(
                        c1.copy(alpha = (opacity * 0.70f).coerceIn(0.32f, 0.86f)),
                        c2.copy(alpha = (opacity * 0.82f).coerceIn(0.40f, 0.92f))
                    )
                )
            }
            GlassSurfaceMode.ATMOSPHERIC -> {
                val isDayNow = weather?.isDay ?: true
                val (c1, c2) = if (isDayNow) Color(0xFF1E68BA) to Color(0xFF113880) else Color(0xFF121E3E) to Color(0xFF090E1E)
                Brush.linearGradient(listOf(c1.copy(alpha = opacity), c2.copy(alpha = opacity)))
            }
            GlassSurfaceMode.FROSTED_LIGHT -> {
                val (c1, c2) = when (tone) {
                    GlassTintTone.NEUTRAL -> Color(0xFFF8F9FB) to Color(0xFFE8ECF2)
                    GlassTintTone.WARM -> Color(0xFFFCF8F3) to Color(0xFFF0E8E0)
                    GlassTintTone.COOL -> Color(0xFFF4FAFF) to Color(0xFFDEECFA)
                }
                Brush.linearGradient(
                    listOf(
                        c1.copy(alpha = (opacity * 0.90f).coerceIn(0.62f, 0.94f)),
                        c2.copy(alpha = (opacity * 0.84f).coerceIn(0.58f, 0.90f))
                    )
                )
            }
            GlassSurfaceMode.CRYSTAL -> Brush.linearGradient(
                listOf(
                    Color(0xFF1E2026).copy(alpha = (opacity * 0.40f).coerceIn(0.20f, 0.56f)),
                    Color(0xFF12141A).copy(alpha = (opacity * 0.52f).coerceIn(0.26f, 0.66f))
                )
            )
            GlassSurfaceMode.PURE_FLOATING -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFC89268), Color(0xFF7D8FA3), Color(0xFF3E4B59))))
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (previewTab == 3 || previewTab == 5) 0.56f else if (previewTab == 4) 0.82f else 1f)
                    .clip(previewShape)
                    .background(previewBrush)
                    .then(
                        if (style.showGlassBorder && !isPureFloating) Modifier.border(
                            0.8.dp, Color.White.copy(alpha = 0.35f), previewShape
                        ) else Modifier
                    )
                    .padding(11.dp)
            ) {
                when (previewTab) {
                    0, 1, 2 -> {
                        val is5x3 = previewTab == 0
                        Column(verticalArrangement = Arrangement.spacedBy(balanced.tierGapDp.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = nowTime,
                                        color = primaryInk,
                                        fontSize = ((if (is5x3) 40f else 36f) * cScale).sp,
                                        fontWeight = clockWeight,
                                        letterSpacing = (-1).sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("$wd, ${today.dayOfMonth}/${today.monthValue}", color = primaryInk, fontSize = (11f * cScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        if (style.showLunarDate) {
                                            Spacer(Modifier.width(5.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(pillBg)
                                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                            ) {
                                                Text(lunar.shortLabel(), color = primaryInk, fontSize = (9.5f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                    Row(modifier = Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Image(
                                            painter = painterResource(if (isLightSurface) R.drawable.ic_pin_mono_dark else R.drawable.ic_pin_mono),
                                            contentDescription = null,
                                            modifier = Modifier.size((10f * mScale).dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = if (style.showYesterdayDiff) "$locName · ↓5° hôm qua" else locName,
                                            color = secondaryInk,
                                            fontSize = (10.5f * mScale).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size((32f * wScale).dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(tempStr, color = primaryInk, fontSize = ((if (is5x3) 34f else 30f) * wScale).sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                                    }
                                    Text(
                                        text = "${WeatherAnalyzer.weatherCodeToDescription(weather?.weatherCode ?: 3)} · 18°/23°",
                                        color = primaryInk,
                                        fontSize = (10.5f * wScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Row(modifier = Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (style.showAqiBadge) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(if (isPureFloating) Color.Transparent else if (isLightSurface) Color(0xD9111827) else Color(0x47000000))
                                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                            ) {
                                                Text("● AQI $aqiVal", color = Color(aqiColor), fontSize = (9.5f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(pillBg)
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        ) {
                                            Text("Ẩm ${weather?.humidity ?: 64}%", color = primaryInk, fontSize = (9.5f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }

                            if (hasCommute) {
                                val mStr = "%02d:%02d".format(state.settings.morningCommuteHour, state.settings.morningCommuteMinute)
                                val eStr = "%02d:%02d".format(state.settings.eveningCommuteHour, state.settings.eveningCommuteMinute)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(commuteBg)
                                            .padding(horizontal = 7.dp, vertical = 3.5.dp)
                                    ) {
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(SpanStyle(color = Color(0xFF6EE7B7))) { append("● ") }
                                                append("Sáng $mStr · 20%")
                                            },
                                            color = primaryInk,
                                            fontSize = (9.5f * mScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(commuteBg)
                                            .padding(horizontal = 7.dp, vertical = 3.5.dp)
                                    ) {
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(SpanStyle(color = Color(0xFF6EE7B7))) { append("● ") }
                                                append("Chiều $eStr · 2%")
                                            },
                                            color = primaryInk,
                                            fontSize = (9.5f * mScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            if (hasForecast) {
                                val count = if (is5x3) 5 else 4
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(dockBg)
                                        .clickable {
                                            val next = if (forecastMode == WidgetForecastMode.HOURLY) WidgetForecastMode.DAILY else WidgetForecastMode.HOURLY
                                            onUpdateStyle { it.copy(forecastMode = next) }
                                        }
                                        .padding(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (style.showForecastHeader != false) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(pillBg)
                                                    .padding(horizontal = 7.dp, vertical = 1.5.dp)
                                            ) {
                                                val isH = forecastMode == WidgetForecastMode.HOURLY
                                                Text(
                                                    text = buildAnnotatedString {
                                                        withStyle(SpanStyle(color = if (isH) primaryInk else mutedInk)) { append("Giờ") }
                                                        withStyle(SpanStyle(color = mutedInk)) { append(" | ") }
                                                        withStyle(SpanStyle(color = if (!isH) primaryInk else mutedInk)) { append("Ngày") }
                                                    },
                                                    fontSize = (9f * fScale).sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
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
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (idx == 0) pillBg else Color.Transparent)
                                                    .padding(vertical = 2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(lbl, color = if (idx == 0) primaryInk else mutedInk, fontSize = (10f * fScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size((18f * fScale).dp))
                                                Text(tmp, color = primaryInk, fontSize = (12f * fScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                Text("$rain%", color = rColor, fontSize = (9.5f * fScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
                                Text(nowTime, color = primaryInk, fontSize = (22f * cScale).sp, fontWeight = clockWeight, maxLines = 1, softWrap = false)
                                Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size((24f * wScale).dp))
                            }
                            Text(tempStr, color = primaryInk, fontSize = (28f * wScale).sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                            Text(locName, color = primaryInk, fontSize = (11.5f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            Text("${lunar.shortLabel()} · AQI $aqiVal", color = secondaryInk, fontSize = (9.5f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }

                    4 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(painterResource(iconRes), contentDescription = null, modifier = Modifier.size((24f * wScale).dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tempStr, color = primaryInk, fontSize = (20f * wScale).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(lunar.shortLabel(), color = primaryInk, fontSize = (11.5f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                Text("● AQI $aqiVal · $locName", color = if (isLightSurface) secondaryInk else Color(aqiColor), fontSize = (9.5f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    5 -> {
                        // Standalone Lunar 2x2 Preview
                        val goldInk = if (isLightSurface) Color(0xFFB45309) else Color(0xFFFFD86B)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("$wd, ${today.dayOfMonth}/${today.monthValue}", color = secondaryInk, fontSize = (10.5f * mScale).sp, fontWeight = FontWeight.Bold)
                            Text("${lunar.day}/${lunar.month}", color = if (lunar.isSpecialDay()) goldInk else primaryInk, fontSize = (30f * cScale).sp, fontWeight = FontWeight.Medium)
                            Text("${lunar.canChiDay} · ☾ ${lunar.moonIlluminationPercent}%", color = secondaryInk, fontSize = (10f * mScale).sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(pillBg).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                Text("● Tiết ${lunar.solarTerm}", color = primaryInk, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }

                    6 -> {
                        // Standalone Lunar 4x2 Preview
                        val goldInk = if (isLightSurface) Color(0xFFB45309) else Color(0xFFFFD86B)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("$wd, ${today.dayOfMonth}/${today.monthValue}/${today.year}", color = secondaryInk, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Text("${lunar.day}/${lunar.month} ÂL", color = if (lunar.isSpecialDay()) goldInk else primaryInk, fontSize = (28f * cScale).sp, fontWeight = FontWeight.Medium)
                                    Text("Năm ${lunar.canChiYear}", color = mutedInk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("☾ ${lunar.moonIlluminationPercent}% · ${lunar.moonPhaseName}", color = goldInk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Ngày ${lunar.canChiDay} · Tháng ${lunar.canChiMonth}", color = primaryInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("Tiết ${lunar.solarTerm}", color = secondaryInk, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(commuteBg).padding(horizontal = 8.dp, vertical = 3.5.dp)) {
                                Text("● Tiết ${lunar.solarTerm} · Đồng bộ Lịch Google sẵn sàng", color = primaryInk, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }

                    else -> {
                        // Full Month Calendar 4x3 (7) & 5x3 (8) Live Preview
                        val is5x3Month = previewTab == 8
                        val goldInk = if (isLightSurface) Color(0xFFB45309) else Color(0xFFFFD86B)
                        val blueInk = if (isLightSurface) Color(0xFF0284C7) else Color(0xFF53CCF8)
                        val ym = YearMonth.now()
                        val weekHeaders = if (state.settings.weekStartsSunday) listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7") else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                        val firstOfMonth = ym.atDay(1)
                        val startOffset = if (state.settings.weekStartsSunday) firstOfMonth.dayOfWeek.value % 7 else firstOfMonth.dayOfWeek.value - 1
                        val daysInMonth = ym.lengthOfMonth()

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Tháng ${ym.monthValue}/${ym.year} · Tháng ${lunar.month} ÂL", color = primaryInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("‹   ›", color = secondaryInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                weekHeaders.forEach { h ->
                                    Text(h, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = if (h == "CN") goldInk else mutedInk, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            for (row in 0 until 5) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (col in 0 until 7) {
                                        val dn = row * 7 + col - startOffset + 1
                                        if (dn in 1..daysInMonth) {
                                            val d = ym.atDay(dn)
                                            val ld = LunarCalendarEngine.convertSolarToLunar(d)
                                            val isTodayCell = d == today
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(if (isTodayCell) Color(0x4D53CCF8) else Color.Transparent)
                                                    .padding(vertical = 1.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text("$dn", color = primaryInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                                Text(if (ld.day == 1) "1/${ld.month}" else "${ld.day}", color = if (ld.isSpecialDay()) goldInk else mutedInk, fontSize = 7.sp)
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(4.dp)) {
                                                    if (ld.isSpecialDay()) Box(Modifier.size(3.5.dp).clip(CircleShape).background(goldInk))
                                                    if (isTodayCell) Box(Modifier.size(3.5.dp).clip(CircleShape).background(blueInk))
                                                }
                                            }
                                        } else {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            if (is5x3Month && style.isMonthSummaryShown()) {
                                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(commuteBg).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                    Text("● Hôm nay · ${lunar.shortLabel()} · Tiết ${lunar.solarTerm}", color = primaryInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetChip("Kính khói chuẩn", modifier = Modifier.weight(1f)) {
                onUpdateStyle {
                    it.copy(
                        glassSurfaceMode = GlassSurfaceMode.SMOKED,
                        glassTintTone = GlassTintTone.NEUTRAL,
                        glassOpacity = 0.74f,
                        showGlassBorder = false,
                        autoAdaptiveGlass = false
                    )
                }
            }
            PresetChip("Chữ nổi 0%", modifier = Modifier.weight(1f)) {
                onUpdateStyle {
                    it.copy(
                        glassSurfaceMode = GlassSurfaceMode.PURE_FLOATING,
                        textShadowStrength = 0.85f,
                        showGlassBorder = false,
                        autoAdaptiveGlass = false
                    )
                }
            }
            PresetChip("Kính sáng", modifier = Modifier.weight(1f)) {
                onUpdateStyle {
                    it.copy(
                        glassSurfaceMode = GlassSurfaceMode.FROSTED_LIGHT,
                        glassTintTone = GlassTintTone.NEUTRAL,
                        glassOpacity = 0.86f,
                        showGlassBorder = false,
                        autoAdaptiveGlass = false
                    )
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    subTabs.forEachIndexed { idx, title ->
                        val active = studioSubTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (active) Color.White.copy(alpha = 0.28f) else Color.Transparent)
                                .clickable { studioSubTab = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (studioSubTab) {
                        0 -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(GlassSurfaceMode.entries) { mode ->
                                    val active = effectiveMode == mode
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (active) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.13f))
                                            .clickable {
                                                onUpdateStyle {
                                                    it.copy(
                                                        glassSurfaceMode = mode,
                                                        useWallpaperGlass = mode == GlassSurfaceMode.CRYSTAL,
                                                        autoAdaptiveGlass = false
                                                    )
                                                }
                                            }
                                            .padding(horizontal = 13.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = mode.label,
                                            color = if (active) Color(0xFF0A1931) else Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (!isPureFloating) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassTintTone.entries.forEach { t ->
                                        val sel = tone == t
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(if (sel) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
                                                .clickable { onUpdateStyle { it.copy(glassTintTone = t) } }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(t.label, color = Color.White, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                        }
                                    }
                                }

                                CompactSlider("Độ đậm nền kính: ${(opacity * 100).roundToInt()}%", opacity, 0.30f..0.95f) { v ->
                                    onUpdateStyle { it.copy(glassOpacity = v) }
                                }
                                CompactSlider("Độ bo góc: ${style.safeCornerDp()}dp", style.safeCornerDp().toFloat(), 14f..34f) { v ->
                                    onUpdateStyle { it.copy(cornerRadiusDp = v.roundToInt()) }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ToggleChip("Tự đổi Ngày/Đêm", style.autoAdaptiveGlass, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(autoAdaptiveGlass = !it.autoAdaptiveGlass) }
                                }
                                ToggleChip("Viền kính mảnh", style.showGlassBorder, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showGlassBorder = !it.showGlassBorder) }
                                }
                            }
                        }

                        1 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tùy chỉnh từng cụm (Chữ + Icon)", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Đặt lại 100%",
                                    color = Color(0xFF7AD7FF),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        onUpdateStyle {
                                            it.copy(
                                                fontScale = 1.0f,
                                                clockGroupScale = 1.0f,
                                                weatherGroupScale = 1.0f,
                                                metaGroupScale = 1.0f,
                                                forecastGroupScale = 1.0f
                                            )
                                        }
                                    }
                                )
                            }

                            CompactSlider(
                                label = "1. Đồng hồ & Ngày: ${(style.rawClockScale() * 100).roundToInt()}%",
                                value = style.rawClockScale(),
                                range = 0.85f..1.15f
                            ) { v ->
                                onUpdateStyle { it.copy(clockGroupScale = v) }
                            }

                            CompactSlider(
                                label = "2. Nhiệt độ & Icon chính: ${(style.rawWeatherScale() * 100).roundToInt()}%",
                                value = style.rawWeatherScale(),
                                range = 0.85f..1.15f
                            ) { v ->
                                onUpdateStyle { it.copy(weatherGroupScale = v) }
                            }

                            CompactSlider(
                                label = "3. Lịch Âm, Vị trí, AQI & Ra đường: ${(style.rawMetaScale() * 100).roundToInt()}%",
                                value = style.rawMetaScale(),
                                range = 0.85f..1.15f
                            ) { v ->
                                onUpdateStyle { it.copy(metaGroupScale = v) }
                            }

                            CompactSlider(
                                label = "4. Khay dự báo & Icon nhỏ: ${(style.rawForecastScale() * 100).roundToInt()}%",
                                value = style.rawForecastScale(),
                                range = 0.85f..1.15f
                            ) { v ->
                                onUpdateStyle { it.copy(forecastGroupScale = v) }
                            }

                            CompactSlider(
                                label = "Độ đậm nền & bóng chữ: ${(style.safeShadow() * 100).roundToInt()}%",
                                value = style.safeShadow(),
                                range = 0f..1f
                            ) { v ->
                                onUpdateStyle { it.copy(textShadowStrength = v) }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ClockFontStyle.entries.forEach { cf ->
                                    val sel = clockFont == cf
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (sel) Color(0xFF53CCF8) else Color.White.copy(alpha = 0.14f))
                                            .clickable { onUpdateStyle { it.copy(clockFontStyle = cf) } }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(cf.label, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                listOf(true to "24h", false to "12h").forEach { (is24, lbl) ->
                                    val sel = use24 == is24
                                    Box(
                                        modifier = Modifier
                                            .weight(0.75f)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (sel) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
                                            .clickable { onUpdateStyle { it.copy(use24HourClock = is24) } }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        else -> {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                ToggleChip("Nhãn Giờ | Ngày", style.showForecastHeader != false, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showForecastHeader = !(it.showForecastHeader != false)) }
                                }
                                ToggleChip("Khay dự báo", style.isForecastDockShown(), Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showForecastDock = !it.isForecastDockShown()) }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                ToggleChip("Lịch Âm", style.showLunarDate, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showLunarDate = !it.showLunarDate) }
                                }
                                ToggleChip("Chỉ số AQI", style.showAqiBadge, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showAqiBadge = !it.showAqiBadge) }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                ToggleChip("So sánh hôm qua", style.showYesterdayDiff, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showYesterdayDiff = !it.showYesterdayDiff) }
                                }
                                ToggleChip("Giờ ra đường", style.showCommuteBanner, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showCommuteBanner = !it.showCommuteBanner) }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                ToggleChip("Tóm tắt lịch tháng", style.isMonthSummaryShown(), Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showMonthBottomSummary = !it.isMonthSummaryShown()) }
                                }
                                ToggleChip("Tia UV", style.showUvIndex, Modifier.weight(1f)) {
                                    onUpdateStyle { it.copy(showUvIndex = !it.showUvIndex) }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Dự báo mặc định:", color = Color.White.copy(alpha = 0.82f), fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.11f))
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    WidgetForecastMode.entries.forEach { fm ->
                                        val sel = forecastMode == fm
                                        val shortLbl = if (fm == WidgetForecastMode.HOURLY) "Giờ" else "Ngày"
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(if (sel) Color(0xFF53CCF8) else Color.Transparent)
                                                .clickable { onUpdateStyle { it.copy(forecastMode = fm) } }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(shortLbl, color = if (sel) Color(0xFF0A1931) else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ToggleChip(label: String, active: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.09f))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        Text(if (active) "Bật" else "Tắt", color = if (active) Color(0xFF7AD7FF) else Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CompactSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    Column {
        Text(label, color = Color.White.copy(alpha = 0.86f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.height(28.dp),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8))
        )
    }
}
