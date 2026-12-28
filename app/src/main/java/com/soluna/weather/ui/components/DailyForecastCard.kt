package com.soluna.weather.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.DailyForecast
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** Màu theo nhiệt độ thật (°C), nên cùng một màu luôn nghĩa là cùng một mức nóng lạnh. */
fun temperatureColor(celsius: Double): Color {
    val stops = listOf(
        0.0 to Color(0xFF7FA8FF), 12.0 to Color(0xFF7CC7FF), 20.0 to Color(0xFF86E3C1),
        26.0 to Color(0xFFFFDC7A), 32.0 to Color(0xFFFFAE62), 38.0 to Color(0xFFFF7A66)
    )
    if (celsius <= stops.first().first) return stops.first().second
    for (i in 0 until stops.lastIndex) {
        val (t0, c0) = stops[i]
        val (t1, c1) = stops[i + 1]
        if (celsius <= t1) return lerp(c0, c1, ((celsius - t0) / (t1 - t0)).toFloat())
    }
    return stops.last().second
}

@Composable
fun DailyForecastCard(
    days: List<DailyForecast>,
    currentTemp: Double,
    windUnitMs: Boolean,
    modifier: Modifier = Modifier
) {
    if (days.isEmpty()) return
    var expandedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val (lo, hi) = WeatherAnalyzer.weekTemperatureRange(days)

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CardHeader("${days.size} ngày tới", icon = SolunaIcons.Calendar, modifier = Modifier.padding(bottom = 6.dp))
        days.forEachIndexed { index, day ->
            DayRow(
                day = day,
                low = lo,
                high = hi,
                currentTemp = currentTemp.takeIf { index == 0 },
                expanded = expandedDate == day.dateIso,
                windUnitMs = windUnitMs,
                onClick = { expandedDate = if (expandedDate == day.dateIso) null else day.dateIso }
            )
        }
    }
}

@Composable
private fun DayRow(
    day: DailyForecast,
    low: Double,
    high: Double,
    currentTemp: Double?,
    expanded: Boolean,
    windUnitMs: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (expanded) Modifier.insetGlass() else Modifier)
            .clickable(onClickLabel = if (expanded) "Thu gọn" else "Xem chi tiết", onClick = onClick)
            .padding(horizontal = if (expanded) 10.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(day.dayLabel, style = SolunaType.BodyStrong, modifier = Modifier.width(70.dp), maxLines = 1)
            Image(
                painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(day.weatherCode, true)),
                contentDescription = WeatherAnalyzer.weatherCodeToDescription(day.weatherCode),
                modifier = Modifier.size(28.dp)
            )
            Text(
                "${day.rainProbabilityMax}%",
                style = SolunaType.Label,
                color = if (day.rainProbabilityMax >= 30) SolunaColors.Rain else SolunaColors.TextFaint,
                modifier = Modifier.width(44.dp),
                textAlign = TextAlign.Center
            )
            Text(
                "${day.tempMin.roundToInt()}°",
                style = SolunaType.Body, color = SolunaColors.TextSoft,
                modifier = Modifier.width(32.dp), textAlign = TextAlign.End
            )
            TemperatureBar(day, low, high, currentTemp, Modifier.weight(1f).padding(horizontal = 10.dp))
            Text("${day.tempMax.roundToInt()}°", style = SolunaType.BodyStrong, modifier = Modifier.width(32.dp))
        }
        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            DayDetails(day, windUnitMs)
        }
    }
}

@Composable
private fun TemperatureBar(day: DailyForecast, low: Double, high: Double, currentTemp: Double?, modifier: Modifier) {
    Canvas(modifier = modifier.height(12.dp)) {
        val bar = 6.dp.toPx()
        val y = (size.height - bar) / 2f
        val radius = CornerRadius(bar / 2f)
        fun x(t: Double) = (((t - low) / (high - low)).toFloat().coerceIn(0f, 1f)) * size.width
        drawRoundRect(Color.White.copy(alpha = 0.14f), Offset(0f, y), Size(size.width, bar), radius)
        val start = x(day.tempMin).coerceAtMost(size.width - bar)
        val width = (x(day.tempMax) - start).coerceAtLeast(bar)
        drawRoundRect(
            Brush.horizontalGradient(
                listOf(temperatureColor(day.tempMin), temperatureColor(day.tempMax)),
                startX = start, endX = start + width
            ),
            Offset(start, y), Size(width, bar), radius
        )
        if (currentTemp != null) {
            val at = Offset(x(currentTemp).coerceIn(bar, size.width - bar), size.height / 2f)
            drawCircle(SolunaColors.Ink.copy(alpha = 0.55f), 6.5.dp.toPx(), at)
            drawCircle(Color.White, 4.5.dp.toPx(), at)
        }
    }
}

@Composable
private fun DayDetails(day: DailyForecast, windUnitMs: Boolean) {
    val date = runCatching { LocalDate.parse(day.dateIso) }.getOrNull()
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (date != null) {
            val lunar = LunarCalendarEngine.convertSolarToLunar(date)
            Text(
                "Ngày ${date.dayOfMonth}/${date.monthValue}, Âm lịch ${lunar.day}/${lunar.month}. " +
                    WeatherAnalyzer.weatherCodeToDescription(day.weatherCode) + ".",
                style = SolunaType.Label, color = SolunaColors.TextSoft
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Fact("Lượng mưa", day.precipitationSumMm?.let { String.format(Locale.US, "%.1f mm", it) } ?: "--", Modifier.weight(1f))
            Fact("Gió mạnh nhất", day.windMaxKmh?.let { WeatherAnalyzer.formatWind(it, windUnitMs) } ?: "--", Modifier.weight(1.2f))
            Fact("Tia UV", "${day.uvIndexMax.roundToInt()} (${WeatherAnalyzer.uvLabel(day.uvIndexMax).lowercase()})", Modifier.weight(1.2f))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Fact("Bình minh", WeatherAnalyzer.clockLabel(day.sunriseIso), Modifier.weight(1f))
            Fact("Hoàng hôn", WeatherAnalyzer.clockLabel(day.sunsetIso), Modifier.weight(1.2f))
            Spacer(Modifier.weight(1.2f))
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, style = SolunaType.Caption, color = SolunaColors.TextFaint, maxLines = 1)
        Text(value, style = SolunaType.BodyStrong, maxLines = 1)
    }
}
