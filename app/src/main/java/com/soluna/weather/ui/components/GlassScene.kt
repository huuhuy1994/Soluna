package com.soluna.weather.ui.components

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalView
import com.soluna.weather.ui.theme.SkyState
import com.soluna.weather.ui.theme.SolunaColors

/** Ba dải sáng uốn lượn trên nền trời; kính bẻ cong chúng nên nhìn ra ngay là kính. */
val SkyRibbons = LiquidRibbons(dark = true, 0xFF6E63D9.toInt(), 0xFFC86A8C.toInt(), 0xFF3F7CCB.toInt(), strength = 0.62f)

/** Màu trời đang dùng, để bảng trượt mở ở cửa sổ khác vẫn đứng trên cùng một nền. */
val LocalSky = compositionLocalOf<SkyState?> { null }

/** Tăng lên mỗi khi ảnh nền dựng xong, để kính Compose vẽ lại. */
private var sceneTick by mutableIntStateOf(0)

/** Số bảng đang mở. Khác 0 thì nội dung phía sau mờ đi. */
var openSheets by mutableIntStateOf(0)
    internal set

private fun skyDrawable(sky: SkyState): Drawable = LiquidSceneDrawable(
    GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(sky.top.toArgb(), sky.middle.toArgb(), sky.bottom.toArgb())), SkyRibbons
)

/** Cho mọi tấm kính trong cửa sổ hiện tại nhìn xuyên xuống nền trời [sky]. */
@Composable
fun GlassScene(sky: SkyState) {
    val view = LocalView.current
    val key = Triple(sky.top, sky.middle, sky.bottom)
    var shown by remember { mutableStateOf<Triple<Color, Color, Color>?>(null) }
    SideEffect {
        if (shown == null) LiquidScene.attach(view, skyDrawable(sky), paintBackground = false)
        else if (shown != key) LiquidScene.swap(view, skyDrawable(sky))
        LiquidScene.of(view)?.onBuilt = { sceneTick++ }
        if (shown != key) shown = key
    }
}

/** Lớp dải sáng đặt ngay trên màu trời. Giữ thành một ảnh nên bầu trời động không phải vẽ lại nó. */
@Composable
fun SkyRibbonLayer(modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind { SkyRibbons.draw(drawContext.canvas.nativeCanvas, size.width, size.height) }
    )
}

/** Đếm bảng đang mở để làm mờ nội dung phía sau. */
@Composable
internal fun BlurBehind() {
    DisposableEffect(Unit) { openSheets++; onDispose { openSheets-- } }
}

internal class GlassTone(val top: Color, val bottom: Color, val glow: Color = Color.White.copy(alpha = 0.16f), val bend: Float = 1f, val shine: Float = 1f, val sheen: Boolean = true) {
    override fun equals(other: Any?) = other is GlassTone && other.top == top && other.bottom == bottom && other.glow == glow && other.bend == bend && other.shine == shine && other.sheen == sheen
    override fun hashCode() = top.hashCode() * 31 + bottom.hashCode()

    companion object {
        /** Thẻ kính: một chút xanh đen để chữ trắng rõ trên trời sáng, [depth] càng lớn càng đậm. */
        fun card(depth: Float) = GlassTone(
            Color(0xFF1B2C6B).copy(alpha = (0.10f + depth * 0.62f).coerceAtMost(0.8f)),
            Color(0xFF12204F).copy(alpha = (0.05f + depth * 0.72f).coerceAtMost(0.8f)),
            glow = Color(0xFFBFD0FF).copy(alpha = 0.30f)
        )
        val Lens = GlassTone(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.10f), glow = SolunaColors.Sol.copy(alpha = 0.55f), bend = 1.5f)
        val Sol = GlassTone(Color(0xFFFFD27F), Color(0xFFF3AE48), glow = Color(0xFFFFF1CF).copy(alpha = 0.9f))
        val Danger = GlassTone(Color(0xFFFF8F84), Color(0xFFE0564C), glow = Color(0xFFFFE0DA).copy(alpha = 0.8f))
    }
}

internal fun Modifier.glass(shape: Shape, tone: GlassTone): Modifier = this.clip(shape).then(GlassElement(shape, tone))

private data class GlassElement(val shape: Shape, val tone: GlassTone) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(shape, tone)
    override fun update(node: GlassNode) { node.shape = shape; node.tone = tone; node.invalidateDraw() }
    override fun InspectorInfo.inspectableProperties() { name = "glass" }
}

private class GlassNode(var shape: Shape, var tone: GlassTone) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    private var at = Offset.Unspecified
    private val box = android.graphics.RectF()
    private val place = FloatArray(2)

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        // Cuộn thì phần nền nhìn qua kính phải đổi theo
        val now = coordinates.positionInWindow()
        if (now != at) { at = now; invalidateDraw() }
    }

    override fun ContentDrawScope.draw() {
        @Suppress("UNUSED_VARIABLE") val redrawOn = sceneTick
        val radius = when (val o = shape.createOutline(size, layoutDirection, this)) {
            is Outline.Rounded -> o.roundRect.topLeftCornerRadius.x
            else -> 0f
        }
        box.set(0f, 0f, size.width, size.height)
        place[0] = if (at == Offset.Unspecified) 0f else at.x
        place[1] = if (at == Offset.Unspecified) 0f else at.y
        LiquidGlass.draw(
            drawContext.canvas.nativeCanvas, currentValueOf(LocalView), box, radius, tone.top.toArgb(), tone.bottom.toArgb(), tone.glow.toArgb(),
            density, dark = true, bend = tone.bend, shine = tone.shine, sheen = tone.sheen, windowAt = place
        )
        drawContent()
    }
}
