package com.soluna.weather.domain

import com.soluna.weather.data.model.LunarDate
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.LunarHour
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.data.model.SolarHolidayPreset
import com.soluna.weather.data.model.UpcomingLunarEvent
import com.soluna.weather.data.model.UpcomingSolarEvent
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Thuật toán Lịch Âm chuẩn Việt Nam (múi giờ GMT+7), hoạt động 100% ngoại tuyến.
 * Bao gồm: Chuyển đổi Dương <-> Âm, Tháng nhuận, Can Chi, 24 Tiết khí, Giờ Hoàng Đạo, Pha trăng & Ngày lễ Dương lịch VN.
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

    private val HOANG_DAO_TABLE = arrayOf(
        intArrayOf(0, 1, 3, 6, 8, 9),   // Tý, Ngọ
        intArrayOf(2, 3, 5, 8, 10, 11), // Sửu, Mùi
        intArrayOf(0, 1, 4, 5, 7, 10),  // Dần, Thân
        intArrayOf(0, 2, 3, 6, 7, 9),   // Mão, Dậu
        intArrayOf(2, 4, 5, 8, 9, 11),  // Thìn, Tuất
        intArrayOf(1, 4, 6, 7, 10, 11)  // Tỵ, Hợi
    )

    /** Vòng 12 thần trực nhật, bắt đầu từ Thanh Long. true = Hoàng đạo. */
    private val DAY_GODS = arrayOf(
        "Thanh Long" to true, "Minh Đường" to true, "Thiên Hình" to false, "Chu Tước" to false,
        "Kim Quỹ" to true, "Kim Đường" to true, "Bạch Hổ" to false, "Ngọc Đường" to true,
        "Thiên Lao" to false, "Nguyên Vũ" to false, "Tư Mệnh" to true, "Câu Trận" to false
    )

    /** Địa chi khởi Thanh Long theo tháng Âm: Giêng/Bảy khởi Tý, Hai/Tám khởi Dần... */
    private fun dayGodIndex(lunarMonth: Int, chiDayIndex: Int): Int {
        val start = ((lunarMonth - 1) % 6) * 2
        return ((chiDayIndex - start) % 12 + 12) % 12
    }

    val vietnameseSolarHolidays: List<SolarHolidayPreset> = listOf(
        SolarHolidayPreset(1, 1, "Tết Dương lịch"),
        SolarHolidayPreset(3, 2, "Ngày thành lập Đảng CSVN"),
        SolarHolidayPreset(14, 2, "Lễ Tình nhân (Valentine)"),
        SolarHolidayPreset(27, 2, "Ngày Thầy thuốc Việt Nam"),
        SolarHolidayPreset(8, 3, "Quốc tế Phụ nữ 8/3"),
        SolarHolidayPreset(26, 3, "Ngày thành lập Đoàn TNCS HCM"),
        SolarHolidayPreset(30, 4, "Giải phóng miền Nam 30/4"),
        SolarHolidayPreset(1, 5, "Quốc tế Lao động 1/5"),
        SolarHolidayPreset(19, 5, "Ngày sinh Chủ tịch Hồ Chí Minh"),
        SolarHolidayPreset(1, 6, "Quốc tế Thiếu nhi 1/6"),
        SolarHolidayPreset(28, 6, "Ngày Gia đình Việt Nam"),
        SolarHolidayPreset(27, 7, "Ngày Thương binh - Liệt sĩ"),
        SolarHolidayPreset(19, 8, "Cách mạng Tháng Tám"),
        SolarHolidayPreset(2, 9, "Quốc khánh Việt Nam 2/9"),
        SolarHolidayPreset(10, 10, "Ngày Giải phóng Thủ đô"),
        SolarHolidayPreset(13, 10, "Ngày Doanh nhân Việt Nam"),
        SolarHolidayPreset(20, 10, "Ngày Phụ nữ Việt Nam 20/10"),
        SolarHolidayPreset(20, 11, "Ngày Nhà giáo Việt Nam 20/11"),
        SolarHolidayPreset(22, 12, "Ngày thành lập QĐND Việt Nam"),
        SolarHolidayPreset(25, 12, "Lễ Giáng sinh")
    )

    fun getVietnameseSolarHoliday(date: LocalDate): String? {
        return vietnameseSolarHolidays.firstOrNull {
            it.day == date.dayOfMonth && it.month == date.monthValue
        }?.title
    }

    fun findUpcomingSolarHolidays(
        today: LocalDate,
        enabled: Boolean,
        lookAheadDays: Int = 14
    ): List<Pair<SolarHolidayPreset, Int>> {
        if (!enabled) return emptyList()
        val list = mutableListOf<Pair<SolarHolidayPreset, Int>>()
        for (offset in 0..lookAheadDays) {
            val d = today.plusDays(offset.toLong())
            val match = vietnameseSolarHolidays.firstOrNull { it.day == d.dayOfMonth && it.month == d.monthValue }
            if (match != null) list.add(match to offset)
        }
        return list
    }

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

    // Lưới lịch, widget và nhắc việc hỏi đi hỏi lại cùng một nhóm ngày, nên nhớ lại kết quả gần nhất.
    private const val CACHE_LIMIT = 900
    private val lunarCache = object : LinkedHashMap<Long, LunarDate>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, LunarDate>?): Boolean = size > CACHE_LIMIT
    }

    fun convertSolarToLunar(date: LocalDate): LunarDate {
        val key = date.toEpochDay()
        synchronized(lunarCache) { lunarCache[key]?.let { return it } }
        val result = computeLunar(date.dayOfMonth, date.monthValue, date.year)
        synchronized(lunarCache) { lunarCache[key] = result }
        return result
    }

    fun convertSolarToLunar(dd: Int, mm: Int, yy: Int): LunarDate = convertSolarToLunar(LocalDate.of(yy, mm, dd))

    /**
     * Đổi Âm -> Dương. Trả về null nếu ngày không tồn tại
     * (ví dụ 30 của tháng thiếu, hoặc tháng nhuận không có trong năm đó).
     */
    fun convertLunarToSolar(day: Int, month: Int, year: Int, leap: Boolean = false): LocalDate? {
        if (day !in 1..30 || month !in 1..12 || year !in 1900..2100) return null
        val a11: Int
        val b11: Int
        if (month < 11) {
            a11 = getLunarMonth11(year - 1, TIME_ZONE)
            b11 = getLunarMonth11(year, TIME_ZONE)
        } else {
            a11 = getLunarMonth11(year, TIME_ZONE)
            b11 = getLunarMonth11(year + 1, TIME_ZONE)
        }
        val k = floor(0.5 + (a11 - 2415021.076998695) / 29.530588853).toInt()
        var off = month - 11
        if (off < 0) off += 12
        if (b11 - a11 > 365) {
            val leapOff = getLeapMonthOffset(a11, TIME_ZONE)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) leapMonth += 12
            if (leap && month != leapMonth) return null
            if (leap || off >= leapOff) off += 1
        } else if (leap) {
            return null
        }
        val monthStart = getNewMoonDay(k + off, TIME_ZONE)
        val candidate = dateFromJd(monthStart + day - 1)
        // Kiểm tra ngược để loại ngày 30 của tháng thiếu
        val check = convertSolarToLunar(candidate)
        return candidate.takeIf { check.day == day && check.month == month && check.isLeapMonth == leap }
    }

    private fun dateFromJd(jd: Int): LocalDate = LocalDate.ofEpochDay((jd - 2440588).toLong())

    /**
     * Sự kiện Âm lịch có rơi vào ngày này không. Ngày 30 của tháng chỉ có 29 ngày
     * được tính vào ngày cuối tháng, theo cách làm giỗ thông thường.
     */
    fun matchesLunarEvent(lunar: LunarDate, ev: LunarEvent): Boolean {
        if (lunar.isLeapMonth || lunar.month != ev.lunarMonth) return false
        return lunar.day == ev.lunarDay || (ev.lunarDay == 30 && lunar.isLastDayOfMonth && lunar.day == 29)
    }

    /** Lần tới gần nhất (tính cả hôm nay) của một ngày Âm lịch lặp hàng năm. */
    fun nextLunarOccurrence(from: LocalDate, ev: LunarEvent): LocalDate? {
        val currentYear = convertSolarToLunar(from).year
        for (y in currentYear..currentYear + 2) {
            val date = convertLunarToSolar(ev.lunarDay, ev.lunarMonth, y)
                ?: if (ev.lunarDay == 30) convertLunarToSolar(29, ev.lunarMonth, y) else null
            if (date != null && !date.isBefore(from)) return date
        }
        return null
    }

    /** Mùng 1 Tết gần nhất, tính từ [from] (kể cả hôm nay). */
    fun nextTet(from: LocalDate): LocalDate {
        val y = convertSolarToLunar(from).year
        val thisYear = convertLunarToSolar(1, 1, y)
        if (thisYear != null && !thisYear.isBefore(from)) return thisYear
        return convertLunarToSolar(1, 1, y + 1) ?: from
    }

    fun canChiOfYear(lunarYear: Int): String = "${CAN[(lunarYear + 6) % 10]} ${CHI[(lunarYear + 8) % 12]}"

    /** 12 khung giờ của ngày kèm trạng thái Hoàng đạo. */
    fun hoursOfDay(lunar: LunarDate): List<LunarHour> {
        val lucky = HOANG_DAO_TABLE[((lunar.julianDay + 1) % 12) % 6]
        return CHI_HOURS.mapIndexed { i, label ->
            LunarHour(
                chi = label.substringBefore(" "),
                range = label.substringAfter("(").removeSuffix(")"),
                isAuspicious = i in lucky
            )
        }
    }

    /** Chỉ số canh giờ hiện tại: 23h–1h là Tý (0), 1h–3h là Sửu (1)... */
    fun hourIndex(hour: Int): Int = ((hour + 1) / 2) % 12

    private fun computeLunar(dd: Int, mm: Int, yy: Int): LunarDate {
        val dayNumber = jdFromDate(dd, mm, yy)
        val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
        // Lùi dần tới điểm sóc gần nhất không vượt quá ngày đang xét. Lùi một bước là chưa đủ:
        // khi sóc rơi sát nửa đêm, k ước lượng bị dư và ra "ngày 0" (ví dụ 7/5/2054).
        var moon = k + 1
        while (getNewMoonDay(moon, TIME_ZONE) > dayNumber) moon--
        val monthStart = getNewMoonDay(moon, TIME_ZONE)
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

        val age = ((lunarDay - 1).toDouble() / 29.53).coerceIn(0.0, 1.0)
        val illumination = (((1.0 - cos(2.0 * PI * age)) / 2.0) * 100.0).toInt().coerceIn(0, 100)
        val phaseName = when (lunarDay) {
            1 -> "Trăng non"
            in 2..6 -> "Trăng lưỡi liềm"
            7, 8 -> "Trăng thượng huyền"
            in 9..13 -> "Trăng đang tròn dần"
            14, 15, 16 -> "Trăng tròn"
            in 17..21 -> "Trăng khuyết dần"
            22, 23 -> "Trăng hạ huyền"
            else -> "Trăng tàn"
        }

        val nextMonthStart = getNewMoonDay(moon + 1, TIME_ZONE)
        val isLastDay = dayNumber == nextMonthStart - 1
        val holiday = when {
            lunarLeap -> null
            lunarMonth == 12 && isLastDay -> "Đêm Giao thừa"
            else -> getVietnameseHoliday(lunarDay, lunarMonth)
        }
        val (godName, godGood) = DAY_GODS[dayGodIndex(lunarMonth, chiDayIndex)]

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
            holidayName = holiday,
            isLastDayOfMonth = isLastDay,
            dayGod = godName,
            isAuspiciousDay = godGood,
            clashChi = CHI[(chiDayIndex + 6) % 12]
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
        return events.mapNotNull { ev ->
            val target = nextLunarOccurrence(today, ev) ?: return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, target).toInt()
            if (days in 0..lookAheadDays) UpcomingLunarEvent(ev, days, target) else null
        }.sortedBy { it.daysRemaining }
    }

    fun safeSolarDate(year: Int, month: Int, day: Int): LocalDate {
        val safeY = year.coerceIn(1900, 2100)
        val safeM = month.coerceIn(1, 12)
        val maxD = YearMonth.of(safeY, safeM).lengthOfMonth()
        return LocalDate.of(safeY, safeM, day.coerceIn(1, maxD))
    }

    fun nextOccurrenceForSolarEvent(today: LocalDate, ev: SolarEvent): LocalDate? {
        return when (ev.effectiveRecurrence()) {
            "MONTHLY" -> {
                // Lặp vào cùng ngày mỗi tháng; tháng ngắn hơn thì kẹp về ngày cuối tháng (31 -> 28/29/30)
                val thisMonth = safeSolarDate(today.year, today.monthValue, ev.day)
                if (!thisMonth.isBefore(today)) thisMonth
                else today.plusMonths(1).let { safeSolarDate(it.year, it.monthValue, ev.day) }
            }
            "YEARLY" -> {
                val thisYear = safeSolarDate(today.year, ev.month, ev.day)
                if (!thisYear.isBefore(today)) thisYear else safeSolarDate(today.year + 1, ev.month, ev.day)
            }
            else -> {
                val exact = safeSolarDate(ev.year, ev.month, ev.day)
                if (!exact.isBefore(today)) exact else null
            }
        }
    }

    fun matchesSolarEventOnDate(date: LocalDate, ev: SolarEvent): Boolean {
        return when (ev.effectiveRecurrence()) {
            "MONTHLY" -> safeSolarDate(date.year, date.monthValue, ev.day) == date
            "YEARLY" -> safeSolarDate(date.year, ev.month, ev.day) == date
            else -> safeSolarDate(ev.year, ev.month, ev.day) == date
        }
    }

    fun findUpcomingSolarEvents(
        today: LocalDate,
        events: List<SolarEvent>,
        lookAheadDays: Int = 60
    ): List<UpcomingSolarEvent> {
        if (events.isEmpty()) return emptyList()
        val results = mutableListOf<UpcomingSolarEvent>()
        for (ev in events) {
            val target = nextOccurrenceForSolarEvent(today, ev) ?: continue
            val days = ChronoUnit.DAYS.between(today, target).toInt()
            if (days in 0..lookAheadDays) {
                results.add(UpcomingSolarEvent(ev, target, days))
            }
        }
        return results.sortedWith(compareBy({ it.daysRemaining }, { if (it.event.isAllDay) 0 else it.event.hour * 60 + it.event.minute }))
    }
}
