package com.soluna.weather.data.model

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
