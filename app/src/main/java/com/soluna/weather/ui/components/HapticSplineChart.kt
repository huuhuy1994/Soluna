package com.soluna.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.domain.WeatherAnalyzer
import kotlin.math.roundToInt

@Composable
fun HapticSplineChart(
    hourly: List<HourlyForecast>,
    modifier: Modifier = Modifier
) {
    if (hourly.size < 2) return
    val items = remember(hourly) { hourly.take(24) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current

    val active = items[selectedIdx.coerceIn(0, items.lastIndex)]

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Biểu đồ 24 giờ • Kéo để xem chi tiết",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${active.hourLabel}  •  ${active.temperature.roundToInt()}°C  •  ${WeatherAnalyzer.weatherCodeToDescription(active.weatherCode)}",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Mưa ${active.rainProbability}%",
                        color = Color(0xFF9BDFFF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gió ${active.windSpeedKmh.roundToInt()} km/h",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .pointerInput(items) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width) * (items.size - 1))
                                .roundToInt()
                                .coerceIn(0, items.lastIndex)
                            if (idx != selectedIdx) {
                                selectedIdx = idx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                    .pointerInput(items) {
                        detectHorizontalDragGestures { change, _ ->
                            val idx = ((change.position.x / size.width) * (items.size - 1))
                                .roundToInt()
                                .coerceIn(0, items.lastIndex)
                            if (idx != selectedIdx) {
                                selectedIdx = idx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 18f
                val botPad = 24f
                val chartH = h - topPad - botPad

                val minT = items.minOf { it.temperature } - 1.5
                val maxT = items.maxOf { it.temperature } + 1.5
                val rangeT = (maxT - minT).coerceAtLeast(3.0)

                val stepX = w / (items.size - 1).coerceAtLeast(1)

                items.forEachIndexed { idx, it ->
                    val x = idx * stepX
                    val barH = (it.rainProbability / 100f) * (chartH * 0.55f)
                    if (barH > 2f) {
                        drawLine(
                            color = Color(0x557AD7FF),
                            start = Offset(x, h - botPad),
                            end = Offset(x, h - botPad - barH),
                            strokeWidth = (stepX * 0.36f).coerceIn(4f, 12f),
                            cap = StrokeCap.Round
                        )
                    }
                }

                val pts = items.mapIndexed { idx, it ->
                    val x = idx * stepX
                    val norm = ((it.temperature - minT) / rangeT).toFloat()
                    val y = topPad + chartH * (1f - norm)
                    Offset(x, y)
                }

                val splinePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.lastIndex) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(splinePath)
                    lineTo(pts.last().x, h - botPad)
                    lineTo(pts.first().x, h - botPad)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(Color(0x55FFE082), Color(0x00FFFFFF))
                    )
                )

                drawPath(
                    path = splinePath,
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFFFFD86B), Color(0xFF8BE4FF))
                    ),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )

                val activePt = pts[selectedIdx.coerceIn(0, pts.lastIndex)]
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(activePt.x, topPad),
                    end = Offset(activePt.x, h - botPad),
                    strokeWidth = 2f
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = 16f,
                    center = activePt
                )
                drawCircle(
                    color = Color.White,
                    radius = 7f,
                    center = activePt
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val ticks = listOf(0, items.size / 3, (items.size * 2) / 3, items.lastIndex).distinct()
                ticks.forEach { i ->
                    Text(
                        text = items[i].hourLabel,
                        color = Color.White.copy(alpha = 0.70f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
