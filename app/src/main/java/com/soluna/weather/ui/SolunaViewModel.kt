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
import com.soluna.weather.domain.EventTidy
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.util.AppIconManager
import com.soluna.weather.widget.WidgetRenderer
import com.soluna.weather.worker.NotificationHelper
import com.soluna.weather.worker.SolunaAlarms
import com.soluna.weather.worker.WeatherSyncWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

data class SolunaUiState(
    val settings: SolunaSettings = SolunaSettings(),
    val weather: WeatherSnapshot? = null,
    val locationSnapshots: Map<String, WeatherSnapshot> = emptyMap(),
    val isLoading: Boolean = false,
    /** Lần làm mới gần nhất không tới được máy chủ; số liệu đang hiện (nếu có) là của lần trước. */
    val isOffline: Boolean = false,
    val isLocating: Boolean = false,
    val statusMessage: String? = null,
    val searchResults: List<SavedLocation> = emptyList(),
    val googleCalendars: List<GoogleCalendarInfo> = emptyList(),
    val googleUpcomingEvents: List<GoogleUpcomingCalendarItem> = emptyList(),
    val isSyncingCalendar: Boolean = false,
    val isSearching: Boolean = false,
    val searchFailed: Boolean = false
)

class SolunaViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = WeatherRepository(application)
    private var widgetApplyJob: Job? = null
    private var refreshJob: Job? = null
    private var searchJob: Job? = null
    private var lastRefreshAt = 0L

    private val _uiState = MutableStateFlow(
        SolunaUiState(
            settings = repo.getSettings(),
            weather = repo.getSmartCachedWeather(),
            locationSnapshots = repo.getAllLocationSnapshots(),
            googleUpcomingEvents = repo.storage.loadCachedGoogleEvents()
        )
    )
    val uiState: StateFlow<SolunaUiState> = _uiState.asStateFlow()

    /** Bản cũ cho lưu cùng một sự kiện nhiều lần; gộp lại những mục giống hệt nhau. */
    private fun mergeDuplicateEvents() {
        val removed = EventTidy.merge(repo.getSettings()).second
        if (removed == 0) return
        updateSettings { EventTidy.merge(it).first }
        notify("Đã gộp $removed sự kiện bị trùng")
    }

    /** Xoá các mục chỉ ghi lại ngày Âm, khi người dùng đồng ý. */
    fun removeLunarDateLabels() {
        val before = repo.getSettings().safeSolarEvents().size
        updateSettings { s -> s.copy(solarEvents = s.shownSolarEvents()) }
        notify("Đã xoá ${before - repo.getSettings().safeSolarEvents().size} mục chỉ ghi ngày Âm")
        autoSyncIfEnabled()
    }

    /** Gọi mỗi khi app trở lại màn hình, kể cả lần mở đầu tiên. */
    fun onForeground() {
        mergeDuplicateEvents()
        // Widget có thể đã đổi địa điểm hoặc cài đặt trong lúc app ở nền
        val settings = repo.getSettings()
        val cached = repo.getSmartCachedWeather(settings)
        _uiState.update { it.copy(settings = settings, weather = cached ?: it.weather?.takeIf { w -> w.location.id == settings.currentLocation().id }) }
        if (cached == null || cached.ageMillis() > WeatherRepository.MIN_REFRESH_GAP_MS) refreshWeather()
        refreshGoogleCalendarState()
    }

    /** Gọi mỗi phút khi app đang mở: để màn hình sáng lâu thì số liệu vẫn tự mới. */
    fun onMinuteTick() {
        val weather = _uiState.value.weather ?: return
        val sinceAttempt = System.currentTimeMillis() - lastRefreshAt
        if (weather.ageMillis() > AUTO_REFRESH_MS && sinceAttempt > WeatherRepository.MIN_REFRESH_GAP_MS) refreshWeather()
    }

    fun refreshWeather() {
        lastRefreshAt = System.currentTimeMillis()
        // Đổi địa điểm liên tiếp: chỉ giữ lần cuối, để kết quả về muộn của nơi cũ không ghi đè
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val outcome = repo.refreshWeather(forceNetwork = true)
            val settings = repo.getSettings()
            val all = withContext(Dispatchers.IO) { repo.getAllLocationSnapshots() }
            _uiState.update {
                it.copy(
                    weather = outcome.snapshot?.takeIf { w -> w.location.id == settings.currentLocation().id }
                        ?: all[settings.currentLocation().id],
                    settings = settings,
                    locationSnapshots = all,
                    isLoading = false,
                    isOffline = !outcome.fetched
                )
            }
            pushToSystem(settings)
        }
    }

    /** Vẽ lại widget và thông báo nhiệt độ, luôn ở ngoài luồng giao diện. */
    private fun pushToSystem(settings: SolunaSettings, delayMs: Long = 0L) {
        widgetApplyJob?.cancel()
        widgetApplyJob = viewModelScope.launch(Dispatchers.Default) {
            if (delayMs > 0) delay(delayMs)
            val weather = _uiState.value.weather
            WidgetRenderer.updateAllWidgets(getApplication(), weather, settings)
            NotificationHelper.updateStatusBarTemperature(getApplication(), weather, settings.statusBarTempEnabled)
            SolunaAlarms.scheduleAll(getApplication(), settings)
        }
    }

    fun prefetchAllLocations() {
        viewModelScope.launch {
            val all = repo.prefetchOtherSavedLocations()
            _uiState.update { it.copy(locationSnapshots = all) }
        }
    }

    /** Chờ người dùng ngừng gõ rồi mới tìm; gõ tiếp thì bỏ yêu cầu cũ. */
    fun searchCities(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false, searchFailed = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchFailed = false) }
            delay(350)
            try {
                val found = repo.searchCity(trimmed)
                _uiState.update { it.copy(searchResults = found, isSearching = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(searchResults = emptyList(), isSearching = false, searchFailed = true) }
            }
        }
    }

    /** Hiện ngay số liệu đã lưu của nơi vừa chọn (nếu có), rồi mới tải bản mới. */
    private fun showLocation(settings: SolunaSettings) {
        _uiState.update {
            it.copy(settings = settings, weather = repo.getSmartCachedWeather(settings), searchResults = emptyList(), isOffline = false)
        }
        refreshWeather()
    }

    fun addAndSelectLocation(loc: SavedLocation) {
        showLocation(
            repo.updateSettings { s ->
                val existing = s.safeLocations().indexOfFirst { it.id == loc.id }
                if (existing >= 0) {
                    s.copy(activeLocationIndex = existing)
                } else {
                    val list = s.safeLocations() + loc
                    s.copy(savedLocations = list, activeLocationIndex = list.lastIndex)
                }
            }
        )
    }

    fun selectLocationIndex(index: Int) {
        if (index == _uiState.value.settings.safeActiveIndex()) return
        showLocation(repo.updateSettings { s -> s.copy(activeLocationIndex = index.coerceIn(0, s.safeLocations().lastIndex)) })
    }

    fun removeLocation(index: Int) {
        val before = _uiState.value.settings
        val removed = before.safeLocations().getOrNull(index) ?: return
        val updated = repo.updateSettings { s ->
            val list = s.safeLocations()
            if (list.size <= 1) return@updateSettings s
            val activeId = s.currentLocation().id
            val remaining = list.filterNot { it.id == removed.id }
            // Giữ nguyên nơi đang xem dù vị trí của nó trong danh sách đã dịch đi
            val newActive = remaining.indexOfFirst { it.id == activeId }.takeIf { it >= 0 }
                ?: index.coerceIn(0, remaining.lastIndex)
            s.copy(savedLocations = remaining, activeLocationIndex = newActive)
        }
        repo.storage.removeCachedWeather(removed.id)
        if (updated.currentLocation().id == before.currentLocation().id) {
            _uiState.update { it.copy(settings = updated, locationSnapshots = it.locationSnapshots - removed.id) }
        } else {
            showLocation(updated)
        }
    }

    fun detectGpsLocation() {
        if (_uiState.value.isLocating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLocating = true, statusMessage = "Đang xác định vị trí của bạn") }
            val detected = repo.detectAndPinGpsLocation()
            _uiState.update { it.copy(isLocating = false) }
            if (detected != null) {
                showLocation(repo.getSettings())
                notify("Đang xem thời tiết ở ${detected.name}")
            } else {
                notify("Chưa xác định được vị trí. Hãy bật Vị trí trên máy rồi thử lại.")
            }
        }
    }

    fun notify(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun updateWidgetStyle(transform: (WidgetStyleConfig) -> WidgetStyleConfig) {
        val updated = repo.updateSettings { s -> s.copy(widgetStyle = transform(s.safeWidgetStyle())) }
        _uiState.update { it.copy(settings = updated) }
        pushToSystem(updated, delayMs = 160)
    }

    fun updateSettings(transform: (SolunaSettings) -> SolunaSettings) {
        val before = _uiState.value.settings
        val updated = repo.updateSettings(transform)
        _uiState.update { it.copy(settings = updated) }
        if (before.refreshIntervalMinutes != updated.refreshIntervalMinutes) {
            WeatherSyncWorker.schedulePeriodic(getApplication(), updated.refreshIntervalMinutes)
        }
        // Vừa hẹn lại một giờ nhắc còn chưa tới trong hôm nay thì cho phép nhắc thêm một lần
        val reminderChanged = before.safeReminderHour() != updated.safeReminderHour() ||
            before.safeReminderMinute() != updated.safeReminderMinute() ||
            before.isEventReminderEnabled() != updated.isEventReminderEnabled() ||
            before.isFullMoonReminderEnabled() != updated.isFullMoonReminderEnabled()
        if (reminderChanged && LocalTime.of(updated.safeReminderHour(), updated.safeReminderMinute()).isAfter(LocalTime.now())) {
            repo.storage.setLastReminderDate("")
        }
        // Kéo thanh trượt gọi hàm này hàng chục lần mỗi giây, nên gom lại một lần vẽ
        pushToSystem(updated, delayMs = 160)
    }

    fun switchAppIcon(variant: AppIconVariant) {
        AppIconManager.applyIconVariant(getApplication(), variant)
        updateSettings { it.copy(iconVariant = variant) }
        notify("Đã đổi biểu tượng. Màn hình chính có thể mất vài giây để cập nhật.")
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
            // Một lần của sự kiện lặp không nên nối với bản gốc: đồng bộ sau sẽ kéo nó về ngày đầu tiên
            googleEventId = item.eventId.takeIf { it > 0L && !item.isRecurring }?.toString()
        )
        notify("Đã lưu \"${item.title}\" vào sự kiện Dương lịch")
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
        repo.storage.importBackupJson(json).onSuccess { restored ->
            WeatherSyncWorker.schedulePeriodic(getApplication(), restored.refreshIntervalMinutes)
            runCatching { AppIconManager.applyIconVariant(getApplication(), restored.safeIconVariant()) }
            val (clean, merged) = EventTidy.merge(restored)
            showLocation(if (merged > 0) repo.updateSettings { EventTidy.merge(it).first } else clean)
            notify(if (merged > 0) "Đã khôi phục và gộp $merged sự kiện bị trùng" else "Đã khôi phục cài đặt và sự kiện")
        }.onFailure {
            notify("Tệp này không phải bản sao lưu Soluna")
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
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
            _uiState.update { it.copy(googleCalendars = cals, googleUpcomingEvents = upcoming) }
            pushToSystem(repo.getSettings())
        }
    }

    /** Hai lượt đồng bộ chạy chồng nhau sẽ tạo sự kiện trùng trên Google, nên xếp hàng lần lượt. */
    private val calendarMutex = Mutex()

    fun syncGoogleCalendarNow(silent: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            if (!GoogleCalendarSyncManager.hasCalendarPermissions(ctx)) {
                if (!silent) notify("Hãy cấp quyền Lịch để đồng bộ với Google")
                return@launch
            }
            calendarMutex.withLock {
                val s = repo.getSettings()
                _uiState.update { it.copy(isSyncingCalendar = true) }
                GoogleCalendarSyncManager.syncWithGoogleCalendar(
                    context = ctx,
                    calendarIds = s.safeSelectedCalendarIds(),
                    lunarEvents = s.safeLunarEvents(),
                    solarEvents = s.safeSolarEvents(),
                    pushLunarEvents = s.googleCalendarPushLunar,
                    pushSolarEvents = s.isPushSolarEnabled(),
                    pullUpcomingEvents = s.googleCalendarPullEvents,
                    filterKeyword = s.safeCalendarFilterKeyword()
                ).onSuccess { result ->
                    repo.storage.saveCachedGoogleEvents(result.pulledEvents)
                    val calendars = GoogleCalendarSyncManager.getAvailableCalendars(ctx)
                    val settings = result.updatedLinkedSolarEvents
                        ?.let { changed -> repo.updateSettings { it.mergeSolarEvents(changed) } }
                        ?: repo.getSettings()
                    _uiState.update {
                        it.copy(
                            settings = settings,
                            isSyncingCalendar = false,
                            googleCalendars = calendars,
                            googleUpcomingEvents = result.pulledEvents,
                            statusMessage = if (silent) it.statusMessage else result.statusSummary
                        )
                    }
                    pushToSystem(settings)
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSyncingCalendar = false,
                            statusMessage = if (silent) it.statusMessage else (err.message ?: "Chưa đồng bộ được Lịch Google. Thử lại sau.")
                        )
                    }
                }
            }
        }
    }

    fun cleanupAllSolunaGoogleEvents() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            calendarMutex.withLock {
                GoogleCalendarSyncManager.deleteAllSolunaEvents(ctx).onSuccess { count ->
                    notify(if (count > 0) "Đã xoá $count sự kiện Soluna trên Google" else "Không có sự kiện nào của Soluna trên Lịch Google")
                }.onFailure { err ->
                    notify(err.message ?: "Chưa xoá được sự kiện trên Lịch Google. Thử lại sau.")
                }
            }
        }
    }

    private companion object {
        const val AUTO_REFRESH_MS = 20 * 60 * 1000L
    }
}
