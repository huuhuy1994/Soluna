package com.soluna.weather.domain

import com.soluna.weather.R
import com.soluna.weather.data.model.CommuteAdvice
import com.soluna.weather.data.model.DailyForecast
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.data.model.LifestyleIndex
import com.soluna.weather.data.model.LifestyleKind
import com.soluna.weather.data.model.LunarDate
import com.soluna.weather.data.model.MoldHumidityStatus
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.data.model.WidgetStyleConfig
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object WeatherAnalyzer {

    /** Quá mốc này thì số liệu "hiện tại" chỉ còn là dự báo cũ, giao diện phải nói rõ. */
    const val STALE_AFTER_MS = 3 * 3600 * 1000L

    fun weatherCodeToDescription(code: Int, isDay: Boolean = true): String = when (code) {
        0 -> if (isDay) "Trời nắng" else "Trời quang"
        1 -> if (isDay) "Nắng nhẹ" else "Trời quang, ít mây"
        2 -> "Có mây"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55 -> "Mưa phùn"
        56, 57 -> "Mưa phùn lạnh"
        61 -> "Mưa nhỏ"
        63 -> "Mưa vừa"
        65 -> "Mưa to"
        66, 67 -> "Mưa lạnh"
        71 -> "Tuyết nhẹ"
        73 -> "Tuyết rơi"
        75, 77 -> "Tuyết dày"
        80, 81 -> "Mưa rào"
        82 -> "Mưa rào rất to"
        85, 86 -> "Mưa tuyết"
        95 -> "Dông sét"
        96, 99 -> "Dông kèm mưa đá"
        else -> "Có mây"
    }

    fun isRainCode(code: Int): Boolean = code in 51..67 || code in 80..82 || code in 95..99
    fun isSnowCode(code: Int): Boolean = code in 71..77 || code in 85..86

    fun weatherCodeToDrawable(code: Int, isDay: Boolean): Int = when (code) {
        0 -> if (isDay) R.drawable.ic_weather_sun else R.drawable.ic_weather_moon
        1, 2 -> if (isDay) R.drawable.ic_weather_partly_cloudy else R.drawable.ic_weather_partly_cloudy_night
        3 -> R.drawable.ic_weather_cloudy
        45, 48 -> R.drawable.ic_weather_fog
        in 51..67, in 80..82 -> R.drawable.ic_weather_rain
        in 71..77, 85, 86 -> R.drawable.ic_weather_snow
        in 95..99 -> R.drawable.ic_weather_storm
        else -> R.drawable.ic_weather_cloudy
    }

    /** Biểu tượng cho nền sáng: mây trắng trên nền trắng gần như biến mất, nên có bản màu đậm riêng. */
    fun weatherCodeToDrawable(code: Int, isDay: Boolean, onLight: Boolean): Int {
        val normal = weatherCodeToDrawable(code, isDay)
        if (!onLight) return normal
        return when (normal) {
            R.drawable.ic_weather_moon -> R.drawable.ic_weather_moon_deep
            R.drawable.ic_weather_partly_cloudy -> R.drawable.ic_weather_partly_cloudy_deep
            R.drawable.ic_weather_partly_cloudy_night -> R.drawable.ic_weather_partly_cloudy_night_deep
            R.drawable.ic_weather_cloudy -> R.drawable.ic_weather_cloudy_deep
            R.drawable.ic_weather_fog -> R.drawable.ic_weather_fog_deep
            R.drawable.ic_weather_rain -> R.drawable.ic_weather_rain_deep
            R.drawable.ic_weather_snow -> R.drawable.ic_weather_snow_deep
            R.drawable.ic_weather_storm -> R.drawable.ic_weather_storm_deep
            else -> normal
        }
    }

    fun aqiLabelAndColor(aqi: Int): Pair<String, Long> = when {
        aqi < 0 -> "Chưa có số liệu" to 0xFFCBD5E1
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

    /** Hướng gió thổi tới, ví dụ 45 -> "Đông Bắc". */
    fun windDirectionLabel(deg: Int): String {
        val names = arrayOf("Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc")
        val normalized = ((deg % 360) + 360) % 360
        return names[((normalized + 22.5) / 45.0).toInt() % 8]
    }

    fun yesterdayDiffText(currentTemp: Double, yesterdayTemp: Double?): String? {
        if (yesterdayTemp == null) return null
        val diff = (currentTemp - yesterdayTemp).roundToInt()
        return when {
            diff >= 2 -> "Ấm hơn hôm qua ${diff}°"
            diff <= -2 -> "Lạnh hơn hôm qua ${abs(diff)}°"
            else -> "Nhiệt độ như hôm qua"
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

    /** Một đến hai câu tóm tắt, viết theo thứ tự người đọc cần: trời thế nào, có mưa không, không khí ra sao. */
    fun buildSmartDailyBrief(snapshot: WeatherSnapshot, lunar: LunarDate): String {
        val parts = mutableListOf<String>()

        val next12h = nextHourlyItems(snapshot, 12)
        val rainingNow = isRainCode(snapshot.weatherCode)
        val firstRain = next12h.firstOrNull { it.rainProbability >= 55 }
        val dryAgain = next12h.firstOrNull { it.rainProbability < 35 && it.precipitationMm < 0.2 }
        parts += when {
            rainingNow && dryAgain != null && dryAgain !== next12h.firstOrNull() ->
                "Đang mưa, có thể ngớt từ khoảng ${dryAgain.hourLabel}."
            rainingNow -> "Đang mưa và còn kéo dài vài giờ tới."
            firstRain != null && firstRain === next12h.firstOrNull() ->
                "Khả năng mưa ${firstRain.rainProbability}% ngay trong giờ này."
            firstRain != null ->
                "Khả năng mưa ${firstRain.rainProbability}% từ khoảng ${firstRain.hourLabel}."
            next12h.isNotEmpty() -> "12 giờ tới ít khả năng mưa."
            else -> "Chưa có dự báo cho các giờ tới."
        }

        val aqi = snapshot.airQuality.usAqi
        if (aqi > 100) {
            parts += "Không khí mức ${aqiLabelAndColor(aqi).first.lowercase()}, nên đeo khẩu trang."
        } else if (snapshot.uvIndex >= 8.0) {
            parts += "Tia UV ${uvLabel(snapshot.uvIndex).lowercase()}, nhớ che nắng."
        }

        val nom = analyzeNomAm(snapshot.currentTemp, snapshot.humidity, snapshot.dewPoint)
        if (nom.severity == 2) parts += "Trời nồm, nên đóng kín cửa."

        when {
            lunar.holidayName != null -> parts += "Hôm nay là ${lunar.holidayName}."
            lunar.day == 1 -> parts += "Hôm nay mùng 1 Âm lịch."
            lunar.day == 15 -> parts += "Hôm nay ngày Rằm."
        }
        return parts.take(3).joinToString(" ")
    }

    fun analyzeNomAm(tempC: Double, humidity: Int, dewPointC: Double): MoldHumidityStatus {
        val spread = tempC - dewPointC
        val dew = dewPointC.roundToInt()
        return when {
            humidity >= 88 && spread <= 2.2 && tempC in 16.0..28.0 -> MoldHumidityStatus(
                isNomAmRisk = true,
                levelLabel = "Nồm ẩm cao",
                detail = "Điểm sương $dew° sát nhiệt độ ngoài trời. Đóng kín cửa và bật chế độ hút ẩm.",
                severity = 2
            )
            humidity >= 82 && spread <= 3.5 -> MoldHumidityStatus(
                isNomAmRisk = true,
                levelLabel = "Ẩm ướt",
                detail = "Độ ẩm $humidity%, quần áo lâu khô, chú ý chống ẩm đồ điện tử.",
                severity = 1
            )
            humidity <= 35 -> MoldHumidityStatus(
                isNomAmRisk = false,
                levelLabel = "Hanh khô",
                detail = "Độ ẩm chỉ $humidity%, nên uống đủ nước và dưỡng ẩm da."
            )
            else -> MoldHumidityStatus(
                isNomAmRisk = false,
                levelLabel = "Dễ chịu",
                detail = "Điểm sương $dew°, độ ẩm $humidity%."
            )
        }
    }

    /**
     * Dựng lại ảnh chụp thời tiết đúng với thời điểm hiện tại từ dữ liệu đã lưu:
     * lấy giờ gần nhất, bỏ những ngày đã qua và đặt lại nhãn "Hôm nay".
     */
    fun resolveLiveSnapshot(snapshot: WeatherSnapshot, now: Instant = Instant.now()): WeatherSnapshot {
        val rolled = rollToToday(snapshot, now)
        val nowSec = now.epochSecond
        if (abs(nowSec - snapshot.fetchedAtMillis / 1000) < 2700) return rolled
        val nearest = snapshot.hourly48h.minByOrNull { abs(it.epochSeconds - nowSec) } ?: return rolled
        // Dữ liệu quá cũ, không còn giờ nào khớp: giữ nguyên thay vì lấy bừa giờ cuối cùng.
        if (abs(nearest.epochSeconds - nowSec) > 5400) return rolled
        val sameHourYesterday = snapshot.hourly48h.firstOrNull { it.epochSeconds == nearest.epochSeconds - 86400 }?.temperature
        return rolled.copy(
            currentTemp = nearest.temperature,
            feelsLike = nearest.apparentTemperature,
            humidity = nearest.humidity,
            dewPoint = nearest.dewPoint,
            windSpeedKmh = nearest.windSpeedKmh,
            windDirectionDeg = nearest.windDirectionDeg ?: snapshot.windDirectionDeg,
            uvIndex = nearest.uvIndex,
            weatherCode = nearest.weatherCode,
            isDay = nearest.isDay,
            yesterdaySameHourTemp = sameHourYesterday
                ?: snapshot.yesterdaySameHourTemp.takeIf { snapshot.ageMillis(now.toEpochMilli()) < STALE_AFTER_MS }
        )
    }

    private fun rollToToday(snapshot: WeatherSnapshot, now: Instant): WeatherSnapshot {
        val today = now.atZone(snapshot.zone()).toLocalDate()
        val todayIso = today.toString()
        val first = snapshot.daily7d.firstOrNull() ?: return snapshot
        if (first.dateIso == todayIso) return snapshot
        val remaining = snapshot.daily7d.filter { it.dateIso >= todayIso }
            .map { it.copy(dayLabel = dayLabel(it.dateIso, today)) }
        val head = remaining.firstOrNull() ?: return snapshot
        return snapshot.copy(
            daily7d = remaining,
            tempMaxToday = head.tempMax,
            tempMinToday = head.tempMin,
            sunriseIso = head.sunriseIso,
            sunsetIso = head.sunsetIso
        )
    }

    fun dayLabel(dateIso: String, today: LocalDate): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
        return if (date == today) "Hôm nay" else shortWeekday(date.dayOfWeek.value)
    }

    fun shortWeekday(dayOfWeek: Int): String = if (dayOfWeek == 7) "CN" else "Th ${dayOfWeek + 1}"

    fun longWeekday(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Thứ Hai"; 2 -> "Thứ Ba"; 3 -> "Thứ Tư"; 4 -> "Thứ Năm"
        5 -> "Thứ Sáu"; 6 -> "Thứ Bảy"; else -> "Chủ Nhật"
    }

    /** Các giờ kể từ giờ hiện tại (giờ đang diễn ra là phần tử đầu tiên). */
    fun nextHourlyItems(snapshot: WeatherSnapshot, count: Int = 24, now: Instant = Instant.now()): List<HourlyForecast> {
        val startOfHour = now.epochSecond - 3599
        val items = snapshot.hourly48h.filter { it.epochSeconds >= startOfHour }.take(count)
        val first = items.firstOrNull() ?: return items
        if (first.epochSeconds > now.epochSecond) return items
        // Ô "bây giờ" phải khớp với nhiệt độ lớn phía trên, không lấy số dự báo tròn giờ
        return listOf(
            first.copy(
                temperature = snapshot.currentTemp, apparentTemperature = snapshot.feelsLike,
                weatherCode = snapshot.weatherCode, isDay = snapshot.isDay,
                humidity = snapshot.humidity, windSpeedKmh = snapshot.windSpeedKmh
            )
        ) + items.drop(1)
    }

    fun buildCommuteAdvices(
        snapshot: WeatherSnapshot,
        settings: SolunaSettings,
        now: Instant = Instant.now()
    ): List<CommuteAdvice> {
        val zone = snapshot.zone()
        val nowLocal = now.atZone(zone).toLocalDateTime()
        val slots = listOf(
            Triple("Sáng", settings.morningCommuteHour, settings.morningCommuteMinute),
            Triple("Chiều", settings.eveningCommuteHour, settings.eveningCommuteMinute)
        )

        return slots.map { (name, h, m) ->
            val label = "$name ${"%02d:%02d".format(h, m)}"
            val slotToday = nowLocal.toLocalDate().atTime(h.coerceIn(0, 23), m.coerceIn(0, 59))
            // Đã qua giờ ra đường hôm nay (cho trễ 30 phút) thì chuyển sang ngày mai
            val isTomorrow = slotToday.plusMinutes(30).isBefore(nowLocal)
            val target = (if (isTomorrow) slotToday.plusDays(1) else slotToday).atZone(zone).toEpochSecond()
            val match = snapshot.hourly48h.minByOrNull { abs(it.epochSeconds - target) }
                ?.takeIf { abs(it.epochSeconds - target) <= 3600 }

            if (match == null) {
                CommuteAdvice(label, h, snapshot.currentTemp, 0, "Chưa có dự báo", false, isTomorrow)
            } else {
                val (badge, warn) = when {
                    match.weatherCode in 95..99 -> "Có dông" to true
                    match.rainProbability >= 55 || match.precipitationMm >= 1.5 -> "Mang áo mưa" to true
                    match.rainProbability >= 35 -> "Có thể mưa" to true
                    match.windSpeedKmh >= 30.0 -> "Gió mạnh" to true
                    match.temperature <= 15.0 -> "Trời lạnh" to true
                    match.apparentTemperature >= 38.0 -> "Oi nóng" to true
                    match.uvIndex >= 7.0 -> "Nắng gắt" to true
                    else -> "Thuận lợi" to false
                }
                CommuteAdvice(label, h, match.temperature, match.rainProbability, badge, warn, isTomorrow)
            }
        }
    }

    fun buildLifestyleIndices(snapshot: WeatherSnapshot, windUnitMs: Boolean = false): List<LifestyleIndex> {
        val next4h = nextHourlyItems(snapshot, 4)
        val maxRain = next4h.maxOfOrNull { it.rainProbability } ?: 0
        val nom = analyzeNomAm(snapshot.currentTemp, snapshot.humidity, snapshot.dewPoint)
        val air = snapshot.airQuality
        val (aqiLabel, _) = aqiLabelAndColor(air.usAqi)
        val wind = formatWind(snapshot.windSpeedKmh, windUnitMs)

        val commuteIdx = when {
            isRainCode(snapshot.weatherCode) -> LifestyleIndex(
                LifestyleKind.COMMUTE, "Đi lại", "Mang áo mưa", "Trời đang mưa, đường trơn nên đi chậm.", true
            )
            maxRain >= 55 -> LifestyleIndex(
                LifestyleKind.COMMUTE, "Đi lại", "Mang áo mưa",
                "Khả năng mưa tới $maxRain% trong 4 giờ tới.", true
            )
            snapshot.windSpeedKmh >= 30 -> LifestyleIndex(
                LifestyleKind.COMMUTE, "Đi lại", "Gió mạnh", "Gió $wind, chú ý giữ chắc tay lái.", true
            )
            snapshot.visibilityKm in 0.0..1.5 -> LifestyleIndex(
                LifestyleKind.COMMUTE, "Đi lại", "Tầm nhìn kém",
                "Chỉ nhìn rõ khoảng ${String.format(Locale.US, "%.1f", snapshot.visibilityKm)} km, nên bật đèn xe.", true
            )
            else -> LifestyleIndex(LifestyleKind.COMMUTE, "Đi lại", "Thuận lợi", "Đường khô, gió $wind.", false)
        }

        val healthIdx = when {
            !air.isAvailable() -> LifestyleIndex(
                LifestyleKind.HEALTH, "Hô hấp", "Chưa rõ", "Chưa lấy được số liệu không khí.", false
            )
            air.usAqi > 150 -> LifestyleIndex(
                LifestyleKind.HEALTH, "Hô hấp", aqiLabel,
                "Đeo khẩu trang lọc bụi, hạn chế ra ngoài lâu." + (air.pm25Text()?.let { " Bụi mịn $it." } ?: ""), true
            )
            air.usAqi > 100 -> LifestyleIndex(
                LifestyleKind.HEALTH, "Hô hấp", "Cẩn trọng",
                "Không khí mức ${aqiLabel.lowercase()}, hạn chế vận động mạnh ngoài trời.", true
            )
            else -> LifestyleIndex(
                LifestyleKind.HEALTH, "Hô hấp", "An toàn",
                "Không khí ${aqiLabel.lowercase()}" + (air.pm25Text()?.let { ", bụi mịn $it." } ?: "."), false
            )
        }

        val laundryIdx = when {
            maxRain >= 45 || isRainCode(snapshot.weatherCode) -> LifestyleIndex(
                LifestyleKind.LAUNDRY, "Phơi đồ", "Không nên phơi", "Có thể mưa ($maxRain%), nên phơi nơi có mái che.", true
            )
            nom.isNomAmRisk -> LifestyleIndex(LifestyleKind.LAUNDRY, "Phơi đồ", nom.levelLabel, nom.detail, true)
            snapshot.humidity >= 70 -> LifestyleIndex(
                LifestyleKind.LAUNDRY, "Phơi đồ", "Khô chậm", "Độ ẩm ${snapshot.humidity}%, nên phơi chỗ thoáng gió.", false
            )
            else -> LifestyleIndex(
                LifestyleKind.LAUNDRY, "Phơi đồ", "Khô nhanh", "Độ ẩm ${snapshot.humidity}%, hợp để phơi đồ và mở cửa.", false
            )
        }

        return listOf(commuteIdx, healthIdx, laundryIdx)
    }

    fun isQuietHoursNow(settings: SolunaSettings, now: LocalDateTime = LocalDateTime.now()): Boolean {
        if (!settings.quietHoursEnabled) return false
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

    /** Vị trí mặt trời giữa bình minh (0) và hoàng hôn (1); ngoài khoảng đó là ban đêm. */
    fun sunProgress(sunriseIso: String, sunsetIso: String, now: LocalDateTime): Float? {
        val sr = parseIso(sunriseIso) ?: return null
        val ss = parseIso(sunsetIso) ?: return null
        val total = java.time.Duration.between(sr, ss).toMinutes()
        if (total <= 0) return null
        return java.time.Duration.between(sr, now).toMinutes().toFloat() / total
    }

    fun parseIso(iso: String): LocalDateTime? = runCatching { LocalDateTime.parse(iso) }.getOrNull()

    fun clockLabel(iso: String): String = parseIso(iso)?.let { "%02d:%02d".format(it.hour, it.minute) } ?: "--:--"

    fun weekTemperatureRange(days: List<DailyForecast>): Pair<Double, Double> {
        val lo = days.minOfOrNull { it.tempMin } ?: 10.0
        val hi = days.maxOfOrNull { it.tempMax } ?: 35.0
        return lo to maxOf(hi, lo + 1.0)
    }
}
