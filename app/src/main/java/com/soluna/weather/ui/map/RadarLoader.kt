package com.soluna.weather.ui.map

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.gson.JsonParser
import com.soluna.weather.data.remote.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException
import kotlin.math.floor
import kotlin.math.roundToInt

internal data class RadarFrame(val epochSec: Long, val path: String)

internal class RadarTimeline(val host: String, val frames: List<RadarFrame>, val loadedAtMillis: Long)

/** Ảnh mưa của một khung giờ và vùng bản đồ mà nó phủ. */
internal class RadarOverlay(val image: ImageBitmap, val region: MapRegion)

internal object RadarLoader {
    /** Từ 1/1/2026 RainViewer chỉ còn phục vụ tới zoom 7, bảng màu số 2, không còn khung dự báo. */
    private const val MAX_TILE_ZOOM = 7
    private const val TILE = 512
    private const val MAX_FRAMES = 7
    private const val KEEP_MS = 4 * 60 * 1000L

    @Volatile
    private var latest: RadarTimeline? = null

    private val tileCache = object : LruCache<String, Bitmap>(28 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    /** Danh sách khung giờ radar; còn mới thì dùng lại, đỡ hỏi máy chủ mỗi lần cuộn qua thẻ. */
    suspend fun timeline(force: Boolean = false): RadarTimeline = withContext(Dispatchers.IO) {
        latest?.takeIf { !force && System.currentTimeMillis() - it.loadedAtMillis < KEEP_MS }?.let { return@withContext it }
        val body = download("https://api.rainviewer.com/public/weather-maps.json")
        parseTimeline(String(body, Charsets.UTF_8), System.currentTimeMillis()).also { latest = it }
    }

    internal fun parseTimeline(body: String, now: Long): RadarTimeline {
        val root = JsonParser.parseString(body).asJsonObject
        val frames = root.getAsJsonObject("radar")?.getAsJsonArray("past")
            ?.map { it.asJsonObject }
            ?.map { RadarFrame(it.get("time").asLong, it.get("path").asString) }
            .orEmpty()
        if (frames.isEmpty()) throw IOException("Máy chủ chưa có khung radar nào")
        return RadarTimeline(root.get("host")?.asString ?: "https://tilecache.rainviewer.com", frames.takeLast(MAX_FRAMES), now)
    }

    /** Mức zoom của ô ảnh: ô 512 điểm ở mức z-1 nét ngang ô 256 điểm ở mức z mà chỉ tốn một phần tư số lần tải. */
    internal fun tileZoom(cameraZoom: Float): Int = (cameraZoom.roundToInt() - 1).coerceIn(2, MAX_TILE_ZOOM)

    /** Các ô (cột, hàng) ở mức [zoom] cần để phủ kín [region]. Cột có thể vượt biên khi qua kinh tuyến 180. */
    internal fun tilesFor(region: MapRegion, zoom: Int): List<Pair<Int, Int>> {
        val n = 1 shl zoom
        val rows = floor(region.top * n).toInt().coerceAtLeast(0)..floor(region.bottom * n).toInt().coerceAtMost(n - 1)
        val columns = floor(region.left * n).toInt()..floor(region.right * n).toInt()
        return rows.flatMap { y -> columns.map { x -> x to y } }
    }

    /** Ghép các ô mưa của một khung giờ. Trả về null khi không tải được ô nào. */
    suspend fun overlay(timeline: RadarTimeline, frame: RadarFrame, region: MapRegion, cameraZoom: Float): RadarOverlay? = coroutineScope {
        val z = tileZoom(cameraZoom)
        val n = 1 shl z
        val tiles = tilesFor(region, z).map { (x, y) ->
            async(Dispatchers.IO) {
                tile("${timeline.host}${frame.path}/$TILE/$z/${Math.floorMod(x, n)}/$y/2/1_1.png")?.let { Triple(x, y, it) }
            }
        }.awaitAll().filterNotNull()
        if (tiles.isEmpty()) return@coroutineScope null

        withContext(Dispatchers.Default) {
            val pxPerWorld = n.toDouble() * TILE
            val scale = minOf(1.0, MAX_SIDE / (maxOf(region.width, region.height) * pxPerWorld))
            val width = (region.width * pxPerWorld * scale).roundToInt().coerceAtLeast(1)
            val height = (region.height * pxPerWorld * scale).roundToInt().coerceAtLeast(1)
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val side = (TILE * scale).toFloat()
            for ((x, y, bitmap) in tiles) {
                val left = ((x - region.left * n) * TILE * scale).toFloat()
                val top = ((y - region.top * n) * TILE * scale).toFloat()
                canvas.drawBitmap(bitmap, null, RectF(left, top, left + side, top + side), paint)
            }
            RadarOverlay(out.asImageBitmap(), region)
        }
    }

    /** Ảnh vùng phủ: trong suốt là có radar, đen là không có. Không tải được thì coi như có. */
    suspend fun isCovered(timeline: RadarTimeline, lat: Double, lon: Double): Boolean = withContext(Dispatchers.IO) {
        val z = 6
        val at = WorldPoint.of(lat, lon)
        val fx = at.x * (1 shl z)
        val fy = at.y * (1 shl z)
        val bmp = tile("${timeline.host}/v2/coverage/0/256/$z/${floor(fx).toInt()}/${floor(fy).toInt()}/0/0_0.png") ?: return@withContext true
        val px = ((fx - floor(fx)) * bmp.width).toInt().coerceIn(0, bmp.width - 1)
        val py = ((fy - floor(fy)) * bmp.height).toInt().coerceIn(0, bmp.height - 1)
        android.graphics.Color.alpha(bmp.getPixel(px, py)) < 40
    }

    private fun download(url: String): ByteArray {
        val request = Request.Builder().url(url).header("User-Agent", HttpClient.USER_AGENT).build()
        return HttpClient.shared.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.bytes() ?: throw IOException("Phản hồi rỗng")
        }
    }

    private fun tile(url: String): Bitmap? {
        tileCache.get(url)?.let { return it }
        val bytes = runCatching { download(url) }.getOrNull() ?: return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { tileCache.put(url, it) }
    }

    private const val MAX_SIDE = 1100.0
}
