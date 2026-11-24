package com.soluna.weather.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

fun Modifier.glassShimmer(active: Boolean): Modifier = composed {
    if (!active) return@composed this
    val transition = rememberInfiniteTransition(label = "glassShimmer")
    val progress by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerProgress"
    )
    this.drawWithContent {
        drawContent()
        val startX = size.width * progress
        val brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.22f),
                Color.Transparent
            ),
            start = Offset(startX - size.width * 0.35f, 0f),
            end = Offset(startX + size.width * 0.35f, size.height)
        )
        drawRect(brush = brush)
    }
}

@Composable
fun solunaGlassTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color(0xFF7AD7FF),
    unfocusedBorderColor = Color.White.copy(alpha = 0.42f),
    focusedLabelColor = Color(0xFF9BDFFF),
    unfocusedLabelColor = Color.White.copy(alpha = 0.72f),
    cursorColor = Color(0xFF7AD7FF),
    focusedTrailingIconColor = Color.White,
    unfocusedTrailingIconColor = Color.White.copy(alpha = 0.75f)
)
