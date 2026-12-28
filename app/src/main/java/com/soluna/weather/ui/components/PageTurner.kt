package com.soluna.weather.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.theme.SolunaColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/** Tờ đã lật hẳn và rời khỏi mép trái màn hình. Lớn hơn 1 để không còn dải giấy thò ra ở lề. */
private const val GONE = 1.16f
private val FlingAway = CubicBezierEasing(0.2f, 0.55f, 0.45f, 1f)

/** Một lần lật: [top] là tờ đang cong, [under] là tờ lộ ra bên dưới. */
private class Turn(val top: LocalDate, val under: LocalDate, val forward: Boolean) {
    val target get() = if (forward) under else top
    val origin get() = if (forward) top else under
}

@Stable
private class PageTurnState(initial: LocalDate, private val scope: CoroutineScope) {
    /** Tờ đang nằm yên trên cùng. */
    var shown by mutableStateOf(initial)
    var turn by mutableStateOf<Turn?>(null)

    /** 0: tờ nằm phẳng. [GONE]: đã lật đi. */
    var progress by mutableFloatStateOf(0f)
        private set
    var lift by mutableFloatStateOf(0f)
    private var job: Job? = null

    fun begin(from: LocalDate, to: LocalDate) {
        val forward = to > from
        progress = if (forward) 0f else GONE
        lift = 0f
        turn = if (forward) Turn(from, to, true) else Turn(to, from, false)
    }

    fun dragTo(value: Float) {
        job?.cancel()
        progress = value.coerceIn(0f, GONE)
    }

    /** Dừng ngay lần lật đang chạy và coi như đã xong. */
    fun finishNow() {
        job?.cancel()
        turn?.let { shown = it.target }
        turn = null
    }

    fun release(commit: Boolean, onDone: (LocalDate) -> Unit) {
        val current = turn ?: return
        job?.cancel()
        job = scope.launch {
            val end = if (commit == current.forward) GONE else 0f
            val left = abs(end - progress) / GONE
            animate(progress, end, animationSpec = tween((130 + 330 * left).toInt(), easing = FlingAway)) { value, _ -> progress = value }
            val landed = if (commit) current.target else current.origin
            shown = landed
            turn = null
            onDone(landed)
        }
    }

    suspend fun play(to: LocalDate) {
        finishNow()
        if (to == shown) return
        val current = if (to > shown) Turn(shown, to, true) else Turn(to, shown, false)
        lift = 0f
        val end = if (current.forward) GONE else 0f
        progress = GONE - end
        turn = current
        animate(progress, end, animationSpec = tween(620, easing = FastOutSlowInEasing)) { value, _ ->
            // Người dùng đặt tay vào lật tiếp khi tờ này còn đang bay: từ đó tiến độ thuộc về ngón tay
            if (turn === current) progress = value
        }
        if (turn !== current) return
        shown = to
        turn = null
    }
}

/**
 * Lật từng tờ như lật sách: góc dưới bên phải cong lên theo ngón tay, thấy mặt sau tờ giấy và bóng đổ
 * xuống tờ kế tiếp. Thả tay sau khi kéo đủ xa (hoặc vuốt nhanh) thì tờ giấy bứt khỏi đường răng cưa và bay đi;
 * chưa đủ thì nằm lại như cũ. Vuốt ngược lại để lấy tờ hôm trước đặt về chỗ.
 */
@Composable
internal fun PageTurner(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    corner: Dp,
    modifier: Modifier = Modifier,
    page: @Composable (LocalDate) -> Unit
) {
    val scope = rememberCoroutineScope()
    val state = remember { PageTurnState(date, scope) }
    val selected by rememberUpdatedState(date)
    val change by rememberUpdatedState(onDateChange)
    val haptic = LocalHapticFeedback.current

    // Ngày đổi từ bên ngoài (mũi tên, lịch tháng, qua nửa đêm) thì tờ giấy tự lật
    LaunchedEffect(date) {
        if (date != state.shown) state.play(date)
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            val velocity = VelocityTracker()
            var travelled = 0f
            var raised = 0f
            detectHorizontalDragGestures(
                onDragStart = {
                    velocity.resetTracking()
                    travelled = 0f
                    raised = 0f
                    if (state.turn != null) {
                        state.finishNow()
                        if (state.shown != selected) change(state.shown)
                    }
                },
                onDragEnd = {
                    val turn = state.turn
                    if (turn != null) {
                        val speed = velocity.calculateVelocity().x
                        val flick = 620.dp.toPx()
                        val p = state.progress
                        val commit = if (turn.forward) speed < -flick || (p > 0.30f && speed < flick)
                        else speed > flick || (p < GONE - 0.30f && speed > -flick)
                        if (commit) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.release(commit) { if (it != selected) change(it) }
                    }
                },
                onDragCancel = { state.release(false) { } }
            ) { pointer, amount ->
                velocity.addPointerInputChange(pointer)
                pointer.consume()
                travelled += amount
                raised -= pointer.position.y - pointer.previousPosition.y
                if (state.turn == null && travelled != 0f) {
                    val next = state.shown.plusDays(if (travelled < 0) 1 else -1)
                    if (next in FirstDay..LastDay) state.begin(state.shown, next)
                }
                state.turn?.let { turn ->
                    val part = travelled / (size.width * 0.92f) * GONE
                    state.lift = (raised / size.height).coerceIn(-0.5f, 1f)
                    state.dragTo(if (turn.forward) -part else GONE - part)
                }
            }
        }
    ) {
        val turn = state.turn
        val pages = if (turn == null) listOf(state.shown) else listOf(turn.under, turn.top)
        for (day in pages) key(day) {
            val layer = rememberGraphicsLayer()
            Box(
                Modifier.drawWithContent {
                    val active = state.turn
                    if (active != null && active.top == day) {
                        layer.record { this@drawWithContent.drawContent() }
                        drawTurningPage(layer, state.progress, state.lift, corner.toPx())
                    } else {
                        clipPath(restingShape(size, corner.toPx())) { this@drawWithContent.drawContent() }
                    }
                }
            ) { page(day) }
        }
    }
}

internal val FirstDay: LocalDate = LocalDate.of(1900, 1, 31)
internal val LastDay: LocalDate = LocalDate.of(2100, 12, 31)

private fun restingShape(size: Size, corner: Float) = Path().apply {
    addRoundRect(RoundRect(Rect(Offset.Zero, size), bottomLeft = CornerRadius(corner), bottomRight = CornerRadius(corner)))
}

/** Mép trên lởm chởm vì vừa bứt khỏi đường răng cưa. */
private fun DrawScope.tornShape(corner: Float): Path {
    val tooth = 6.dp.toPx()
    val depth = 2.2.dp.toPx()
    val teeth = Path().apply {
        moveTo(0f, 0f)
        var x = 0f
        while (x < size.width) {
            lineTo(x + tooth / 2, depth)
            lineTo(x + tooth, 0f)
            x += tooth
        }
        lineTo(size.width + tooth, -depth)
        lineTo(-tooth, -depth)
        close()
    }
    return Path().apply { op(restingShape(size, corner), teeth, PathOperation.Difference) }
}

/**
 * Vẽ tờ giấy bị gấp theo một đường thẳng. Góc giấy C được kéo tới T; đường gấp là trung trực của CT.
 * Phần phía góc bị lật sang bên kia, chính là ảnh đối xứng của nó qua đường gấp.
 */
private fun DrawScope.drawTurningPage(layer: GraphicsLayer, progress: Float, lift: Float, corner: Float) {
    val w = size.width
    val h = size.height
    if (progress <= 0.002f) {
        clipPath(restingShape(size, corner)) { drawLayer(layer) }
        return
    }
    val rise = h * (0.17f + 0.15f * lift.coerceIn(-0.5f, 1f)) * sin(PI * progress.coerceAtMost(1f)).toFloat()
    val c = Offset(w, h)
    val t = Offset(w - 2f * w * progress, h - rise)
    val length = hypot(c.x - t.x, c.y - t.y).coerceAtLeast(0.5f)
    val n = Offset((c.x - t.x) / length, (c.y - t.y) / length) // hướng về phía góc bị lật
    val m = Offset((c.x + t.x) / 2, (c.y + t.y) / 2)
    val along = Offset(-n.y, n.x)

    val far = (w + h) * 3f
    fun at(side: Float, out: Float) = Offset(m.x + along.x * side + n.x * out, m.y + along.y * side + n.y * out)
    val half = Path().apply {
        at(-far, 0f).let { moveTo(it.x, it.y) }
        at(far, 0f).let { lineTo(it.x, it.y) }
        at(far, far).let { lineTo(it.x, it.y) }
        at(-far, far).let { lineTo(it.x, it.y) }
        close()
    }
    val sheet = tornShape(corner)
    val front = Path().apply { op(sheet, half, PathOperation.Difference) }
    val folded = Path().apply { op(sheet, half, PathOperation.Intersect) }

    // Phép đối xứng qua đường gấp: P' = P - 2((P - M)·n)n
    val d = m.x * n.x + m.y * n.y
    val mirror = Matrix().apply {
        this[0, 0] = 1 - 2 * n.x * n.x
        this[0, 1] = -2 * n.x * n.y
        this[1, 0] = -2 * n.x * n.y
        this[1, 1] = 1 - 2 * n.y * n.y
        this[3, 0] = 2 * d * n.x
        this[3, 1] = 2 * d * n.y
    }
    val back = Path().apply {
        addPath(folded)
        transform(mirror)
    }

    /** Dải màu song song với đường gấp, tính từ [from] tới [to] theo hướng pháp tuyến. */
    fun band(from: Float, to: Float, vararg stops: Pair<Float, Color>) =
        Brush.linearGradient(*stops, start = at(0f, from), end = at(0f, to))

    val curl = (length / 2).coerceAtMost(w * 0.5f)
    val strength = (progress / 0.08f).coerceAtMost(1f)

    // 1. Bóng của phần giấy cong đổ xuống tờ bên dưới
    val reach = (18.dp.toPx() + curl * 0.22f)
    clipPath(folded) {
        drawRect(
            band(0f, reach, 0f to Color.Black.copy(alpha = 0.34f * strength), 0.35f to Color.Black.copy(alpha = 0.14f * strength), 1f to Color.Transparent),
            topLeft = Offset(-w, -h), size = Size(w * 3, h * 3)
        )
    }

    // 2. Phần mặt trước còn lại
    clipPath(front) {
        drawLayer(layer)
        drawRect(
            band(-curl * 0.5f - 12.dp.toPx(), 0f, 0f to Color.Transparent, 0.72f to Color.White.copy(alpha = 0.10f), 1f to Color.Black.copy(alpha = 0.13f * strength)),
            topLeft = Offset(-w, -h), size = Size(w * 3, h * 3)
        )
    }

    // 3. Bóng mềm quanh mép giấy đang lật
    for (step in 1..8) {
        drawPath(back, Color.Black.copy(alpha = 0.021f * strength), style = Stroke((step * 3f).dp.toPx()))
    }

    // 4. Mặt sau: giấy trơn, nét in mặt trước hằn mờ qua, sáng tối theo độ cong
    clipPath(back) {
        withTransform({ transform(mirror) }) { drawLayer(layer) }
        drawRect(SolunaColors.PaperEdge.copy(alpha = 0.90f), topLeft = Offset(-w * 2, -h), size = Size(w * 4, h * 3))
        drawRect(
            band(
                -curl * 1.02f, 0f,
                0f to Color.Black.copy(alpha = 0.07f),
                0.30f to Color.Transparent,
                0.66f to Color.White.copy(alpha = 0.55f),
                0.86f to Color.Black.copy(alpha = 0.05f),
                1f to Color.Black.copy(alpha = 0.26f)
            ),
            topLeft = Offset(-w * 2, -h), size = Size(w * 4, h * 3)
        )
    }
}
