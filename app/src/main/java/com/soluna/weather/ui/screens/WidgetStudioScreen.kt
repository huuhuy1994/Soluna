package com.soluna.weather.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.background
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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.soluna.weather.data.model.ClockFontStyle
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.GlassTintTone
import com.soluna.weather.data.model.WidgetForecastMode
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.ActionRow
import com.soluna.weather.ui.components.ChoiceChip
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.SegmentedPicker
import com.soluna.weather.ui.components.SolunaButton
import com.soluna.weather.ui.components.ToggleRow
import com.soluna.weather.ui.components.WidgetPreview
import com.soluna.weather.ui.components.bleed
import com.soluna.weather.ui.components.solunaSliderColors
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import com.soluna.weather.widget.WidgetKind
import kotlin.math.roundToInt

private const val TAB_GLASS = 0
private const val TAB_SIZE = 1
private const val TAB_CONTENT = 2

@Composable
fun WidgetStudioScreen(
    state: SolunaUiState,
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

    // Bản xem trước đứng yên phía trên, chỉ phần tuỳ chỉnh cuộn, để kéo thanh nào cũng thấy ngay kết quả
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Widget", style = SolunaType.Screen)
                    Text(kind.summary, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 2, modifier = Modifier.padding(end = 10.dp))
                }
                SolunaButton("Ghim ra Home", ::pin, icon = SolunaIcons.Pin)
            }
            PreviewStage(kind, state)
        }

        LazyRow(
            modifier = Modifier.padding(vertical = 12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(WidgetKind.entries) { item -> ChoiceChip(item.label, item == kind, { kind = item }) }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SegmentedPicker(
                    listOf(TAB_GLASS to "Mặt kính", TAB_SIZE to "Cỡ chữ", TAB_CONTENT to "Nội dung"), tab, { tab = it }
                )
            }
            when (tab) {
                TAB_GLASS -> {
                    item { PresetRow(onUpdateStyle) }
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
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            // Nền giả hình nền điện thoại có cả vùng sáng và tối, để thấy độ trong của kính
            .background(Brush.linearGradient(listOf(Color(0xFFE7B58A), Color(0xFF8C93B8), Color(0xFF2E4167))))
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

@Composable
private fun PresetRow(onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit) {
    fun apply(mode: GlassSurfaceMode, opacity: Float, shadow: Float) = onUpdateStyle {
        it.copy(
            glassSurfaceMode = mode, glassTintTone = GlassTintTone.NEUTRAL, glassOpacity = opacity,
            textShadowStrength = shadow, showGlassBorder = false, autoAdaptiveGlass = false,
            useWallpaperGlass = mode == GlassSurfaceMode.CRYSTAL
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Mẫu có sẵn", style = SolunaType.Label, color = SolunaColors.TextSoft)
        LazyRow(
            modifier = Modifier.bleed(16.dp), contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { ChoiceChip("Kính khói", false, { apply(GlassSurfaceMode.SMOKED, 0.74f, 0.65f) }) }
            item { ChoiceChip("Kính sáng", false, { apply(GlassSurfaceMode.FROSTED_LIGHT, 0.86f, 0.4f) }) }
            item { ChoiceChip("Theo bầu trời", false, { apply(GlassSurfaceMode.ATMOSPHERIC, 0.82f, 0.5f) }) }
            item { ChoiceChip("Chỉ có chữ", false, { apply(GlassSurfaceMode.PURE_FLOATING, 0.74f, 0.85f) }) }
        }
    }
}

@Composable
private fun GlassControls(style: WidgetStyleConfig, onUpdateStyle: ((WidgetStyleConfig) -> WidgetStyleConfig) -> Unit) {
    val mode = style.glassSurfaceMode ?: GlassSurfaceMode.SMOKED
    val tone = style.glassTintTone ?: GlassTintTone.NEUTRAL
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("Kiểu kính", style = SolunaType.Label, color = SolunaColors.TextSoft)
        LazyRow(
            modifier = Modifier.bleed(18.dp), contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GlassSurfaceMode.entries) { item ->
                ChoiceChip(item.label, item == mode, {
                    onUpdateStyle {
                        it.copy(glassSurfaceMode = item, useWallpaperGlass = item == GlassSurfaceMode.CRYSTAL, autoAdaptiveGlass = false)
                    }
                })
            }
        }
        if (mode != GlassSurfaceMode.PURE_FLOATING) {
            if (mode != GlassSurfaceMode.ATMOSPHERIC) {
                Text("Tông màu", style = SolunaType.Label, color = SolunaColors.TextSoft)
                SegmentedPicker(GlassTintTone.entries.map { it to it.label }, tone, { t -> onUpdateStyle { it.copy(glassTintTone = t) } })
            }
            PercentSlider("Độ đậm nền", style.safeOpacity(), 0.30f..0.95f) { v -> onUpdateStyle { it.copy(glassOpacity = v) } }
            StudioSlider(
                "Bo góc", "${style.safeCornerDp()}", style.safeCornerDp().toFloat(), 14f..34f
            ) { v -> onUpdateStyle { it.copy(cornerRadiusDp = v.roundToInt()) } }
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
        PercentSlider("Tăng độ tối để chữ rõ hơn", style.safeShadow(), 0f..1f) { v -> onUpdateStyle { it.copy(textShadowStrength = v) } }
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
        Slider(
            value = if (dragging) local else value,
            onValueChange = {
                dragging = true
                local = it
                onChange(it)
            },
            onValueChangeFinished = { dragging = false },
            valueRange = range,
            colors = solunaSliderColors()
        )
    }
}
