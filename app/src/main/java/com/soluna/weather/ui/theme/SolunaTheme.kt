package com.soluna.weather.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SolunaPalette {
    val AzureAccent = Color(0xFF53CCF8)
    val DeepAzure = Color(0xFF194EB8)
    val WarmAmber = Color(0xFFFFC94D)
    val GlassWhite = Color(0xFFFFFFFF)
    val SoftText = Color(0xD9FFFFFF)
    val MutedText = Color(0xA6FFFFFF)
    val DangerRed = Color(0xFFF87171)
    val MintGreen = Color(0xFF4ADE80)
}

fun dynamicSkyColors(weatherCode: Int, isDay: Boolean): List<Color> = when {
    !isDay -> listOf(Color(0xFF0A1228), Color(0xFF14254D), Color(0xFF1E3769))
    weatherCode in 95..99 -> listOf(Color(0xFF202A42), Color(0xFF334366), Color(0xFF4A5D82))
    weatherCode in 51..82 -> listOf(Color(0xFF23456E), Color(0xFF346496), Color(0xFF4A82B5))
    weatherCode in 45..48 -> listOf(Color(0xFF566E85), Color(0xFF728BA3), Color(0xFF8FA7BD))
    weatherCode == 3 -> listOf(Color(0xFF396494), Color(0xFF5182B5), Color(0xFF6B9DD0))
    else -> listOf(Color(0xFF1A65C7), Color(0xFF2D90E8), Color(0xFF6BC4F8))
}

fun dynamicSkyBrush(weatherCode: Int, isDay: Boolean): Brush =
    Brush.verticalGradient(dynamicSkyColors(weatherCode, isDay))

private val SolunaColorScheme = darkColorScheme(
    primary = SolunaPalette.AzureAccent,
    secondary = SolunaPalette.WarmAmber,
    background = Color(0xFF0D1B36),
    surface = Color(0xFF142447),
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

private val SolunaTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 74.sp,
        fontWeight = FontWeight.ExtraLight,
        letterSpacing = (-2).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun SolunaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SolunaColorScheme,
        typography = SolunaTypography,
        content = content
    )
}
