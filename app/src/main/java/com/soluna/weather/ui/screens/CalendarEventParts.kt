package com.soluna.weather.ui.screens

import com.soluna.weather.ui.components.GlassRow
import com.soluna.weather.ui.components.GroupLabel
import com.soluna.weather.ui.components.Hairline
import com.soluna.weather.ui.components.RowPadding
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.calendar.GoogleUpcomingCalendarItem
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.data.model.SolarHolidayPreset
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.domain.EventTidy
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.ActionRow
import com.soluna.weather.ui.components.ButtonTone
import com.soluna.weather.ui.components.CardHeader
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.PillShape
import com.soluna.weather.ui.components.SolunaButton
import com.soluna.weather.ui.components.SolunaSheet
import com.soluna.weather.ui.components.ToggleRow
import com.soluna.weather.ui.components.insetGlass
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Một sự kiện sắp tới. [draft] trống nghĩa là lễ có sẵn, không sửa được. */
private class UpcomingRow(val date: LocalDate?, val title: String, val note: String, val isLunar: Boolean, val draft: EventDraft?)

/** Sự kiện của người dùng, Tết và ngày lễ, xếp theo ngày gần nhất. */
@Composable
internal fun UpcomingEvents(
    settings: SolunaSettings,
    today: LocalDate,
    query: String,
    onEdit: (EventDraft) -> Unit,
    onAdd: () -> Unit,
    onRemoveLabels: () -> Unit
) {
    val labels = remember(settings.solarEvents) { settings.safeSolarEvents().filter(EventTidy::isLunarDateLabel) }
    val rows = remember(settings, today) {
        val lunar = settings.safeLunarEvents().map { ev ->
            UpcomingRow(LunarCalendarEngine.nextLunarOccurrence(today, ev), ev.title, "${ev.lunarDay}/${ev.lunarMonth} Âm lịch, hằng năm", true, EventDraft.EditLunar(ev))
        }
        val solar = settings.shownSolarEvents().map { ev ->
            UpcomingRow(
                LunarCalendarEngine.nextOccurrenceForSolarEvent(today, ev), ev.title,
                ev.dateShortLabel() + if (ev.isAllDay) "" else ", ${ev.timeLabel()}", false, EventDraft.EditSolar(ev)
            )
        }
        val tet = LunarCalendarEngine.nextTet(today)
        // Người dùng đã có sẵn mồng 1 Tết trong danh sách Âm lịch thì không thêm một dòng trùng
        val hasTet = settings.safeLunarEvents().any { it.lunarDay == 1 && it.lunarMonth == 1 }
        val own = (if (hasTet) emptyList() else listOf(UpcomingRow(tet, "Tết Nguyên đán", "Mồng 1 tháng Giêng, ${LunarCalendarEngine.canChiOfYear(LunarCalendarEngine.convertSolarToLunar(tet).year)}", true, null))) +
            if (!settings.isSolarHolidaysShown()) emptyList() else LunarCalendarEngine.findUpcomingSolarHolidays(today, true, 365).take(8)
                .filter { (preset, _) -> solar.none { it.title.equals(preset.title, ignoreCase = true) } }
                .map { (preset, days) -> UpcomingRow(today.plusDays(days.toLong()), preset.title, "Ngày lễ", false, null) }
        (lunar + solar + own).sortedBy { it.date?.toEpochDay() ?: Long.MAX_VALUE }
    }
    val found = rows.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) || it.note.contains(query.trim(), ignoreCase = true) }
    val soon = found.filter { it.date != null && ChronoUnit.DAYS.between(today, it.date) <= 45 }
    val later = found.filter { it.date != null && ChronoUnit.DAYS.between(today, it.date) > 45 }
    val past = found.filter { it.date == null }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (found.isEmpty()) Text(
            "Không có sự kiện nào tên \"${query.trim()}\".", style = SolunaType.Body, color = SolunaColors.TextSoft, modifier = Modifier.padding(horizontal = 16.dp)
        )
        EventGroup("Sắp tới", soon, today, onEdit)
        EventGroup("Cả năm", later, today, onEdit)
        EventGroup("Đã qua", past, today, onEdit)
        if (query.isBlank() && rows.none { it.draft != null }) GlassCard(Modifier.fillMaxWidth(), contentPadding = RowPadding) {
            GlassRow("Chưa có sự kiện của bạn", subtitle = "Thêm ngày giỗ, sinh nhật, ngày kỷ niệm để được nhắc", icon = SolunaIcons.Bell, onClick = onAdd)
        }
        if (labels.isNotEmpty() && query.isBlank()) GlassCard(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(
                "Đang ẩn ${labels.size} mục chỉ ghi ngày Âm, ví dụ \"${labels.first().title}\". Soluna đã tự hiện ngày Âm ở mọi nơi.",
                style = SolunaType.Note, color = SolunaColors.TextSoft
            )
            Text(
                "Xoá các mục này", style = SolunaType.BodyStrong, color = SolunaColors.Lunar,
                modifier = Modifier.clickable(onClick = onRemoveLabels).padding(top = 12.dp, bottom = 2.dp)
            )
        }
    }
}

@Composable
private fun EventGroup(name: String, rows: List<UpcomingRow>, today: LocalDate, onEdit: (EventDraft) -> Unit) {
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel(name)
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
            rows.forEachIndexed { i, row ->
                if (i > 0) Hairline(start = 60.dp)
                val tint = if (row.isLunar) SolunaColors.Lunar else SolunaColors.Solar
                GlassRow(
                    row.title, subtitle = row.note, onClickLabel = "Sửa", onClick = row.draft?.let { d -> ({ onEdit(d) }) },
                    leading = {
                        Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(row.date?.let { "%02d".format(it.dayOfMonth) } ?: "--", style = SolunaType.Number.copy(fontSize = 26.sp, lineHeight = 28.sp), color = tint)
                            Text(row.date?.let { "Th ${it.monthValue}" } ?: "", style = SolunaType.Caption, color = SolunaColors.TextSoft)
                        }
                    },
                    trailing = {
                        val days = row.date?.let { ChronoUnit.DAYS.between(today, it).toInt() }
                        Text(
                            when (days) { null -> "Đã qua"; 0 -> "Hôm nay"; 1 -> "Ngày mai"; else -> "$days ngày" },
                            style = SolunaType.Note, color = if (days != null && days <= 1) tint else SolunaColors.TextSoft
                        )
                    }
                )
            }
        }
    }
}

@Composable
internal fun GoogleCard(
    state: SolunaUiState,
    onSync: () -> Unit,
    onSaveSolar: (GoogleUpcomingCalendarItem) -> Unit,
    onSaveLunar: (GoogleUpcomingCalendarItem, LocalDate) -> Unit
) {
    val enabled = state.settings.googleCalendarSyncEnabled
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardHeader("Lịch Google", icon = SolunaIcons.Sync)
        if (!enabled) {
            Text(
                "Kết nối để thấy lịch hẹn ngay cạnh ngày Âm, và đưa ngày giỗ, sinh nhật trong Soluna sang Lịch Google.",
                style = SolunaType.Body, color = SolunaColors.TextSoft
            )
        } else if (state.googleUpcomingEvents.isEmpty()) {
            Text("Không có lịch hẹn nào trong 45 ngày tới.", style = SolunaType.Body, color = SolunaColors.TextSoft)
        } else {
            state.googleUpcomingEvents.take(6).forEach { item ->
                val date = GoogleCalendarSyncManager.toLocalDate(item)
                val lunar = LunarCalendarEngine.convertSolarToLunar(date)
                Column(
                    modifier = Modifier.fillMaxWidth().insetGlass().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)
                ) {
                    Text(item.title, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${GoogleCalendarSyncManager.formatEventTimeShort(item)}, ${lunar.shortLabel()}",
                        style = SolunaType.Label, color = SolunaColors.TextSoft
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        SaveLink("Lưu vào Dương lịch", SolunaColors.Solar) { onSaveSolar(item) }
                        SaveLink("Lưu vào Âm lịch", SolunaColors.Lunar) { onSaveLunar(item, date) }
                    }
                }
            }
        }
        SolunaButton(
            text = when {
                state.isSyncingCalendar -> "Đang đồng bộ"
                enabled -> "Đồng bộ ngay"
                else -> "Kết nối Lịch Google"
            },
            onClick = onSync,
            enabled = !state.isSyncingCalendar,
            tone = if (enabled) ButtonTone.GLASS else ButtonTone.PRIMARY,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SaveLink(text: String, color: Color, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, style = SolunaType.Label, color = color)
    }
}

@Composable
internal fun HolidaysCard(shown: Boolean, onToggle: (Boolean) -> Unit, onOpenAll: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        ToggleRow("Hiện ngày lễ trên lịch", shown, onToggle, icon = SolunaIcons.Celebration, modifier = Modifier.heightIn(min = 66.dp))
        Hairline()
        GlassRow("Nhắc ngày lễ", subtitle = "Chọn ngày muốn được nhắc trước 3 ngày", icon = SolunaIcons.Bell, onClick = onOpenAll)
    }
}

@Composable
internal fun HolidayLibrarySheet(existing: List<SolarEvent>, onAdd: (SolarHolidayPreset) -> Unit, onDismiss: () -> Unit) {
    SolunaSheet(title = "Ngày lễ Dương lịch", onDismiss = onDismiss) {
        Text("Thêm vào sự kiện để được nhắc trước 3 ngày.", style = SolunaType.Body, color = SolunaColors.TextSoft)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LunarCalendarEngine.vietnameseSolarHolidays.forEach { preset ->
                val added = existing.any { it.day == preset.day && it.month == preset.month && it.title.equals(preset.title, ignoreCase = true) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(enabled = !added) { onAdd(preset) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.width(56.dp).clip(PillShape).background(Color.White.copy(alpha = 0.10f)).padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("${preset.day}/${preset.month}", style = SolunaType.BodyStrong) }
                    Spacer(Modifier.width(12.dp))
                    Text(preset.title, style = SolunaType.Body, modifier = Modifier.weight(1f))
                    if (added) {
                        Icon(SolunaIcons.CheckCircle, contentDescription = "Đã thêm", tint = SolunaColors.Good, modifier = Modifier.size(22.dp))
                    } else {
                        Icon(SolunaIcons.Add, contentDescription = "Thêm", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}
