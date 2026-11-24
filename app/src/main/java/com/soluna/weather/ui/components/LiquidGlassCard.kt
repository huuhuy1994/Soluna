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
    fillAlpha: Float = 0.18f,
    contentPadding: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (fillAlpha + 0.08f).coerceAtMost(0.45f)),
            Color.White.copy(alpha = fillAlpha),
            Color.White.copy(alpha = (fillAlpha - 0.05f).coerceAtLeast(0.06f))
        )
    )
    val rimBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.58f),
            Color.White.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.08f)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = rimBorderBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}
