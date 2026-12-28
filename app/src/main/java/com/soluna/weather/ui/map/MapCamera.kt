package com.soluna.weather.ui.map

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

/** Điểm trên bản đồ Web Mercator, mỗi chiều từ 0 tới 1. */
internal data class WorldPoint(val x: Double, val y: Double) {
    companion object {
        fun of(lat: Double, lon: Double): WorldPoint {
            val rad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
            return WorldPoint((lon + 180.0) / 360.0, (1.0 - asinh(tan(rad)) / PI) / 2.0)
        }
    }

    val latitude: Double get() = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y))))
}

/** Một hình chữ nhật trên bản đồ, cùng đơn vị với [WorldPoint]. */
internal data class MapRegion(val left: Double, val top: Double, val width: Double, val height: Double) {
    val right get() = left + width
    val bottom get() = top + height

    fun contains(other: MapRegion): Boolean =
        other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom
}

/** Tâm và độ phóng của khung nhìn. Ở zoom z, cả thế giới rộng 256·2^z dp. */
internal data class MapCamera(val x: Double, val y: Double, val zoom: Float) {

    fun worldPx(density: Float): Double = 256.0 * density * 2.0.pow(zoom.toDouble())

    /** Vùng đang thấy, nới thêm [margin] mỗi bên (tính theo phần của khung nhìn) để kéo nhẹ không lộ mép. */
    fun region(widthPx: Int, heightPx: Int, density: Float, margin: Double = 0.0): MapRegion {
        val world = worldPx(density)
        val w = widthPx / world * (1 + 2 * margin)
        val h = heightPx / world * (1 + 2 * margin)
        return MapRegion(x - w / 2, y - h / 2, w, h)
    }

    /** Kéo và chụm: điểm nằm dưới ngón tay giữ nguyên vị trí trên bản đồ. */
    fun transformed(centroid: Offset, pan: Offset, scale: Float, widthPx: Int, heightPx: Int, density: Float): MapCamera {
        val before = worldPx(density)
        val nextZoom = (zoom + (ln(scale.toDouble()) / ln(2.0)).toFloat()).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val next = copy(zoom = nextZoom)
        val after = next.worldPx(density)
        val fx = centroid.x - widthPx / 2.0
        val fy = centroid.y - heightPx / 2.0
        val wx = x + (fx - pan.x) / before
        val wy = y + (fy - pan.y) / before
        return next.copy(
            // Kéo quá kinh tuyến 180 thì vòng sang phía bên kia
            x = (wx - fx / after).let { it - kotlin.math.floor(it) },
            y = (wy - fy / after).coerceIn(0.05, 0.93)
        )
    }

    /** Độ dài thật (mét) ứng với một điểm ảnh tại tâm khung nhìn. */
    fun metersPerPx(density: Float): Double =
        EARTH_CIRCUMFERENCE * cos(Math.toRadians(WorldPoint(x, y).latitude)) / worldPx(density)

    companion object {
        const val MIN_ZOOM = 4.5f
        const val MAX_ZOOM = 10f
        private const val EARTH_CIRCUMFERENCE = 40_075_016.7
    }
}
