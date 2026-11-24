package com.soluna.weather.domain

import com.soluna.weather.R
import com.soluna.weather.data.model.CommuteAdvice
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.data.model.LifestyleIndex
import com.soluna.weather.data.model.LunarDate
import com.soluna.weather.data.model.MoldHumidityStatus
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.data.model.WidgetStyleConfig
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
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
        aqi <= 50 -> "Tốt" to 0xFF6EE7B7
        aqi <= 100 -> "Trung bình" to 0xFFFDE047
        aqi <= 150 -> "Kém" to 0xFFFDBA74
        aqi <= 200 -> "Xấu" to 0xFFFCA5A5
        aqi <= 300 -> "Rất xấu" to 0xFFD8B4FE
        else -> "Nguy hại" to 0xFFFB7185
    }

    fun uvLabel(uv: Double): String = when {
        uv < 3.0 -> "Thấp"
        uv < 6.0 -> "Trung bình"
        uv < 8.0 -> "Cao"
        uv < 11.0 -> "Rất cao"
        else -> "Cực đại"
    }

    fun formatWind(kmh: Double, useMs: Boolean): String {
        return if (useMs) {
            String.format(Locale.US, "%.1f m/s", kmh / 3.6)
        } else {
            "${kmh.roundToInt()} km/h"
        }
    }

    fun yesterdayDiffText(currentTemp: Double, yesterdayTemp: Double?): String {
        if (yesterdayTemp == null) return "Ổn định"
        val diff = (currentTemp - yesterdayTemp).roundToInt()
        return when {
            diff >= 2 -> "Ấm hơn hôm qua ${diff}°C"
            diff <= -2 -> "Lạnh hơn hôm qua ${abs(diff)}°C"
            else -> "Tương đương hôm qua"
        }
    }

    fun yesterdayShortArrow(currentTemp: Double, yesterdayTemp: Double?): String? {
        if (yesterdayTemp == null) return null
        val diff = (currentTemp - yesterdayTemp).roundToInt()
        return when {
            diff >= 2 -> "↑${diff}° hôm qua"
            diff <= -2 -> "↓${abs(diff)}° hôm qua"
            else -> "Bằng hôm qua"
        }
    }

    fun resolveEffectiveGlassMode(style: WidgetStyleConfig, isDay: Boolean): GlassSurfaceMode {
        val base = style.glassSurfaceMode ?: GlassSurfaceMode.SMOKED
        if (!style.autoAdaptiveGlass) return base
        return if (isDay) {
            if (base == GlassSurfaceMode.SMOKED) GlassSurfaceMode.FROSTED_LIGHT else base
        } else {
            if (base == GlassSurfaceMode.FROSTED_LIGHT || base == GlassSurfaceMode.ATMOSPHERIC) {
                GlassSurfaceMode.SMOKED
            } else base
        }
    }

    fun buildSmartDailyBrief(snapshot: WeatherSnapshot, lunar: LunarDate): String {
        val desc = weatherCodeToDescription(snapshot.weatherCode).lowercase()
        val temp = snapshot.currentTemp.roundToInt()
        val diff = snapshot.yesterdaySameHourTemp?.let { (snapshot.currentTemp - it).roundToInt() }
        val diffPhrase = when {
            diff != null && diff <= -3 -> ", lạnh hơn hôm qua ${abs(diff)}°"
            diff != null && diff >= 3 -> ", ấm hơn hôm qua ${diff}°"
            else -> ""
        }
        val next6h = nextHourlyItems(snapshot, 6)
        val peakRain = next6h.maxByOrNull { it.rainProbability }
        val rainPhrase = when {
            peakRain != null && peakRain.rainProbability >= 55 -> "khả năng mưa ${peakRain.rainProbability}% lúc ${peakRain.hourLabel}"
            else -> "vài giờ tới khá tạnh ráo"
        }
        val (aqiLabel, _) = aqiLabelAndColor(snapshot.airQuality.usAqi)
        val aqiPhrase = if (snapshot.airQuality.usAqi > 100) {
            "nhưng AQI đang mức ${aqiLabel.lowercase()}"
        } else {
            "không khí ${aqiLabel.lowercase()}"
        }
        val lunarNote = when {
            lunar.holidayName != null -> " • Hôm nay là ${lunar.holidayName}."
            lunar.day == 1 -> " • Hôm nay là Mùng 1 Âm lịch."
            lunar.day == 15 -> " • Hôm nay là ngày Rằm."
            else -> "."
        }
        return "Trời $desc ${temp}°$diffPhrase; $rainPhrase, $aqiPhrase$lunarNote"
    }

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
        val morningTarget = (settings.morningCommuteHour + if (settings.morningCommuteMinute >= 35) 1 else 0) % 24
        val eveningTarget = (settings.eveningCommuteHour + if (settings.eveningCommuteMinute >= 35) 1 else 0) % 24
        val slots = listOf(
            "Sáng ${"%02d:%02d".format(settings.morningCommuteHour, settings.morningCommuteMinute)}" to morningTarget,
            "Chiều ${"%02d:%02d".format(settings.eveningCommuteHour, settings.eveningCommuteMinute)}" to eveningTarget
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
                    match.rainProbability >= 55 || match.precipitationMm >= 1.5 -> "Áo mưa" to true
                    match.rainProbability >= 35 -> "Mưa nhẹ" to true
                    match.temperature <= 17.0 || match.windSpeedKmh >= 24.0 -> "Gió lạnh" to true
                    match.uvIndex >= 7.0 -> "Nắng gắt" to true
                    else -> "Thuận lợi" to false
                }
                CommuteAdvice(label, targetHour, match.temperature, match.rainProbability, badge, warn)
            }
        }
    }

    fun buildLifestyleIndices(snapshot: WeatherSnapshot, windUnitMs: Boolean = false): List<LifestyleIndex> {
        val next4h = nextHourlyItems(snapshot, 4)
        val maxRain = next4h.maxOfOrNull { it.rainProbability } ?: 0
        val nom = analyzeNomAm(snapshot.currentTemp, snapshot.humidity, snapshot.dewPoint)
        val (aqiLabel, _) = aqiLabelAndColor(snapshot.airQuality.usAqi)

        val commuteIdx = when {
            maxRain >= 55 -> LifestyleIndex("Di chuyển ngoài trời", "Lưu ý mưa", "Khả năng mưa tới ${maxRain}% trong 4h tới, mang áo mưa.", true)
            snapshot.windSpeedKmh >= 25 -> LifestyleIndex("Di chuyển ngoài trời", "Gió mạnh", "Gió ${formatWind(snapshot.windSpeedKmh, windUnitMs)}, chú ý giữ tay lái.", true)
            else -> LifestyleIndex("Di chuyển ngoài trời", "Thuận lợi", "Tầm nhìn ${snapshot.visibilityKm.roundToInt()} km, gió ${formatWind(snapshot.windSpeedKmh, windUnitMs)}.", false)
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
        val now = LocalDateTime.now()
        val nowMin = now.hour * 60 + now.minute
        val startMin = settings.quietStartHour * 60 + settings.quietStartMinute
        val endMin = settings.quietEndHour * 60 + settings.quietEndMinute
        return if (startMin > endMin) {
            nowMin >= startMin || nowMin < endMin
        } else if (startMin < endMin) {
            nowMin in startMin until endMin
        } else {
            false
        }
    }
}
