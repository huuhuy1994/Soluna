package com.soluna.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import kotlin.math.roundToInt

private val ColumnWidth = 60.dp
private val ColumnHeight = 124.dp

/** Dự báo theo giờ: cuộn ngang để xem, chạm một giờ thì giọt kính trượt tới và chi tiết hiện bên dưới. */
@Composable
fun HourlyForecastCard(
    hourly: List<HourlyForecast>,
    windUnitMs: Boolean,
    modifier: Modifier = Modifier
) {
    if (hourly.size < 2) return
    var selected by remember(hourly.first().epochSeconds) { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val active = hourly[selected.coerceIn(0, hourly.lastIndex)]
    val at by animateDpAsState(ColumnWidth * selected, spring(dampingRatio = 0.72f, stiffness = 380f), label = "lens")

    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Box(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 9.dp)) {
            Box(Modifier.offset { IntOffset(at.roundToPx(), 0) }.padding(horizontal = 4.dp).size(ColumnWidth - 8.dp, ColumnHeight).liquidLens(RoundedCornerShape(26.dp)))
            Row {
                hourly.forEachIndexed { i, item ->
                    HourColumn(item, isNow = i == 0, isNewDay = i > 0 && item.hourLabel == "00:00") {
                        if (selected != i) {
                            selected = i
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
            }
        }
        AnimatedVisibility(selected != 0, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(
                text = "${active.hourLabel}: ${WeatherAnalyzer.weatherCodeToDescription(active.weatherCode, active.isDay).lowercase()}, " +
                    "cảm nhận ${active.apparentTemperature.roundToInt()}°, mưa ${active.rainProbability}%, " +
                    "gió ${WeatherAnalyzer.formatWind(active.windSpeedKmh, windUnitMs)}, ẩm ${active.humidity}%",
                style = SolunaType.Note, color = SolunaColors.TextSoft,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 6.dp)
            )
        }
    }
}

@Composable
private fun HourColumn(item: HourlyForecast, isNow: Boolean, isNewDay: Boolean, onClick: () -> Unit) {
    val description = "${item.hourLabel}, ${item.temperature.roundToInt()} độ, " +
        "${WeatherAnalyzer.weatherCodeToDescription(item.weatherCode, item.isDay)}, mưa ${item.rainProbability}%"
    Column(
        modifier = Modifier
            .size(ColumnWidth, ColumnHeight)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = when {
                isNow -> "Giờ"
                isNewDay -> "Mai"
                else -> item.hourLabel.substringBefore(":").trimStart('0').ifEmpty { "0" } + "h"
            },
            style = SolunaType.Label, color = if (isNow || isNewDay) Color.White else SolunaColors.TextSoft, maxLines = 1
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(WeatherAnalyzer.weatherCodeToDrawable(item.weatherCode, item.isDay)),
                contentDescription = null, modifier = Modifier.size(32.dp)
            )
            // Chỉ ghi khả năng mưa khi đáng chú ý
            if (item.rainProbability >= 20) Text("${item.rainProbability}%", style = SolunaType.Caption, color = SolunaColors.Rain)
        }
        Text("${item.temperature.roundToInt()}°", style = SolunaType.Row)
    }
}
