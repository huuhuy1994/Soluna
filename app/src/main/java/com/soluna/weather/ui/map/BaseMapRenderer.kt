package com.soluna.weather.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.ui.theme.BeVietnamPro
import kotlin.math.abs
import kotlin.math.floor

/** Ảnh bản đồ đã vẽ và đúng vùng nó phủ. */
internal class MapLayer(val image: ImageBitmap, val region: MapRegion, val zoom: Float)

/** Vẽ [BaseMapData] thành ảnh, theo màu nền trời đêm của app để vệt mưa nổi rõ. */
internal object BaseMapRenderer {

    val Sea = Color(0xFF0E1B36)
    private val Land = Color(0xFF22345A)
    private val Coast = Color(0xFF6C8AC0)
    private val River = Color(0xFF3A5C97)
    private val Border = Color(0xFFC3D3F2)
    private val Province = Color(0xFF8FA6D8)
    private val Road = Color(0xFF7B8CB4)

    fun render(
        data: BaseMapData,
        region: MapRegion,
        widthPx: Int,
        heightPx: Int,
        zoom: Float,
        density: Density,
        measurer: TextMeasurer
    ): MapLayer {
        val image = ImageBitmap(widthPx, heightPx)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(widthPx.toFloat(), heightPx.toFloat())) {
            drawRect(Sea)
            val projection = Projection(data, region, size)
            drawGround(projection, zoom)
            drawLabels(projection, zoom, measurer)
        }
        return MapLayer(image, region, zoom)
    }

    /** Đổi toạ độ nguyên của dữ liệu ra điểm ảnh, và gom các ô nhìn thấy. */
    private class Projection(val data: BaseMapData, val region: MapRegion, val size: Size) {
        val scale = size.width / region.width / data.units
        val cellUnits = data.units / BaseMapData.GRID

        fun px(x: Int, shift: Long): Float = ((x + shift - region.left * data.units) * scale).toFloat()
        fun py(y: Int): Float = ((y - region.top * data.units) * scale).toFloat()

        /** Gọi [block] cho từng ô trong vùng; `shift` khác 0 khi ô nằm bên kia kinh tuyến 180. */
        inline fun eachCell(block: (cell: BaseMapData.Cell, column: Int, row: Int, shift: Long) -> Unit) {
            val g = BaseMapData.GRID
            for (row in floor(region.top * g).toInt().coerceAtLeast(0)..floor(region.bottom * g).toInt().coerceAtMost(g - 1)) {
                for (c in floor(region.left * g).toInt()..floor(region.right * g).toInt()) {
                    val column = Math.floorMod(c, g)
                    val cell = data.cell(column, row) ?: continue
                    block(cell, column, row, Math.floorDiv(c, g).toLong() * data.units)
                }
            }
        }

        fun addRing(path: Path, ring: IntArray, shift: Long) {
            var lastX = px(ring[0], shift)
            var lastY = py(ring[1])
            path.moveTo(lastX, lastY)
            for (i in 2 until ring.size step 2) {
                val x = px(ring[i], shift)
                val y = py(ring[i + 1])
                if (abs(x - lastX) + abs(y - lastY) < MIN_STEP) continue
                path.lineTo(x, y)
                lastX = x
                lastY = y
            }
            path.close()
        }

        /** Đường bờ biển: đi theo vòng đất nhưng bỏ những cạnh chỉ do cắt ô mà có. */
        fun addShore(path: Path, ring: IntArray, column: Int, row: Int, shift: Long) {
            val x0 = column * cellUnits
            val x1 = x0 + cellUnits
            val y0 = row * cellUnits
            val y1 = y0 + cellUnits
            fun isCut(i: Int, j: Int): Boolean =
                (ring[i] == ring[j] && (ring[i] == x0 || ring[i] == x1)) ||
                    (ring[i + 1] == ring[j + 1] && (ring[i + 1] == y0 || ring[i + 1] == y1))

            val n = ring.size
            var penDown = false
            var lastX = 0f
            var lastY = 0f
            for (k in 0 until n step 2) {
                val next = (k + 2) % n
                if (isCut(k, next)) {
                    // Nét đang vẽ phải chạm đúng mép ô, nếu không ô bên cạnh sẽ hở một chút
                    if (penDown) path.lineTo(px(ring[k], shift), py(ring[k + 1]))
                    penDown = false
                    continue
                }
                if (!penDown) {
                    lastX = px(ring[k], shift)
                    lastY = py(ring[k + 1])
                    path.moveTo(lastX, lastY)
                    penDown = true
                }
                val x = px(ring[next], shift)
                val y = py(ring[next + 1])
                if (abs(x - lastX) + abs(y - lastY) < MIN_STEP && next != 0) continue
                path.lineTo(x, y)
                lastX = x
                lastY = y
            }
        }

        fun addLine(path: Path, points: IntArray, shift: Long) {
            var lastX = px(points[0], shift)
            var lastY = py(points[1])
            path.moveTo(lastX, lastY)
            for (i in 2 until points.size step 2) {
                val x = px(points[i], shift)
                val y = py(points[i + 1])
                if (abs(x - lastX) + abs(y - lastY) < MIN_STEP && i < points.size - 2) continue
                path.lineTo(x, y)
                lastX = x
                lastY = y
            }
        }
    }

    private fun DrawScope.drawGround(p: Projection, zoom: Float) {
        val land = Path().apply { fillType = PathFillType.EvenOdd }
        val lakes = Path().apply { fillType = PathFillType.EvenOdd }
        val shore = Path()
        val lakeShore = Path()
        val rivers = Path()
        val bigRivers = Path()
        val borders = Path()
        val provinces = Path()
        val roads = Path()
        val bigRoads = Path()
        val riverRank = zoom + 1.5f
        val roadRank = zoom + 0.6f

        p.eachCell { cell, column, row, shift ->
            cell.land.forEach { p.addRing(land, it, shift); p.addShore(shore, it, column, row, shift) }
            cell.lakes.forEach { p.addRing(lakes, it, shift); p.addShore(lakeShore, it, column, row, shift) }
            cell.lines.forEach { line ->
                when (line.type) {
                    BaseMapData.RIVER -> if (line.rank <= riverRank) p.addLine(if (line.rank <= 5) bigRivers else rivers, line.points, shift)
                    BaseMapData.BORDER -> p.addLine(borders, line.points, shift)
                    // Địa giới tỉnh của Việt Nam mang hạng 0, của các nước khác hạng 1 và chỉ hiện khi đã phóng gần
                    BaseMapData.PROVINCE -> if (line.rank == 0 && zoom >= 5.4f || zoom >= 6.6f) p.addLine(provinces, line.points, shift)
                    BaseMapData.ROAD -> if (zoom >= 5.6f && line.rank <= roadRank) p.addLine(if (line.rank <= 5) bigRoads else roads, line.points, shift)
                }
            }
        }

        fun stroke(width: Float, effect: PathEffect? = null) =
            Stroke(width.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)

        drawPath(land, Land)
        // Viền cùng màu đất che khe hở li ti giữa hai ô liền nhau
        drawPath(land, Land, style = stroke(0.6f))
        drawPath(lakes, Sea)
        drawPath(rivers, River, alpha = 0.75f, style = stroke(0.6f))
        drawPath(bigRivers, River, style = stroke(1.1f))
        drawPath(provinces, Province, alpha = 0.62f, style = stroke(0.8f, PathEffect.dashPathEffect(floatArrayOf(1.2.dp.toPx(), 2.6.dp.toPx()))))
        drawPath(roads, Road, alpha = 0.34f, style = stroke(0.7f))
        drawPath(bigRoads, Road, alpha = 0.60f, style = stroke(1.0f))
        drawPath(lakeShore, Coast, alpha = 0.5f, style = stroke(0.6f))
        drawPath(shore, Coast, style = stroke(0.9f))
        drawPath(borders, Border, alpha = 0.75f, style = stroke(1.1f, PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.2.dp.toPx()))))
    }

    private fun DrawScope.drawLabels(p: Projection, zoom: Float, measurer: TextMeasurer) {
        val halo = Shadow(Color(0xF0081126), Offset.Zero, 3.dp.toPx())
        fun style(sizeSp: Float, weight: FontWeight, color: Color, spacing: Float = 0f) = TextStyle(
            fontFamily = BeVietnamPro, fontSize = sizeSp.sp, fontWeight = weight, color = color,
            letterSpacing = spacing.sp, shadow = halo
        )

        val capital = style(13f, FontWeight.Bold, Color.White)
        val city = style(11.5f, FontWeight.SemiBold, Color(0xFFEAF0FF))
        val town = style(10f, FontWeight.Medium, Color(0xFFB9C7E6))
        val country = style(12f, FontWeight.SemiBold, Color(0xFF9FB3DD), 1.6f)
        val sea = style(11.5f, FontWeight.Medium, Color(0xFF7F9BD2), 1.2f)

        val taken = ArrayList<Rect>()
        var shown = 0
        for (place in p.data.places) {
            // Danh sách đã xếp theo độ quan trọng, nên gặp chữ đè nhau thì tên nhỏ hơn bị bỏ
            if (place.minZoom > zoom + 0.35f || shown >= MAX_LABELS) break
            if (place.kind == BaseMapData.COUNTRY && zoom > 7.2f) continue
            val shift = when {
                place.x / p.data.units.toDouble() < p.region.left -> p.data.units.toLong()
                place.x / p.data.units.toDouble() > p.region.right -> -p.data.units.toLong()
                else -> 0L
            }
            val x = p.px(place.x, shift)
            val y = p.py(place.y)
            if (x < -40f || y < -20f || x > size.width + 40f || y > size.height + 20f) continue

            val isPoint = place.kind <= BaseMapData.TOWN
            val text = measurer.measure(
                place.name,
                when (place.kind) {
                    BaseMapData.CAPITAL -> capital
                    BaseMapData.CITY -> city
                    BaseMapData.COUNTRY -> country
                    BaseMapData.SEA, BaseMapData.ISLAND -> sea
                    else -> town
                },
                maxLines = 1, softWrap = false
            )
            val w = text.size.width.toFloat()
            val h = text.size.height.toFloat()
            val gap = 6.dp.toPx()
            // Tên thành phố đặt bên phải chấm; chật thì thử bên trái
            val options = if (isPoint) listOf(Offset(x + gap, y - h / 2), Offset(x - gap - w, y - h / 2))
            else listOf(Offset(x - w / 2, y - h / 2))
            val at = options.firstOrNull { o ->
                val box = Rect(minOf(o.x, x - gap / 2) - 2f, o.y, maxOf(o.x + w, x + gap / 2) + 2f, o.y + h)
                taken.none { it.overlaps(box) }
            } ?: continue
            taken += Rect(minOf(at.x, x - gap / 2) - 2f, at.y, maxOf(at.x + w, x + gap / 2) + 2f, at.y + h)
            shown++

            if (isPoint) {
                val r = (if (place.kind == BaseMapData.CAPITAL) 3.4f else if (place.kind == BaseMapData.CITY) 2.6f else 1.8f).dp.toPx()
                drawCircle(Color(0xFF081126), r + 1.dp.toPx(), Offset(x, y))
                drawCircle(if (place.kind == BaseMapData.TOWN) Color(0xFFB9C7E6) else Color.White, r, Offset(x, y))
            }
            drawText(text, topLeft = at)
        }
    }

    /** Hai điểm gần nhau hơn chừng này (điểm ảnh) thì gộp lại, mắt không phân biệt được. */
    private const val MIN_STEP = 0.9f
    private const val MAX_LABELS = 90
}
