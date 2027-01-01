package com.soluna.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import com.soluna.weather.ui.theme.SkyScene
import com.soluna.weather.ui.theme.SkyState
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Particle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)

/**
 * Bầu trời động phía sau toàn app. Thời gian chạy liên tục nên không bị giật khi hết một vòng lặp,
 * và chỉ vẽ lại khoảng 30 lần mỗi giây để đỡ tốn pin trên màn hình 120 Hz.
 */
@Composable
fun SkyCanvas(
    sky: SkyState,
    windSpeedKmh: Double,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val particles = remember {
        val rnd = Random(20)
        List(90) { Particle(rnd.nextFloat(), rnd.nextFloat(), 0.7f + rnd.nextFloat() * 0.6f, rnd.nextFloat(), rnd.nextFloat()) }
    }
    val seconds = rememberSkyClock(enabled, if (sky.scene == SkyScene.RAIN || sky.scene == SkyScene.STORM || sky.scene == SkyScene.SNOW) 32_000_000L else 66_000_000L)
    val wind = (windSpeedKmh.toFloat() / 45f).coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = seconds.value
        if (sky.isNight && (sky.scene == SkyScene.CLEAR || sky.scene == SkyScene.CLOUDY)) {
            drawStars(particles, t, if (sky.scene == SkyScene.CLEAR) 1f else 0.35f)
        }
        when (sky.scene) {
            SkyScene.CLEAR -> if (!sky.isNight) drawSunHaze(sky.sunProgress, t)
            SkyScene.CLOUDY -> drawClouds(t, wind, if (sky.isNight) 0.05f else 0.10f)
            SkyScene.FOG -> drawFog(t)
            SkyScene.RAIN -> drawRain(particles, t, wind, 60)
            SkyScene.STORM -> {
                drawClouds(t, wind, 0.05f)
                drawRain(particles, t, wind.coerceAtLeast(0.4f), 90)
                drawLightning(t)
            }
            SkyScene.SNOW -> drawSnow(particles, t, wind)
        }
    }
}

@Composable
private fun rememberSkyClock(enabled: Boolean, step: Long): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    // Sao và mây trôi chậm nên 15 khung mỗi giây là đủ mượt; mưa và tuyết cần gấp đôi
    LaunchedEffect(enabled, step) {
        if (!enabled) return@LaunchedEffect
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            // Bỏ qua khoảng nghỉ dài (app vừa quay lại) để hình không nhảy
            if (last != 0L) seconds.floatValue += ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
            last = now
            delay(step / 1_000_000L - 6L)
        }
    }
    return seconds
}

private fun DrawScope.drawStars(particles: List<Particle>, t: Float, strength: Float) {
    particles.take(64).forEach { p ->
        val twinkle = 0.55f + 0.45f * sin(t * (0.5f + p.speed * 0.6f) + p.phase * 2 * PI.toFloat())
        drawCircle(
            color = Color.White.copy(alpha = (0.18f + p.size * 0.62f) * twinkle * strength),
            radius = (0.45f + p.size * 0.85f) * density,
            center = Offset(p.x * size.width, p.y * size.height * 0.62f)
        )
    }
}

private fun DrawScope.drawSunHaze(progress: Float, t: Float) {
    val p = progress.coerceIn(0f, 1f)
    val center = Offset(size.width * (0.08f + 0.84f * p), size.height * (0.30f - 0.18f * sin(p * PI.toFloat())))
    val radius = size.width * (0.85f + 0.02f * sin(t * 0.8f))
    drawCircle(
        Brush.radialGradient(listOf(Color(0x40FFE3A6), Color(0x14FFD98A), Color.Transparent), center, radius),
        radius, center
    )
}

private fun DrawScope.drawClouds(t: Float, wind: Float, alpha: Float) {
    val drift = t * (6f + 26f * wind) * density
    for (i in 0 until 6) {
        val r = size.width * (0.30f + (i % 3) * 0.09f)
        val span = size.width + 2 * r
        val x = ((i * 0.37f * size.width + drift * (0.6f + (i % 3) * 0.25f)) % span) - r
        val y = size.height * (0.05f + (i * 0.083f))
        scale(scaleX = 1f, scaleY = 0.5f, pivot = Offset(x, y)) {
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), Offset(x, y), r),
                r, Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawFog(t: Float) {
    for (i in 0 until 6) {
        val shift = sin(t * 0.12f + i * 1.3f) * size.width * 0.12f
        val y = size.height * (0.08f + i * 0.15f)
        val h = size.height * 0.10f
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent),
                startY = y - h, endY = y + h
            ),
            topLeft = Offset(-size.width * 0.2f + shift, y - h),
            size = Size(size.width * 1.4f, h * 2)
        )
    }
}

private fun DrawScope.drawRain(particles: List<Particle>, t: Float, wind: Float, count: Int) {
    val lean = 0.04f + 0.20f * wind
    particles.take(count).forEach { p ->
        val len = (12f + p.size * 16f) * density
        val travel = size.height + len
        val y = ((p.y * travel + t * p.speed * size.height * 1.1f) % travel) - len
        val x = (((p.x * 1.3f * size.width) - (y * lean)) % (size.width * 1.3f))
        drawLine(
            color = Color.White.copy(alpha = 0.10f + p.size * 0.16f),
            start = Offset(x, y),
            end = Offset(x - len * lean, y + len),
            strokeWidth = (0.7f + p.size * 0.7f) * density,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSnow(particles: List<Particle>, t: Float, wind: Float) {
    particles.take(70).forEach { p ->
        val y = (p.y * size.height + t * p.speed * 46f * density) % (size.height * 1.05f)
        val sway = sin(t * 0.7f + p.phase * 6f) * 14f * density + t * wind * 20f * density
        val x = (p.x * size.width + sway) % size.width
        drawCircle(Color.White.copy(alpha = 0.30f + p.size * 0.45f), (1.1f + p.size * 1.9f) * density, Offset(x, y))
    }
}

/** Chớp nhẹ và thưa (khoảng 9 giây một lần), không nhấp nháy để an toàn cho người nhạy cảm ánh sáng. */
private fun DrawScope.drawLightning(t: Float) {
    val phase = t % 9f
    if (phase < 0.45f) {
        val a = 0.14f * (1f - phase / 0.45f)
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = a), Color.Transparent), endY = size.height * 0.6f))
    }
}
