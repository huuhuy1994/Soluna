package com.soluna.weather.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Thanh trượt có núm kính: khi kéo, núm nở ra và trong suốt để nhìn thấy rãnh bên dưới, như giọt kính trên dock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val dragged by touch.collectIsDraggedAsState()
    val grow by animateFloatAsState(if (pressed || dragged) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 480f), label = "knob")
    val colors = solunaSliderColors()
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = touch,
        thumb = {
            Canvas(Modifier.size(26.dp, 30.dp)) {
                val k = grow.coerceIn(0f, 1f)
                val w = size.width + 12.dp.toPx() * grow
                val h = 19.dp.toPx() + 10.dp.toPx() * grow
                val at = Offset((size.width - w) / 2, (size.height - h) / 2)
                val round = CornerRadius(h / 2)
                val line = 0.9.dp.toPx()
                if (k < 0.95f) drawRoundRect(Color.Black.copy(alpha = 0.20f * (1f - k)), at + Offset(0f, 1.2.dp.toPx()), Size(w, h), round)
                drawRoundRect(Color.White.copy(alpha = 1f - 0.80f * k), at, Size(w, h), round)
                drawRoundRect(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.75f)),
                        at, Offset(at.x + w, at.y + h)
                    ),
                    at, Size(w, h), round, style = Stroke(line)
                )
            }
        },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                modifier = Modifier.height(7.dp),
                enabled = enabled,
                colors = colors,
                drawStopIndicator = null,
                thumbTrackGapSize = 0.dp
            )
        }
    )
}
