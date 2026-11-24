package com.soluna.weather.domain

import com.soluna.weather.data.model.LunarDate
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.UpcomingLunarEvent
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Thuật toán Lịch Âm chuẩn Việt Nam (múi giờ GMT+7), hoạt động 100% ngoại tuyến.
 * Bao gồm: Chuyển đổi Dương -> Âm, Tháng nhuận, Can Chi, 24 Tiết khí, Giờ Hoàng Đạo và Pha trăng.
 */
object LunarCalendarEngine {

    private const val TIME_ZONE = 7.0

    private val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    private val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")
    private val CHI_HOURS = arrayOf(
        "Tý (23-1h)", "Sửu (1-3h)", "Dần (3-5h)", "Mão (5-7h)",
        "Thìn (7-9h)", "Tỵ (9-11h)", "Ngọ (11-13h)", "Mùi (13-15h)",
        "Thân (15-17h)", "Dậu (17-19h)", "Tuất (19-21h)", "Hợi (21-23h)"
    )

    private val SOLAR_TERMS = arrayOf(
        "Xuân Phân", "Thanh Minh", "Cốc Vũ", "Lập Hạ", "Tiểu Mãn", "Mang Chủng",
        "Hạ Chí", "Tiểu Thử", "Đại Thử", "Lập Thu", "Xử Thử", "Bạch Lộ",
        "Thu Phân", "Hàn Lộ", "Sương Giáng", "Lập Đông", "Tiểu Tuyết", "Đại Tuyết",
        "Đông Chí", "Tiểu Hàn", "Đại Hàn", "Lập Xuân", "Vũ Thủy", "Kinh Trập"
    )

    // Giờ Hoàng Đạo theo Chi ngày (0=Tý .. 11=Hợi)
    private val HOANG_DAO_TABLE = arrayOf(
        intArrayOf(0, 1, 3, 6, 8, 9),   // Tý, Ngọ
        intArrayOf(2, 3, 5, 8, 10, 11), // Sửu, Mùi
        intArrayOf(0, 1, 4, 5, 7, 10),  // Dần, Thân
        intArrayOf(0, 2, 3, 6, 7, 9),   // Mão, Dậu
        intArrayOf(2, 4, 5, 8, 9, 11),  // Thìn, Tuất
        intArrayOf(1, 4, 6, 7, 10, 11)  // Tỵ, Hợi
    )

    fun jdFromDate(dd: Int, mm: Int, yy: Int): Int {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        var jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
        if (jd < 2299161) {
            jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
        }
        return jd
    }

    private fun newMoon(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
        c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
        c1 -= 0.0004 * sin(dr * 3 * mpr)
        c1 = c1 + 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
        c1 = c1 - 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
        c1 = c1 + 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
        val deltaT = if (t < -11) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return jd1 + c1 - deltaT
    }

    private fun getNewMoonDay(k: Int, timeZone: Double): Int {
        return floor(newMoon(k) + 0.5 + timeZone / 24.0).toInt()
    }

    private fun sunLongitudeDegree(jdn: Double): Double {
        val t = (jdn - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
        dl += (0.019993 - 0.000101 * t) * sin(dr * 2 * m) + 0.000290 * sin(dr * 3 * m)
        var l = l0 + dl
        l -= 360.0 * floor(l / 360.0)
        return l
    }

    private fun getSunLongitudeSector(dayNumber: Int, timeZone: Double): Int {
        return floor(sunLongitudeDegree(dayNumber - 0.5 - timeZone / 24.0) / 30.0).toInt()
    }

    private fun getLunarMonth11(yy: Int, timeZone: Double): Int {
        val off = jdFromDate(31, 12, yy) - 2415021
        val k = floor(off / 29.530588853).toInt()
        var nm = getNewMoonDay(k, timeZone)
        val sunLong = getSunLongitudeSector(nm, timeZone)
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone)
        }
        return nm
    }

    private fun getLeapMonthOffset(a11: Int, timeZone: Double): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
        var last: Int
        var i = 1
        var arc = getSunLongitudeSector(getNewMoonDay(k + i, timeZone), timeZone)
        do {
            last = arc
            i++
            arc = getSunLongitudeSector(getNewMoonDay(k + i, timeZone), timeZone)
        } while (arc != last && i < 14)
        return i - 1
    }

    fun convertSolarToLunar(date: LocalDate): LunarDate {
        return convertSolarToLunar(date.dayOfMonth, date.monthValue, date.year)
    }

    fun convertSolarToLunar(dd: Int, mm: Int, yy: Int): LunarDate {
        val dayNumber = jdFromDate(dd, mm, yy)
        val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
        var monthStart = getNewMoonDay(k + 1, TIME_ZONE)
        if (monthStart > dayNumber) {
            monthStart = getNewMoonDay(k, TIME_ZONE)
        }
        var a11 = getLunarMonth11(yy, TIME_ZONE)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = yy
            a11 = getLunarMonth11(yy - 1, TIME_ZONE)
        } else {
            lunarYear = yy + 1
            b11 = getLunarMonth11(yy + 1, TIME_ZONE)
        }

        val lunarDay = dayNumber - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365) {
            val leapMonthDiff = getLeapMonthOffset(a11, TIME_ZONE)
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10
                if (diff == leapMonthDiff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) lunarMonth -= 12
        if (lunarMonth >= 11 && diff < 4) lunarYear -= 1

        val canYear = CAN[(lunarYear + 6) % 10]
        val chiYear = CHI[(lunarYear + 8) % 12]
        val canMonth = CAN[(lunarYear * 12 + lunarMonth + 3) % 10]
        val chiMonth = CHI[(lunarMonth + 1) % 12]
        val canDay = CAN[(dayNumber + 9) % 10]
        val chiDayIndex = (dayNumber + 1) % 12
        val chiDay = CHI[chiDayIndex]

        val sunDeg = sunLongitudeDegree(dayNumber + 0.5 - TIME_ZONE / 24.0)
        val termIndex = (floor(sunDeg / 15.0).toInt() % 24 + 24) % 24
        val solarTerm = SOLAR_TERMS[termIndex]

        val hdIndices = HOANG_DAO_TABLE[chiDayIndex % 6]
        val hoangDaoHours = hdIndices.map { CHI_HOURS[it] }

        // Moon phase from lunar day (29.53 day synodic cycle)
        val age = ((lunarDay - 1).toDouble() / 29.53).coerceIn(0.0, 1.0)
        val illumination = (((1.0 - cos(2.0 * PI * age)) / 2.0) * 100.0).toInt().coerceIn(0, 100)
        val phaseName = when (lunarDay) {
            1 -> "Trăng non (Sóc)"
            in 2..6 -> "Trăng lưỡi liềm đầu tháng"
            7, 8 -> "Trăng bán nguyệt đầu"
            in 9..13 -> "Trăng khuyết tròn dần"
            14, 15, 16 -> "Trăng tròn (Vọng)"
            in 17..21 -> "Trăng khuyết sau rằm"
            22, 23 -> "Trăng bán nguyệt cuối"
            else -> "Trăng tàn cuối tháng"
        }

        val holiday = if (!lunarLeap) getVietnameseHoliday(lunarDay, lunarMonth) else null

        return LunarDate(
            day = lunarDay,
            month = lunarMonth,
            year = lunarYear,
            isLeapMonth = lunarLeap,
            julianDay = dayNumber,
            canChiYear = "$canYear $chiYear",
            canChiMonth = "$canMonth $chiMonth",
            canChiDay = "$canDay $chiDay",
            solarTerm = solarTerm,
            hoangDaoHours = hoangDaoHours,
            moonPhaseName = phaseName,
            moonIlluminationPercent = illumination,
            holidayName = holiday
        )
    }

    private fun getVietnameseHoliday(day: Int, month: Int): String? = when (month to day) {
        1 to 1 -> "Mùng 1 Tết Nguyên Đán"
        1 to 2 -> "Mùng 2 Tết Nguyên Đán"
        1 to 3 -> "Mùng 3 Tết Nguyên Đán"
        1 to 15 -> "Rằm Tháng Giêng (Tết Nguyên Tiêu)"
        3 to 3 -> "Tết Hàn Thực"
        3 to 10 -> "Giỗ Tổ Hùng Vương"
        4 to 15 -> "Lễ Phật Đản"
        5 to 5 -> "Tết Đoan Ngọ"
        7 to 15 -> "Lễ Vu Lan"
        8 to 15 -> "Tết Trung Thu"
        10 to 10 -> "Tết Cơm Mới"
        12 to 23 -> "Ông Công Ông Táo"
        else -> null
    }

    fun findUpcomingLunarEvents(
        today: LocalDate,
        events: List<LunarEvent>,
        lookAheadDays: Int = 35
    ): List<UpcomingLunarEvent> {
        if (events.isEmpty()) return emptyList()
        val results = mutableListOf<UpcomingLunarEvent>()
        val matchedIds = mutableSetOf<String>()

        for (offset in 0..lookAheadDays) {
            val lunar = convertSolarToLunar(today.plusDays(offset.toLong()))
            if (lunar.isLeapMonth) continue
            for (ev in events) {
                if (ev.id !in matchedIds && ev.lunarDay == lunar.day && ev.lunarMonth == lunar.month) {
                    results.add(UpcomingLunarEvent(ev, offset))
                    matchedIds.add(ev.id)
                }
            }
        }
        return results.sortedBy { it.daysRemaining }
    }
}
