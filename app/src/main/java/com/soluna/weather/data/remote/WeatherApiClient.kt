package com.soluna.weather.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.soluna.weather.data.model.AirQualityData
import com.soluna.weather.data.model.DailyForecast
import com.soluna.weather.data.model.HourlyForecast
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class WeatherApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchFullWeather(
        location: SavedLocation,
        waqiToken: String = ""
    ): WeatherSnapshot = withContext(Dispatchers.IO) {
        val lat = String.format(Locale.US, "%.4f", location.latitude)
        val lon = String.format(Locale.US, "%.4f", location.longitude)

        val weatherUrl = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,dew_point_2m,visibility" +
            "&hourly=temperature_2m,relative_humidity_2m,dew_point_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,wind_speed_10m,uv_index,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max" +
            "&past_days=1&forecast_days=7&timezone=auto"

        val weatherBody = executeGet(weatherUrl)
        val root = JsonParser.parseString(weatherBody).asJsonObject
        val current = root.getAsJsonObject("current")
        val hourly = root.getAsJsonObject("hourly")
        val daily = root.getAsJsonObject("daily")

        val zone = ZoneId.systemDefault()
        val nowHour = LocalDateTime.now(zone).withMinute(0).withSecond(0).withNano(0)
        val yesterdaySameHour = nowHour.minusDays(1)
        val isoFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

        val times = hourly.getAsJsonArray("time")
        val temps = hourly.getAsJsonArray("temperature_2m")
        val appTemps = hourly.getAsJsonArray("apparent_temperature")
        val hums = hourly.getAsJsonArray("relative_humidity_2m")
        val dews = hourly.getAsJsonArray("dew_point_2m")
        val rainProbs = hourly.getAsJsonArray("precipitation_probability")
        val precips = hourly.getAsJsonArray("precipitation")
        val codes = hourly.getAsJsonArray("weather_code")
        val winds = hourly.getAsJsonArray("wind_speed_10m")
        val uvs = hourly.getAsJsonArray("uv_index")
        val isDays = hourly.getAsJsonArray("is_day")

        var yesterdayTemp: Double? = null
        var currentUv = 0.0
        val hourlyList = mutableListOf<HourlyForecast>()

        for (i in 0 until times.size()) {
            val tStr = times.optStringAt(i, "")
            val ldt = runCatching { LocalDateTime.parse(tStr, isoFmt) }.getOrNull() ?: continue
            val temp = temps.optDoubleAt(i, current.optDouble("temperature_2m", 22.0))

            if (ldt == yesterdaySameHour) {
                yesterdayTemp = temp
            }
            if (ldt == nowHour) {
                currentUv = uvs.optDoubleAt(i, 0.0)
            }
            if (!ldt.isBefore(nowHour.minusHours(1)) && hourlyList.size < 48) {
                val epochSec = ldt.atZone(zone).toEpochSecond()
                hourlyList.add(
                    HourlyForecast(
                        epochSeconds = epochSec,
                        isoTime = tStr,
                        hourLabel = "%02d:00".format(ldt.hour),
                        temperature = temp,
                        apparentTemperature = appTemps.optDoubleAt(i, temp),
                        humidity = hums.optIntAt(i, 65),
                        dewPoint = dews.optDoubleAt(i, 16.0),
                        rainProbability = rainProbs.optIntAt(i, 0),
                        precipitationMm = precips.optDoubleAt(i, 0.0),
                        weatherCode = codes.optIntAt(i, 1),
                        windSpeedKmh = winds.optDoubleAt(i, 8.0),
                        uvIndex = uvs.optDoubleAt(i, 0.0),
                        isDay = isDays.optIntAt(i, 1) == 1
                    )
                )
            }
        }

        val dTimes = daily.getAsJsonArray("time")
        val dCodes = daily.getAsJsonArray("weather_code")
        val dMax = daily.getAsJsonArray("temperature_2m_max")
        val dMin = daily.getAsJsonArray("temperature_2m_min")
        val dRain = daily.getAsJsonArray("precipitation_probability_max")
        val dUv = daily.getAsJsonArray("uv_index_max")
        val dSunrise = daily.getAsJsonArray("sunrise")
        val dSunset = daily.getAsJsonArray("sunset")

        val todayStr = LocalDate.now(zone).toString()
        val dailyList = mutableListOf<DailyForecast>()
        var todayIndex = 0
        for (i in 0 until dTimes.size()) {
            val dStr = dTimes.optStringAt(i, "")
            if (dStr == todayStr) todayIndex = i
            if (dStr >= todayStr && dStr.isNotBlank()) {
                val ld = LocalDate.parse(dStr)
                val dayName = if (dStr == todayStr) "Hôm nay" else vietnameseWeekday(ld.dayOfWeek.value)
                dailyList.add(
                    DailyForecast(
                        dateIso = dStr,
                        dayLabel = dayName,
                        weatherCode = dCodes.optIntAt(i, 1),
                        tempMax = dMax.optDoubleAt(i, 25.0),
                        tempMin = dMin.optDoubleAt(i, 18.0),
                        rainProbabilityMax = dRain.optIntAt(i, 0),
                        uvIndexMax = dUv.optDoubleAt(i, 5.0),
                        sunriseIso = dSunrise.optStringAt(i, "${dStr}T06:00"),
                        sunsetIso = dSunset.optStringAt(i, "${dStr}T17:30")
                    )
                )
            }
        }

        val aqi = fetchAirQuality(lat, lon, waqiToken)
        val todayDaily = dailyList.firstOrNull()
        val curTemp = current.optDouble("temperature_2m", 22.0)

        WeatherSnapshot(
            location = location,
            fetchedAtMillis = System.currentTimeMillis(),
            currentTemp = curTemp,
            feelsLike = current.optDouble("apparent_temperature", curTemp),
            humidity = current.optInt("relative_humidity_2m", 65),
            dewPoint = current.optDouble("dew_point_2m", 16.0),
            windSpeedKmh = current.optDouble("wind_speed_10m", 8.0),
            visibilityKm = current.optDouble("visibility", 10000.0) / 1000.0,
            uvIndex = currentUv,
            weatherCode = current.optInt("weather_code", 1),
            isDay = current.optInt("is_day", 1) == 1,
            tempMaxToday = todayDaily?.tempMax ?: dMax.optDoubleAt(todayIndex, curTemp + 3),
            tempMinToday = todayDaily?.tempMin ?: dMin.optDoubleAt(todayIndex, curTemp - 3),
            yesterdaySameHourTemp = yesterdayTemp,
            sunriseIso = todayDaily?.sunriseIso ?: dSunrise.optStringAt(todayIndex, "${todayStr}T06:00"),
            sunsetIso = todayDaily?.sunsetIso ?: dSunset.optStringAt(todayIndex, "${todayStr}T17:30"),
            airQuality = aqi,
            hourly48h = hourlyList,
            daily7d = dailyList.take(7)
        )
    }

    private fun fetchAirQuality(lat: String, lon: String, waqiToken: String): AirQualityData {
        if (waqiToken.isNotBlank()) {
            runCatching {
                val url = "https://api.waqi.info/feed/geo:$lat;$lon/?token=${waqiToken.trim()}"
                val body = executeGet(url)
                val obj = JsonParser.parseString(body).asJsonObject
                if (obj.get("status")?.takeIf { !it.isJsonNull }?.asString == "ok") {
                    val data = obj.getAsJsonObject("data")
                    val aqi = data.optInt("aqi", 42)
                    val iaqi = data.getAsJsonObject("iaqi")
                    val pm25 = iaqi?.getAsJsonObject("pm25")?.optDouble("v", 10.0) ?: 10.0
                    val pm10 = iaqi?.getAsJsonObject("pm10")?.optDouble("v", 18.0) ?: 18.0
                    return AirQualityData(aqi, pm25, pm10, "WAQI Ground Station")
                }
            }
        }
        return runCatching {
            val url = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=$lat&longitude=$lon&current=us_aqi,pm2_5,pm10"
            val body = executeGet(url)
            val current = JsonParser.parseString(body).asJsonObject.getAsJsonObject("current")
            AirQualityData(
                usAqi = current.optInt("us_aqi", 40),
                pm25 = current.optDouble("pm2_5", 10.0),
                pm10 = current.optDouble("pm10", 18.0),
                source = "Open-Meteo AQI"
            )
        }.getOrDefault(AirQualityData(42, 11.0, 19.0, "Ước tính"))
    }

    suspend fun searchLocations(query: String): List<SavedLocation> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=8&language=vi&format=json"
        val body = executeGet(url)
        val obj = JsonParser.parseString(body).asJsonObject
        val results = obj.getAsJsonArray("results") ?: return@withContext emptyList()
        val list = mutableListOf<SavedLocation>()
        for (i in 0 until results.size()) {
            val item = results[i].asJsonObject
            val name = item.get("name")?.takeIf { !it.isJsonNull }?.asString ?: continue
            val admin = listOfNotNull(
                item.get("admin1")?.takeIf { !it.isJsonNull }?.asString,
                item.get("country")?.takeIf { !it.isJsonNull }?.asString
            ).joinToString(", ")
            val lat = item.optDouble("latitude", 0.0)
            val lon = item.optDouble("longitude", 0.0)
            list.add(SavedLocation("${name}_${lat}_${lon}", name, admin, lat, lon))
        }
        list
    }

    suspend fun reverseGeocodeNominatim(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&accept-language=vi"
            val req = Request.Builder().url(url).header("User-Agent", "SolunaWeatherAndroid/1.5").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val addr = JsonParser.parseString(body).asJsonObject.getAsJsonObject("address")
                listOf("suburb", "quarter", "city_district", "county", "city", "state")
                    .firstNotNullOfOrNull { k -> addr?.get(k)?.takeIf { !it.isJsonNull }?.asString }
            }
        }.getOrNull()
    }

    private fun executeGet(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", "SolunaWeatherAndroid/1.5").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string() ?: throw IllegalStateException("Empty body")
        }
    }

    private fun JsonObject.optDouble(key: String, fallback: Double): Double =
        runCatching { get(key)?.takeIf { !it.isJsonNull }?.asDouble }.getOrNull() ?: fallback

    private fun JsonObject.optInt(key: String, fallback: Int): Int =
        runCatching { get(key)?.takeIf { !it.isJsonNull }?.asInt }.getOrNull() ?: fallback

    private fun JsonArray?.optDoubleAt(idx: Int, fallback: Double): Double =
        runCatching { this?.get(idx)?.takeIf { !it.isJsonNull }?.asDouble }.getOrNull() ?: fallback

    private fun JsonArray?.optIntAt(idx: Int, fallback: Int): Int =
        runCatching { this?.get(idx)?.takeIf { !it.isJsonNull }?.asInt }.getOrNull() ?: fallback

    private fun JsonArray?.optStringAt(idx: Int, fallback: String): String =
        runCatching { this?.get(idx)?.takeIf { !it.isJsonNull }?.asString }.getOrNull() ?: fallback

    private fun vietnameseWeekday(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Th 2"; 2 -> "Th 3"; 3 -> "Th 4"; 4 -> "Th 5"; 5 -> "Th 6"; 6 -> "Th 7"; else -> "CN"
    }
}
