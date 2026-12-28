package com.soluna.weather.data.model

import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

data class SavedLocation(
    val id: String,
    val name: String,
    val adminArea: String = "",
    val latitude: Double,
    val longitude: Double,
    val isGps: Boolean = false
)

data class HourlyForecast(
    val epochSeconds: Long,
    val isoTime: String,
    val hourLabel: String,
    val temperature: Double,
    val apparentTemperature: Double,
    val humidity: Int,
    val dewPoint: Double,
    val rainProbability: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val windSpeedKmh: Double,
    val uvIndex: Double,
    val isDay: Boolean,
    /** Hướng gió (độ, 0 = Bắc). null với dữ liệu lưu từ bản cũ. */
    val windDirectionDeg: Int? = null
)

data class DailyForecast(
    val dateIso: String,
    val dayLabel: String,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double,
    val rainProbabilityMax: Int,
    val uvIndexMax: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val precipitationSumMm: Double? = null,
    val windMaxKmh: Double? = null
)

data class AirQualityData(
    /** US AQI; giá trị âm nghĩa là chưa có số liệu (không bao giờ tự bịa số). */
    val usAqi: Int,
    val pm25: Double,
    val pm10: Double,
    val source: String = "Open-Meteo"
) {
    fun isAvailable(): Boolean = usAqi >= 0
    fun aqiText(): String = if (isAvailable()) usAqi.toString() else "--"
    fun pm25Text(): String? = if (pm25 >= 0) "${pm25.roundToInt()} µg/m³" else null

    companion object {
        val Unavailable = AirQualityData(usAqi = -1, pm25 = -1.0, pm10 = -1.0, source = "")
    }
}

data class WeatherSnapshot(
    val location: SavedLocation,
    val fetchedAtMillis: Long,
    val currentTemp: Double,
    val feelsLike: Double,
    val humidity: Int,
    val dewPoint: Double,
    val windSpeedKmh: Double,
    val visibilityKm: Double,
    val uvIndex: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val tempMaxToday: Double,
    val tempMinToday: Double,
    val yesterdaySameHourTemp: Double?,
    val sunriseIso: String,
    val sunsetIso: String,
    val airQuality: AirQualityData,
    val hourly48h: List<HourlyForecast>,
    /** Tên trường giữ nguyên để đọc được bộ đệm cũ; bản mới chứa tối đa 10 ngày. */
    val daily7d: List<DailyForecast>,
    /** Chênh lệch giờ của địa điểm so với UTC. null = dữ liệu cũ, dùng múi giờ của máy. */
    val utcOffsetSeconds: Int? = null,
    val pressureHpa: Double? = null,
    val windDirectionDeg: Int? = null,
    val windGustKmh: Double? = null,
    val cloudCoverPercent: Int? = null
) {
    /** Múi giờ tại địa điểm xem thời tiết (không phải múi giờ của máy). */
    fun zone(): ZoneId = utcOffsetSeconds
        ?.let { runCatching { ZoneOffset.ofTotalSeconds(it) }.getOrNull() }
        ?: ZoneId.systemDefault()

    fun ageMillis(now: Long = System.currentTimeMillis()): Long = (now - fetchedAtMillis).coerceAtLeast(0L)
}

data class CommuteAdvice(
    val slotLabel: String,
    val hour: Int,
    val temp: Double,
    val rainProbability: Int,
    val badge: String,
    val isWarning: Boolean,
    /** true khi khung giờ hôm nay đã qua và số liệu thuộc về ngày mai. */
    val isTomorrow: Boolean = false
)

enum class LifestyleKind { COMMUTE, HEALTH, LAUNDRY }

data class LifestyleIndex(
    val kind: LifestyleKind,
    val title: String,
    val level: String,
    val advice: String,
    val isAlert: Boolean
)

data class MoldHumidityStatus(
    val isNomAmRisk: Boolean,
    val levelLabel: String,
    val detail: String,
    /** 0 = bình thường, 1 = ẩm ướt, 2 = nồm. */
    val severity: Int = 0
)
