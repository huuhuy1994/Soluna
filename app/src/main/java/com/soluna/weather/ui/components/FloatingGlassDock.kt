package com.soluna.weather.ui.components

import android.graphics.RenderNode
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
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

/** Thanh điều hướng kính lỏng: chạm để chọn, hoặc giữ giọt kính rồi kéo sang mục khác. Giọt nắng bên cạnh là việc chính của trang đang mở. */
@Composable
fun FloatingGlassDock(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    sky: SkyState,
    backdrop: ComposeBackdrop,
    actionIcon: ImageVector,
    actionLabel: String,
    onAction: () -> Unit,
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

    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
            .widthIn(max = 500.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AndroidView(
            modifier = Modifier.weight(1f).height(66.dp),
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
        val touch = remember { MutableInteractionSource() }
        val pressed by touch.collectIsPressedAsState()
        val scale by animateFloatAsState(if (pressed) 0.90f else 1f, spring(dampingRatio = 0.55f, stiffness = 520f), label = "orb")
        Box(
            Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.size(66.dp).solGlass(CircleShape)
                .clickable(touch, indication = null, role = Role.Button, onClick = onAction),
            contentAlignment = Alignment.Center
        ) { Icon(actionIcon, contentDescription = actionLabel, tint = SolunaColors.Ink, modifier = Modifier.size(28.dp)) }
    }
}
