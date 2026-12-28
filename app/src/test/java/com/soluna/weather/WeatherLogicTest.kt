package com.soluna.weather

import com.google.gson.Gson
import com.soluna.weather.data.model.AirQualityData
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.data.model.SolunaBackupPayload
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.data.remote.WeatherApiClient
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class WeatherLogicTest {

    private val api = WeatherApiClient()
    private val air = AirQualityData(96, 33.0, 50.0)

    /** Dựng phản hồi giống Open-Meteo: giờ địa phương của địa điểm, bắt đầu từ hôm qua. */
    private fun forecast(now: Instant, offsetHours: Int, rain: (LocalDateTime) -> Int = { 10 }): WeatherSnapshot {
        val local = now.atOffset(ZoneOffset.ofHours(offsetHours)).toLocalDateTime()
        val start = local.toLocalDate().minusDays(1)
        val hours = (0 until 24 * 11).map { start.atStartOfDay().plusHours(it.toLong()) }
        val days = (0 until 11).map { start.plusDays(it.toLong()) }
        fun <T> List<T>.json(f: (T) -> Any) = joinToString(",", "[", "]") { f(it).toString() }
        val body = """
            {"utc_offset_seconds": ${offsetHours * 3600},
             "current": {"temperature_2m": 19.4, "relative_humidity_2m": 72, "apparent_temperature": 18.1, "is_day": 1,
               "weather_code": 3, "wind_speed_10m": 9.0, "wind_direction_10m": 45, "wind_gusts_10m": 20.5, "dew_point_2m": 14.2,
               "visibility": 9000.0, "pressure_msl": 1018.2, "cloud_cover": 90},
             "hourly": {"time": ${hours.json { "\"$it\"" }}, "temperature_2m": ${hours.json { it.hour + it.toLocalDate().dayOfYear * 0.0 }},
               "precipitation_probability": ${hours.json { rain(it) }}, "weather_code": ${hours.json { 3 }}, "is_day": ${hours.json { 1 }}},
             "daily": {"time": ${days.json { "\"$it\"" }}, "weather_code": ${days.json { 3 }}, "temperature_2m_max": ${days.json { 23.0 }},
               "temperature_2m_min": ${days.json { 15.0 }}, "sunrise": ${days.json { "\"${it}T06:32\"" }}, "sunset": ${days.json { "\"${it}T17:22\"" }},
               "precipitation_probability_max": [${days.joinToString(",") { "null" }}]}}
        """.trimIndent()
        return api.parseForecast(body, SavedLocation("x", "Nơi thử", "", 1.0, 2.0), air, now)
    }

    @Test
    fun `gio lay theo mui gio cua dia diem, khong theo may`() {
        val now = Instant.parse("2026-12-28T03:44:00Z")
        val hanoi = forecast(now, 7)
        val newYork = forecast(now, -5)
        // Phần tử thứ hai là giờ đang diễn ra (phần tử đầu là giờ trước đó)
        assertEquals("10:00", WeatherAnalyzer.nextHourlyItems(hanoi, 1, now).first().hourLabel)
        assertEquals("22:00", WeatherAnalyzer.nextHourlyItems(newYork, 1, now).first().hourLabel)
        assertEquals("2026-12-28", hanoi.daily7d.first().dateIso)
        assertEquals("2026-12-27", newYork.daily7d.first().dateIso)
        assertEquals("Hôm nay", newYork.daily7d.first().dayLabel)
        assertEquals(10, hanoi.daily7d.size)
        assertEquals(10.0, hanoi.yesterdaySameHourTemp!!, 0.01)
        assertEquals(22.0, newYork.yesterdaySameHourTemp!!, 0.01)
    }

    @Test
    fun `du lieu cu duoc cuon sang ngay moi`() {
        val fetched = Instant.parse("2026-12-28T14:00:00Z") // 21h tại Hà Nội
        val snapshot = forecast(fetched, 7)
        val nextMorning = Instant.parse("2026-12-29T00:10:00Z") // 7h10 sáng hôm sau
        val live = WeatherAnalyzer.resolveLiveSnapshot(snapshot, nextMorning)
        assertEquals("2026-12-29", live.daily7d.first().dateIso)
        assertEquals("Hôm nay", live.daily7d.first().dayLabel)
        assertEquals("2026-12-29T06:32", live.sunriseIso)
        assertEquals(7.0, live.currentTemp, 0.01)
        // Quá xa dự báo đã lưu thì giữ nguyên, không lấy giờ cuối cùng làm hiện tại
        val muchLater = WeatherAnalyzer.resolveLiveSnapshot(snapshot, Instant.parse("2027-02-01T00:00:00Z"))
        assertEquals(snapshot.currentTemp, muchLater.currentTemp, 0.01)
    }

    @Test
    fun `gio ra duong da qua thi chuyen sang ngay mai`() {
        val now = Instant.parse("2026-12-28T03:44:00Z") // 10h44
        val snapshot = forecast(now, 7) { if (it.hour == 7 || it.hour == 8) 80 else 5 }
        val (morning, evening) = WeatherAnalyzer.buildCommuteAdvices(snapshot, SolunaSettings(), now)
        assertTrue(morning.isTomorrow)
        assertEquals(80, morning.rainProbability)
        assertTrue(morning.isWarning)
        assertFalse(evening.isTomorrow)
        assertEquals(5, evening.rainProbability)
    }

    @Test
    fun `khong bia so lieu khong khi`() {
        assertNull(api.parseWaqi("""{"status":"error","data":"Invalid key"}"""))
        assertNull(api.parseWaqi("""{"status":"ok","data":{"aqi":"-","iaqi":{}}}"""))
        assertNull(api.parseOpenMeteoAir("""{"current":{"us_aqi":null}}"""))
        val station = api.parseWaqi("""{"status":"ok","data":{"aqi":150,"iaqi":{"pm25":{"v":150}}}}""")!!
        assertEquals(150, station.usAqi)
        assertEquals(55.4, station.pm25, 0.1)
        assertEquals("--", AirQualityData.Unavailable.aqiText())
        assertNull(AirQualityData.Unavailable.pm25Text())
    }

    @Test
    fun `gio yen lang qua nua dem`() {
        val s = SolunaSettings(quietStartHour = 23, quietEndHour = 5)
        assertTrue(WeatherAnalyzer.isQuietHoursNow(s, LocalDateTime.of(2026, 1, 1, 23, 30)))
        assertTrue(WeatherAnalyzer.isQuietHoursNow(s, LocalDateTime.of(2026, 1, 1, 4, 59)))
        assertFalse(WeatherAnalyzer.isQuietHoursNow(s, LocalDateTime.of(2026, 1, 1, 5, 0)))
    }

    @Test
    fun `huong gio`() {
        assertEquals("Bắc", WeatherAnalyzer.windDirectionLabel(350))
        assertEquals("Đông Bắc", WeatherAnalyzer.windDirectionLabel(45))
        assertEquals("Tây Nam", WeatherAnalyzer.windDirectionLabel(225))
    }

    @Test
    fun `doc duoc ban sao luu va so lieu cua phien ban cu`() {
        val gson = Gson()
        val oldBackup = """{"version":13,"exportedAtMillis":1,"settings":{"activeLocationIndex":0,"rainAlertThreshold":65,
            "lunarEvents":[{"id":"a","title":"Giỗ ông","lunarDay":15,"lunarMonth":11,"remindDaysBefore":3,"note":""}],
            "solarEvents":[{"id":"b","title":"Sinh nhật","day":2,"month":1,"year":2026,"isYearlyRecurring":true,"isAllDay":true,"hour":9,"minute":0,"remindDaysBefore":3,"note":""}]}}"""
        val settings = gson.fromJson(oldBackup, SolunaBackupPayload::class.java).settings!!
        assertTrue(settings.isEventReminderEnabled())
        assertEquals(7, settings.safeReminderHour())
        assertEquals("YEARLY", settings.safeSolarEvents().first().effectiveRecurrence())
        assertEquals(1, LunarCalendarEngine.findUpcomingLunarEvents(LocalDate.of(2026, 12, 20), settings.safeLunarEvents(), 10).size)
        assertNull(gson.fromJson("{}", SolunaBackupPayload::class.java).settings)

        val now = Instant.parse("2026-12-28T03:44:00Z")
        val oldCache = gson.toJson(forecast(now, 7)).replace(Regex(",\"utcOffsetSeconds\":\\d+"), "")
        val restored = gson.fromJson(oldCache, WeatherSnapshot::class.java)
        assertNull(restored.utcOffsetSeconds)
        assertEquals(java.time.ZoneId.systemDefault(), restored.zone())
    }

    @Test
    fun `ghep ket qua dong bo khong ghi de su kien vua them`() {
        val a = SolarEvent("a", "Cũ", 1, 1)
        val justAdded = SolarEvent("b", "Vừa thêm", 2, 2)
        val merged = SolunaSettings(solarEvents = listOf(a, justAdded)).mergeSolarEvents(listOf(a.copy(title = "Mới")))
        assertEquals(listOf("Mới", "Vừa thêm"), merged.safeSolarEvents().map { it.title })
    }
}
