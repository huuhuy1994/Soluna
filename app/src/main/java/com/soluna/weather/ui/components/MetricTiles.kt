package com.soluna.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Lưới chỉ số: mỗi ô có một hình đo riêng để đọc bằng mắt trước khi đọc số. */
@Composable
fun MetricGrid(weather: WeatherSnapshot, windUnitMs: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AirTile(weather, Modifier.weight(1f))
            UvTile(weather, Modifier.weight(1f))
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WindTile(weather, windUnitMs, Modifier.weight(1f))
            HumidityTile(weather, Modifier.weight(1f))
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RainTile(weather, Modifier.weight(1f))
            PressureTile(weather, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    icon: ImageVector,
    value: String,
    note: String,
    modifier: Modifier,
    valueSuffix: String? = null,
    gauge: @Composable () -> Unit
) {
    GlassCard(
        modifier = modifier.fillMaxHeight().heightIn(min = 156.dp).semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(15.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = SolunaColors.TextSoft, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = SolunaType.Value, maxLines = 1)
            if (valueSuffix != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    valueSuffix, style = SolunaType.BodyStrong, maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        gauge()
        Text(note, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Thang màu ngang có chấm đánh dấu vị trí hiện tại. */
@Composable
private fun ScaleGauge(fraction: Float?, colors: List<Color>) {
    Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
        val bar = 6.dp.toPx()
        val y = (size.height - bar) / 2f
        drawRoundRect(
            Brush.horizontalGradient(colors), Offset(0f, y), Size(size.width, bar), CornerRadius(bar / 2f),
            alpha = if (fraction == null) 0.3f else 1f
        )
        if (fraction != null) {
            val r = 6.dp.toPx()
            val at = Offset((fraction.coerceIn(0f, 1f) * size.width).coerceIn(r, size.width - r), size.height / 2f)
            drawCircle(SolunaColors.Ink, r + 1.5.dp.toPx(), at)
            drawCircle(Color.White, r - 0.5.dp.toPx(), at)
        }
    }
}

@Composable
private fun AirTile(weather: WeatherSnapshot, modifier: Modifier) {
    val air = weather.airQuality
    val (label, _) = WeatherAnalyzer.aqiLabelAndColor(air.usAqi)
    // Mỗi mức AQI chiếm một phần sáu thang, để các mức thấp không bị dồn vào một góc
    val fraction = if (!air.isAvailable()) null else {
        val steps = listOf(0, 50, 100, 150, 200, 300, 500)
        val i = steps.indexOfLast { it <= air.usAqi }.coerceIn(0, 5)
        (i + (air.usAqi - steps[i]).toFloat() / (steps[i + 1] - steps[i])) / 6f
    }
    MetricTile(
        title = "Không khí", icon = SolunaIcons.Masks, modifier = modifier,
        value = air.aqiText(), valueSuffix = if (air.isAvailable()) label else null,
        note = when {
            !air.isAvailable() -> "Chưa lấy được số liệu"
            else -> air.pm25Text()?.let { "PM2.5 lúc này: $it" } ?: "Chỉ số AQI"
        }
    ) {
        ScaleGauge(
            fraction,
            listOf(50, 100, 150, 200, 300, 400).map { Color(WeatherAnalyzer.aqiLabelAndColor(it).second) }
        )
    }
}

@Composable
private fun UvTile(weather: WeatherSnapshot, modifier: Modifier) {
    val uv = weather.uvIndex
    val peak = weather.daily7d.firstOrNull()?.uvIndexMax
    MetricTile(
        title = "Tia UV", icon = SolunaIcons.Sunny, modifier = modifier,
        value = "${uv.roundToInt()}", valueSuffix = WeatherAnalyzer.uvLabel(uv),
        note = when {
            uv >= 6.0 -> "Nên che nắng khi ra ngoài"
            peak != null && peak >= 3.0 && weather.isDay -> "Cao nhất hôm nay: ${peak.roundToInt()}"
            else -> "Không cần che nắng"
        }
    ) {
        ScaleGauge(
            (uv / 12.0).toFloat(),
            listOf(Color(0xFF8BE3A8), Color(0xFFFFE07A), Color(0xFFFFB061), Color(0xFFFF7D74), Color(0xFFC9A0FF))
        )
    }
}

@Composable
private fun WindTile(weather: WeatherSnapshot, windUnitMs: Boolean, modifier: Modifier) {
    val dir = weather.windDirectionDeg
    GlassCard(
        modifier = modifier.fillMaxHeight().heightIn(min = 156.dp).semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(15.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(SolunaIcons.Air, contentDescription = null, tint = SolunaColors.TextSoft, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Gió", style = SolunaType.Label, color = SolunaColors.TextSoft)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                val parts = WeatherAnalyzer.formatWind(weather.windSpeedKmh, windUnitMs).split(" ")
                Text(parts[0], style = SolunaType.Value)
                Text(parts.getOrElse(1) { "" }, style = SolunaType.Label, color = SolunaColors.TextSoft)
            }
            Canvas(modifier = Modifier.size(62.dp)) { drawCompass(dir) }
        }
        Text(
            text = buildString {
                append(if (dir != null) "Từ hướng ${WeatherAnalyzer.windDirectionLabel(dir)}" else "Chưa rõ hướng gió")
                weather.windGustKmh?.let { append(", giật ${WeatherAnalyzer.formatWind(it, windUnitMs)}") }
            },
            style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

private fun DrawScope.drawCompass(directionDeg: Int?) {
    val r = size.minDimension / 2f
    for (i in 0 until 24) {
        val a = i * 15 * PI / 180.0
        val major = i % 6 == 0
        val inner = r - (if (major) 7.dp else 4.dp).toPx()
        drawLine(
            Color.White.copy(alpha = if (major) 0.9f else 0.35f),
            Offset(center.x + (sin(a) * inner).toFloat(), center.y - (cos(a) * inner).toFloat()),
            Offset(center.x + (sin(a) * r).toFloat(), center.y - (cos(a) * r).toFloat()),
            strokeWidth = (if (major) 2.dp else 1.2.dp).toPx(), cap = StrokeCap.Round
        )
    }
    if (directionDeg == null) return
    // Gió "từ" hướng Bắc thì mũi tên chỉ về Nam
    rotate(directionDeg + 180f) {
        val tip = r * 0.60f
        val arrow = Path().apply {
            moveTo(center.x, center.y - tip)
            lineTo(center.x + r * 0.26f, center.y + r * 0.42f)
            lineTo(center.x, center.y + r * 0.22f)
            lineTo(center.x - r * 0.26f, center.y + r * 0.42f)
            close()
        }
        drawPath(arrow, SolunaColors.Rain)
    }
}

@Composable
private fun HumidityTile(weather: WeatherSnapshot, modifier: Modifier) {
    val nom = WeatherAnalyzer.analyzeNomAm(weather.currentTemp, weather.humidity, weather.dewPoint)
    MetricTile(
        title = "Độ ẩm", icon = SolunaIcons.WaterDrop, modifier = modifier,
        value = "${weather.humidity}%", valueSuffix = nom.levelLabel,
        note = "Điểm sương ${weather.dewPoint.roundToInt()}°" + if (nom.severity == 2) ", dễ nồm" else ""
    ) {
        ScaleGauge(weather.humidity / 100f, listOf(Color(0xFFFFD9A0), Color(0xFF9FE6C4), Color(0xFF7CC7FF), Color(0xFF5F8DF0)))
    }
}

@Composable
private fun RainTile(weather: WeatherSnapshot, modifier: Modifier) {
    val today = weather.daily7d.firstOrNull()
    val next12 = WeatherAnalyzer.nextHourlyItems(weather, 12)
    MetricTile(
        title = "Mưa hôm nay", icon = SolunaIcons.Umbrella, modifier = modifier,
        value = today?.precipitationSumMm?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
        valueSuffix = "mm",
        note = "Khả năng mưa ${today?.rainProbabilityMax ?: 0}%"
    ) {
        // Mỗi cột là một giờ trong 12 giờ tới
        Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            if (next12.isEmpty()) return@Canvas
            val gap = 3.dp.toPx()
            val w = (size.width - gap * (next12.size - 1)) / next12.size
            next12.forEachIndexed { i, h ->
                val barH = (h.rainProbability / 100f * size.height).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    SolunaColors.Rain.copy(alpha = if (h.rainProbability >= 30) 1f else 0.4f),
                    Offset(i * (w + gap), size.height - barH), Size(w, barH), CornerRadius(w / 2f)
                )
            }
        }
    }
}

@Composable
private fun PressureTile(weather: WeatherSnapshot, modifier: Modifier) {
    val p = weather.pressureHpa
    GlassCard(
        modifier = modifier.fillMaxHeight().heightIn(min = 156.dp).semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(15.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(SolunaIcons.Speed, contentDescription = null, tint = SolunaColors.TextSoft, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Áp suất", style = SolunaType.Label, color = SolunaColors.TextSoft)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(p?.roundToInt()?.toString() ?: "--", style = SolunaType.Value, maxLines = 1)
                Text("hPa", style = SolunaType.Label, color = SolunaColors.TextSoft)
            }
            Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(58.dp)) {
                    val stroke = 6.dp.toPx()
                    val inset = stroke / 2f
                    val arc = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        Color.White.copy(alpha = 0.16f), 135f, 270f, false, Offset(inset, inset), arc,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                    if (p != null) {
                        val f = ((p - 980.0) / 60.0).toFloat().coerceIn(0.02f, 1f)
                        drawArc(
                            SolunaColors.Rain, 135f, 270f * f, false, Offset(inset, inset), arc,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
        Text(
            if (weather.visibilityKm >= 0) "Tầm nhìn ${weather.visibilityKm.roundToInt()} km" else "Tầm nhìn chưa rõ",
            style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 2
        )
    }
}
