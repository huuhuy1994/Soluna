package com.soluna.weather.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

private data class RadarFrameMeta(
    val timeEpochSec: Long,
    val path: String,
    val isNowcast: Boolean
)

private data class NativeRadarBundle(
    val baseMap: ImageBitmap,
    val radarOverlays: List<ImageBitmap?>,
    val frames: List<RadarFrameMeta>,
    val centerNormX: Float,
    val centerNormY: Float
)

private object NativeRadarLoader {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val tileCache = LinkedHashMap<String, Bitmap>(80, 0.75f, true)

    @Synchronized
    private fun getCachedTile(key: String): Bitmap? = tileCache[key]

    @Synchronized
    private fun putCachedTile(key: String, bmp: Bitmap) {
        if (tileCache.size > 90) {
            val firstKey = tileCache.keys.firstOrNull()
            if (firstKey != null) tileCache.remove(firstKey)
        }
        tileCache[key] = bmp
    }

    private fun latLonToTileFloat(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val n = 2.0.pow(zoom)
        val x = (lon + 180.0) / 360.0 * n
        val latRad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
        val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return x to y
    }

    private fun downloadBitmap(url: String): Bitmap? {
        getCachedTile(url)?.let { return it }
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SolunaWeatherAndroid/1.4")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bytes = resp.body?.bytes() ?: return@use null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also {
                    putCachedTile(url, it)
                }
            }
        }.getOrNull()
    }

    private suspend fun stitch3x3Grid(
        centerTileX: Int,
        centerTileY: Int,
        maxTile: Int,
        urlBuilder: (x: Int, y: Int) -> String,
        fallbackUrlBuilder: ((x: Int, y: Int) -> String)? = null
    ): Bitmap? = coroutineScope {
        val tileSize = 256
        val coords = buildList {
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val tx = ((centerTileX + dx) % maxTile + maxTile) % maxTile
                    val ty = (centerTileY + dy).coerceIn(0, maxTile - 1)
                    add(Triple(dx + 1, dy + 1, tx to ty))
                }
            }
        }
        val fetched = coords.map { (gx, gy, xy) ->
            async(Dispatchers.IO) {
                val bmp = downloadBitmap(urlBuilder(xy.first, xy.second))
                    ?: fallbackUrlBuilder?.let { downloadBitmap(it(xy.first, xy.second)) }
                Triple(gx, gy, bmp)
            }
        }.awaitAll()

        if (fetched.all { it.third == null }) return@coroutineScope null

        val out = Bitmap.createBitmap(tileSize * 3, tileSize * 3, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        for ((gx, gy, bmp) in fetched) {
            if (bmp != null) {
                val dst = Rect(gx * tileSize, gy * tileSize, (gx + 1) * tileSize, (gy + 1) * tileSize)
                c.drawBitmap(bmp, null, dst, paint)
            }
        }
        out
    }

    suspend fun loadRadar(lat: Double, lon: Double, zoom: Int, isDark: Boolean): Result<NativeRadarBundle> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (fx, fy) = latLonToTileFloat(lat, lon, zoom)
                val cx = floor(fx).toInt()
                val cy = floor(fy).toInt()
                val maxTile = 1 shl zoom

                // Position of user marker inside the 3x3 stitched grid [0..1]
                val normX = ((1.0 + (fx - cx)) / 3.0).toFloat()
                val normY = ((1.0 + (fy - cy)) / 3.0).toFloat()

                val themePath = if (isDark) "dark_all" else "rastertiles/voyager"
                val baseBmp = stitch3x3Grid(
                    centerTileX = cx,
                    centerTileY = cy,
                    maxTile = maxTile,
                    urlBuilder = { x, y -> "https://a.basemaps.cartocdn.com/$themePath/$zoom/$x/$y.png" },
                    fallbackUrlBuilder = { x, y -> "https://tile.openstreetmap.org/$zoom/$x/$y.png" }
                ) ?: throw IllegalStateException("Không tải được nền bản đồ")

                // Fetch RainViewer frame manifest
                val metaReq = Request.Builder()
                    .url("https://api.rainviewer.com/public/weather-maps.json")
                    .header("User-Agent", "SolunaWeatherAndroid/1.4")
                    .build()

                val frames = mutableListOf<RadarFrameMeta>()
                var host = "https://tilecache.rainviewer.com"
                runCatching {
                    client.newCall(metaReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val json = resp.body?.string() ?: return@use
                            val obj = JsonParser.parseString(json).asJsonObject
                            host = obj.get("host")?.asString ?: host
                            val radar = obj.getAsJsonObject("radar")
                            val past = radar?.getAsJsonArray("past")
                            val nowcast = radar?.getAsJsonArray("nowcast")
                            if (past != null) {
                                val start = (past.size() - 6).coerceAtLeast(0)
                                for (i in start until past.size()) {
                                    val f = past[i].asJsonObject
                                    frames.add(RadarFrameMeta(f.get("time").asLong, f.get("path").asString, false))
                                }
                            }
                            if (nowcast != null) {
                                for (i in 0 until nowcast.size().coerceAtMost(3)) {
                                    val f = nowcast[i].asJsonObject
                                    frames.add(RadarFrameMeta(f.get("time").asLong, f.get("path").asString, true))
                                }
                            }
                        }
                    }
                }

                val overlays = coroutineScope {
                    frames.map { frame ->
                        async(Dispatchers.IO) {
                            stitch3x3Grid(
                                centerTileX = cx,
                                centerTileY = cy,
                                maxTile = maxTile,
                                urlBuilder = { x, y -> "$host${frame.path}/256/$zoom/$x/$y/2/1_1.png" }
                            )?.asImageBitmap()
                        }
                    }.awaitAll()
                }

                NativeRadarBundle(
                    baseMap = baseBmp.asImageBitmap(),
                    radarOverlays = overlays,
                    frames = frames,
                    centerNormX = normX,
                    centerNormY = normY
                )
            }
        }
}

@Composable
fun RainRadarCard(
    latitude: Double,
    longitude: Double,
    locationName: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    var zoom by remember { mutableIntStateOf(8) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var bundle by remember { mutableStateOf<NativeRadarBundle?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var frameIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var showFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(latitude, longitude, zoom, isDark, reloadNonce) {
        isLoading = true
        errorMsg = null
        val res = NativeRadarLoader.loadRadar(latitude, longitude, zoom, isDark)
        res.onSuccess {
            bundle = it
            frameIndex = (it.frames.size - 1).coerceAtLeast(0)
        }.onFailure {
            errorMsg = "Không thể tải bản đồ radar. Chạm để thử lại."
        }
        isLoading = false
    }

    LaunchedEffect(bundle, isPlaying) {
        val count = bundle?.frames?.size ?: 0
        if (count > 1 && isPlaying) {
            while (true) {
                delay(780)
                frameIndex = (frameIndex + 1) % count
            }
        }
    }

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Radar mưa trực tiếp",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$locationName • Zoom $zoom",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.5.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadarMiniIconBtn(onClick = { reloadNonce++ }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Tải lại", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    RadarMiniIconBtn(onClick = { showFullscreen = true }) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Toàn màn hình", tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                }
            }

            RadarViewport(
                bundle = bundle,
                frameIndex = frameIndex,
                isLoading = isLoading,
                errorMsg = errorMsg,
                zoom = zoom,
                onZoomIn = { if (zoom < 9) zoom++ },
                onZoomOut = { if (zoom > 6) zoom-- },
                onRetry = { reloadNonce++ },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp)
            )

            // Playback & Timeline Controls
            val frames = bundle?.frames ?: emptyList()
            if (frames.isNotEmpty()) {
                val curFrame = frames[frameIndex.coerceIn(0, frames.lastIndex)]
                val dt = Instant.ofEpochSecond(curFrame.timeEpochSec).atZone(ZoneId.systemDefault())
                val timeLbl = "%02d:%02d".format(dt.hour, dt.minute) + if (curFrame.isNowcast) " (Dự báo)" else ""

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF53CCF8))
                            .clickable { isPlaying = !isPlaying },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Phát/Dừng",
                            tint = Color(0xFF0A1931),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Slider(
                        value = frameIndex.toFloat(),
                        onValueChange = {
                            isPlaying = false
                            frameIndex = it.roundToInt().coerceIn(0, frames.lastIndex)
                        },
                        valueRange = 0f..(frames.lastIndex.coerceAtLeast(1)).toFloat(),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8)),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = timeLbl,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Rain Intensity Color Legend
            RainIntensityLegend()
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0C1628))
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Radar mưa • $locationName", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        RadarMiniIconBtn(onClick = { showFullscreen = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }

                    RadarViewport(
                        bundle = bundle,
                        frameIndex = frameIndex,
                        isLoading = isLoading,
                        errorMsg = errorMsg,
                        zoom = zoom,
                        onZoomIn = { if (zoom < 9) zoom++ },
                        onZoomOut = { if (zoom > 6) zoom-- },
                        onRetry = { reloadNonce++ },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    val frames = bundle?.frames ?: emptyList()
                    if (frames.isNotEmpty()) {
                        val cur = frames[frameIndex.coerceIn(0, frames.lastIndex)]
                        val dt = Instant.ofEpochSecond(cur.timeEpochSec).atZone(ZoneId.systemDefault())
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF53CCF8))
                                    .clickable { isPlaying = !isPlaying },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF0A1931)
                                )
                            }
                            Slider(
                                value = frameIndex.toFloat(),
                                onValueChange = {
                                    isPlaying = false
                                    frameIndex = it.roundToInt().coerceIn(0, frames.lastIndex)
                                },
                                valueRange = 0f..(frames.lastIndex.coerceAtLeast(1)).toFloat(),
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF53CCF8)),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "%02d:%02d".format(dt.hour, dt.minute),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    RainIntensityLegend()
                }
            }
        }
    }
}

@Composable
private fun RadarViewport(
    bundle: NativeRadarBundle?,
    frameIndex: Int,
    isLoading: Boolean,
    errorMsg: String?,
    zoom: Int,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF10203A))
    ) {
        if (bundle != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width
                val ch = size.height
                val side = maxOf(cw, ch) * 1.15f

                // Center the user's exact lat/lon coordinate in the viewport
                val drawLeft = (cw / 2f) - bundle.centerNormX * side
                val drawTop = (ch / 2f) - bundle.centerNormY * side
                val dstOffset = IntOffset(drawLeft.roundToInt(), drawTop.roundToInt())
                val dstSize = IntSize(side.roundToInt(), side.roundToInt())

                drawImage(image = bundle.baseMap, dstOffset = dstOffset, dstSize = dstSize)

                val overlay = bundle.radarOverlays.getOrNull(frameIndex)
                if (overlay != null) {
                    drawImage(image = overlay, dstOffset = dstOffset, dstSize = dstSize, alpha = 0.72f)
                }

                // Glowing blue user location pin right at center
                val center = Offset(cw / 2f, ch / 2f)
                drawCircle(color = Color(0x5553CCF8), radius = 16.dp.toPx(), center = center)
                drawCircle(color = Color.White, radius = 6.5.dp.toPx(), center = center)
                drawCircle(color = Color(0xFF1D9BF0), radius = 4.5.dp.toPx(), center = center)
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x550A1426)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF53CCF8), strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
            }
        } else if (errorMsg != null && bundle == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onRetry)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(errorMsg, color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp)
            }
        }

        // Zoom + / - Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RadarMiniIconBtn(onClick = onZoomIn, enabled = zoom < 9) {
                Icon(Icons.Rounded.Add, contentDescription = "Phóng to", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            RadarMiniIconBtn(onClick = onZoomOut, enabled = zoom > 6) {
                Icon(Icons.Rounded.Remove, contentDescription = "Thu nhỏ", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RadarMiniIconBtn(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color(0xA60F1C34))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun RainIntensityLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Nhỏ", color = Color.White.copy(alpha = 0.72f), fontSize = 10.5.sp)
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF60D5FF),
                            Color(0xFF34D399),
                            Color(0xFFFACC15),
                            Color(0xFFFB923C),
                            Color(0xFFEF4444)
                        )
                    )
                )
        )
        Spacer(Modifier.width(8.dp))
        Text("Mưa to / Dông", color = Color.White.copy(alpha = 0.72f), fontSize = 10.5.sp)
    }
}
