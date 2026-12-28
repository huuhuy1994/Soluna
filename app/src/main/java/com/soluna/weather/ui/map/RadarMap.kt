package com.soluna.weather.ui.map

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.theme.SolunaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Mọi thứ của một khung bản đồ mưa: đang nhìn vào đâu, đang ở khung giờ nào, đã tải được gì. */
@Stable
internal class RadarState(val latitude: Double, val longitude: Double, initialZoom: Float, private val scope: CoroutineScope) {
    val home = WorldPoint.of(latitude, longitude)
    var camera by mutableStateOf(MapCamera(home.x, home.y, initialZoom))
    var timeline by mutableStateOf<RadarTimeline?>(null)
    var frame by mutableIntStateOf(0)
    var playing by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var loading by mutableStateOf(true)
    var isCovered by mutableStateOf(true)
    var retries by mutableIntStateOf(0)
        private set

    /** Khoá là mốc giờ của khung radar. */
    val overlays = mutableStateMapOf<Long, RadarOverlay>()

    private var cameraJob: Job? = null

    val isAway: Boolean
        get() = abs(camera.x - home.x) * camera.worldPx(1f) > 24 || abs(camera.y - home.y) * camera.worldPx(1f) > 24

    fun zoomBy(delta: Float) = moveTo(camera.copy(zoom = (camera.zoom + delta).coerceIn(MapCamera.MIN_ZOOM, MapCamera.MAX_ZOOM)))

    fun goHome() = moveTo(MapCamera(home.x, home.y, camera.zoom.coerceAtLeast(6.5f)))

    fun retry() {
        failed = false
        retries++
    }

    fun setByHand(next: MapCamera) {
        cameraJob?.cancel()
        camera = next
    }

    private fun moveTo(target: MapCamera) {
        cameraJob?.cancel()
        val from = camera
        cameraJob = scope.launch {
            Animatable(0f).animateTo(1f, tween(320, easing = FastOutSlowInEasing)) {
                camera = MapCamera(
                    from.x + (target.x - from.x) * value,
                    from.y + (target.y - from.y) * value,
                    from.zoom + (target.zoom - from.zoom) * value
                )
            }
        }
    }
}

@Composable
internal fun rememberRadarState(latitude: Double, longitude: Double, zoom: Float, refreshKey: Any?): RadarState {
    val scope = rememberCoroutineScope()
    val state = remember(latitude, longitude) { RadarState(latitude, longitude, zoom, scope) }

    LaunchedEffect(state, refreshKey, state.retries) {
        state.loading = true
        try {
            val fresh = RadarLoader.timeline(force = state.retries > 0)
            val wasAtEnd = state.timeline.let { it == null || state.frame >= it.frames.lastIndex }
            state.timeline = fresh
            if (wasAtEnd || state.frame > fresh.frames.lastIndex) state.frame = fresh.frames.lastIndex
            state.isCovered = RadarLoader.isCovered(fresh, latitude, longitude)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Đã có hình từ trước thì cứ giữ, mốc giờ bên dưới cho biết hình cũ hay mới
            if (state.timeline == null) state.failed = true
            state.loading = false
        }
    }

    LaunchedEffect(state.timeline, state.playing) {
        val count = state.timeline?.frames?.size ?: 0
        while (state.playing && count > 1) {
            // Dừng lâu hơn ở khung mới nhất để mắt kịp nhận ra hiện trạng
            delay(if (state.frame == count - 1) 1500L else 520L)
            state.frame = (state.frame + 1) % count
        }
    }
    return state
}

/**
 * Bản đồ nền và lớp mưa. Trong lúc kéo hoặc chụm, ảnh cũ được dời theo ngón tay;
 * ngừng tay thì vẽ lại cho nét ở mức phóng mới.
 */
@Composable
internal fun RadarMap(state: RadarState, modifier: Modifier = Modifier, interactive: Boolean = false, showScale: Boolean = true) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val fonts = LocalFontFamilyResolver.current
    val measurer = remember(fonts, density) { TextMeasurer(fonts, density, LayoutDirection.Ltr, 0) }
    val scaleMeasurer = rememberTextMeasurer()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var base by remember(state) { mutableStateOf<MapLayer?>(null) }

    val margin = if (interactive) 0.22 else 0.02
    LaunchedEffect(state, state.camera, size) {
        if (size.width == 0 || size.height == 0) return@LaunchedEffect
        val camera = state.camera
        val layer = base
        val visible = camera.region(size.width, size.height, density.density)
        if (layer != null && layer.zoom == camera.zoom && layer.region.contains(visible)) return@LaunchedEffect
        if (layer != null) delay(130) // còn đang kéo thì camera đổi tiếp và lần vẽ này bị huỷ
        val region = camera.region(size.width, size.height, density.density, margin)
        val grow = 1 + 2 * margin
        base = withContext(Dispatchers.Default) {
            BaseMapRenderer.render(
                BaseMapData.get(context), region,
                ceil(size.width * grow).toInt(), ceil(size.height * grow).toInt(), camera.zoom, density, measurer
            )
        }
    }

    val settled = base
    LaunchedEffect(state, settled?.region, state.timeline, state.retries) {
        val timeline = state.timeline ?: return@LaunchedEffect
        val region = settled?.region ?: return@LaunchedEffect
        state.loading = true
        val known = timeline.frames.map { it.epochSec }.toSet()
        state.overlays.keys.filterNot { it in known }.forEach { state.overlays.remove(it) }
        // Khung đang xem trước, rồi tới các khung mới nhất: hình hiện ra sớm, diễn biến tải tiếp phía sau
        val order = listOfNotNull(timeline.frames.getOrNull(state.frame)) + timeline.frames.asReversed()
        var any = false
        for (item in order.distinct()) {
            if (state.overlays[item.epochSec]?.region == region) {
                any = true
                continue
            }
            val overlay = RadarLoader.overlay(timeline, item, region, settled.zoom)
            if (overlay != null) {
                state.overlays[item.epochSec] = overlay
                any = true
            }
            state.loading = false
        }
        state.loading = false
        state.failed = !any
    }

    Box(
        modifier = modifier
            .background(BaseMapRenderer.Sea)
            .clipToBounds()
            .onSizeChanged { size = it }
            .semantics { contentDescription = "Bản đồ mưa quanh vị trí đang xem" }
            .then(
                if (!interactive) Modifier else Modifier
                    .pointerInput(state) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            state.setByHand(state.camera.transformed(centroid, pan, zoom, this.size.width, this.size.height, this.density))
                        }
                    }
                    .pointerInput(state) { detectTapGestures(onDoubleTap = { state.zoomBy(1f) }) }
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val camera = state.camera
            base?.let { drawLayer(it.image, it.region, camera, 1f) }
            val shown = state.timeline?.frames?.getOrNull(state.frame)?.epochSec
            state.overlays[shown]?.let { drawLayer(it.image, it.region, camera, 0.82f) }
            drawPin(state.home, camera)
            if (showScale) drawScaleBar(camera, scaleMeasurer)
        }
    }
}

private fun DrawScope.drawLayer(image: ImageBitmap, region: MapRegion, camera: MapCamera, alpha: Float) {
    val world = camera.worldPx(density)
    // Đi qua kinh tuyến 180, tâm nhảy từ 1 về 0: chọn bản sao nằm gần khung nhìn nhất
    var dx = region.left + region.width / 2 - camera.x
    dx -= dx.roundToInt()
    val left = (dx - region.width / 2) * world + size.width / 2
    val top = (region.top - camera.y) * world + size.height / 2
    drawImage(
        image,
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize((region.width * world).roundToInt(), (region.height * world).roundToInt()),
        alpha = alpha
    )
}

private fun DrawScope.drawPin(home: WorldPoint, camera: MapCamera) {
    val world = camera.worldPx(density)
    var dx = home.x - camera.x
    dx -= dx.roundToInt()
    val at = Offset((dx * world + size.width / 2).toFloat(), ((home.y - camera.y) * world + size.height / 2).toFloat())
    drawCircle(Color.White.copy(alpha = 0.22f), 16.dp.toPx(), at)
    drawCircle(Color.White, 7.5.dp.toPx(), at)
    drawCircle(Color(0xFF2E7CE6), 5.2.dp.toPx(), at)
}

/** Thước tỉ lệ: biết đám mưa còn cách mình bao xa. */
private fun DrawScope.drawScaleBar(camera: MapCamera, measurer: TextMeasurer) {
    val metersPerPx = camera.metersPerPx(density)
    val target = 84.dp.toPx() * metersPerPx / 1000
    val km = intArrayOf(500, 200, 100, 50, 20, 10, 5, 2, 1).firstOrNull { it <= target } ?: 1
    val width = (km * 1000 / metersPerPx).toFloat()
    val x = 14.dp.toPx()
    val y = size.height - 14.dp.toPx()
    val tick = 5.dp.toPx()
    for ((color, stroke) in listOf(Color(0xCC081126) to 4.dp.toPx(), Color.White to 1.6.dp.toPx())) {
        drawLine(color, Offset(x, y), Offset(x + width, y), stroke, StrokeCap.Round)
        drawLine(color, Offset(x, y - tick), Offset(x, y), stroke, StrokeCap.Round)
        drawLine(color, Offset(x + width, y - tick), Offset(x + width, y), stroke, StrokeCap.Round)
    }
    val label = measurer.measure("$km km", SolunaType.Caption.copy(color = Color.White))
    drawText(label, topLeft = Offset(x + 6.dp.toPx(), y - label.size.height - 2.dp.toPx()))
}
