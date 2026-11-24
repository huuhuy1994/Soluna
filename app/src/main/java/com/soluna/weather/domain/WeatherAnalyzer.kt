package com.soluna.weather.domain

import com.soluna.weather.R
import com.soluna.weather.data.model.CommuteAdvice
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.data.model.LifestyleIndex
import com.soluna.weather.data.model.MoldHumidityStatus
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

object WeatherAnalyzer {

    fun weatherCodeToDescription(code: Int): String = when (code) {
        0 -> "Trời quang"
        1 -> "Nắng nhẹ"
        2 -> "Ít mây"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55 -> "Mưa phùn"
        56, 57 -> "Mưa phùn lạnh"
        61 -> "Mưa nhỏ"
        63 -> "Mưa vừa"
        65 -> "Mưa to"
        66, 67 -> "Mưa lạnh"
        71, 73, 75, 77 -> "Tuyết nhẹ"
        80, 81 -> "Mưa rào"
        82 -> "Mưa rào rất to"
        95 -> "Dông sét"
        96, 99 -> "Dông kèm mưa đá"
        else -> "Có mây"
    }

    fun weatherCodeToDrawable(code: Int, isDay: Boolean): Int = when (code) {
        0 -> if (isDay) R.drawable.ic_weather_sun else R.drawable.ic_weather_moon
        1, 2 -> if (isDay) R.drawable.ic_weather_partly_cloudy else R.drawable.ic_weather_cloudy
        3 -> R.drawable.ic_weather_cloudy
        45, 48 -> R.drawable.ic_weather_fog
        in 51..67, in 80..82 -> R.drawable.ic_weather_rain
        in 95..99 -> R.drawable.ic_weather_storm
        else -> if (isDay) R.drawable.ic_weather_partly_cloudy else R.drawable.ic_weather_cloudy
    }

    fun aqiLabelAndColor(aqi: Int): Pair<String, Long> = when {
        aqi <= 50 -> "Tốt" to 0xFF4ADE80
        aqi <= 100 -> "Trung bình" to 0xFFFACC15
        aqi <= 150 -> "Kém" to 0xFFFB923C
        aqi <= 200 -> "Xấu" to 0xFFF87171
        aqi <= 300 -> "Rất xấu" to 0xFFC084FC
        else -> "Nguy hại" to 0xFFE11D48
    }

    fun uvLabel(uv: Double): String = when {
        uv < 3.0 -> "Thấp"
        uv < 6.0 -> "Trung bình"
        uv < 8.0 -> "Cao"
        uv < 11.0 -> "Rất cao"
        else -> "Cực đại"
    }

    fun yesterdayDiffText(currentTemp: Double, yesterdayTemp: Double?): String {
        if (yesterdayTemp == null) return "Dữ liệu ổn định"
        val diff = (currentTemp - yesterdayTemp).roundToInt()
        return when {
            diff >= 2 -> "Ấm hơn hôm qua ${diff}°C"
            diff <= -2 -> "Lạnh hơn hôm qua ${abs(diff)}°C"
            else -> "Tương đương hôm qua"
        }
    }

    /**
     * Đánh giá nguy cơ Nồm ẩm dựa trên Điểm sương (Dew Point) và Độ ẩm tương đối.
     */
    fun analyzeNomAm(tempC: Double, humidity: Int, dewPointC: Double): MoldHumidityStatus {
        val spread = tempC - dewPointC
        return when {
            humidity >= 88 && spread <= 2.2 && tempC in 16.0..28.0 -> MoldHumidityStatus(
                isNomAmRisk = true,
                levelLabel = "Nồm ẩm cao",
                detail = "Điểm sương ${dewPointC.roundToInt()}°C sát nhiệt độ phòng. Nên đóng kín cửa, bật chế độ hút ẩm (Dry)."
            )
            humidity >= 82 && spread <= 3.5 -> MoldHumidityStatus(
                isNomAmRisk = true,
                levelLabel = "Ẩm ướt nhẹ",
                detail = "Không khí ẩm (${humidity}%), đồ vải lâu khô, lưu ý chống ẩm thiết bị điện tử."
            )
            else -> MoldHumidityStatus(
                isNomAmRisk = false,
                levelLabel = "Khô ráo",
                detail = "Điểm sương ${dewPointC.roundToInt()}°C, độ ẩm dễ chịu."
            )
        }
    }

    /**
     * Tự trượt sang mốc dự báo giờ hiện tại khi ngoại tuyến (Smart Offline Cache).
     */
    fun resolveLiveSnapshot(snapshot: WeatherSnapshot): WeatherSnapshot {
        val nowSec = Instant.now().epochSecond
        val nearest = snapshot.hourly48h.minByOrNull { abs(it.epochSeconds - nowSec) }
        if (nearest == null || abs(nowSec - snapshot.fetchedAtMillis / 1000) < 2700) {
            return snapshot
        }
        return snapshot.copy(
            currentTemp = nearest.temperature,
            feelsLike = nearest.apparentTemperature,
            humidity = nearest.humidity,
            dewPoint = nearest.dewPoint,
            windSpeedKmh = nearest.windSpeedKmh,
            uvIndex = nearest.uvIndex,
            weatherCode = nearest.weatherCode,
            isDay = nearest.isDay
        )
    }

    fun nextHourlyItems(snapshot: WeatherSnapshot, count: Int = 24): List<HourlyForecast> {
        val nowSec = Instant.now().epochSecond - 1800
        return snapshot.hourly48h.filter { it.epochSeconds >= nowSec }.take(count)
    }

    fun buildCommuteAdvices(snapshot: WeatherSnapshot, settings: SolunaSettings): List<CommuteAdvice> {
        val zone = ZoneId.systemDefault()
        val slots = listOf(
            "Sáng ${"%02d:%02d".format(settings.morningCommuteHour, settings.morningCommuteMinute)}" to settings.morningCommuteHour,
            "Chiều ${"%02d:%02d".format(settings.eveningCommuteHour, settings.eveningCommuteMinute)}" to settings.eveningCommuteHour
        )
        val today = LocalDateTime.now(zone).toLocalDate()

        return slots.map { (label, targetHour) ->
            val match = snapshot.hourly48h.firstOrNull { h ->
                val dt = Instant.ofEpochSecond(h.epochSeconds).atZone(zone)
                dt.toLocalDate() == today && dt.hour == targetHour
            } ?: snapshot.hourly48h.firstOrNull { h ->
                Instant.ofEpochSecond(h.epochSeconds).atZone(zone).hour == targetHour
            }

            if (match == null) {
                CommuteAdvice(label, targetHour, snapshot.currentTemp, 0, "Ổn định", false)
            } else {
                val (badge, warn) = when {
                    match.rainProbability >= 55 || match.precipitationMm >= 1.5 -> "Mang áo mưa" to true
                    match.rainProbability >= 35 -> "Có thể mưa nhẹ" to true
                    match.temperature <= 17.0 || match.windSpeedKmh >= 24.0 -> "Gió lạnh • Mặc ấm" to true
                    match.uvIndex >= 7.0 -> "Nắng gắt • Che nắng" to true
                    else -> "Thuận lợi" to false
                }
                CommuteAdvice(label, targetHour, match.temperature, match.rainProbability, badge, warn)
            }
        }
    }

    fun buildLifestyleIndices(snapshot: WeatherSnapshot): List<LifestyleIndex> {
        val next4h = nextHourlyItems(snapshot, 4)
        val maxRain = next4h.maxOfOrNull { it.rainProbability } ?: 0
        val nom = analyzeNomAm(snapshot.currentTemp, snapshot.humidity, snapshot.dewPoint)
        val (aqiLabel, _) = aqiLabelAndColor(snapshot.airQuality.usAqi)

        val commuteIdx = when {
            maxRain >= 55 -> LifestyleIndex("Di chuyển ngoài trời", "Lưu ý mưa", "Khả năng mưa tới ${maxRain}% trong 4h tới, mang áo mưa.", true)
            snapshot.windSpeedKmh >= 25 -> LifestyleIndex("Di chuyển ngoài trời", "Gió mạnh", "Gió ${snapshot.windSpeedKmh.roundToInt()} km/h, chú ý giữ tay lái.", true)
            else -> LifestyleIndex("Di chuyển ngoài trời", "Thuận lợi", "Tầm nhìn ${snapshot.visibilityKm.roundToInt()} km, trời thoáng.", false)
        }

        val healthIdx = when {
            snapshot.airQuality.usAqi > 150 -> LifestyleIndex("Sức khỏe hô hấp", "AQI $aqiLabel", "PM2.5 đạt ${snapshot.airQuality.pm25.roundToInt()} µg/m³. Nên đeo khẩu trang lọc bụi.", true)
            snapshot.airQuality.usAqi > 100 -> LifestyleIndex("Sức khỏe hô hấp", "Cẩn trọng", "Không khí mức $aqiLabel, hạn chế vận động mạnh ngoài trời.", true)
            else -> LifestyleIndex("Sức khỏe hô hấp", "An toàn", "Không khí $aqiLabel (PM2.5: ${snapshot.airQuality.pm25.roundToInt()} µg/m³).", false)
        }

        val laundryIdx = when {
            nom.isNomAmRisk -> LifestyleIndex("Phơi phóng / Trong nhà", nom.levelLabel, nom.detail, true)
            maxRain >= 45 -> LifestyleIndex("Phơi phóng / Trong nhà", "Không nên phơi", "Sắp có mưa (${maxRain}%), nên phơi nơi có mái che.", true)
            else -> LifestyleIndex("Phơi phóng / Trong nhà", "Khô nhanh", "Độ ẩm ${snapshot.humidity}%, thích hợp phơi đồ và mở cửa thông thoáng.", false)
        }

        return listOf(commuteIdx, healthIdx, laundryIdx)
    }

    fun isQuietHoursNow(settings: SolunaSettings): Boolean {
        if (!settings.quietHoursEnabled) return false
        val hour = LocalDateTime.now().hour
        return if (settings.quietStartHour > settings.quietEndHour) {
            hour >= settings.quietStartHour || hour < settings.quietEndHour
        } else {
            hour in settings.quietStartHour until settings.quietEndHour
        }
    }
}
