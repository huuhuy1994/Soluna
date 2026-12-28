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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Kết quả một lần làm mới: có dữ liệu để hiện không, và dữ liệu đó có thật sự mới không. */
data class RefreshOutcome(
    val snapshot: WeatherSnapshot?,
    val fetched: Boolean,
    val error: Throwable? = null
)

class WeatherRepository(
    context: Context,
    val storage: SolunaStorage = SolunaStorage(context.applicationContext ?: context),
    private val api: WeatherApiClient = WeatherApiClient()
) {
    private val context: Context = context.applicationContext ?: context

    fun getSettings(): SolunaSettings = storage.loadSettings()

    /** Đọc–sửa–ghi phải trọn vẹn: widget, worker và giao diện cùng ghi vào một chỗ. */
    fun updateSettings(transform: (SolunaSettings) -> SolunaSettings): SolunaSettings = synchronized(SETTINGS_LOCK) {
        val updated = transform(storage.loadSettings())
        storage.saveSettings(updated)
        updated
    }

    /** Chỉ trả về dữ liệu của đúng địa điểm đang chọn, không mượn tạm nơi khác. */
    fun getSmartCachedWeather(settings: SolunaSettings = storage.loadSettings()): WeatherSnapshot? =
        storage.loadCachedWeather(settings.currentLocation().id)?.let { WeatherAnalyzer.resolveLiveSnapshot(it) }

    fun getAllLocationSnapshots(): Map<String, WeatherSnapshot> {
        val map = mutableMapOf<String, WeatherSnapshot>()
        for (loc in storage.loadSettings().safeLocations()) {
            storage.loadCachedWeather(loc.id)?.let { map[loc.id] = WeatherAnalyzer.resolveLiveSnapshot(it) }
        }
        return map
    }

    suspend fun refreshWeather(forceNetwork: Boolean = true): RefreshOutcome = withContext(Dispatchers.IO) {
        val settings = storage.loadSettings()
        if (!forceNetwork) {
            val cached = getSmartCachedWeather(settings)
            if (cached != null) {
                val isFresh = cached.ageMillis() < MIN_REFRESH_GAP_MS
                if (isFresh || WeatherAnalyzer.isQuietHoursNow(settings)) return@withContext RefreshOutcome(cached, false)
            }
        }

        var target = settings.currentLocation()
        if (target.isGps) target = followGps(target)

        try {
            val fresh = api.fetchFullWeather(target, settings.safeWaqiToken())
            storage.saveCachedWeather(fresh)
            RefreshOutcome(fresh, true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RefreshOutcome(getSmartCachedWeather(settings), false, e)
        }
    }

    /** Cập nhật toạ độ của địa điểm GPS nếu người dùng đã đi đủ xa, và lưu lại để lần sau dùng tiếp. */
    private suspend fun followGps(current: SavedLocation): SavedLocation {
        val loc = LocationHelper.getBestKnownLocation(context) ?: return current
        val moved = FloatArray(1)
        android.location.Location.distanceBetween(
            current.latitude, current.longitude, loc.latitude, loc.longitude, moved
        )
        if (moved[0] < MIN_GPS_MOVE_METERS) return current
        val name = nameOf(loc.latitude, loc.longitude)
        val updated = current.copy(
            name = name ?: "Vị trí hiện tại",
            latitude = loc.latitude,
            longitude = loc.longitude
        )
        // Chưa tra được tên thì không lưu toạ độ mới, để lần sau còn tra lại thay vì kẹt mãi với tên sai
        if (name == null) return updated
        updateSettings { s -> s.copy(savedLocations = s.safeLocations().map { if (it.isGps) updated else it }) }
        return updated
    }

    private suspend fun nameOf(lat: Double, lon: Double): String? =
        LocationHelper.resolveLocationName(context, lat, lon) ?: api.reverseGeocodeNominatim(lat, lon)

    suspend fun prefetchOtherSavedLocations(): Map<String, WeatherSnapshot> = withContext(Dispatchers.IO) {
        val settings = storage.loadSettings()
        val map = getAllLocationSnapshots().toMutableMap()
        for (loc in settings.safeLocations()) {
            val existing = map[loc.id]
            if (existing == null || existing.ageMillis() > 25 * 60 * 1000L) {
                try {
                    val fresh = api.fetchFullWeather(loc, settings.safeWaqiToken())
                    storage.saveCachedWeather(fresh)
                    map[loc.id] = fresh
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Giữ số liệu cũ của địa điểm này, thử lại ở lần sau
                }
            }
        }
        map
    }

    suspend fun searchCity(query: String): List<SavedLocation> = api.searchLocations(query)

    suspend fun detectAndPinGpsLocation(): SavedLocation? = withContext(Dispatchers.IO) {
        val loc = LocationHelper.awaitCurrentLocation(context) ?: return@withContext null
        val gpsSaved = SavedLocation(
            id = GPS_LOCATION_ID,
            name = nameOf(loc.latitude, loc.longitude) ?: "Vị trí hiện tại",
            adminArea = "Vị trí của bạn",
            latitude = loc.latitude,
            longitude = loc.longitude,
            isGps = true
        )
        updateSettings { s ->
            s.copy(
                savedLocations = listOf(gpsSaved) + s.safeLocations().filterNot { it.isGps },
                activeLocationIndex = 0,
                useGpsLocation = true,
                gpsPromptDismissed = true
            )
        }
        gpsSaved
    }

    fun cycleNextLocation(): SolunaSettings = updateSettings { s ->
        val list = s.safeLocations()
        if (list.size <= 1) s else s.copy(activeLocationIndex = (s.safeActiveIndex() + 1) % list.size)
    }

    fun toggleWidgetForecastMode(): SolunaSettings = updateSettings { s ->
        val ws = s.safeWidgetStyle()
        val next = if ((ws.forecastMode ?: WidgetForecastMode.HOURLY) == WidgetForecastMode.HOURLY) {
            WidgetForecastMode.DAILY
        } else {
            WidgetForecastMode.HOURLY
        }
        s.copy(widgetStyle = ws.copy(forecastMode = next))
    }

    companion object {
        const val GPS_LOCATION_ID = "gps_current"
        const val MIN_REFRESH_GAP_MS = 10 * 60 * 1000L
        private const val MIN_GPS_MOVE_METERS = 1500f
        private val SETTINGS_LOCK = Any()
    }
}
