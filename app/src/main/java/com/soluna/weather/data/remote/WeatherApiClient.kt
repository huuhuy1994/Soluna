package com.soluna.weather.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.soluna.weather.data.model.AirQualityData
import com.soluna.weather.data.model.DailyForecast
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.WeatherAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

class WeatherApiClient {

    suspend fun fetchFullWeather(
        location: SavedLocation,
        waqiToken: String = ""
    ): WeatherSnapshot = withContext(Dispatchers.IO) {
        val lat = String.format(Locale.US, "%.4f", location.latitude)
        val lon = String.format(Locale.US, "%.4f", location.longitude)

        val weatherUrl = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,dew_point_2m,visibility,pressure_msl,cloud_cover" +
            "&hourly=temperature_2m,relative_humidity_2m,dew_point_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,wind_speed_10m,wind_direction_10m,uv_index,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,precipitation_sum,wind_speed_10m_max" +
            "&past_days=1&forecast_days=10&timezone=auto"

        // Tải song song để thời gian chờ bằng yêu cầu chậm nhất, không phải tổng của cả hai.
        coroutineScope {
            val air = async { fetchAirQuality(lat, lon, waqiToken) }
            val body = executeGet(weatherUrl)
            parseForecast(body, location, air.await(), Instant.now())
        }
    }

    /** Tách riêng để kiểm thử được mà không cần mạng. */
    internal fun parseForecast(
        body: String,
        location: SavedLocation,
        air: AirQualityData,
        now: Instant
    ): WeatherSnapshot {
        val root = JsonParser.parseString(body).asJsonObject
        val current = root.getAsJsonObject("current") ?: throw IllegalStateException("Thiếu dữ liệu hiện tại")
        val hourly = root.getAsJsonObject("hourly") ?: throw IllegalStateException("Thiếu dự báo theo giờ")
        val daily = root.getAsJsonObject("daily") ?: throw IllegalStateException("Thiếu dự báo theo ngày")
        val curTemp = current.optDoubleOrNull("temperature_2m") ?: throw IllegalStateException("Thiếu nhiệt độ hiện tại")

        // timezone=auto: mọi mốc giờ trả về là giờ địa phương của địa điểm, không phải của máy.
        val offsetSeconds = root.optInt("utc_offset_seconds", 0)
        val zone = ZoneOffset.ofTotalSeconds(offsetSeconds)
        val nowHour = now.atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.HOURS)
        val yesterdaySameHour = nowHour.minusDays(1)
        val today = nowHour.toLocalDate()

        val times = hourly.getAsJsonArray("time")
        val temps = hourly.getAsJsonArray("temperature_2m")
        val appTemps = hourly.getAsJsonArray("apparent_temperature")
        val hums = hourly.getAsJsonArray("relative_humidity_2m")
        val dews = hourly.getAsJsonArray("dew_point_2m")
        val rainProbs = hourly.getAsJsonArray("precipitation_probability")
        val precips = hourly.getAsJsonArray("precipitation")
        val codes = hourly.getAsJsonArray("weather_code")
        val winds = hourly.getAsJsonArray("wind_speed_10m")
        val windDirs = hourly.getAsJsonArray("wind_direction_10m")
        val uvs = hourly.getAsJsonArray("uv_index")
        val isDays = hourly.getAsJsonArray("is_day")

        val humidityNow = current.optInt("relative_humidity_2m", 65)
        val dewNow = current.optDoubleOrNull("dew_point_2m") ?: (curTemp - (100 - humidityNow) / 5.0)

        var yesterdayTemp: Double? = null
        var currentUv = 0.0
        val hourlyList = mutableListOf<HourlyForecast>()

        for (i in 0 until (times?.size() ?: 0)) {
            val tStr = times.optStringAt(i, "")
            val ldt = runCatching { LocalDateTime.parse(tStr) }.getOrNull() ?: continue
            // Giờ thiếu nhiệt độ thì bỏ qua, không điền số thay thế.
            val temp = temps.optDoubleOrNullAt(i) ?: continue

            if (ldt == yesterdaySameHour) yesterdayTemp = temp
            if (ldt == nowHour) currentUv = uvs.optDoubleAt(i, 0.0)
            if (!ldt.isBefore(nowHour.minusHours(1)) && hourlyList.size < 50) {
                hourlyList.add(
                    HourlyForecast(
                        epochSeconds = ldt.toEpochSecond(zone),
                        isoTime = tStr,
                        hourLabel = "%02d:00".format(ldt.hour),
                        temperature = temp,
                        apparentTemperature = appTemps.optDoubleAt(i, temp),
                        humidity = hums.optIntAt(i, humidityNow),
                        dewPoint = dews.optDoubleAt(i, dewNow),
                        rainProbability = rainProbs.optIntAt(i, 0),
                        precipitationMm = precips.optDoubleAt(i, 0.0),
                        weatherCode = codes.optIntAt(i, 2),
                        windSpeedKmh = winds.optDoubleAt(i, 0.0),
                        uvIndex = uvs.optDoubleAt(i, 0.0),
                        isDay = isDays.optIntAt(i, 1) == 1,
                        windDirectionDeg = windDirs.optIntOrNullAt(i)
                    )
                )
            }
        }

        val dTimes = daily.getAsJsonArray("time")
        val dCodes = daily.getAsJsonArray("weather_code")
        val dMax = daily.getAsJsonArray("temperature_2m_max")
        val dMin = daily.getAsJsonArray("temperature_2m_min")
        val dRain = daily.getAsJsonArray("precipitation_probability_max")
        val dRainSum = daily.getAsJsonArray("precipitation_sum")
        val dWind = daily.getAsJsonArray("wind_speed_10m_max")
        val dUv = daily.getAsJsonArray("uv_index_max")
        val dSunrise = daily.getAsJsonArray("sunrise")
        val dSunset = daily.getAsJsonArray("sunset")

        val dailyList = mutableListOf<DailyForecast>()
        for (i in 0 until (dTimes?.size() ?: 0)) {
            val dStr = dTimes.optStringAt(i, "")
            val date = runCatching { LocalDate.parse(dStr) }.getOrNull() ?: continue
            if (date.isBefore(today)) continue
            val hi = dMax.optDoubleOrNullAt(i) ?: continue
            val lo = dMin.optDoubleOrNullAt(i) ?: continue
            dailyList.add(
                DailyForecast(
                    dateIso = dStr,
                    dayLabel = WeatherAnalyzer.dayLabel(dStr, today),
                    weatherCode = dCodes.optIntAt(i, 2),
                    tempMax = hi,
                    tempMin = lo,
                    rainProbabilityMax = dRain.optIntAt(i, 0),
                    uvIndexMax = dUv.optDoubleAt(i, 0.0),
                    sunriseIso = dSunrise.optStringAt(i, "${dStr}T06:00"),
                    sunsetIso = dSunset.optStringAt(i, "${dStr}T18:00"),
                    precipitationSumMm = dRainSum.optDoubleOrNullAt(i),
                    windMaxKmh = dWind.optDoubleOrNullAt(i)
                )
            )
        }
        val head = dailyList.firstOrNull() ?: throw IllegalStateException("Thiếu dự báo theo ngày")

        return WeatherSnapshot(
            location = location,
            fetchedAtMillis = now.toEpochMilli(),
            currentTemp = curTemp,
            feelsLike = current.optDoubleOrNull("apparent_temperature") ?: curTemp,
            humidity = humidityNow,
            dewPoint = dewNow,
            windSpeedKmh = current.optDoubleOrNull("wind_speed_10m") ?: 0.0,
            visibilityKm = current.optDoubleOrNull("visibility")?.div(1000.0) ?: -1.0,
            uvIndex = currentUv,
            weatherCode = current.optInt("weather_code", 2),
            isDay = current.optInt("is_day", 1) == 1,
            // Cao/thấp trong ngày phải bao được nhiệt độ đang đo
            tempMaxToday = maxOf(head.tempMax, curTemp),
            tempMinToday = minOf(head.tempMin, curTemp),
            yesterdaySameHourTemp = yesterdayTemp,
            sunriseIso = head.sunriseIso,
            sunsetIso = head.sunsetIso,
            airQuality = air,
            hourly48h = hourlyList,
            daily7d = dailyList.take(10),
            utcOffsetSeconds = offsetSeconds,
            pressureHpa = current.optDoubleOrNull("pressure_msl"),
            windDirectionDeg = current.optDoubleOrNull("wind_direction_10m")?.roundToInt(),
            windGustKmh = current.optDoubleOrNull("wind_gusts_10m"),
            cloudCoverPercent = current.optDoubleOrNull("cloud_cover")?.roundToInt()
        )
    }

    private fun fetchAirQuality(lat: String, lon: String, waqiToken: String): AirQualityData {
        if (waqiToken.isNotBlank()) {
            runCatching {
                val token = URLEncoder.encode(waqiToken.trim(), "UTF-8")
                parseWaqi(executeGet("https://api.waqi.info/feed/geo:$lat;$lon/?token=$token"))
            }.getOrNull()?.let { return it }
        }
        return runCatching {
            val url = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=$lat&longitude=$lon&current=us_aqi,pm2_5,pm10"
            parseOpenMeteoAir(executeGet(url))
        }.getOrNull() ?: AirQualityData.Unavailable
    }

    internal fun parseOpenMeteoAir(body: String): AirQualityData? {
        val current = JsonParser.parseString(body).asJsonObject.getAsJsonObject("current") ?: return null
        val aqi = current.optDoubleOrNull("us_aqi") ?: return null
        return AirQualityData(
            usAqi = aqi.roundToInt(),
            pm25 = current.optDoubleOrNull("pm2_5") ?: -1.0,
            pm10 = current.optDoubleOrNull("pm10") ?: -1.0,
            source = "Open-Meteo"
        )
    }

    internal fun parseWaqi(body: String): AirQualityData? {
        val obj = JsonParser.parseString(body).asJsonObject
        if (obj.get("status")?.takeIf { it.isJsonPrimitive }?.asString != "ok") return null
        val data = obj.getAsJsonObject("data") ?: return null
        // Trạm mất tín hiệu trả về "-" thay cho số
        val aqi = data.optDoubleOrNull("aqi")?.roundToInt() ?: return null
        val iaqi = data.getAsJsonObject("iaqi")
        // WAQI trả về chỉ số phụ (AQI) của từng chất, phải quy ngược ra nồng độ µg/m³
        val pm25 = iaqi?.getAsJsonObject("pm25")?.optDoubleOrNull("v")?.let { subIndexToConcentration(it, PM25_BREAKS) }
        val pm10 = iaqi?.getAsJsonObject("pm10")?.optDoubleOrNull("v")?.let { subIndexToConcentration(it, PM10_BREAKS) }
        return AirQualityData(aqi, pm25 ?: -1.0, pm10 ?: -1.0, "Trạm WAQI")
    }

    private fun subIndexToConcentration(index: Double, breaks: DoubleArray): Double {
        val steps = doubleArrayOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0, 500.0)
        for (i in 0 until steps.lastIndex) {
            if (index <= steps[i + 1]) {
                val f = ((index - steps[i]) / (steps[i + 1] - steps[i])).coerceIn(0.0, 1.0)
                return breaks[i] + f * (breaks[i + 1] - breaks[i])
            }
        }
        return breaks.last()
    }

    suspend fun searchLocations(query: String): List<SavedLocation> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList<SavedLocation>()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=8&language=vi&format=json"
        val body = executeGet(url)
        val obj = JsonParser.parseString(body).asJsonObject
        val results = obj.getAsJsonArray("results") ?: return@withContext emptyList<SavedLocation>()
        val list = mutableListOf<SavedLocation>()
        for (i in 0 until results.size()) {
            val item = results[i].asJsonObject
            val name = item.get("name")?.takeIf { !it.isJsonNull }?.asString ?: continue
            val admin = listOfNotNull(
                item.get("admin1")?.takeIf { !it.isJsonNull }?.asString,
                item.get("country")?.takeIf { !it.isJsonNull }?.asString
            ).joinToString(", ")
            val lat = item.optDoubleOrNull("latitude") ?: continue
            val lon = item.optDoubleOrNull("longitude") ?: continue
            list.add(SavedLocation("${name}_${lat}_${lon}", name, admin, lat, lon))
        }
        list
    }

    suspend fun reverseGeocodeNominatim(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&accept-language=vi"
            val addr = JsonParser.parseString(executeGet(url)).asJsonObject.getAsJsonObject("address")
            listOf("suburb", "quarter", "city_district", "town", "county", "city", "state")
                .firstNotNullOfOrNull { k -> addr?.get(k)?.takeIf { !it.isJsonNull }?.asString }
        }.getOrNull()
    }

    private fun executeGet(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", HttpClient.USER_AGENT).build()
        HttpClient.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string() ?: throw IllegalStateException("Empty body")
        }
    }

    private fun JsonObject.optDoubleOrNull(key: String): Double? =
        runCatching { get(key)?.takeIf { !it.isJsonNull }?.asDouble }.getOrNull()

    private fun JsonObject.optInt(key: String, fallback: Int): Int =
        optDoubleOrNull(key)?.roundToInt() ?: fallback

    private fun JsonArray?.optDoubleOrNullAt(idx: Int): Double? =
        runCatching { this?.get(idx)?.takeIf { !it.isJsonNull }?.asDouble }.getOrNull()

    private fun JsonArray?.optDoubleAt(idx: Int, fallback: Double): Double = optDoubleOrNullAt(idx) ?: fallback

    private fun JsonArray?.optIntOrNullAt(idx: Int): Int? = optDoubleOrNullAt(idx)?.roundToInt()

    private fun JsonArray?.optIntAt(idx: Int, fallback: Int): Int = optIntOrNullAt(idx) ?: fallback

    private fun JsonArray?.optStringAt(idx: Int, fallback: String): String =
        runCatching { this?.get(idx)?.takeIf { !it.isJsonNull }?.asString }.getOrNull() ?: fallback

    private companion object {
        val PM25_BREAKS = doubleArrayOf(0.0, 12.0, 35.4, 55.4, 150.4, 250.4, 500.4)
        val PM10_BREAKS = doubleArrayOf(0.0, 54.0, 154.0, 254.0, 354.0, 424.0, 604.0)
    }
}
