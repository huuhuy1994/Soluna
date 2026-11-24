package com.soluna.weather.data.model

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
    val isDay: Boolean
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
    val sunsetIso: String
)

data class AirQualityData(
    val usAqi: Int,
    val pm25: Double,
    val pm10: Double,
    val source: String = "Open-Meteo"
)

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
    val daily7d: List<DailyForecast>
)

data class CommuteAdvice(
    val slotLabel: String,
    val hour: Int,
    val temp: Double,
    val rainProbability: Int,
    val badge: String,
    val isWarning: Boolean
)

data class LifestyleIndex(
    val title: String,
    val level: String,
    val advice: String,
    val isAlert: Boolean
)

data class MoldHumidityStatus(
    val isNomAmRisk: Boolean,
    val levelLabel: String,
    val detail: String
)
