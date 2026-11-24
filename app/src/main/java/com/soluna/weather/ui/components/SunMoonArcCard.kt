package com.soluna.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.model.LunarDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SunMoonArcCard(
    sunriseIso: String,
    sunsetIso: String,
    lunarDate: LunarDate,
    modifier: Modifier = Modifier
) {
    val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
    val sr = runCatching { LocalDateTime.parse(sunriseIso, fmt) }.getOrNull()
    val ss = runCatching { LocalDateTime.parse(sunsetIso, fmt) }.getOrNull()
    val now = LocalDateTime.now()

    val srLabel = sr?.let { "%02d:%02d".format(it.hour, it.minute) } ?: "06:05"
    val ssLabel = ss?.let { "%02d:%02d".format(it.hour, it.minute) } ?: "17:25"

    val progress = if (sr != null && ss != null) {
        val srMin = sr.hour * 60 + sr.minute
        val ssMin = ss.hour * 60 + ss.minute
        val nowMin = now.hour * 60 + now.minute
        ((nowMin - srMin).toFloat() / (ssMin - srMin).coerceAtLeast(1)).coerceIn(0f, 1f)
    } else 0.5f

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mặt trời & Pha trăng",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "☾ ${lunarDate.moonPhaseName} (${lunarDate.moonIlluminationPercent}%)",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(12.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
            ) {
                val w = size.width
                val h = size.height
                val baseY = h - 14f
                val arcH = h - 26f

                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(0f, baseY),
                    end = Offset(w, baseY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )

                val fullPath = Path()
                val steps = 60
                for (i in 0..steps) {
                    val t = i / steps.toFloat()
                    val x = t * w
                    val y = baseY - sin(t * PI).toFloat() * arcH
                    if (i == 0) fullPath.moveTo(x, y) else fullPath.lineTo(x, y)
                }

                drawPath(
                    path = fullPath,
                    color = Color.White.copy(alpha = 0.32f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                val sunX = progress * w
                val sunY = baseY - sin(progress * PI).toFloat() * arcH

                drawCircle(color = Color(0x55FFD15C), radius = 19f, center = Offset(sunX, sunY))
                drawCircle(color = Color(0xFFFFD86B), radius = 8.5f, center = Offset(sunX, sunY))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Bình minh $srLabel", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                Text("Hoàng hôn $ssLabel", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
        }
    }
}
