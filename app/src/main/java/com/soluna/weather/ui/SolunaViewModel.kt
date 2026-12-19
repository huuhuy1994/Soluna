package com.soluna.weather.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.soluna.weather.data.calendar.GoogleCalendarInfo
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.calendar.GoogleUpcomingCalendarItem
import com.soluna.weather.data.model.AppIconVariant
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.util.AppIconManager
import com.soluna.weather.widget.WidgetRenderer
import com.soluna.weather.worker.NotificationHelper
import com.soluna.weather.worker.WeatherSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

data class SolunaUiState(
    val settings: SolunaSettings = SolunaSettings(),
    val weather: WeatherSnapshot? = null,
    val locationSnapshots: Map<String, WeatherSnapshot> = emptyMap(),
    val isLoading: Boolean = false,
    val isOfflineFallback: Boolean = false,
    val statusMessage: String? = null,
    val searchResults: List<SavedLocation> = emptyList(),
    val googleCalendars: List<GoogleCalendarInfo> = emptyList(),
    val googleUpcomingEvents: List<GoogleUpcomingCalendarItem> = emptyList(),
    val isSyncingCalendar: Boolean = false,
    val isSearching: Boolean = false
)

class SolunaViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = WeatherRepository(application)
    private var widgetApplyJob: Job? = null

    private val _uiState = MutableStateFlow(
        SolunaUiState(
            settings = repo.getSettings(),
            weather = repo.getSmartCachedWeather(),
            locationSnapshots = repo.getAllLocationSnapshots(),
            googleUpcomingEvents = repo.storage.loadCachedGoogleEvents()
        )
    )
    val uiState: StateFlow<SolunaUiState> = _uiState.asStateFlow()

    init {
        refreshWeather(force = true)
        refreshGoogleCalendarState()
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
        widgetApplyJob?.cancel()
        widgetApplyJob = viewModelScope.launch(Dispatchers.IO) {
            delay(140)
            WidgetRenderer.updateAllWidgets(getApplication(), _uiState.value.weather, updated)
        }
    }

    fun applyWidgetsNow() {
        widgetApplyJob?.cancel()
        val s = _uiState.value.settings
        viewModelScope.launch(Dispatchers.IO) {
            WidgetRenderer.updateAllWidgets(getApplication(), _uiState.value.weather, s)
        }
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

    // --- Lunar Events ---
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
        autoSyncIfEnabled()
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
        autoSyncIfEnabled()
    }

    fun deleteLunarEvent(id: String) {
        val prevSettings = _uiState.value.settings
        updateSettings { s -> s.copy(lunarEvents = s.safeLunarEvents().filterNot { it.id == id }) }
        if (prevSettings.googleCalendarSyncEnabled && prevSettings.googleCalendarPushLunar) {
            viewModelScope.launch(Dispatchers.IO) {
                GoogleCalendarSyncManager.deleteSolunaEventById(
                    getApplication(),
                    prevSettings.safeSelectedCalendarIds(),
                    id
                )
            }
        }
    }

    // --- Solar Events ---
    fun addSolarEvent(
        title: String,
        day: Int,
        month: Int,
        year: Int,
        recurrence: String,
        isAllDay: Boolean,
        hour: Int,
        minute: Int,
        remindBefore: Int,
        note: String,
        googleEventId: String? = null
    ) {
        if (title.isBlank()) return
        val newEv = SolarEvent(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            day = day.coerceIn(1, 31),
            month = month.coerceIn(1, 12),
            year = year.coerceIn(1900, 2100),
            isYearlyRecurring = recurrence == "YEARLY",
            isAllDay = isAllDay,
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            remindDaysBefore = remindBefore.coerceIn(0, 7),
            note = note.trim(),
            googleEventId = googleEventId,
            recurrence = recurrence
        )
        updateSettings { s ->
            val filtered = if (!googleEventId.isNullOrBlank()) {
                s.safeSolarEvents().filterNot { it.googleEventId == googleEventId }
            } else s.safeSolarEvents()
            s.copy(solarEvents = filtered + newEv)
        }
        autoSyncIfEnabled()
    }

    fun importGoogleEventAsSolar(item: GoogleUpcomingCalendarItem) {
        val zone = if (item.isAllDay) ZoneOffset.UTC else ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(item.startMillis).atZone(zone)
        addSolarEvent(
            title = item.title,
            day = dt.dayOfMonth,
            month = dt.monthValue,
            year = dt.year,
            recurrence = "NONE",
            isAllDay = item.isAllDay,
            hour = if (item.isAllDay) 9 else dt.hour,
            minute = if (item.isAllDay) 0 else dt.minute,
            remindBefore = 1,
            note = item.location.ifBlank { "Đồng bộ từ Lịch Google" },
            googleEventId = if (item.eventId > 0L) item.eventId.toString() else null
        )
        _uiState.value = _uiState.value.copy(statusMessage = "Đã lưu '${item.title}' vào sự kiện Dương lịch!")
    }

    fun updateSolarEvent(
        id: String,
        title: String,
        day: Int,
        month: Int,
        year: Int,
        recurrence: String,
        isAllDay: Boolean,
        hour: Int,
        minute: Int,
        remindBefore: Int,
        note: String
    ) {
        if (title.isBlank()) return
        updateSettings { s ->
            s.copy(
                solarEvents = s.safeSolarEvents().map { ev ->
                    if (ev.id == id) ev.copy(
                        title = title.trim(),
                        day = day.coerceIn(1, 31),
                        month = month.coerceIn(1, 12),
                        year = year.coerceIn(1900, 2100),
                        isYearlyRecurring = recurrence == "YEARLY",
                        recurrence = recurrence,
                        isAllDay = isAllDay,
                        hour = hour.coerceIn(0, 23),
                        minute = minute.coerceIn(0, 59),
                        remindDaysBefore = remindBefore.coerceIn(0, 7),
                        note = note.trim()
                    ) else ev
                }
            )
        }
        autoSyncIfEnabled()
    }

    fun deleteSolarEvent(id: String) {
        val prevSettings = _uiState.value.settings
        updateSettings { s -> s.copy(solarEvents = s.safeSolarEvents().filterNot { it.id == id }) }
        if (prevSettings.googleCalendarSyncEnabled && prevSettings.isPushSolarEnabled()) {
            viewModelScope.launch(Dispatchers.IO) {
                GoogleCalendarSyncManager.deleteSolunaSolarEventById(
                    getApplication(),
                    prevSettings.safeSelectedCalendarIds(),
                    id
                )
            }
        }
    }

    private fun autoSyncIfEnabled() {
        val s = _uiState.value.settings
        if (s.googleCalendarSyncEnabled && (s.googleCalendarPushLunar || s.isPushSolarEnabled()) &&
            GoogleCalendarSyncManager.hasCalendarPermissions(getApplication())
        ) {
            syncGoogleCalendarNow(silent = true)
        }
    }

    fun exportBackupJson(): String = repo.storage.exportBackupJson()

    fun importBackupJson(json: String) {
        val res = repo.storage.importBackupJson(json)
        res.onSuccess { restored ->
            _uiState.value = _uiState.value.copy(
                settings = restored,
                statusMessage = "Khôi phục cấu hình & sự kiện thành công!"
            )
            refreshWeather(force = true)
        }.onFailure {
            _uiState.value = _uiState.value.copy(statusMessage = "File sao lưu không hợp lệ.")
        }
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    fun toggleSelectedGoogleCalendar(calId: Long) {
        updateSettings { s ->
            val current = s.safeSelectedCalendarIds().toMutableList()
            if (calId in current) {
                if (current.size > 1) current.remove(calId)
            } else {
                current.add(calId)
            }
            s.copy(
                googleCalendarId = current.firstOrNull() ?: 1L,
                selectedGoogleCalendarIds = current
            )
        }
        if (_uiState.value.settings.googleCalendarSyncEnabled) {
            syncGoogleCalendarNow(silent = true)
        }
    }

    fun refreshGoogleCalendarState() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val s = _uiState.value.settings
            if (!GoogleCalendarSyncManager.hasCalendarPermissions(ctx)) return@launch
            val cals = GoogleCalendarSyncManager.getAvailableCalendars(ctx)
            val targets = GoogleCalendarSyncManager.resolveTargetCalendarIds(ctx, s.safeSelectedCalendarIds())
            val upcoming = if (s.googleCalendarPullEvents) {
                GoogleCalendarSyncManager.fetchUpcomingGoogleEvents(ctx, targets, 45, s.safeCalendarFilterKeyword())
            } else emptyList()
            repo.storage.saveCachedGoogleEvents(upcoming)
            _uiState.value = _uiState.value.copy(googleCalendars = cals, googleUpcomingEvents = upcoming)
            WidgetRenderer.updateAllWidgets(ctx, _uiState.value.weather, s)
        }
    }

    fun syncGoogleCalendarNow(
        pushLunar: Boolean? = null,
        pushSolar: Boolean? = null,
        pullEvents: Boolean? = null,
        silent: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val s = _uiState.value.settings
            if (!GoogleCalendarSyncManager.hasCalendarPermissions(ctx)) {
                if (!silent) {
                    _uiState.value = _uiState.value.copy(statusMessage = "Hãy cấp quyền Lịch để đồng bộ với Google")
                }
                return@launch
            }
            _uiState.value = _uiState.value.copy(isSyncingCalendar = true)
            val doPushLunar = pushLunar ?: s.googleCalendarPushLunar
            val doPushSolar = pushSolar ?: s.isPushSolarEnabled()
            val doPull = pullEvents ?: s.googleCalendarPullEvents
            val res = GoogleCalendarSyncManager.syncWithGoogleCalendar(
                context = ctx,
                calendarIds = s.safeSelectedCalendarIds(),
                lunarEvents = s.safeLunarEvents(),
                solarEvents = s.safeSolarEvents(),
                pushLunarEvents = doPushLunar,
                pushSolarEvents = doPushSolar,
                pullUpcomingEvents = doPull,
                filterKeyword = s.safeCalendarFilterKeyword()
            )
            res.onSuccess { syncRes ->
                val cals = GoogleCalendarSyncManager.getAvailableCalendars(ctx)
                repo.storage.saveCachedGoogleEvents(syncRes.pulledEvents)
                var latestSettings = _uiState.value.settings
                syncRes.updatedLinkedSolarEvents?.let { reconciled ->
                    latestSettings = repo.updateSettings { it.copy(solarEvents = reconciled) }
                }
                _uiState.value = _uiState.value.copy(
                    settings = latestSettings,
                    isSyncingCalendar = false,
                    googleCalendars = cals,
                    googleUpcomingEvents = syncRes.pulledEvents,
                    statusMessage = if (silent) null else syncRes.statusSummary
                )
                WidgetRenderer.updateAllWidgets(ctx, _uiState.value.weather, latestSettings)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isSyncingCalendar = false,
                    statusMessage = if (silent) null else (err.message ?: "Đồng bộ Lịch Google thất bại")
                )
            }
        }
    }

    fun cleanupAllSolunaGoogleEvents() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val res = GoogleCalendarSyncManager.deleteAllSolunaEvents(ctx)
            res.onSuccess { count ->
                _uiState.value = _uiState.value.copy(
                    statusMessage = if (count > 0) "Đã xóa $count sự kiện do Soluna tạo trên Google" else "Không có sự kiện nào của Soluna trên Lịch Google"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    statusMessage = err.message ?: "Không thể xóa sự kiện trên Lịch Google"
                )
            }
        }
    }
}
