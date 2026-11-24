package com.soluna.weather.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.soluna.weather.data.model.AppIconVariant
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.util.AppIconManager
import com.soluna.weather.widget.WidgetRenderer
import com.soluna.weather.worker.NotificationHelper
import com.soluna.weather.worker.WeatherSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class SolunaUiState(
    val settings: SolunaSettings = SolunaSettings(),
    val weather: WeatherSnapshot? = null,
    val locationSnapshots: Map<String, WeatherSnapshot> = emptyMap(),
    val isLoading: Boolean = false,
    val isOfflineFallback: Boolean = false,
    val statusMessage: String? = null,
    val searchResults: List<SavedLocation> = emptyList(),
    val isSearching: Boolean = false
)

class SolunaViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = WeatherRepository(application)

    private val _uiState = MutableStateFlow(
        SolunaUiState(
            settings = repo.getSettings(),
            weather = repo.getSmartCachedWeather(),
            locationSnapshots = repo.getAllLocationSnapshots()
        )
    )
    val uiState: StateFlow<SolunaUiState> = _uiState.asStateFlow()

    init {
        refreshWeather(force = true)
    }

    fun refreshWeather(force: Boolean = true) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, statusMessage = null)
            val res = repo.refreshWeather(forceNetwork = force)
            val snap = res.getOrNull() ?: repo.getSmartCachedWeather()
            val settings = repo.getSettings()
            val allMap = repo.getAllLocationSnapshots()
            _uiState.value = _uiState.value.copy(
                weather = snap,
                settings = settings,
                locationSnapshots = allMap,
                isLoading = false,
                isOfflineFallback = res.isFailure,
                statusMessage = if (res.isFailure) "Đang dùng bộ đệm ngoại tuyến 48h" else null
            )
            WidgetRenderer.updateAllWidgets(getApplication(), snap, settings)
            NotificationHelper.updateStatusBarTemperature(getApplication(), snap, settings.statusBarTempEnabled)
        }
    }

    fun prefetchAllLocations() {
        viewModelScope.launch {
            val all = repo.prefetchOtherSavedLocations()
            _uiState.value = _uiState.value.copy(locationSnapshots = all)
        }
    }

    fun searchCities(query: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearching = true)
            val found = runCatching { repo.searchCity(query) }.getOrDefault(emptyList())
            _uiState.value = _uiState.value.copy(searchResults = found, isSearching = false)
        }
    }

    fun addAndSelectLocation(loc: SavedLocation) {
        val updated = repo.updateSettings { s ->
            val existsIdx = s.safeLocations().indexOfFirst { it.id == loc.id }
            if (existsIdx >= 0) {
                s.copy(activeLocationIndex = existsIdx)
            } else {
                val newList = s.safeLocations() + loc
                s.copy(savedLocations = newList, activeLocationIndex = newList.lastIndex)
            }
        }
        _uiState.value = _uiState.value.copy(settings = updated, searchResults = emptyList())
        refreshWeather(force = true)
    }

    fun selectLocationIndex(index: Int) {
        val updated = repo.updateSettings { s ->
            s.copy(activeLocationIndex = index.coerceIn(0, (s.safeLocations().size - 1).coerceAtLeast(0)))
        }
        _uiState.value = _uiState.value.copy(settings = updated)
        refreshWeather(force = true)
    }

    fun removeLocation(index: Int) {
        val updated = repo.updateSettings { s ->
            if (s.safeLocations().size <= 1) s
            else {
                val mutable = s.safeLocations().toMutableList()
                mutable.removeAt(index)
                s.copy(
                    savedLocations = mutable,
                    activeLocationIndex = s.activeLocationIndex.coerceIn(0, mutable.lastIndex)
                )
            }
        }
        _uiState.value = _uiState.value.copy(settings = updated)
        refreshWeather(force = true)
    }

    fun detectGpsLocation() {
        viewModelScope.launch {
            val detected = repo.detectAndPinGpsLocation()
            if (detected != null) {
                _uiState.value = _uiState.value.copy(
                    settings = repo.getSettings(),
                    statusMessage = "Đã cập nhật vị trí GPS: ${detected.name}"
                )
                refreshWeather(force = true)
            } else {
                _uiState.value = _uiState.value.copy(
                    statusMessage = "Chưa lấy được GPS. Hãy cấp quyền vị trí trong Cài đặt."
                )
            }
        }
    }

    fun updateWidgetStyle(transform: (WidgetStyleConfig) -> WidgetStyleConfig) {
        val updated = repo.updateSettings { s -> s.copy(widgetStyle = transform(s.safeWidgetStyle())) }
        _uiState.value = _uiState.value.copy(settings = updated)
    }

    fun applyWidgetsNow() {
        val s = _uiState.value.settings
        WidgetRenderer.updateAllWidgets(getApplication(), _uiState.value.weather, s)
        _uiState.value = _uiState.value.copy(statusMessage = "Đã áp dụng phong cách ra toàn bộ Widget!")
    }

    fun updateSettings(transform: (SolunaSettings) -> SolunaSettings) {
        val updated = repo.updateSettings(transform)
        _uiState.value = _uiState.value.copy(settings = updated)
        WeatherSyncWorker.schedulePeriodic(getApplication(), updated.refreshIntervalMinutes)
        NotificationHelper.updateStatusBarTemperature(
            getApplication(), _uiState.value.weather, updated.statusBarTempEnabled
        )
        WidgetRenderer.updateAllWidgets(getApplication(), _uiState.value.weather, updated)
    }

    fun switchAppIcon(variant: AppIconVariant) {
        AppIconManager.applyIconVariant(getApplication(), variant)
        updateSettings { it.copy(iconVariant = variant) }
        _uiState.value = _uiState.value.copy(statusMessage = "Đã đổi biểu tượng sang ${variant.label}")
    }

    fun addLunarEvent(title: String, day: Int, month: Int, remindBefore: Int, note: String) {
        if (title.isBlank()) return
        val newEv = LunarEvent(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            lunarDay = day.coerceIn(1, 30),
            lunarMonth = month.coerceIn(1, 12),
            remindDaysBefore = remindBefore.coerceIn(0, 7),
            note = note.trim()
        )
        updateSettings { s -> s.copy(lunarEvents = s.safeLunarEvents() + newEv) }
    }

    fun updateLunarEvent(id: String, title: String, day: Int, month: Int, remindBefore: Int, note: String) {
        if (title.isBlank()) return
        updateSettings { s ->
            s.copy(
                lunarEvents = s.safeLunarEvents().map { ev ->
                    if (ev.id == id) ev.copy(
                        title = title.trim(),
                        lunarDay = day.coerceIn(1, 30),
                        lunarMonth = month.coerceIn(1, 12),
                        remindDaysBefore = remindBefore.coerceIn(0, 7),
                        note = note.trim()
                    ) else ev
                }
            )
        }
    }

    fun deleteLunarEvent(id: String) {
        updateSettings { s -> s.copy(lunarEvents = s.safeLunarEvents().filterNot { it.id == id }) }
    }

    fun exportBackupJson(): String = repo.storage.exportBackupJson()

    fun importBackupJson(json: String) {
        val res = repo.storage.importBackupJson(json)
        res.onSuccess { restored ->
            _uiState.value = _uiState.value.copy(
                settings = restored,
                statusMessage = "Khôi phục cấu hình & sự kiện Lịch Âm thành công!"
            )
            refreshWeather(force = true)
        }.onFailure {
            _uiState.value = _uiState.value.copy(statusMessage = "File sao lưu không hợp lệ.")
        }
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }
}
