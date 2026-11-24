package com.soluna.weather.data.remote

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
import java.time.Instant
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

        // 1. Open-Meteo Weather API (includes past_days=1 for exact yesterday same-hour comparison)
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
            val tStr = times[i].asString
            val ldt = runCatching { LocalDateTime.parse(tStr, isoFmt) }.getOrNull() ?: continue
            val temp = temps[i].asDouble

            if (ldt == yesterdaySameHour) {
                yesterdayTemp = temp
            }
            if (ldt == nowHour) {
                currentUv = uvs[i].asDouble
            }
            if (!ldt.isBefore(nowHour.minusHours(1)) && hourlyList.size < 48) {
                val epochSec = ldt.atZone(zone).toEpochSecond()
                hourlyList.add(
                    HourlyForecast(
                        epochSeconds = epochSec,
                        isoTime = tStr,
                        hourLabel = "%02d:00".format(ldt.hour),
                        temperature = temp,
                        apparentTemperature = appTemps[i].asDouble,
                        humidity = hums[i].asInt,
                        dewPoint = dews[i].asDouble,
                        rainProbability = rainProbs[i].asInt,
                        precipitationMm = precips[i].asDouble,
                        weatherCode = codes[i].asInt,
                        windSpeedKmh = winds[i].asDouble,
                        uvIndex = uvs[i].asDouble,
                        isDay = isDays[i].asInt == 1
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
            val dStr = dTimes[i].asString
            if (dStr == todayStr) todayIndex = i
            if (dStr >= todayStr) {
                val ld = LocalDate.parse(dStr)
                val dayName = if (dStr == todayStr) "Hôm nay" else vietnameseWeekday(ld.dayOfWeek.value)
                dailyList.add(
                    DailyForecast(
                        dateIso = dStr,
                        dayLabel = dayName,
                        weatherCode = dCodes[i].asInt,
                        tempMax = dMax[i].asDouble,
                        tempMin = dMin[i].asDouble,
                        rainProbabilityMax = dRain[i].asInt,
                        uvIndexMax = dUv[i].asDouble,
                        sunriseIso = dSunrise[i].asString,
                        sunsetIso = dSunset[i].asString
                    )
                )
            }
        }

        // 2. Air Quality (WAQI optional if token supplied, otherwise Open-Meteo Air Quality)
        val aqi = fetchAirQuality(lat, lon, waqiToken)

        val todayDaily = dailyList.firstOrNull()
        WeatherSnapshot(
            location = location,
            fetchedAtMillis = System.currentTimeMillis(),
            currentTemp = current.get("temperature_2m").asDouble,
            feelsLike = current.get("apparent_temperature").asDouble,
            humidity = current.get("relative_humidity_2m").asInt,
            dewPoint = current.get("dew_point_2m").asDouble,
            windSpeedKmh = current.get("wind_speed_10m").asDouble,
            visibilityKm = (current.get("visibility")?.asDouble ?: 10000.0) / 1000.0,
            uvIndex = currentUv,
            weatherCode = current.get("weather_code").asInt,
            isDay = current.get("is_day").asInt == 1,
            tempMaxToday = todayDaily?.tempMax ?: dMax[todayIndex].asDouble,
            tempMinToday = todayDaily?.tempMin ?: dMin[todayIndex].asDouble,
            yesterdaySameHourTemp = yesterdayTemp,
            sunriseIso = todayDaily?.sunriseIso ?: dSunrise[todayIndex].asString,
            sunsetIso = todayDaily?.sunsetIso ?: dSunset[todayIndex].asString,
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
                if (obj.get("status")?.asString == "ok") {
                    val data = obj.getAsJsonObject("data")
                    val aqi = data.get("aqi").asInt
                    val iaqi = data.getAsJsonObject("iaqi")
                    val pm25 = iaqi?.getAsJsonObject("pm25")?.get("v")?.asDouble ?: 0.0
                    val pm10 = iaqi?.getAsJsonObject("pm10")?.get("v")?.asDouble ?: 0.0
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
                usAqi = current.get("us_aqi")?.asInt ?: 40,
                pm25 = current.get("pm2_5")?.asDouble ?: 10.0,
                pm10 = current.get("pm10")?.asDouble ?: 18.0,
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
            val name = item.get("name")?.asString ?: continue
            val admin = listOfNotNull(
                item.get("admin1")?.asString,
                item.get("country")?.asString
            ).joinToString(", ")
            val lat = item.get("latitude").asDouble
            val lon = item.get("longitude").asDouble
            list.add(
                SavedLocation(
                    id = "${name}_${lat}_${lon}",
                    name = name,
                    adminArea = admin,
                    latitude = lat,
                    longitude = lon
                )
            )
        }
        list
    }

    suspend fun reverseGeocodeNominatim(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&accept-language=vi"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SolunaWeatherAndroid/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val addr = JsonParser.parseString(body).asJsonObject.getAsJsonObject("address")
                addr?.get("suburb")?.asString
                    ?: addr?.get("quarter")?.asString
                    ?: addr?.get("city_district")?.asString
                    ?: addr?.get("county")?.asString
                    ?: addr?.get("city")?.asString
                    ?: addr?.get("state")?.asString
            }
        }.getOrNull()
    }

    private fun executeGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "SolunaWeatherAndroid/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string() ?: throw IllegalStateException("Empty body")
        }
    }

    private fun vietnameseWeekday(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Th 2"
        2 -> "Th 3"
        3 -> "Th 4"
        4 -> "Th 5"
        5 -> "Th 6"
        6 -> "Th 7"
        else -> "CN"
    }
}
