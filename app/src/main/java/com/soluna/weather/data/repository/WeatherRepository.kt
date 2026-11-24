package com.soluna.weather.data.repository

import android.content.Context
import com.soluna.weather.data.local.SolunaStorage
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.data.model.WidgetForecastMode
import com.soluna.weather.data.remote.WeatherApiClient
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.util.LocationHelper

class WeatherRepository(
    private val context: Context,
    val storage: SolunaStorage = SolunaStorage(context),
    private val api: WeatherApiClient = WeatherApiClient()
) {

    fun getSettings(): SolunaSettings = storage.loadSettings()

    fun updateSettings(transform: (SolunaSettings) -> SolunaSettings): SolunaSettings {
        val updated = transform(storage.loadSettings())
        storage.saveSettings(updated)
        return updated
    }

    fun getSmartCachedWeather(): WeatherSnapshot? {
        val settings = storage.loadSettings()
        val active = settings.currentLocation()
        val cached = storage.loadCachedWeather(active.id) ?: storage.loadLastActiveWeather()
        return cached?.let { WeatherAnalyzer.resolveLiveSnapshot(it) }
    }

    fun getAllLocationSnapshots(): Map<String, WeatherSnapshot> {
        val settings = storage.loadSettings()
        val map = mutableMapOf<String, WeatherSnapshot>()
        for (loc in settings.safeLocations()) {
            storage.loadCachedWeather(loc.id)?.let {
                map[loc.id] = WeatherAnalyzer.resolveLiveSnapshot(it)
            }
        }
        return map
    }

    suspend fun refreshWeather(forceNetwork: Boolean = true): Result<WeatherSnapshot> {
        val settings = storage.loadSettings()
        if (!forceNetwork && WeatherAnalyzer.isQuietHoursNow(settings)) {
            val cached = getSmartCachedWeather()
            if (cached != null) return Result.success(cached)
        }

        var targetLocation = settings.currentLocation()
        if (settings.useGpsLocation && targetLocation.isGps) {
            LocationHelper.getBestKnownLocation(context)?.let { loc ->
                val resolvedName = LocationHelper.resolveLocationName(context, loc.latitude, loc.longitude)
                    ?: api.reverseGeocodeNominatim(loc.latitude, loc.longitude)
                    ?: targetLocation.name
                targetLocation = targetLocation.copy(
                    name = resolvedName,
                    latitude = loc.latitude,
                    longitude = loc.longitude
                )
            }
        }

        return runCatching {
            val fresh = api.fetchFullWeather(targetLocation, settings.safeWaqiToken())
            storage.saveCachedWeather(fresh)
            fresh
        }.recoverCatching { err ->
            getSmartCachedWeather() ?: throw err
        }
    }

    suspend fun prefetchOtherSavedLocations(): Map<String, WeatherSnapshot> {
        val settings = storage.loadSettings()
        val map = getAllLocationSnapshots().toMutableMap()
        val now = System.currentTimeMillis()
        for (loc in settings.safeLocations()) {
            val existing = map[loc.id]
            if (existing == null || now - existing.fetchedAtMillis > 25 * 60 * 1000L) {
                runCatching {
                    val fresh = api.fetchFullWeather(loc, settings.safeWaqiToken())
                    storage.saveCachedWeather(fresh)
                    map[loc.id] = fresh
                }
            }
        }
        return map
    }

    suspend fun searchCity(query: String): List<SavedLocation> = api.searchLocations(query)

    suspend fun detectAndPinGpsLocation(): SavedLocation? {
        val loc = LocationHelper.getBestKnownLocation(context) ?: return null
        val name = LocationHelper.resolveLocationName(context, loc.latitude, loc.longitude)
            ?: api.reverseGeocodeNominatim(loc.latitude, loc.longitude)
            ?: "Vị trí hiện tại"
        val gpsSaved = SavedLocation(
            id = "gps_current",
            name = name,
            adminArea = "Định vị GPS",
            latitude = loc.latitude,
            longitude = loc.longitude,
            isGps = true
        )
        updateSettings { s ->
            val filtered = s.safeLocations().filterNot { it.isGps }
            s.copy(
                savedLocations = listOf(gpsSaved) + filtered,
                activeLocationIndex = 0,
                useGpsLocation = true
            )
        }
        return gpsSaved
    }

    fun cycleNextLocation(): SolunaSettings {
        return updateSettings { s ->
            val list = s.safeLocations()
            if (list.size <= 1) s
            else s.copy(activeLocationIndex = (s.activeLocationIndex + 1) % list.size)
        }
    }

    fun toggleWidgetForecastMode(): SolunaSettings {
        return updateSettings { s ->
            val ws = s.safeWidgetStyle()
            val cur = ws.forecastMode ?: WidgetForecastMode.HOURLY
            val next = if (cur == WidgetForecastMode.HOURLY) WidgetForecastMode.DAILY else WidgetForecastMode.HOURLY
            s.copy(widgetStyle = ws.copy(forecastMode = next))
        }
    }
}
