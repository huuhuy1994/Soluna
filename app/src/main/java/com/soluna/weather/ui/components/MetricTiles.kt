package com.soluna.weather.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import com.soluna.weather.data.model.CommuteAdvice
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

/** Số liệu trong ngày, mỗi thứ một dòng; chạm để xem hình đo và chi tiết. */
@Composable
fun WeatherRows(
    weather: WeatherSnapshot,
    windUnitMs: Boolean,
    commute: List<CommuteAdvice>,
    onEditCommute: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var opened by rememberSaveable { mutableStateOf("") }
    val air = weather.airQuality
    val uv = weather.uvIndex
    val peak = weather.daily7d.firstOrNull()?.uvIndexMax
    val nom = WeatherAnalyzer.analyzeNomAm(weather.currentTemp, weather.humidity, weather.dewPoint)
    val rain = weather.daily7d.firstOrNull()
    val dir = weather.windDirectionDeg
    val (airLabel, _) = WeatherAnalyzer.aqiLabelAndColor(air.usAqi)
    val rows = buildList {
        if (commute.isNotEmpty()) add(
            TileSpec("commute", "Giờ ra đường", SolunaIcons.Umbrella, if (commute.any { it.isWarning }) SolunaColors.Warn else SolunaColors.Lunar,
                commute.joinToString(", ") { it.slotLabel.replace(Regex(" 0(\\d:)"), " $1") + " " + it.badge.lowercase() }.replaceFirstChar { it.uppercase() }
            ) { CommuteSlots(commute, onEditCommute) }
        )
        add(TileSpec("air", if (air.isAvailable()) "Không khí mức ${airLabel.lowercase()}" else "Không khí", SolunaIcons.Masks, SolunaColors.Lunar,
            when {
                !air.isAvailable() -> "Chưa lấy được số liệu"
                air.usAqi > 150 -> "${air.aqiText()} AQI, hạn chế ra ngoài lâu"
                air.usAqi > 100 -> "${air.aqiText()} AQI, nên đeo khẩu trang"
                else -> "${air.aqiText()} AQI"
            }
        ) {
            // Mỗi mức AQI chiếm một phần sáu thang, để các mức thấp không bị dồn vào một góc
            val fraction = if (!air.isAvailable()) null else {
                val steps = listOf(0, 50, 100, 150, 200, 300, 500)
                val i = steps.indexOfLast { it <= air.usAqi }.coerceIn(0, 5)
                (i + (air.usAqi - steps[i]).toFloat() / (steps[i + 1] - steps[i])) / 6f
            }
            Detail(air.pm25Text()?.let { "Bụi mịn PM2.5 lúc này: $it" } ?: "Thang từ tốt tới nguy hại") {
                ScaleGauge(fraction, listOf(50, 100, 150, 200, 300, 400).map { Color(WeatherAnalyzer.aqiLabelAndColor(it).second) })
            }
        })
        add(TileSpec("wind", "Gió ${WeatherAnalyzer.formatWind(weather.windSpeedKmh, windUnitMs)}", SolunaIcons.Air, SolunaColors.Lunar,
            if (dir != null) "Hướng ${WeatherAnalyzer.windDirectionLabel(dir).lowercase()}" else "Chưa rõ hướng"
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Canvas(modifier = Modifier.size(84.dp)) { drawCompass(dir) }
                Column {
                    Text(if (dir != null) "Từ hướng ${WeatherAnalyzer.windDirectionLabel(dir).lowercase()}" else "Chưa rõ hướng gió", style = SolunaType.Row)
                    weather.windGustKmh?.let { Text("Giật ${WeatherAnalyzer.formatWind(it, windUnitMs)}", style = SolunaType.Note, color = SolunaColors.TextSoft) }
                }
            }
        })
        add(TileSpec("humid", "Độ ẩm ${weather.humidity}%", SolunaIcons.WaterDrop, SolunaColors.Lunar,
            "Điểm sương ${weather.dewPoint.roundToInt()}°" + if (nom.severity == 2) ", dễ nồm" else ""
        ) {
            Detail(nom.levelLabel) { ScaleGauge(weather.humidity / 100f, listOf(Color(0xFFFFD9A0), Color(0xFF9FE6C4), Color(0xFF7CC7FF), Color(0xFF5F8DF0))) }
        })
        add(TileSpec("uv", "Tia UV ${uv.roundToInt()}, ${WeatherAnalyzer.uvLabel(uv).lowercase()}", SolunaIcons.Sunny, SolunaColors.Lunar,
            when {
                uv >= 6.0 -> "Nên che nắng khi ra ngoài"
                peak != null && peak >= 3.0 && weather.isDay -> "Cao nhất hôm nay ${peak.roundToInt()}"
                else -> "Không cần che nắng"
            }
        ) {
            Detail("Từ 6 trở lên nên che nắng") {
                ScaleGauge((uv / 12.0).toFloat(), listOf(Color(0xFF8BE3A8), Color(0xFFFFE07A), Color(0xFFFFB061), Color(0xFFFF7D74), Color(0xFFC9A0FF)))
            }
        })
        add(TileSpec("rain", "Mưa hôm nay " + (rain?.precipitationSumMm?.let { String.format(Locale.US, "%.1f mm", it) } ?: "--"), SolunaIcons.Umbrella, SolunaColors.Lunar,
            "Khả năng mưa ${rain?.rainProbabilityMax ?: 0}%"
        ) { Detail("Mỗi cột là một giờ trong 12 giờ tới") { RainBars(weather) } })
        add(TileSpec("press", "Áp suất ${weather.pressureHpa?.roundToInt() ?: "--"} hPa", SolunaIcons.Speed, SolunaColors.Lunar,
            if (weather.visibilityKm >= 0) "Tầm nhìn ${weather.visibilityKm.roundToInt()} km" else "Tầm nhìn chưa rõ"
        ))
    }
    val set = opened.split(",").filter { it.isNotEmpty() }.toSet()
    GlassTiles(rows, set, { id -> opened = (if (id in set) set - id else set + id).joinToString(",") }, modifier)
}

@Composable
private fun Detail(note: String, gauge: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        gauge()
        Text(note, style = SolunaType.Note, color = SolunaColors.TextSoft)
    }
}

@Composable
private fun CommuteSlots(slots: List<CommuteAdvice>, onEdit: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        slots.forEachIndexed { index, slot ->
            Column(
                modifier = Modifier.weight(1f).insetGlass().clickable(onClickLabel = "Đổi giờ") { onEdit(index == 0) }.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(if (slot.isTomorrow) slot.slotLabel.replaceFirst(" ", " mai ") else slot.slotLabel, style = SolunaType.Label, color = SolunaColors.TextSoft)
                Text("${slot.temp.roundToInt()}°", style = SolunaType.Number)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (slot.isWarning) SolunaColors.Warn else SolunaColors.Good))
                    Spacer(Modifier.width(6.dp))
                    Text(slot.badge, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("Mưa ${slot.rainProbability}%", style = SolunaType.Label, color = SolunaColors.TextSoft)
            }
        }
    }
}

@Composable
private fun RainBars(weather: WeatherSnapshot) {
    val next12 = WeatherAnalyzer.nextHourlyItems(weather, 12)
    Canvas(modifier = Modifier.fillMaxWidth().height(40.dp)) {
        if (next12.isEmpty()) return@Canvas
        val gap = 4.dp.toPx()
        val w = (size.width - gap * (next12.size - 1)) / next12.size
        next12.forEachIndexed { i, h ->
            val barH = (h.rainProbability / 100f * size.height).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                SolunaColors.Rain.copy(alpha = if (h.rainProbability >= 30) 1f else 0.4f),
                Offset(i * (w + gap), size.height - barH), Size(w, barH), CornerRadius(4.dp.toPx())
            )
        }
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
