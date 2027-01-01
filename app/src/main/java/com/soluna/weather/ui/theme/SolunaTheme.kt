package com.soluna.weather.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.soluna.weather.R

/** Màu có ý nghĩa cố định trong toàn app và trên widget: vàng là Âm lịch, xanh là Dương lịch. */
object SolunaColors {
    val Text = Color.White
    val TextSoft = Color(0xDBFFFFFF)
    val TextFaint = Color(0xBFFFFFFF)

    val Sol = Color(0xFFFFC66B)
    val Lunar = Color(0xFFFFD98A)
    val Solar = Color(0xFF9CD0FF)
    val Rain = Color(0xFF8FD3FF)
    val Good = Color(0xFF9BEBBE)
    val Warn = Color(0xFFFFCE85)
    val Danger = Color(0xFFFFB0A8)

    /** Mực đậm đặt trên nền trắng của nút và lựa chọn đang bật. */
    val Ink = Color(0xFF0B1730)
    val Sheet = Color(0xFF12203C)

    // Tờ lịch bloc
    val Paper = Color(0xFFFBF7EE)
    val PaperEdge = Color(0xFFEDE5D3)
    val PaperInk = Color(0xFF1D3247)
    val PaperSoft = Color(0xFF5C6773)
    val PaperRed = Color(0xFFC4302B)
    val PaperGold = Color(0xFF8A5A10)
}

val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_light, FontWeight.Light),
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold)
)

/** Thang chữ. Không dùng cỡ dưới 11.5sp cho nội dung cần đọc. */
object SolunaType {
    private fun style(size: Double, line: Double, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = size.sp,
        lineHeight = line.sp,
        fontWeight = weight,
        letterSpacing = spacing.sp
    )

    val Hero = style(104.0, 108.0, FontWeight.Light, -5.0)
    val Screen = style(32.0, 38.0, FontWeight.Bold, -0.8)
    val Headline = style(22.0, 28.0, FontWeight.SemiBold, -0.2)
    val Section = style(16.0, 22.0, FontWeight.SemiBold)
    val Value = style(24.0, 28.0, FontWeight.Medium, -0.4)
    /** Số lớn nét mảnh trong thẻ kính. */
    val Number = style(29.0, 34.0, FontWeight.Light, -1.0)
    /** Tiêu đề và chú thích của một dòng trong tấm kính. */
    val Row = style(16.0, 21.0, FontWeight.SemiBold, -0.1)
    val Note = style(13.5, 18.0, FontWeight.Normal)
    val Body = style(14.5, 21.0, FontWeight.Normal)
    val BodyStrong = style(14.5, 21.0, FontWeight.SemiBold)
    val Label = style(12.5, 17.0, FontWeight.Medium)
    val Caption = style(11.5, 15.0, FontWeight.Medium)
}

private val SolunaColorScheme = darkColorScheme(
    primary = SolunaColors.Solar,
    onPrimary = SolunaColors.Ink,
    secondary = SolunaColors.Sol,
    onSecondary = SolunaColors.Ink,
    background = Color(0xFF0B1730),
    surface = SolunaColors.Sheet,
    surfaceContainer = SolunaColors.Sheet,
    surfaceContainerHigh = SolunaColors.Sheet,
    surfaceContainerHighest = Color(0xFF22335A),
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = SolunaColors.TextSoft,
    outline = Color(0x66FFFFFF),
    outlineVariant = Color(0x2EFFFFFF),
    error = SolunaColors.Danger
)

private val SolunaTypography = Typography(
    displayLarge = SolunaType.Hero.copy(fontSize = 56.sp, lineHeight = 64.sp, letterSpacing = (-1).sp),
    displayMedium = SolunaType.Hero.copy(fontSize = 45.sp, lineHeight = 52.sp, letterSpacing = 0.sp),
    headlineSmall = SolunaType.Headline,
    titleLarge = SolunaType.Headline,
    titleMedium = SolunaType.Section,
    bodyLarge = SolunaType.Body,
    bodyMedium = SolunaType.Body,
    bodySmall = SolunaType.Label,
    labelLarge = SolunaType.BodyStrong,
    labelMedium = SolunaType.Label,
    labelSmall = SolunaType.Caption
)

@Composable
fun SolunaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SolunaColorScheme, typography = SolunaTypography) {
        // Toàn bộ nội dung nằm trên bầu trời tối, nên chữ và biểu tượng mặc định là màu trắng
        CompositionLocalProvider(LocalContentColor provides SolunaColors.Text, content = content)
    }
}
