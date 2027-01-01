package com.soluna.weather.ui.screens

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.soluna.weather.data.model.ClockFontStyle
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.GlassTintTone
import com.soluna.weather.data.model.WidgetForecastMode
import com.soluna.weather.data.model.WidgetInk
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.ActionRow
import com.soluna.weather.ui.components.ChoiceChip
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.SegmentedPicker
import com.soluna.weather.ui.components.fadeTop
import com.soluna.weather.ui.components.SolunaButton
import com.soluna.weather.ui.components.ToggleRow
import com.soluna.weather.ui.components.WidgetPreview
import com.soluna.weather.ui.components.LiquidSlider
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import com.soluna.weather.util.WallpaperGlassHelper
import com.soluna.weather.widget.WidgetKind
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAB_GLASS = 0
private const val TAB_SIZE = 1
private const val TAB_CONTENT = 2

@Composable
fun WidgetStudioScreen(
    state: SolunaUiState,
    pinRequest: Int,
    onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val style = state.settings.safeWidgetStyle()
    var kind by rememberSaveable { mutableStateOf(WidgetKind.WEATHER_5X3) }
    var tab by rememberSaveable { mutableIntStateOf(TAB_GLASS) }

    fun pin() {
        val manager = AppWidgetManager.getInstance(context)
        val accepted = manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(context, kind.provider), null, null)
        if (!accepted) onNotify("Launcher này không cho ghim từ app. Giữ màn hình chính, chọn Widget rồi tìm Soluna.")
    }

    // Giọt nắng cạnh dock: ghim widget đang xem ra màn hình chính
    var handledPin by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(pinRequest) { if (pinRequest != handledPin) { handledPin = pinRequest; pin() } }

    // Bản xem trước đứng yên phía trên, chỉ phần tuỳ chỉnh cuộn, để kéo thanh nào cũng thấy ngay kết quả
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.padding(start = 4.dp, top = 6.dp)) {
                Text("Widget", style = SolunaType.Screen)
                Text(kind.summary, style = SolunaType.Note, color = SolunaColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PreviewStage(kind, state)
        }

        LazyRow(
            modifier = Modifier.padding(top = 12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(WidgetKind.entries) { item -> ChoiceChip(item.label, item == kind, { kind = item }) }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fadeTop(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SegmentedPicker(
                    listOf(TAB_GLASS to "Mặt kính", TAB_SIZE to "Cỡ chữ", TAB_CONTENT to "Nội dung"), tab, { tab = it }
                )
            }
            when (tab) {
                TAB_GLASS -> {
                    item { GlassControls(style, onUpdateStyle) }
                }
                TAB_SIZE -> item { SizeControls(style, onUpdateStyle) }
                else -> item { ContentControls(style, kind, onUpdateStyle) }
            }
            item {
                Text(
                    "Thay đổi được áp dụng ngay cho mọi widget Soluna trên màn hình chính.",
                    style = SolunaType.Label, color = SolunaColors.TextFaint
                )
            }
        }
    }
}

@Composable
private fun PreviewStage(kind: WidgetKind, state: SolunaUiState) {
    val context = LocalContext.current
    val palette = remember { WallpaperGlassHelper.wallpaperPalette(context) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .drawBehind { drawSampleWallpaper(palette) }
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        val width = min(maxWidth, kind.widthDp.dp)
        val height = kind.heightDp.dp * (width / kind.widthDp.dp).coerceIn(0.85f, 1f)
        Box(Modifier.height(min(height, 252.dp)), contentAlignment = Alignment.Center) {
            WidgetPreview(
                kind = kind,
                snapshot = state.weather,
                settings = state.settings,
                widthDp = width.value,
                heightDp = min(height, 252.dp).value,
                modifier = Modifier.size(width, min(height, 252.dp))
            )
        }
    }
}

/**
 * Phong cảnh giả làm hình nền, pha theo màu hình nền thật của máy khi hệ thống cho biết.
 * Có chi tiết và vùng sáng tối rõ ràng, nên nhìn là biết kính đang trong tới đâu.
 */
private fun DrawScope.drawSampleWallpaper(palette: List<Int>?) {
    val sky = palette?.getOrNull(0)?.let { Color(it) } ?: Color(0xFFE7B58A)
    val far = palette?.getOrNull(1)?.let { Color(it) } ?: Color(0xFF8C93B8)
    val near = palette?.getOrNull(2)?.let { Color(it) } ?: lerp(far, Color(0xFF16233F), 0.72f)
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(lerp(sky, Color.White, 0.12f), sky, lerp(sky, far, 0.6f))))
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.75f), Color.Transparent), Offset(w * 0.72f, h * 0.30f), h * 0.34f), h * 0.34f, Offset(w * 0.72f, h * 0.30f))
    drawCircle(lerp(sky, Color.White, 0.72f), h * 0.11f, Offset(w * 0.72f, h * 0.30f))
    fun ridge(base: Float, swing: Float, phase: Float, color: Color) {
        val path = Path().apply {
            moveTo(0f, h)
            for (i in 0..72) {
                val x = i / 72f
                val y = base - swing * (sin(x * 7.1f + phase) * 0.6f + sin(x * 13.7f + phase * 2.3f) * 0.4f)
                lineTo(x * w, y * h)
            }
            lineTo(w, h)
            close()
        }
        drawPath(path, color)
    }
    ridge(0.56f, 0.12f, 0.4f, lerp(far, sky, 0.35f))
    ridge(0.72f, 0.10f, 2.1f, lerp(far, near, 0.45f))
    ridge(0.88f, 0.09f, 4.0f, near)
}

@Composable
private fun GlassControls(style: WidgetStyleConfig, onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit) {
    val mode = style.glassSurfaceMode ?: GlassSurfaceMode.SMOKED
    val tone = style.glassTintTone ?: GlassTintTone.NEUTRAL
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("Kiểu kính", style = SolunaType.Label, color = SolunaColors.TextSoft)
        SegmentedPicker(
            listOf(
                GlassSurfaceMode.SMOKED to "Khói", GlassSurfaceMode.FROSTED_LIGHT to "Sáng",
                GlassSurfaceMode.ATMOSPHERIC to "Bầu trời", GlassSurfaceMode.CRYSTAL to "Trong"
            ),
            if (mode.isClear) GlassSurfaceMode.CRYSTAL else mode,
            { item ->
                onUpdateStyle {
                    it.copy(
                        glassSurfaceMode = item, useWallpaperGlass = item.isClear, autoAdaptiveGlass = false,
                        // Vừa chọn kính trong thì phải trong hẳn; viền và lớp phủ để người dùng tự thêm
                        showGlassBorder = if (item.isClear) false else it.showGlassBorder,
                        crystalTint = if (item.isClear) 0f else it.crystalTint
                    )
                }
            }
        )
        if (mode.isClear) {
            val tint = style.safeCrystalTint()
            Text(
                "Không còn lớp nền nào, nhìn thẳng xuống hình nền của máy.",
                style = SolunaType.Label, color = SolunaColors.TextFaint
            )
            Text("Màu chữ", style = SolunaType.Label, color = SolunaColors.TextSoft)
            SegmentedPicker(WidgetInk.entries.map { it to it.label }, style.safeClearInk(), { ink -> onUpdateStyle { it.copy(clearInk = ink) } })
            PercentSlider("Phủ thêm cho dễ đọc", tint, 0f..0.6f) { v -> onUpdateStyle { it.copy(crystalTint = v) } }
            ToggleRow("Viền kính mảnh", style.showGlassBorder, { on -> onUpdateStyle { it.copy(showGlassBorder = on) } })
            if (tint >= 0.02f || style.showGlassBorder) CornerSlider(style, onUpdateStyle)
        } else {
            if (mode != GlassSurfaceMode.ATMOSPHERIC) {
                Text("Tông màu", style = SolunaType.Label, color = SolunaColors.TextSoft)
                SegmentedPicker(GlassTintTone.entries.map { it to it.label }, tone, { t -> onUpdateStyle { it.copy(glassTintTone = t) } })
            }
            PercentSlider("Độ đậm nền", style.safeOpacity(), 0.30f..0.95f) { v -> onUpdateStyle { it.copy(glassOpacity = v) } }
            CornerSlider(style, onUpdateStyle)
            ToggleRow("Viền kính mảnh", style.showGlassBorder, { on -> onUpdateStyle { it.copy(showGlassBorder = on) } })
        }
        ToggleRow(
            "Tự đổi theo ngày và đêm", style.autoAdaptiveGlass,
            { on -> onUpdateStyle { it.copy(autoAdaptiveGlass = on) } },
            subtitle = "Kính sáng ban ngày, kính khói ban đêm"
        )
    }
}

@Composable
private fun CornerSlider(style: WidgetStyleConfig, onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit) =
    StudioSlider("Bo góc", "${style.safeCornerDp()}", style.safeCornerDp().toFloat(), 14f..34f) { v ->
        onUpdateStyle { it.copy(cornerRadiusDp = v.roundToInt()) }
    }

@Composable
private fun SizeControls(style: WidgetStyleConfig, onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit) {
    val range = 0.85f..1.15f
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        PercentSlider("Đồng hồ và ngày", style.rawClockScale(), range) { v -> onUpdateStyle { it.copy(clockGroupScale = v) } }
        PercentSlider("Nhiệt độ và biểu tượng", style.rawWeatherScale(), range) { v -> onUpdateStyle { it.copy(weatherGroupScale = v) } }
        PercentSlider("Ngày Âm, vị trí, AQI", style.rawMetaScale(), range) { v -> onUpdateStyle { it.copy(metaGroupScale = v) } }
        PercentSlider("Khay dự báo", style.rawForecastScale(), range) { v -> onUpdateStyle { it.copy(forecastGroupScale = v) } }
        ActionRow("Đưa mọi cỡ chữ về 100%", {
            onUpdateStyle {
                it.copy(fontScale = 1f, clockGroupScale = 1f, weatherGroupScale = 1f, metaGroupScale = 1f, forecastGroupScale = 1f)
            }
        }, icon = SolunaIcons.Refresh)
    }
    GlassCard(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        // Kính trong không có nền để làm tối; đã có mục phủ thêm ở phần Mặt kính
        if ((style.glassSurfaceMode ?: GlassSurfaceMode.SMOKED).isClear.not()) PercentSlider("Tăng độ tối để chữ rõ hơn", style.safeShadow(), 0f..1f) { v -> onUpdateStyle { it.copy(textShadowStrength = v) } }
        Text("Nét chữ đồng hồ", style = SolunaType.Label, color = SolunaColors.TextSoft)
        SegmentedPicker(
            ClockFontStyle.entries.map { it to it.label }, style.clockFontStyle ?: ClockFontStyle.MEDIUM,
            { f -> onUpdateStyle { it.copy(clockFontStyle = f) } }
        )
        SegmentedPicker(
            listOf(true to "24 giờ", false to "12 giờ"), style.use24HourClock != false,
            { on -> onUpdateStyle { it.copy(use24HourClock = on) } }
        )
    }
}

@Composable
private fun ContentControls(
    style: WidgetStyleConfig,
    kind: WidgetKind,
    onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        if (kind.isCalendar) {
            ToggleRow(
                "Sự kiện gần nhất dưới lịch tháng", style.isMonthSummaryShown(),
                { on -> onUpdateStyle { it.copy(showMonthBottomSummary = on) } }, subtitle = "Chỉ có ở widget Tháng 5×3"
            )
        } else {
            ToggleRow("Ngày Âm lịch", style.showLunarDate, { on -> onUpdateStyle { it.copy(showLunarDate = on) } })
            ToggleRow("Chất lượng không khí", style.showAqiBadge, { on -> onUpdateStyle { it.copy(showAqiBadge = on) } })
            ToggleRow(
                "Tia UV khi ở mức cao", style.showUvIndex, { on -> onUpdateStyle { it.copy(showUvIndex = on) } },
                subtitle = "Bình thường ô này hiện độ ẩm"
            )
            ToggleRow("So với hôm qua", style.showYesterdayDiff, { on -> onUpdateStyle { it.copy(showYesterdayDiff = on) } })
            ToggleRow("Giờ ra đường", style.showCommuteBanner, { on -> onUpdateStyle { it.copy(showCommuteBanner = on) } }, subtitle = "Widget 4×3 và 5×3")
            ToggleRow("Khay dự báo", style.isForecastDockShown(), { on -> onUpdateStyle { it.copy(showForecastDock = on) } }, subtitle = "Widget 4×3 và 5×3")
            if (style.isForecastDockShown()) {
                ToggleRow("Nút chuyển Giờ và Ngày", style.showForecastHeader != false, { on -> onUpdateStyle { it.copy(showForecastHeader = on) } })
                SegmentedPicker(
                    listOf(WidgetForecastMode.HOURLY to "Dự báo theo giờ", WidgetForecastMode.DAILY to "Theo ngày"),
                    style.forecastMode ?: WidgetForecastMode.HOURLY,
                    { m -> onUpdateStyle { it.copy(forecastMode = m) } }
                )
            }
        }
    }
}

@Composable
private fun PercentSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) =
    StudioSlider(label, "${(value * 100).roundToInt()}%", value, range, onChange)

@Composable
private fun StudioSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    // Ngón tay điều khiển giá trị tại chỗ; phần lưu và vẽ lại widget chạy theo sau
    var dragging by remember { mutableStateOf(false) }
    var local by remember { mutableFloatStateOf(value) }
    Column {
        Row {
            Text(label, style = SolunaType.Body, modifier = Modifier.weight(1f))
            Text(valueText, style = SolunaType.BodyStrong)
        }
        LiquidSlider(
            value = if (dragging) local else value,
            onValueChange = {
                dragging = true
                local = it
                onChange(it)
            },
            onValueChangeFinished = { dragging = false },
            valueRange = range
        )
    }
}
