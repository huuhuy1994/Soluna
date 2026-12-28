package com.soluna.weather.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.LunarDate
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.theme.SkyPalette
import com.soluna.weather.ui.theme.SkyScene
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Thiên thể đang trên bầu trời và vị trí 0..1 của nó trên vòm. */
private data class SkyBody(val isSun: Boolean, val progress: Float, val startIso: String, val endIso: String)

/**
 * Vòm trời: ban ngày mặt trời đi từ bình minh sang hoàng hôn, ban đêm mặt trăng (đúng pha Âm lịch)
 * đi từ hoàng hôn sang bình minh. Vị trí lấy theo giờ thật tại địa điểm.
 */
private fun bodyFor(weather: WeatherSnapshot, now: LocalDateTime): SkyBody? {
    val sunrise = WeatherAnalyzer.parseIso(weather.sunriseIso) ?: return null
    val sunset = WeatherAnalyzer.parseIso(weather.sunsetIso) ?: return null
    if (!sunset.isAfter(sunrise)) return null

    fun fraction(from: LocalDateTime, to: LocalDateTime) =
        (Duration.between(from, now).toMinutes().toFloat() / Duration.between(from, to).toMinutes().coerceAtLeast(1)).coerceIn(0f, 1f)

    return when {
        now.isBefore(sunrise) -> {
            val previousSunset = sunset.minusDays(1)
            SkyBody(false, fraction(previousSunset, sunrise), previousSunset.toString(), sunrise.toString())
        }
        now.isAfter(sunset) -> {
            val nextSunrise = WeatherAnalyzer.parseIso(weather.daily7d.getOrNull(1)?.sunriseIso ?: "") ?: sunrise.plusDays(1)
            SkyBody(false, fraction(sunset, nextSunrise), sunset.toString(), nextSunrise.toString())
        }
        else -> SkyBody(true, fraction(sunrise, sunset), sunrise.toString(), sunset.toString())
    }
}

@Composable
fun CelestialHero(
    weather: WeatherSnapshot?,
    lunar: LunarDate,
    now: LocalDateTime,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    // Con số này đã rất lớn: giữ cỡ cố định để không đè lên mặt trời khi người dùng tăng cỡ chữ hệ thống
    val heroStyle = with(LocalDensity.current) {
        SolunaType.Hero.copy(fontSize = 104.dp.toSp(), lineHeight = 108.dp.toSp(), letterSpacing = (-5).dp.toSp())
    }
    val body = remember(weather, now) { weather?.let { bodyFor(it, now) } }
    // Lần đầu mở màn hình, thiên thể mọc từ chân trời lên đúng vị trí
    var risen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { risen = true }
    val progress by animateFloatAsState(
        targetValue = if (risen) body?.progress ?: 0.5f else 0f,
        animationSpec = tween(1100, easing = FastOutSlowInEasing),
        label = "bodyProgress"
    )
    val moonAge = moonAge(lunar.day)
    // Trời nhiều mây hoặc mưa thì mặt trời, mặt trăng chỉ sáng mờ
    val veiled = weather != null && SkyPalette.sceneOf(weather.weatherCode) != SkyScene.CLEAR

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.fillMaxWidth().height(if (weather != null) 262.dp else 204.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (body != null) drawDome(body.isSun, progress, moonAge, veiled)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val temp = weather?.currentTemp?.roundToInt()
                AnimatedContent(
                    targetState = temp,
                    transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(200)) },
                    label = "temperature"
                ) { value ->
                    Text(
                        text = if (value != null) "$value°" else "--",
                        style = heroStyle,
                        // Bù phần dấu độ để con số nằm đúng giữa vòm trời
                        modifier = Modifier
                            .padding(start = if (value != null) 24.dp else 0.dp)
                            .semantics { contentDescription = if (value != null) "$value độ" else "Chưa có nhiệt độ" }
                    )
                }
                Text(
                    text = weather?.let { WeatherAnalyzer.weatherCodeToDescription(it.weatherCode, it.isDay) } ?: if (isLoading) "Đang tải thời tiết" else "Chưa có số liệu",
                    style = SolunaType.Headline
                )
            }
        }

        if (weather != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizonLabel(if (body?.isSun != false) "Bình minh" else "Hoàng hôn", body?.startIso, Alignment.Start)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Cao ${weather.tempMaxToday.roundToInt()}°  Thấp ${weather.tempMinToday.roundToInt()}°",
                        style = SolunaType.BodyStrong
                    )
                    Text(
                        "Cảm nhận ${weather.feelsLike.roundToInt()}°",
                        style = SolunaType.Label, color = SolunaColors.TextSoft
                    )
                }
                HorizonLabel(if (body?.isSun != false) "Hoàng hôn" else "Bình minh", body?.endIso, Alignment.End)
            }
        }
    }
}

@Composable
private fun HorizonLabel(label: String, iso: String?, align: Alignment.Horizontal) {
    Column(horizontalAlignment = align) {
        Text(iso?.let { WeatherAnalyzer.clockLabel(it) } ?: "--:--", style = SolunaType.BodyStrong)
        Text(
            label, style = SolunaType.Caption, color = SolunaColors.TextSoft,
            textAlign = if (align == Alignment.Start) TextAlign.Start else TextAlign.End
        )
    }
}

private fun DrawScope.drawDome(isSun: Boolean, progress: Float, moonAge: Float, veiled: Boolean) {
    val horizon = size.height - 4.dp.toPx()
    val radiusX = size.width * 0.5f - 20.dp.toPx()
    val radiusY = horizon - 32.dp.toPx()
    fun pointAt(p: Float): Offset {
        val angle = PI.toFloat() * (1f - p)
        return Offset(center.x + cos(angle) * radiusX, horizon - sin(angle) * radiusY)
    }

    val steps = 72
    val whole = Path()
    val travelled = Path()
    for (i in 0..steps) {
        val pt = pointAt(i / steps.toFloat())
        if (i == 0) whole.moveTo(pt.x, pt.y) else whole.lineTo(pt.x, pt.y)
    }
    val doneSteps = (steps * progress).roundToInt()
    for (i in 0..doneSteps) {
        val pt = pointAt(progress * i / doneSteps.coerceAtLeast(1))
        if (i == 0) travelled.moveTo(pt.x, pt.y) else travelled.lineTo(pt.x, pt.y)
    }

    val warm = if (isSun) SolunaColors.Sol else Color(0xFFDCE6FF)

    // Đường chân trời mờ dần về hai bên
    drawLine(
        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent)),
        Offset(0f, horizon), Offset(size.width, horizon), strokeWidth = 1.dp.toPx()
    )
    drawPath(
        whole, Color.White.copy(alpha = 0.32f),
        style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 7.dp.toPx())))
    )
    drawPath(
        travelled,
        Brush.horizontalGradient(
            listOf(warm.copy(alpha = 0.05f), warm.copy(alpha = 0.95f)),
            startX = pointAt(0f).x, endX = pointAt(progress).x.coerceAtLeast(pointAt(0f).x + 1f)
        ),
        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
    )

    val at = pointAt(progress)
    if (isSun) {
        // Càng gần chân trời mặt trời càng ngả cam
        val height = sin(progress * PI.toFloat())
        val core = androidx.compose.ui.graphics.lerp(Color(0xFFFF9C5B), Color(0xFFFFE08A), height)
        val glow = 46.dp.toPx()
        val halo = androidx.compose.ui.graphics.lerp(core, Color.White, 0.45f)
        drawCircle(
            Brush.radialGradient(listOf(halo.copy(alpha = if (veiled) 0.28f else 0.60f), Color.Transparent), at, glow), glow, at
        )
        val r = 13.dp.toPx()
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFFFFBE8), core), Offset(at.x - r * 0.3f, at.y - r * 0.35f), r * 1.5f), r, at
        )
    } else {
        val glow = 44.dp.toPx()
        drawCircle(Brush.radialGradient(listOf(warm.copy(alpha = if (veiled) 0.16f else 0.34f), Color.Transparent), at, glow), glow, at)
        drawMoon(at, 15.dp.toPx(), moonAge, shade = Color(0xFF26345C))
    }
}
