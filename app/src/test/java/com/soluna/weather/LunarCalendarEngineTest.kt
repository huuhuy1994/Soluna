package com.soluna.weather

import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.domain.LunarCalendarEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LunarCalendarEngineTest {

    private fun lunar(date: String) = LunarCalendarEngine.convertSolarToLunar(LocalDate.parse(date))

    @Test
    fun `mung 1 Tet dung voi lich Viet Nam`() {
        // 1968, 1985 và 2007 là các năm Tết Việt Nam khác Trung Quốc vì lệch múi giờ
        val known = listOf(
            "1968-01-29", "1985-01-21", "2000-02-05", "2001-01-24", "2002-02-12", "2003-02-01", "2004-01-22", "2005-02-09",
            "2006-01-29", "2007-02-17", "2008-02-07", "2009-01-26", "2010-02-14", "2011-02-03", "2012-01-23", "2013-02-10",
            "2014-01-31", "2015-02-19", "2016-02-08", "2017-01-28", "2018-02-16", "2019-02-05", "2020-01-25", "2021-02-12",
            "2022-02-01", "2023-01-22", "2024-02-10", "2025-01-29", "2026-02-17", "2027-02-06", "2028-01-26", "2029-02-13", "2030-02-02"
        )
        known.forEach { iso ->
            val l = lunar(iso)
            assertEquals(iso, "1/1/${iso.take(4)}", "${l.day}/${l.month}/${l.year}")
            assertEquals(LocalDate.parse(iso), LunarCalendarEngine.convertLunarToSolar(1, 1, iso.take(4).toInt()))
            assertEquals("Đêm Giao thừa", LunarCalendarEngine.convertSolarToLunar(LocalDate.parse(iso).minusDays(1)).holidayName)
        }
    }

    @Test
    fun `thang nhuan`() {
        mapOf(2020 to 4, 2023 to 2, 2025 to 6, 2028 to 5, 2031 to 3, 2033 to 11).forEach { (year, month) ->
            val found = (1..12).filter { LunarCalendarEngine.convertLunarToSolar(1, it, year, leap = true) != null }
            assertEquals("Năm $year", listOf(month), found)
        }
        assertNull(LunarCalendarEngine.convertLunarToSolar(1, 1, 2026, leap = true))
    }

    @Test
    fun `doi xuoi roi doi nguoc luon ve dung ngay`() {
        var date = LocalDate.of(1901, 1, 1)
        var previous = LunarCalendarEngine.convertSolarToLunar(date)
        while (date.year < 2100) {
            val l = LunarCalendarEngine.convertSolarToLunar(date)
            assertEquals(date, LunarCalendarEngine.convertLunarToSolar(l.day, l.month, l.year, l.isLeapMonth))
            assertTrue("$date ngày ${l.day}", l.day in 1..30)
            date = date.plusDays(1)
            val next = LunarCalendarEngine.convertSolarToLunar(date)
            // Hoặc tăng một ngày, hoặc sang mùng 1 đúng sau ngày cuối tháng
            if (l.isLastDayOfMonth) assertEquals("$date", 1, next.day) else assertEquals("$date", l.day + 1, next.day)
            previous = next
        }
        assertNotNull(previous)
    }

    @Test
    fun `can chi va gio hoang dao`() {
        val l = lunar("2024-02-10")
        assertEquals("Giáp Thìn", l.canChiDay)
        assertEquals("Bính Dần", l.canChiMonth)
        assertEquals("Giáp Thìn", l.canChiYear)
        assertEquals("Tuất", l.clashChi)
        // Tháng Giêng, ngày Thìn: Kim Quỹ Hoàng đạo
        assertEquals("Kim Quỹ", l.dayGod)
        assertTrue(l.isAuspiciousDay)
        val lucky = LunarCalendarEngine.hoursOfDay(l).filter { it.isAuspicious }.map { it.chi }
        assertEquals(listOf("Dần", "Thìn", "Tỵ", "Thân", "Dậu", "Hợi"), lucky)
        assertEquals(0, LunarCalendarEngine.hourIndex(23))
        assertEquals(0, LunarCalendarEngine.hourIndex(0))
        assertEquals(6, LunarCalendarEngine.hourIndex(12))
    }

    @Test
    fun `tiet khi`() {
        assertEquals("Đông Chí", lunar("2026-12-28").solarTerm)
        assertEquals("Xuân Phân", lunar("2026-03-21").solarTerm)
        assertEquals("Hạ Chí", lunar("2026-06-22").solarTerm)
    }

    @Test
    fun `gio ngay 30 cua thang thieu duoc nhac vao ngay 29`() {
        val event = LunarEvent("a", "Giỗ", lunarDay = 30, lunarMonth = 3)
        var sawShortMonth = false
        for (year in 2024..2040) {
            val from = LunarCalendarEngine.convertLunarToSolar(1, 3, year)!!
            val next = LunarCalendarEngine.nextLunarOccurrence(from, event)!!
            val l = LunarCalendarEngine.convertSolarToLunar(next)
            assertEquals(3, l.month)
            assertEquals(year, l.year)
            assertTrue(l.isLastDayOfMonth)
            assertTrue(LunarCalendarEngine.matchesLunarEvent(l, event))
            if (l.day == 29) sawShortMonth = true
        }
        assertTrue(sawShortMonth)
    }

    @Test
    fun `dem nguoc toi Tet`() {
        assertEquals(LocalDate.of(2027, 2, 6), LunarCalendarEngine.nextTet(LocalDate.of(2026, 12, 28)))
        assertEquals(LocalDate.of(2027, 2, 6), LunarCalendarEngine.nextTet(LocalDate.of(2027, 2, 6)))
        assertEquals(LocalDate.of(2028, 1, 26), LunarCalendarEngine.nextTet(LocalDate.of(2027, 2, 7)))
        assertEquals("Đinh Mùi", LunarCalendarEngine.canChiOfYear(2027))
    }

    @Test
    fun `su kien Duong lich lap hang thang va hang nam`() {
        val monthly = SolarEvent("m", "Tiền nhà", 31, 1, recurrence = "MONTHLY")
        assertEquals(LocalDate.of(2027, 2, 28), LunarCalendarEngine.nextOccurrenceForSolarEvent(LocalDate.of(2027, 2, 1), monthly))
        assertTrue(LunarCalendarEngine.matchesSolarEventOnDate(LocalDate.of(2027, 4, 30), monthly))
        assertFalse(LunarCalendarEngine.matchesSolarEventOnDate(LocalDate.of(2027, 5, 30), monthly))
        val birthday = SolarEvent("y", "Sinh nhật", 29, 2, recurrence = "YEARLY")
        assertEquals(LocalDate.of(2027, 2, 28), LunarCalendarEngine.nextOccurrenceForSolarEvent(LocalDate.of(2027, 1, 1), birthday))
        val once = SolarEvent("o", "Họp", 1, 1, year = 2020, recurrence = "NONE")
        assertNull(LunarCalendarEngine.nextOccurrenceForSolarEvent(LocalDate.of(2026, 1, 1), once))
    }

    /** Lưới tháng cho lật tới hai đầu 1900 và 2100, nên mọi ngày trong đó phải đổi được mà không lỗi. */
    @Test
    fun edgeMonthsNeverCrash() {
        for (start in listOf(LocalDate.of(1900, 1, 1), LocalDate.of(2100, 12, 1))) {
            for (i in 0L until 31L) {
                val lunar = LunarCalendarEngine.convertSolarToLunar(start.plusDays(i))
                assertTrue("${start.plusDays(i)} -> ${lunar.day}/${lunar.month}", lunar.day in 1..30 && lunar.month in 1..12)
            }
        }
    }
}
