package com.soluna.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.LunarDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** Tuổi trăng 0..1 trong chu kỳ, suy từ ngày Âm lịch. */
fun moonAge(lunarDay: Int): Float = ((lunarDay - 1) / 29.53f).coerceIn(0f, 1f)

/** Trăng vẽ đúng pha của ngày Âm lịch: nửa đầu tháng sáng bên phải, nửa cuối tháng sáng bên trái. */
@Composable
fun MoonDisc(
    lunar: LunarDate,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shade: Color = Color(0xFF2A3654),
    light: Color = Color(0xFFF6F1E1)
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "${lunar.moonPhaseName}, sáng ${lunar.moonIlluminationPercent}%" }
    ) {
        drawMoon(center, this.size.minDimension / 2f, moonAge(lunar.day), shade, light)
    }
}

fun DrawScope.drawMoon(
    center: Offset,
    radius: Float,
    age: Float,
    shade: Color = Color(0xFF2A3654),
    light: Color = Color(0xFFF6F1E1)
) {
    drawCircle(shade, radius, center)

    val lit = litPath(center, radius, age)
    drawPath(
        lit,
        Brush.radialGradient(
            listOf(light, lerpTo(light, Color(0xFFC9C2AE), 0.75f)),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.3f),
            radius = radius * 1.7f
        )
    )
    // Vài vùng tối mờ trên bề mặt, chỉ hiện ở phần được chiếu sáng
    clipPath(lit) {
        val sea = Color(0xFF9C947E)
        drawCircle(sea.copy(alpha = 0.26f), radius * 0.28f, Offset(center.x - radius * 0.28f, center.y - radius * 0.22f))
        drawCircle(sea.copy(alpha = 0.20f), radius * 0.20f, Offset(center.x + radius * 0.20f, center.y - radius * 0.38f))
        drawCircle(sea.copy(alpha = 0.18f), radius * 0.24f, Offset(center.x + radius * 0.16f, center.y + radius * 0.30f))
        drawCircle(sea.copy(alpha = 0.16f), radius * 0.13f, Offset(center.x - radius * 0.42f, center.y + radius * 0.30f))
    }
}

private fun lerpTo(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/** Phần sáng = nửa đĩa cộng hoặc trừ một nửa elip có bề ngang theo cos(tuổi trăng). */
private fun litPath(center: Offset, r: Float, age: Float): Path {
    val waxing = age <= 0.5f
    val k = cos(age * 2 * PI).toFloat()
    val disc = Rect(center, r)
    val terminator = Rect(center.x - r * abs(k), center.y - r, center.x + r * abs(k), center.y + r)
    return Path().apply {
        moveTo(center.x, center.y - r)
        // Rìa ngoài: phía phải khi trăng đang tròn dần, phía trái khi khuyết dần
        arcTo(disc, -90f, if (waxing) 180f else -180f, false)
        // Đường phân cách sáng tối, đi từ dưới lên
        val crescent = k > 0f
        val bulgeRight = if (waxing) crescent else !crescent
        arcTo(terminator, 90f, if (bulgeRight) -180f else 180f, false)
        close()
    }
}
