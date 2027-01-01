package com.soluna.weather.ui.screens

import androidx.compose.foundation.layout.padding
import com.soluna.weather.ui.components.GlassField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.ui.theme.SolunaColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.calendar.GoogleUpcomingCalendarItem
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.ConfirmDialog
import com.soluna.weather.ui.components.FirstDay
import com.soluna.weather.ui.components.LastDay
import com.soluna.weather.ui.components.GlassIconButton
import com.soluna.weather.ui.components.SegmentedPicker
import com.soluna.weather.ui.components.fadeTop
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarActions(
    val onSyncGoogle: () -> Unit,
    val onToggleHolidays: (Boolean) -> Unit,
    val onImportGoogleAsSolar: (GoogleUpcomingCalendarItem) -> Unit,
    val onAddLunar: (String, Int, Int, Int, String) -> Unit,
    val onEditLunar: (String, String, Int, Int, Int, String) -> Unit,
    val onDeleteLunar: (String) -> Unit,
    val onAddSolar: (String, Int, Int, Int, String, Boolean, Int, Int, Int, String) -> Unit,
    val onEditSolar: (String, String, Int, Int, Int, String, Boolean, Int, Int, Int, String) -> Unit,
    val onDeleteSolar: (String) -> Unit,
    val onRemoveLunarLabels: () -> Unit
)

/** Sự kiện đang được thêm hoặc sửa. */
internal sealed interface EventDraft {
    data class New(val date: LocalDate, val title: String = "", val note: String = "", val asLunar: Boolean = false) : EventDraft
    data class EditLunar(val event: LunarEvent) : EventDraft
    data class EditSolar(val event: SolarEvent) : EventDraft
}

private const val VIEW_DAY = 0
private const val VIEW_MONTH = 1
private const val VIEW_EVENTS = 2

@Composable
fun LunarCalendarScreen(
    state: SolunaUiState,
    now: Instant,
    addRequest: Int,
    actions: CalendarActions
) {
    val settings = state.settings
    val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
    var view by rememberSaveable { mutableIntStateOf(VIEW_DAY) }
    var selectedEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var knownToday by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedEpoch)
    var monthIndex by rememberSaveable { mutableIntStateOf(today.year * 12 + today.monthValue - 1) }
    val visibleMonth = YearMonth.of(Math.floorDiv(monthIndex, 12), Math.floorMod(monthIndex, 12) + 1)

    var draft by remember { mutableStateOf<EventDraft?>(null) }
    var deleting by remember { mutableStateOf<EventDraft?>(null) }
    var showConverter by rememberSaveable { mutableStateOf(false) }
    var showHolidays by rememberSaveable { mutableStateOf(false) }
    var confirmLabels by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var handledAdd by rememberSaveable { mutableIntStateOf(0) }

    // Giọt nắng cạnh dock: thêm sự kiện vào ngày đang xem
    LaunchedEffect(addRequest) {
        if (addRequest != handledAdd) {
            handledAdd = addRequest
            draft = EventDraft.New(if (view == VIEW_EVENTS) today else selected)
        }
    }

    fun select(date: LocalDate) {
        val safe = date.coerceIn(FirstDay, LastDay)
        selectedEpoch = safe.toEpochDay()
        monthIndex = safe.year * 12 + safe.monthValue - 1
    }

    // Qua nửa đêm: nếu đang xem "hôm nay" thì lật sang ngày mới
    LaunchedEffect(today) {
        if (knownToday != today.toEpochDay()) {
            if (selectedEpoch == knownToday) select(today)
            knownToday = today.toEpochDay()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().fadeTop(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            Row(Modifier.heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(when (view) { VIEW_DAY -> "Lịch"; VIEW_MONTH -> "Tháng ${visibleMonth.monthValue}"; else -> "Sự kiện" }, style = SolunaType.Screen)
                    if (view == VIEW_MONTH) Text(
                        "Năm ${visibleMonth.year} · ${LunarCalendarEngine.canChiOfYear(LunarCalendarEngine.convertSolarToLunar(visibleMonth.atDay(15)).year)}",
                        style = SolunaType.Note, color = SolunaColors.TextSoft
                    )
                }
                if (view == VIEW_EVENTS) {
                    GlassIconButton(if (searching) SolunaIcons.Close else SolunaIcons.Search, if (searching) "Thôi tìm" else "Tìm sự kiện", onClick = { searching = !searching; query = "" })
                } else {
                    val step = { k: Int -> if (view == VIEW_DAY) select(selected.plusDays(k.toLong())) else monthIndex = (monthIndex + k).coerceIn(1900 * 12, 2100 * 12 + 11) }
                    val unit = if (view == VIEW_DAY) "Ngày" else "Tháng"
                    if (view == VIEW_MONTH && (YearMonth.from(today) != visibleMonth || selected != today)) GlassIconButton(SolunaIcons.Today, "Hôm nay", onClick = { select(today) })
                    else GlassIconButton(SolunaIcons.Swap, "Đổi ngày Dương và Âm", onClick = { showConverter = true })
                    GlassIconButton(SolunaIcons.ChevronLeft, "$unit trước", onClick = { step(-1) })
                    GlassIconButton(SolunaIcons.ChevronRight, "$unit sau", onClick = { step(1) })
                }
            }
        }
        item(key = "views") {
            SegmentedPicker(
                options = listOf(VIEW_DAY to "Tờ lịch", VIEW_MONTH to "Tháng", VIEW_EVENTS to "Sự kiện"),
                selected = view,
                onSelect = { view = it }
            )
        }

        when (view) {
            VIEW_DAY -> {
                item(key = "sheet") {
                    BlocCalendarSheet(date = selected, today = today, settings = settings, onChange = ::select)
                }
                item(key = "dayRows") {
                    DayRows(selected, now, selected == today, state, onEdit = { draft = it }, onAdd = { draft = EventDraft.New(selected) })
                }
            }

            VIEW_MONTH -> {
                item(key = "grid") {
                    MonthGridCard(
                        month = visibleMonth, selected = selected, today = today, state = state,
                        onSelect = ::select,
                        onMonthChange = { delta -> monthIndex = (monthIndex + delta).coerceIn(1900 * 12, 2100 * 12 + 11) }
                    )
                }
                item(key = "headline") { DayHeadline(selected, settings) { view = VIEW_DAY } }
                item(key = "monthRows") {
                    DayRows(selected, now, selected == today, state, onEdit = { draft = it }, onAdd = { draft = EventDraft.New(selected) })
                }
            }

            else -> {
                if (searching) item(key = "find") {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    GlassField(query, { query = it }, "Tên sự kiện", Modifier.focusRequester(focus), icon = SolunaIcons.Search)
                }
                item(key = "upcoming") {
                    UpcomingEvents(
                        settings = settings, today = today, query = query,
                        onEdit = { draft = it },
                        onAdd = { draft = EventDraft.New(today) },
                        onRemoveLabels = { confirmLabels = true }
                    )
                }
                item(key = "google") {
                    GoogleCard(
                        state = state,
                        onSync = actions.onSyncGoogle,
                        onSaveSolar = actions.onImportGoogleAsSolar,
                        onSaveLunar = { item, date ->
                            draft = EventDraft.New(date, title = item.title, note = item.location, asLunar = true)
                        }
                    )
                }
                item(key = "holidays") {
                    HolidaysCard(
                        shown = settings.isSolarHolidaysShown(),
                        onToggle = actions.onToggleHolidays,
                        onOpenAll = { showHolidays = true }
                    )
                }
            }
        }
    }

    draft?.let { current ->
        EventEditorSheet(
            draft = current,
            today = today,
            onDismiss = { draft = null },
            onDelete = when (current) {
                is EventDraft.New -> null
                else -> ({
                    deleting = current
                    draft = null
                })
            },
            onSaveLunar = { title, day, month, remind, note ->
                if (current is EventDraft.EditLunar) actions.onEditLunar(current.event.id, title, day, month, remind, note)
                else actions.onAddLunar(title, day, month, remind, note)
                draft = null
            },
            onSaveSolar = { title, day, month, year, recurrence, allDay, hour, minute, remind, note ->
                if (current is EventDraft.EditSolar) {
                    actions.onEditSolar(current.event.id, title, day, month, year, recurrence, allDay, hour, minute, remind, note)
                } else {
                    actions.onAddSolar(title, day, month, year, recurrence, allDay, hour, minute, remind, note)
                }
                draft = null
            }
        )
    }

    deleting?.let { target ->
        val title = when (target) {
            is EventDraft.EditLunar -> target.event.title
            is EventDraft.EditSolar -> target.event.title
            is EventDraft.New -> ""
        }
        ConfirmDialog(
            title = "Xoá \"$title\"?",
            message = "Sự kiện sẽ mất khỏi Soluna, widget và cả Lịch Google nếu bạn đang đồng bộ.",
            confirmLabel = "Xoá sự kiện",
            onConfirm = {
                when (target) {
                    is EventDraft.EditLunar -> actions.onDeleteLunar(target.event.id)
                    is EventDraft.EditSolar -> actions.onDeleteSolar(target.event.id)
                    is EventDraft.New -> Unit
                }
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }

    if (confirmLabels) {
        ConfirmDialog(
            title = "Xoá các mục chỉ ghi ngày Âm?",
            message = "Chỉ xoá trong Soluna. Lịch trên Google của bạn vẫn giữ nguyên.",
            confirmLabel = "Xoá",
            onConfirm = { confirmLabels = false; actions.onRemoveLunarLabels() },
            onDismiss = { confirmLabels = false }
        )
    }

    if (showConverter) {
        DateConverterSheet(
            initial = selected,
            onDismiss = { showConverter = false },
            onOpenDate = {
                select(it)
                view = VIEW_DAY
                showConverter = false
            }
        )
    }

    if (showHolidays) {
        HolidayLibrarySheet(
            existing = settings.safeSolarEvents(),
            onAdd = { preset ->
                actions.onAddSolar(preset.title, preset.day, preset.month, today.year, "YEARLY", true, 9, 0, 3, "")
            },
            onDismiss = { showHolidays = false }
        )
    }
}
