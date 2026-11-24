package com.soluna.weather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    fillAlpha: Float = 0.16f,
    contentPadding: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (fillAlpha + 0.06f).coerceAtMost(0.36f)),
            Color.White.copy(alpha = fillAlpha),
            Color.White.copy(alpha = (fillAlpha - 0.05f).coerceAtLeast(0.06f))
        )
    )
    // Ultra-subtle optical light diffusion instead of hard white outline
    val softSheenBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.06f),
            Color.Transparent
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 0.75.dp, brush = softSheenBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}
