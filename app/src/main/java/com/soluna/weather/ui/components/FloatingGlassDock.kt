package com.soluna.weather.ui.components

import android.graphics.RenderNode
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.soluna.weather.R
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SkyState
import com.soluna.weather.ui.theme.SolunaColors
import kotlin.math.roundToInt

/** Nội dung Compose nằm sau dock, ghi vào một RenderNode để dock khúc xạ trực tiếp. */
class ComposeBackdrop(override val liquidView: View) : LiquidSource {
    private val node: Any? = if (Build.VERSION.SDK_INT >= 31) RenderNode("soluna-backdrop") else null
    private var recorded = false
    override val liquidNode: Any? get() = if (recorded) node else null

    internal fun modifier(): Modifier = Modifier.drawWithContent {
        val out = drawContext.canvas.nativeCanvas
        val n = node
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (Build.VERSION.SDK_INT >= 31 && n is RenderNode && out.isHardwareAccelerated && w > 0 && h > 0) {
            n.setPosition(0, 0, w, h)
            val rec = n.beginRecording(w, h)
            try {
                draw(this, layoutDirection, Canvas(rec), size) { this@drawWithContent.drawContent() }
            } finally {
                n.endRecording()
            }
            out.drawRenderNode(n)
            recorded = true
        } else {
            recorded = false
            drawContent()
        }
    }
}

@Composable
fun rememberLiquidBackdrop(): ComposeBackdrop {
    val view = LocalView.current
    return remember(view) { ComposeBackdrop(view) }
}

/** Đặt lên khung chứa mọi thứ nằm sau dock. */
fun Modifier.liquidBackdrop(source: ComposeBackdrop): Modifier = this.then(source.modifier())

/** Dựng icon vector của Compose thành drawable để dock nhuộm màu được. */
@Composable
private fun vectorDrawable(icon: ImageVector): BitmapDrawable {
    val painter = rememberVectorPainter(icon)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val resources = LocalContext.current.resources
    return remember(icon, density) {
        val px = with(density) { 48.dp.roundToPx() }
        val image = ImageBitmap(px, px)
        val area = Size(px.toFloat(), px.toFloat())
        CanvasDrawScope().draw(density, direction, Canvas(image), area) { with(painter) { draw(area) } }
        BitmapDrawable(resources, image.asAndroidBitmap())
    }
}

/** Thanh điều hướng kính lỏng: chạm để chọn, hoặc giữ giọt kính rồi kéo sang mục khác. */
@Composable
fun FloatingGlassDock(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    sky: SkyState,
    backdrop: ComposeBackdrop,
    modifier: Modifier = Modifier
) {
    val icons = listOf(
        vectorDrawable(SolunaIcons.Sunny), vectorDrawable(SolunaIcons.Calendar),
        vectorDrawable(SolunaIcons.Widgets), vectorDrawable(SolunaIcons.Settings)
    )
    val labels = listOf("Thời tiết", "Lịch", "Widget", "Cài đặt")
    val haptic = LocalHapticFeedback.current
    val select = rememberUpdatedState(onSelect)
    val hue = lerp(sky.bottom, Color(0xFF081126), 0.35f).toArgb()
    val style = remember(hue) {
        LiquidStyle.of(dark = true, accent = SolunaColors.Sol.toArgb(), content = Color.White.toArgb(), hue = hue)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().height(62.dp),
            factory = { context ->
                LiquidDockView(context).apply {
                    source = backdrop
                    ResourcesCompat.getFont(context, R.font.be_vietnam_pro_medium)?.let { labelTypeface = it }
                    setTabs(labels.mapIndexed { i, label -> LiquidDockView.Tab(label, icons[i]) }, selectedIndex)
                    onTick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    this.onSelect = { select.value(it) }
                }
            },
            update = { dock ->
                dock.source = backdrop
                dock.setStyle(style)
                dock.select(selectedIndex)
            }
        )
    }
}
