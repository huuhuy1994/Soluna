package com.soluna.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import kotlin.math.roundToInt

private val ColumnWidth = 58.dp
private val CurveHeight = 72.dp

/** Dự báo theo giờ: cuộn ngang để xem, chạm một giờ để đọc chi tiết ở đầu thẻ. */
@Composable
fun HourlyForecastCard(
    hourly: List<HourlyForecast>,
    windUnitMs: Boolean,
    modifier: Modifier = Modifier
) {
    if (hourly.size < 2) return
    var selected by remember(hourly.first().epochSeconds) { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val active = hourly[selected.coerceIn(0, hourly.lastIndex)]
    val low = remember(hourly) { hourly.minOf { it.temperature } }
    val high = remember(hourly) { hourly.maxOf { it.temperature }.coerceAtLeast(low + 2.0) }

    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 18.dp)) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            CardHeader("Theo giờ", icon = SolunaIcons.Schedule)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${if (selected == 0) "Bây giờ" else active.hourLabel}: " +
                    "${WeatherAnalyzer.weatherCodeToDescription(active.weatherCode, active.isDay).lowercase()}, " +
                    "cảm nhận ${active.apparentTemperature.roundToInt()}°, " +
                    "gió ${WeatherAnalyzer.formatWind(active.windSpeedKmh, windUnitMs)}, ẩm ${active.humidity}%",
                style = SolunaType.Label,
                color = SolunaColors.TextSoft
            )
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
            Box(modifier = Modifier.width(ColumnWidth * hourly.size)) {
                // Đường nhiệt độ nằm dưới các cột, trải suốt chiều dài cuộn
                Canvas(modifier = Modifier.width(ColumnWidth * hourly.size).height(212.dp)) {
                    val colW = ColumnWidth.toPx()
                    val top = 86.dp.toPx()
                    val curveH = CurveHeight.toPx() - 24.dp.toPx()
                    fun point(i: Int): Offset {
                        val f = ((hourly[i].temperature - low) / (high - low)).toFloat()
                        return Offset(colW * (i + 0.5f), top + 24.dp.toPx() + curveH * (1f - f))
                    }

                    drawRoundRect(
                        Color.White.copy(alpha = 0.13f),
                        topLeft = Offset(colW * selected + 3.dp.toPx(), 0f),
                        size = Size(colW - 6.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(20.dp.toPx())
                    )

                    val line = Path()
                    hourly.indices.forEach { i ->
                        val p = point(i)
                        if (i == 0) line.moveTo(p.x, p.y) else {
                            val prev = point(i - 1)
                            val mid = (prev.x + p.x) / 2f
                            line.cubicTo(mid, prev.y, mid, p.y, p.x, p.y)
                        }
                    }
                    drawPath(
                        line,
                        Brush.verticalGradient(
                            listOf(SolunaColors.Sol, SolunaColors.Rain),
                            startY = top + 24.dp.toPx(), endY = top + 24.dp.toPx() + curveH
                        ),
                        style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val at = point(selected.coerceIn(0, hourly.lastIndex))
                    drawCircle(Color.White, 4.5.dp.toPx(), at)
                }

                Row {
                    hourly.forEachIndexed { i, item ->
                        HourColumn(
                            item = item,
                            isNow = i == 0,
                            isNewDay = i > 0 && item.hourLabel == "00:00",
                            offsetFraction = 1f - ((item.temperature - low) / (high - low)).toFloat(),
                            onClick = {
                                if (selected != i) {
                                    selected = i
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourColumn(
    item: HourlyForecast,
    isNow: Boolean,
    isNewDay: Boolean,
    offsetFraction: Float,
    onClick: () -> Unit
) {
    val description = "${item.hourLabel}, ${item.temperature.roundToInt()} độ, " +
        "${WeatherAnalyzer.weatherCodeToDescription(item.weatherCode, item.isDay)}, mưa ${item.rainProbability}%"
    Column(
        modifier = Modifier
            .width(ColumnWidth)
            .height(212.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = when {
                isNow -> "Bây giờ"
                isNewDay -> "Ngày mai"
                else -> item.hourLabel.substringBefore(":").trimStart('0').ifEmpty { "0" } + "h"
            },
            style = SolunaType.Caption,
            color = if (isNow || isNewDay) Color.White else SolunaColors.TextSoft,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Image(
            painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(item.weatherCode, item.isDay)),
            contentDescription = null,
            modifier = Modifier.size(32.dp)
        )
        // Con số đi theo đường nhiệt độ
        Box(modifier = Modifier.height(CurveHeight + 16.dp)) {
            Text(
                "${item.temperature.roundToInt()}°",
                style = SolunaType.BodyStrong,
                modifier = Modifier.offset(x = 2.dp, y = 12.dp + (CurveHeight - 24.dp) * offsetFraction - 4.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(
                SolunaIcons.WaterDrop, contentDescription = null,
                tint = SolunaColors.Rain.copy(alpha = if (item.rainProbability >= 30) 1f else 0.45f),
                modifier = Modifier.size(11.dp)
            )
            Spacer(Modifier.width(2.dp))
            Text(
                "${item.rainProbability}%",
                style = SolunaType.Caption,
                color = if (item.rainProbability >= 30) SolunaColors.Rain else SolunaColors.TextFaint
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}
