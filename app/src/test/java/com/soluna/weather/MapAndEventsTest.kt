package com.soluna.weather

import androidx.compose.ui.geometry.Offset
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.domain.EventTidy
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.ui.map.BaseMapData
import com.soluna.weather.ui.map.MapCamera
import com.soluna.weather.ui.map.MapRegion
import com.soluna.weather.ui.map.RadarLoader
import com.soluna.weather.ui.map.WorldPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import kotlin.math.abs

class MapAndEventsTest {

    private val map: BaseMapData by lazy {
        val file = listOf("src/main/res/raw/basemap.bin", "app/src/main/res/raw/basemap.bin").map(::File).first { it.exists() }
        BaseMapData.parse(file.inputStream())
    }

    private fun place(name: String) = map.places.first { it.name == name }

    @Test
    fun mapHasVietnamesePlacesAtRightSpot() {
        for ((name, lat, lon) in listOf(
            Triple("Hà Nội", 21.03, 105.85), Triple("TP. Hồ Chí Minh", 10.78, 106.70), Triple("Đà Nẵng", 16.07, 108.22),
            Triple("Cần Thơ", 10.03, 105.78), Triple("Điện Biên Phủ", 21.39, 103.02), Triple("Phú Quốc", 10.2, 103.96)
        )) {
            val p = place(name)
            val expected = WorldPoint.of(lat, lon)
            assertTrue(name, abs(p.x / map.units.toDouble() - expected.x) < 0.0006 && abs(p.y / map.units.toDouble() - expected.y) < 0.0006)
        }
        assertNotNull(map.places.firstOrNull { it.name == "QĐ. Hoàng Sa" })
        assertNotNull(map.places.firstOrNull { it.name == "QĐ. Trường Sa" })
    }

    /** Mọi ô phải giải mã được và điểm của nó phải nằm trong đúng ô đó. */
    @Test
    fun everyMapCellDecodes() {
        val side = map.units / BaseMapData.GRID
        var cells = 0
        for (row in 0 until BaseMapData.GRID) for (column in 0 until BaseMapData.GRID) {
            val cell = map.cell(column, row) ?: continue
            cells++
            for (ring in cell.land + cell.lakes + cell.lines.map { it.points }) {
                for (i in ring.indices step 2) {
                    assertTrue(ring[i] in column * side - 1..(column + 1) * side + 1)
                    assertTrue(ring[i + 1] in row * side - 1..(row + 1) * side + 1)
                }
            }
        }
        assertTrue("chỉ có $cells ô", cells > 1200)
    }

    @Test
    fun pinchKeepsPointUnderFinger() {
        val c = WorldPoint.of(21.0, 105.8)
        val camera = MapCamera(c.x, c.y, 7f)
        val finger = Offset(300f, 1500f)
        fun under(cam: MapCamera, at: Offset): Pair<Double, Double> {
            val world = cam.worldPx(3f)
            return cam.x + (at.x - 540) / world to cam.y + (at.y - 1100) / world
        }
        val before = under(camera, finger)
        val zoomed = camera.transformed(finger, Offset.Zero, 1.7f, 1080, 2200, 3f)
        val after = under(zoomed, finger)
        assertTrue(zoomed.zoom > 7.7f)
        assertEquals(before.first, after.first, 1e-9)
        assertEquals(before.second, after.second, 1e-9)

        val moved = camera.transformed(finger, Offset(120f, -80f), 1f, 1080, 2200, 3f)
        val follow = under(moved, finger + Offset(120f, -80f) - Offset(120f, -80f))
        assertEquals(before.first - 120 / camera.worldPx(3f), follow.first, 1e-9)

        // Kéo mãi không văng khỏi bản đồ
        var cam = camera
        repeat(400) { cam = cam.transformed(finger, Offset(-900f, 900f), 0.9f, 1080, 2200, 3f) }
        assertTrue(cam.x in 0.0..1.0 && cam.y in 0.0..1.0 && cam.zoom >= MapCamera.MIN_ZOOM)
    }

    @Test
    fun radarTilesCoverRegion() {
        val c = WorldPoint.of(21.05, 105.76)
        for (zoom in listOf(4.5f, 6f, 7f, 8.4f, 10f)) {
            val region = MapCamera(c.x, c.y, zoom).region(1080, 2376, 3f, 0.22)
            val z = RadarLoader.tileZoom(zoom)
            val n = 1 shl z
            val tiles = RadarLoader.tilesFor(region, z)
            assertTrue("zoom $zoom cần ${tiles.size} ô", tiles.size <= 20)
            assertTrue(tiles.minOf { it.first } <= region.left * n && tiles.maxOf { it.first } + 1 >= region.right * n)
            assertTrue(tiles.minOf { it.second } <= region.top * n && tiles.maxOf { it.second } + 1 >= region.bottom * n)
        }
        // Sát hai cực vẫn chỉ xin các hàng có thật
        assertTrue(RadarLoader.tilesFor(MapRegion(0.4, -0.1, 0.1, 1.2), 3).all { it.second in 0..7 })
    }

    @Test
    fun radarTimelineIsParsed() {
        val body = """{"version":"2.0","host":"https://h","radar":{"past":[${(1..13).joinToString(",") { """{"time":${it * 600},"path":"/v2/radar/$it"}""" }}],"nowcast":[]}}"""
        val timeline = RadarLoader.parseTimeline(body, 0)
        assertEquals("https://h", timeline.host)
        assertEquals("/v2/radar/13", timeline.frames.last().path)
        assertEquals(7, timeline.frames.size)
    }

    private fun solar(title: String, day: Int, month: Int, year: Int = 2026, note: String = "", google: String? = null, repeat: String = "NONE", remind: Int = 1) =
        SolarEvent(id = "$title$day$month$note$google", title = title, day = day, month = month, year = year, recurrence = repeat, note = note, googleEventId = google, remindDaysBefore = remind)

    @Test
    fun lunarDateLabelsAreRecognised() {
        val day = LocalDate.of(2026, 12, 28) // 20/11 Âm lịch
        for (title in listOf("20/11", " 20/11 ", "20-11", "20/11 ÂL", "20/11 (Âm lịch)", "ngày 20/11", "20/11/2026")) {
            assertTrue(title, EventTidy.isLunarDateLabel(title, day))
        }
        for (title in listOf("21/11", "20/11 họp phụ huynh", "Giỗ ông nội", "", "20", "Quà 20/11")) {
            assertFalse(title, EventTidy.isLunarDateLabel(title, day))
        }
        // Ngày Nhà giáo đặt đúng ngày 20/11 Dương là sự kiện thật
        assertFalse(EventTidy.isLunarDateLabel("20/11", LocalDate.of(2026, 11, 20)))
        assertFalse(EventTidy.isLunarDateLabel(solar("20/11", 28, 12, repeat = "YEARLY")))
    }

    @Test
    fun duplicatesMergeWithoutLosingAnything() {
        val auto = "Đồng bộ từ Lịch Google"
        val events = List(12) { solar("20/11", 28, 12, note = auto) } +
            solar("Khám răng", 5, 1, 2027, note = auto, google = "7") + solar("khám răng ", 5, 1, 2027, note = "Mang phim chụp", remind = 3) +
            solar("Khám răng", 6, 1, 2027) + solar("Sinh nhật mẹ", 12, 1, repeat = "YEARLY")
        val lunar = listOf(LunarEvent("a", "Giỗ ông", 24, 11, 3, ""), LunarEvent("b", "Giỗ ông", 24, 11, 1, "Về quê"), LunarEvent("c", "Giỗ bà", 24, 11, 1))
        val (clean, removed) = EventTidy.merge(SolunaSettings(solarEvents = events, lunarEvents = lunar))
        assertEquals(11 + 1 + 1, removed)
        assertEquals(4, clean.safeSolarEvents().size)
        val dentist = clean.safeSolarEvents().first { it.title.trim().equals("Khám răng", true) && it.day == 5 }
        assertEquals("Mang phim chụp", dentist.note)
        assertEquals("7", dentist.googleEventId)
        assertEquals(3, dentist.remindDaysBefore)
        assertEquals("Về quê", clean.safeLunarEvents().first { it.title == "Giỗ ông" }.note)
        assertEquals(0, EventTidy.merge(clean).second)
        assertEquals(listOf("Khám răng", "Khám răng", "Sinh nhật mẹ"), clean.shownSolarEvents().map { it.title })
    }

    /** Cài đặt của bản 2.0 (đã chọn kính trong, độ đậm 74%) mở bằng bản mới phải thành trong hẳn. */
    @Test
    fun oldCrystalSettingBecomesFullyClear() {
        val old = com.google.gson.Gson().fromJson(
            """{"glassOpacity":0.74,"blurRadius":18,"cornerRadiusDp":28,"glassSurfaceMode":"CRYSTAL","textShadowStrength":0.65,"fontScale":1.0}""",
            WidgetStyleConfig::class.java
        )
        assertEquals(0f, old.safeCrystalTint(), 0f)
        assertTrue(old.glassSurfaceMode!!.isClear)
        assertTrue(GlassSurfaceMode.PURE_FLOATING.isClear)
        assertFalse(GlassSurfaceMode.SMOKED.isClear)
    }
}
