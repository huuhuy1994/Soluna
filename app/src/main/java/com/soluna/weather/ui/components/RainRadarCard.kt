package com.soluna.weather.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.gson.JsonParser
import com.soluna.weather.data.remote.HttpClient
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

internal data class RadarFrame(val epochSec: Long, val path: String)

internal class RadarBundle(
    val base: ImageBitmap,
    val overlays: List<ImageBitmap?>,
    val frames: List<RadarFrame>,
    val markerX: Float,
    val markerY: Float,
    /** false khi trạm radar không phủ tới đây: không thấy mưa trên bản đồ không có nghĩa là trời tạnh. */
    val isCovered: Boolean
)

/** Một vùng bản đồ tính bằng toạ độ ô (tile) ở một mức zoom, cho phép số lẻ. */
internal data class TileRegion(val zoom: Int, val left: Double, val top: Double, val span: Double) {
    /** Cùng vùng địa lý đó, nhưng tính ở mức zoom khác. */
    fun atZoom(other: Int): TileRegion {
        val f = 2.0.pow(other - zoom)
        return TileRegion(other, left * f, top * f, span * f)
    }

    fun tiles(): List<Pair<Int, Int>> {
        val x0 = floor(left).toInt()
        val x1 = floor(left + span - 1e-9).toInt()
        val y0 = floor(top).toInt()
        val y1 = floor(top + span - 1e-9).toInt()
        return (y0..y1).flatMap { y -> (x0..x1).map { x -> x to y } }
    }
}

internal object RadarLoader {
    /** Từ 1/1/2026 RainViewer chỉ còn phục vụ tới zoom 7, bảng màu số 2, không còn khung dự báo. */
    const val RADAR_MAX_ZOOM = 7
    const val MIN_ZOOM = 5
    const val MAX_ZOOM = 9
    private const val MAX_FRAMES = 6
    private const val OUTPUT_SIZE = 720
    private const val KEEP_MS = 5 * 60 * 1000L

    /** Kết quả gần nhất: cuộn thẻ ra khỏi màn hình rồi quay lại thì không phải tải lại cả chục ô. */
    @Volatile
    private var latest: Triple<String, Long, RadarBundle>? = null

    fun cached(lat: Double, lon: Double, zoom: Int): RadarBundle? = latest
        ?.takeIf { it.first == keyOf(lat, lon, zoom) && System.currentTimeMillis() - it.second < KEEP_MS }?.third

    private fun keyOf(lat: Double, lon: Double, zoom: Int) = "$lat,$lon,$zoom"

    private val tileCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun tilePosition(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val n = 2.0.pow(zoom)
        val x = (lon + 180.0) / 360.0 * n
        val latRad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
        val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return x to y
    }

    private fun get(url: String): ByteArray? = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", HttpClient.USER_AGENT).build()
        HttpClient.shared.newCall(req).execute().use { resp -> if (resp.isSuccessful) resp.body?.bytes() else null }
    }.getOrNull()

    private fun tile(url: String): Bitmap? {
        tileCache.get(url)?.let { return it }
        val bytes = get(url) ?: return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { tileCache.put(url, it) }
    }

    /** Ghép các ô phủ kín [region] thành một ảnh vuông, phóng to nếu ô gốc ở mức zoom thấp hơn. */
    private suspend fun stitch(region: TileRegion, url: (x: Int, y: Int) -> String): Bitmap? = coroutineScope {
        val max = 1 shl region.zoom
        val loaded = region.tiles().map { (tx, ty) ->
            async(Dispatchers.IO) {
                if (ty !in 0 until max) null
                else tile(url(((tx % max) + max) % max, ty))?.let { Triple(tx, ty, it) }
            }
        }.awaitAll().filterNotNull()
        if (loaded.isEmpty()) return@coroutineScope null

        val scale = OUTPUT_SIZE / region.span
        val out = Bitmap.createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        for ((tx, ty, bmp) in loaded) {
            val l = ((tx - region.left) * scale).toFloat()
            val t = ((ty - region.top) * scale).toFloat()
            canvas.drawBitmap(bmp, null, RectF(l, t, l + scale.toFloat(), t + scale.toFloat()), paint)
        }
        out
    }

    private fun parseFrames(body: String): Pair<String, List<RadarFrame>> {
        val obj = JsonParser.parseString(body).asJsonObject
        val host = obj.get("host")?.asString ?: "https://tilecache.rainviewer.com"
        val past = obj.getAsJsonObject("radar")?.getAsJsonArray("past")
        val frames = past?.map { it.asJsonObject }
            ?.map { RadarFrame(it.get("time").asLong, it.get("path").asString) }
            .orEmpty()
        return host to frames.takeLast(MAX_FRAMES)
    }

    suspend fun load(lat: Double, lon: Double, zoom: Int): RadarBundle = withContext(Dispatchers.IO) {
        val (fx, fy) = tilePosition(lat, lon, zoom)
        val region = TileRegion(zoom, fx - 1.5, fy - 1.5, 3.0)
        val radarRegion = if (zoom > RADAR_MAX_ZOOM) region.atZoom(RADAR_MAX_ZOOM) else region
        val rz = radarRegion.zoom

        coroutineScope {
            val base = async {
                stitch(region) { x, y -> "https://a.basemaps.cartocdn.com/dark_all/$zoom/$x/$y@2x.png" }
            }
            val manifest = get("https://api.rainviewer.com/public/weather-maps.json")
                ?: throw IllegalStateException("Không tải được danh sách khung radar")
            val (host, frames) = parseFrames(String(manifest, Charsets.UTF_8))
            val overlays = frames.map { frame ->
                async { stitch(radarRegion) { x, y -> "$host${frame.path}/512/$rz/$x/$y/2/1_1.png" }?.asImageBitmap() }
            }
            val covered = async { isCovered(host, lat, lon, rz) }
            RadarBundle(
                base = (base.await() ?: throw IllegalStateException("Không tải được nền bản đồ")).asImageBitmap(),
                overlays = overlays.awaitAll(),
                frames = frames,
                markerX = 0.5f,
                markerY = 0.5f,
                isCovered = covered.await()
            ).also { latest = Triple(keyOf(lat, lon, zoom), System.currentTimeMillis(), it) }
        }
    }

    /** Ảnh vùng phủ: trong suốt là có radar, đen là không có. Không tải được thì coi như có. */
    private fun isCovered(host: String, lat: Double, lon: Double, zoom: Int): Boolean {
        val (fx, fy) = tilePosition(lat, lon, zoom)
        val bmp = tile("$host/v2/coverage/0/256/$zoom/${floor(fx).toInt()}/${floor(fy).toInt()}/0/0_0.png") ?: return true
        val px = ((fx - floor(fx)) * bmp.width).toInt().coerceIn(0, bmp.width - 1)
        val py = ((fy - floor(fy)) * bmp.height).toInt().coerceIn(0, bmp.height - 1)
        return android.graphics.Color.alpha(bmp.getPixel(px, py)) < 40
    }
}

@Composable
fun RainRadarCard(
    latitude: Double,
    longitude: Double,
    modifier: Modifier = Modifier,
    /** Đổi giá trị này để xin ảnh mới; ảnh còn mới thì vẫn dùng lại. */
    refreshKey: Any? = null
) {
    var zoom by rememberSaveable { mutableIntStateOf(8) }
    var reload by remember { mutableIntStateOf(0) }
    var bundle by remember(latitude, longitude) { mutableStateOf<RadarBundle?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var frame by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(latitude, longitude, zoom, reload, refreshKey) {
        failed = false
        RadarLoader.cached(latitude, longitude, zoom)?.let {
            bundle = it
            frame = (it.frames.size - 1).coerceAtLeast(0)
            loading = false
            return@LaunchedEffect
        }
        loading = true
        delay(250) // bấm phóng to liên tiếp thì chỉ tải mức cuối cùng
        try {
            bundle = RadarLoader.load(latitude, longitude, zoom).also { frame = (it.frames.size - 1).coerceAtLeast(0) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
        loading = false
    }

    LaunchedEffect(bundle, playing) {
        val count = bundle?.frames?.size ?: 0
        while (playing && count > 1) {
            // Dừng lâu hơn ở khung mới nhất để mắt kịp nhận ra hiện trạng
            delay(if (frame == count - 1) 1600L else 600L)
            frame = (frame + 1) % count
        }
    }

    val viewport: @Composable (Modifier) -> Unit = { m ->
        RadarViewport(
            bundle = bundle, frame = frame, loading = loading, failed = failed, zoom = zoom,
            onZoom = { zoom = (zoom + it).coerceIn(RadarLoader.MIN_ZOOM, RadarLoader.MAX_ZOOM) },
            onRetry = { reload++ }, modifier = m
        )
    }
    val controls: @Composable () -> Unit = {
        RadarControls(
            frames = bundle?.frames.orEmpty(), frame = frame, playing = playing,
            onTogglePlay = { playing = !playing },
            onSeek = { playing = false; frame = it }
        )
    }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        CardHeader("Radar mưa", icon = SolunaIcons.Radar) {
            GlassIconButton(SolunaIcons.Fullscreen, "Xem toàn màn hình", onClick = { fullscreen = true }, size = 36.dp)
        }
        viewport(Modifier.fillMaxWidth().height(236.dp))
        controls()
        if (bundle?.isCovered == false) {
            Text(
                "Khu vực này nằm ngoài vùng phủ của radar. Bản đồ trống không có nghĩa là trời không mưa, hãy xem dự báo theo giờ.",
                style = SolunaType.Label, color = SolunaColors.Warn
            )
        }
        RainLegend()
        Text("Bản đồ © OpenStreetMap, CARTO. Radar © RainViewer.", style = SolunaType.Caption, color = SolunaColors.TextFaint)
    }

    if (fullscreen) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SolunaColors.Ink)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Radar mưa", style = SolunaType.Screen, modifier = Modifier.weight(1f))
                    GlassIconButton(SolunaIcons.Close, "Đóng", onClick = { fullscreen = false })
                }
                viewport(Modifier.fillMaxWidth().weight(1f))
                controls()
                RainLegend()
            }
        }
    }
}

@Composable
private fun RadarViewport(
    bundle: RadarBundle?,
    frame: Int,
    loading: Boolean,
    failed: Boolean,
    zoom: Int,
    onZoom: (Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier
) {
    Box(modifier = modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF101B30))) {
        if (bundle != null) {
            Canvas(Modifier.fillMaxSize()) {
                val side = maxOf(size.width, size.height) * 1.1f
                val offset = IntOffset(
                    (size.width / 2f - bundle.markerX * side).roundToInt(),
                    (size.height / 2f - bundle.markerY * side).roundToInt()
                )
                val dst = IntSize(side.roundToInt(), side.roundToInt())
                drawImage(bundle.base, dstOffset = offset, dstSize = dst)
                bundle.overlays.getOrNull(frame)?.let { drawImage(it, dstOffset = offset, dstSize = dst, alpha = 0.78f) }
                val pin = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Color.White.copy(alpha = 0.25f), 15.dp.toPx(), pin)
                drawCircle(Color.White, 7.dp.toPx(), pin)
                drawCircle(Color(0xFF2E7CE6), 4.8.dp.toPx(), pin)
            }
        }
        when {
            loading -> CircularProgressIndicator(
                color = Color.White, strokeWidth = 2.5.dp,
                modifier = Modifier.align(Alignment.Center).size(28.dp)
            )
            failed -> Column(
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(16.dp))
                    .background(SolunaColors.Ink.copy(alpha = 0.7f)).clickable(onClick = onRetry).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Chưa tải được bản đồ radar", style = SolunaType.Body)
                Text("Chạm để thử lại", style = SolunaType.BodyStrong, color = SolunaColors.Solar)
            }
        }
        Column(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
            GlassIconButton(
                SolunaIcons.Add, "Phóng to", onClick = { onZoom(1) },
                enabled = zoom < RadarLoader.MAX_ZOOM, size = 38.dp
            )
            GlassIconButton(
                SolunaIcons.Remove, "Thu nhỏ", onClick = { onZoom(-1) },
                enabled = zoom > RadarLoader.MIN_ZOOM, size = 38.dp
            )
        }
    }
}

@Composable
private fun RadarControls(
    frames: List<RadarFrame>,
    frame: Int,
    playing: Boolean,
    onTogglePlay: () -> Unit,
    onSeek: (Int) -> Unit
) {
    if (frames.size < 2) return
    val index = frame.coerceIn(0, frames.lastIndex)
    val at = Instant.ofEpochSecond(frames[index].epochSec).atZone(ZoneId.systemDefault())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White).clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (playing) SolunaIcons.Pause else SolunaIcons.Play,
                contentDescription = if (playing) "Dừng" else "Phát diễn biến mưa",
                tint = SolunaColors.Ink, modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Slider(
            value = index.toFloat(),
            onValueChange = { onSeek(it.roundToInt().coerceIn(0, frames.lastIndex)) },
            valueRange = 0f..frames.lastIndex.toFloat(),
            steps = (frames.size - 2).coerceAtLeast(0),
            colors = solunaSliderColors(),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Text("%02d:%02d".format(at.hour, at.minute), style = SolunaType.BodyStrong)
    }
}

@Composable
fun solunaSliderColors() = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = Color.White,
    inactiveTrackColor = Color.White.copy(alpha = 0.20f),
    activeTickColor = SolunaColors.Ink.copy(alpha = 0.35f),
    inactiveTickColor = Color.White.copy(alpha = 0.35f)
)

@Composable
private fun RainLegend() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Nhỏ", style = SolunaType.Caption, color = SolunaColors.TextSoft)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .height(6.dp)
                .clip(PillShape)
                .background(
                    // Bảng màu "Universal Blue" của RainViewer
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF88DDEE), Color(0xFF0099CC), Color(0xFF005588),
                            Color(0xFFFFEE00), Color(0xFFFF9900), Color(0xFFFF4400), Color(0xFFC10000)
                        )
                    )
                )
        )
        Text("Rất to", style = SolunaType.Caption, color = SolunaColors.TextSoft)
    }
}
