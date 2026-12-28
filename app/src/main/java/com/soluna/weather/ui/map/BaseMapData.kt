package com.soluna.weather.ui.map

import android.content.Context
import com.soluna.weather.R
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.lang.ref.SoftReference
import java.util.zip.GZIPInputStream

/**
 * Bản đồ nền nằm sẵn trong app (Natural Earth và GeoNames, xem thư mục licenses).
 *
 * Trước đây bản đồ lấy ảnh từ máy chủ CARTO. Máy chủ này nay đòi khoá API và trả về ảnh
 * "API KEY REQUIRED" thay cho bản đồ. Bản đồ nhúng không cần khoá, hiện ngay và dùng được khi mất mạng.
 *
 * Thế giới được chia thành lưới [GRID] × [GRID] ô theo phép chiếu Web Mercator. Toạ độ là số nguyên từ 0 tới [units].
 */
internal class BaseMapData private constructor(
    private val raw: ByteArray,
    val units: Int,
    private val offsets: IntArray,
    val places: List<Place>
) {
    /** [rank] nhỏ là quan trọng hơn. */
    class Line(val type: Int, val rank: Int, val points: IntArray)

    /** Các vòng đất và hồ (tô theo luật chẵn lẻ), cùng những đường nằm trong một ô. */
    class Cell(val land: List<IntArray>, val lakes: List<IntArray>, val lines: List<Line>)

    class Place(val x: Int, val y: Int, val minZoom: Float, val kind: Int, val name: String)

    private val decoded = HashMap<Int, Cell>()

    fun cell(column: Int, row: Int): Cell? {
        if (column !in 0 until GRID || row !in 0 until GRID) return null
        val key = row * GRID + column
        val offset = offsets[key]
        if (offset < 0) return null
        synchronized(decoded) {
            decoded[key]?.let { return it }
            // Người dùng xem nhiều vùng xa nhau thì bỏ bớt, dựng lại một ô chỉ mất chưa tới một mili giây
            if (decoded.size > 260) decoded.clear()
            return decode(offset).also { decoded[key] = it }
        }
    }

    private fun decode(offset: Int): Cell {
        val r = Reader(raw, offset)
        val land = List(r.varint()) { r.points() }
        val lakes = List(r.varint()) { r.points() }
        val lines = List(r.varint()) {
            val head = r.byte()
            Line(head shr 4, head and 15, r.points())
        }
        return Cell(land, lakes, lines)
    }

    private class Reader(val b: ByteArray, var p: Int) {
        fun byte(): Int = b[p++].toInt() and 255

        fun varint(): Int {
            var shift = 0
            var out = 0
            while (true) {
                val v = byte()
                out = out or ((v and 127) shl shift)
                if (v < 128) return out
                shift += 7
            }
        }

        private fun signed(): Int = varint().let { (it ushr 1) xor -(it and 1) }

        fun int(): Int = (byte() shl 24) or (byte() shl 16) or (byte() shl 8) or byte()

        fun points(): IntArray {
            val out = IntArray(varint() * 2)
            var x = 0
            var y = 0
            for (i in out.indices step 2) {
                x += signed()
                y += signed()
                out[i] = x
                out[i + 1] = y
            }
            return out
        }

        fun text(): String {
            val n = varint()
            return String(b, p, n, Charsets.UTF_8).also { p += n }
        }
    }

    companion object {
        const val GRID = 64

        const val RIVER = 0
        const val BORDER = 1
        const val PROVINCE = 2
        const val ROAD = 3

        const val CAPITAL = 0
        const val CITY = 1
        const val TOWN = 2
        const val COUNTRY = 3
        const val SEA = 4
        const val ISLAND = 5

        private var shared = SoftReference<BaseMapData>(null)

        /** Đọc từ tài nguyên của app; gọi ngoài luồng giao diện. */
        @Synchronized
        fun get(context: Context): BaseMapData =
            shared.get() ?: parse(context.resources.openRawResource(R.raw.basemap)).also { shared = SoftReference(it) }

        fun parse(stream: InputStream): BaseMapData {
            val raw = stream.use { source -> GZIPInputStream(source).use { it.readBytes() } }
            val head = DataInputStream(ByteArrayInputStream(raw))
            val magic = ByteArray(4).also { head.readFully(it) }
            require(String(magic, Charsets.US_ASCII) == "SMAP" && head.readUnsignedByte() == 1) { "Tệp bản đồ không đúng định dạng" }
            val units = head.readInt()
            val count = head.readInt()
            val offsets = IntArray(GRID * GRID) { -1 }
            var at = 4 + 1 + 4 + 4 + count * 6
            repeat(count) {
                val column = head.readUnsignedByte()
                val row = head.readUnsignedByte()
                offsets[row * GRID + column] = at
                at += head.readInt()
            }
            val r = Reader(raw, at)
            val places = List(r.int()) {
                Place(x = r.int(), y = r.int(), minZoom = r.byte() / 10f, kind = r.byte(), name = r.text())
            }
            return BaseMapData(raw, units, offsets, places)
        }
    }
}
