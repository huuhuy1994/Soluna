package com.soluna.weather.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.PI
import kotlin.math.sin

private data class SkyParticle(
    val xRatio: Float,
    val yOffset: Float,
    val speed: Float,
    val size: Float,
    val phase: Float
)

@Composable
fun LiveAtmosphericCanvas(
    weatherCode: Int,
    isDay: Boolean,
    windSpeedKmh: Double,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val particles = remember {
        List(38) { i ->
            val seed = (i * 37 + 13) % 100
            SkyParticle(
                xRatio = ((i * 29 + 7) % 100) / 100f,
                yOffset = (seed / 100f),
                speed = 0.65f + ((i * 17) % 10) * 0.08f,
                size = 1.6f + (i % 4) * 1.1f,
                phase = (i * 0.7f)
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "skyAtmos")
    val tick by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skyTick"
    )

    val isRain = weatherCode in 51..67 || weatherCode in 80..99
    val isFog = weatherCode in 45..48
    val isClearDay = isDay && weatherCode in 0..1

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when {
            isRain -> {
                val slant = ((windSpeedKmh.toFloat().coerceIn(0f, 45f)) / 45f) * 32f + 10f
                particles.forEach { p ->
                    val y = ((p.yOffset + tick * p.speed * 2.4f) % 1.15f - 0.1f) * h
                    val x = (p.xRatio * w + tick * slant * 3f) % (w + 60f) - 30f
                    val len = 18f + p.size * 6f
                    drawLine(
                        color = Color(0x45CFEFFF),
                        start = Offset(x, y),
                        end = Offset(x - slant * 0.45f, y + len),
                        strokeWidth = 2.0f,
                        cap = StrokeCap.Round
                    )
                }
            }

            isFog -> {
                for (i in 0..4) {
                    val drift = sin((tick * 2.0 * PI) + i * 1.3).toFloat() * 48f
                    val cy = h * (0.18f + i * 0.17f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x22FFFFFF), Color.Transparent),
                            center = Offset(w * (0.25f + (i % 2) * 0.5f) + drift, cy),
                            radius = w * 0.55f
                        ),
                        radius = w * 0.55f,
                        center = Offset(w * (0.25f + (i % 2) * 0.5f) + drift, cy)
                    )
                }
            }

            !isDay -> {
                // Soft twinkling night stars
                particles.forEach { p ->
                    val twinkle = (0.25f + 0.75f * ((sin((tick * 2.0 * PI) + p.phase) + 1.0) / 2.0)).toFloat()
                    drawCircle(
                        color = Color.White.copy(alpha = twinkle * 0.55f),
                        radius = p.size * 0.75f,
                        center = Offset(p.xRatio * w, p.yOffset * h * 0.58f)
                    )
                }
            }

            isClearDay -> {
                // Warm solar light diffusion near top-right
                val pulse = 1f + sin(tick * 2.0 * PI).toFloat() * 0.06f
                val sunCenter = Offset(w * 0.85f, h * 0.12f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x3DFFE99E), Color(0x16FFD466), Color.Transparent),
                        center = sunCenter,
                        radius = w * 0.72f * pulse
                    ),
                    radius = w * 0.72f * pulse,
                    center = sunCenter
                )
            }

            else -> {
                // Soft ambient drifting cloud light
                val drift = sin(tick * 2.0 * PI).toFloat() * 35f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1CFFFFFF), Color.Transparent),
                        center = Offset(w * 0.78f + drift, h * 0.16f),
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = Offset(w * 0.78f + drift, h * 0.16f)
                )
            }
        }
    }
}
