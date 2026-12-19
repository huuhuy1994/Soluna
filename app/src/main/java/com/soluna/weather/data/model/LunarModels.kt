package com.soluna.weather.data.model

import java.time.LocalDate

data class LunarDate(
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeapMonth: Boolean,
    val julianDay: Int,
    val canChiYear: String,
    val canChiMonth: String,
    val canChiDay: String,
    val solarTerm: String,
    val hoangDaoHours: List<String>,
    val moonPhaseName: String,
    val moonIlluminationPercent: Int,
    val holidayName: String? = null
) {
    fun shortLabel(): String {
        val leapSuffix = if (isLeapMonth) "N" else ""
        return "$day/$month$leapSuffix ÂL"
    }

    fun isSpecialDay(): Boolean = day == 1 || day == 15 || holidayName != null
}

data class LunarEvent(
    val id: String,
    val title: String,
    val lunarDay: Int,
    val lunarMonth: Int,
    val remindDaysBefore: Int = 3,
    val note: String = ""
)

data class UpcomingLunarEvent(
    val event: LunarEvent,
    val daysRemaining: Int
)

data class SolarEvent(
    val id: String,
    val title: String,
    val day: Int,
    val month: Int,
    val year: Int = 2026,
    val isYearlyRecurring: Boolean = true,
    val isAllDay: Boolean = true,
    val hour: Int = 9,
    val minute: Int = 0,
    val remindDaysBefore: Int = 3,
    val note: String = "",
    val googleEventId: String? = null,
    // "MONTHLY" | "YEARLY" | "NONE"; null = dữ liệu cũ, suy từ isYearlyRecurring
    val recurrence: String? = null
) {
    fun effectiveRecurrence(): String = recurrence ?: if (isYearlyRecurring) "YEARLY" else "NONE"
    fun timeLabel(): String = if (isAllDay) {
        "Cả ngày"
    } else {
        "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    fun dateShortLabel(): String = when (effectiveRecurrence()) {
        "MONTHLY" -> "Ngày $day hàng tháng"
        "YEARLY" -> "$day/$month (Hàng năm)"
        else -> "$day/$month/$year"
    }
}

data class UpcomingSolarEvent(
    val event: SolarEvent,
    val targetDate: LocalDate,
    val daysRemaining: Int
)

data class SolarHolidayPreset(
    val day: Int,
    val month: Int,
    val title: String
)
