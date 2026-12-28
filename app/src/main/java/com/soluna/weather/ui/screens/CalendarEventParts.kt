package com.soluna.weather.ui.screens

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

@Composable
internal fun TetCountdownCard(today: LocalDate) {
    val tet = remember(today) { LunarCalendarEngine.nextTet(today) }
    val days = ChronoUnit.DAYS.between(today, tet).toInt()
    val year = LunarCalendarEngine.canChiOfYear(LunarCalendarEngine.convertSolarToLunar(tet).year)
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (days == 0) "Chúc mừng năm mới" else "Tết $year", style = SolunaType.Section)
                Text("Mùng 1 là ngày ${tet.dayOfMonth}/${tet.monthValue}/${tet.year}", style = SolunaType.Label, color = SolunaColors.TextSoft)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$days", style = SolunaType.Screen.copy(fontSize = SolunaType.Screen.fontSize * 1.5f, lineHeight = SolunaType.Screen.lineHeight * 1.4f), color = SolunaColors.Lunar)
                Spacer(Modifier.width(6.dp))
                Text("ngày nữa", style = SolunaType.Label, color = SolunaColors.TextSoft, modifier = Modifier.padding(bottom = 7.dp))
            }
        }
    }
}

private class UpcomingRow(
    val days: Int?,
    val title: String,
    val note: String,
    val isLunar: Boolean,
    val draft: EventDraft
)

@Composable
internal fun UpcomingEventsCard(
    settings: SolunaSettings,
    today: LocalDate,
    onEdit: (EventDraft) -> Unit,
    onDelete: (EventDraft) -> Unit,
    onAdd: () -> Unit,
    onRemoveLabels: () -> Unit
) {
    val labels = remember(settings.solarEvents) { settings.safeSolarEvents().filter(EventTidy::isLunarDateLabel) }
    // Gộp cả hai loại lịch và xếp theo ngày gần nhất, thay vì tách hai danh sách theo thứ tự thêm vào
    val rows = remember(settings.lunarEvents, settings.solarEvents, today) {
        val lunar = settings.safeLunarEvents().map { ev ->
            val next = LunarCalendarEngine.nextLunarOccurrence(today, ev)
            UpcomingRow(
                days = next?.let { ChronoUnit.DAYS.between(today, it).toInt() },
                title = ev.title,
                note = "${ev.lunarDay}/${ev.lunarMonth} Âm lịch" + (next?.let { ", nhằm ${it.dayOfMonth}/${it.monthValue}/${it.year}" } ?: ""),
                isLunar = true, draft = EventDraft.EditLunar(ev)
            )
        }
        val solar = settings.shownSolarEvents().map { ev ->
            val next = LunarCalendarEngine.nextOccurrenceForSolarEvent(today, ev)
            UpcomingRow(
                days = next?.let { ChronoUnit.DAYS.between(today, it).toInt() },
                title = ev.title,
                note = ev.dateShortLabel() + if (ev.isAllDay) "" else ", ${ev.timeLabel()}",
                isLunar = false, draft = EventDraft.EditSolar(ev)
            )
        }
        (lunar + solar).sortedBy { it.days ?: Int.MAX_VALUE }
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardHeader("Sự kiện của bạn", icon = SolunaIcons.Event)
        if (rows.isEmpty()) {
            Text(
                "Thêm ngày giỗ, sinh nhật, ngày kỷ niệm. Soluna sẽ nhắc trước và hiện trên widget.",
                style = SolunaType.Body, color = SolunaColors.TextSoft
            )
        }
        rows.forEach { row ->
            val tint = if (row.isLunar) SolunaColors.Lunar else SolunaColors.Solar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .insetGlass()
                    .clickable(onClickLabel = "Sửa") { onEdit(row.draft) }
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (row.days) {
                        null -> Text("Đã qua", style = SolunaType.Caption, color = SolunaColors.TextFaint)
                        0 -> Text("Hôm\nnay", style = SolunaType.Label, color = tint)
                        else -> {
                            Text("${row.days}", style = SolunaType.Headline, color = tint, maxLines = 1)
                            Text("ngày", style = SolunaType.Caption, color = SolunaColors.TextSoft)
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(row.title, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(row.note, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onDelete(row.draft) }) {
                    Icon(SolunaIcons.Delete, contentDescription = "Xoá ${row.title}", tint = SolunaColors.TextFaint, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (labels.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().insetGlass().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp)
            ) {
                Text(
                    "Đang ẩn ${labels.size} mục chỉ ghi ngày Âm, ví dụ \"${labels.first().title}\". Soluna đã tự hiện ngày Âm ở mọi nơi.",
                    style = SolunaType.Label, color = SolunaColors.TextSoft
                )
                Text(
                    "Xoá các mục này", style = SolunaType.BodyStrong, color = SolunaColors.Solar,
                    modifier = Modifier.clickable(onClick = onRemoveLabels).padding(vertical = 10.dp)
                )
            }
        }
        SolunaButton("Thêm sự kiện", onAdd, tone = ButtonTone.GLASS, icon = SolunaIcons.Add, modifier = Modifier.fillMaxWidth())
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
internal fun HolidaysCard(shown: Boolean, today: LocalDate, onToggle: (Boolean) -> Unit, onOpenAll: () -> Unit) {
    val next = remember(today) { LunarCalendarEngine.findUpcomingSolarHolidays(today, true, 90).take(3) }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Ngày lễ Việt Nam", icon = SolunaIcons.Celebration)
        ToggleRow("Hiện ngày lễ trên lịch", shown, onToggle)
        if (shown) {
            next.forEach { (preset, days) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(preset.title, style = SolunaType.Body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (days == 0) "Hôm nay" else "$days ngày nữa", style = SolunaType.Label, color = SolunaColors.TextSoft)
                }
            }
        }
        ActionRow("Chọn ngày lễ để được nhắc", onOpenAll)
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
