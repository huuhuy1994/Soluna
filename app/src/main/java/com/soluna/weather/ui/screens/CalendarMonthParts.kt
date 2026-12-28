package com.soluna.weather.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.ChoiceChip
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

private class DayCell(
    val date: LocalDate,
    val lunarText: String,
    val isSpecialLunar: Boolean,
    val isHoliday: Boolean,
    val hasLunarEvent: Boolean,
    val hasSolarEvent: Boolean
)

@Composable
internal fun MonthGridCard(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    state: SolunaUiState,
    onSelect: (LocalDate) -> Unit,
    onMonthChange: (Int) -> Unit,
    onToday: () -> Unit
) {
    val settings = state.settings
    val change by rememberUpdatedState(onMonthChange)
    val sundayFirst = settings.weekStartsSunday
    val firstWeekday = month.atDay(1).dayOfWeek.value
    val offset = if (sundayFirst) firstWeekday % 7 else firstWeekday - 1

    // Tính một lần cho cả tháng thay vì mỗi lần vẽ lại
    val cells = remember(month, settings, state.googleUpcomingEvents) {
        val googleDays = if (settings.googleCalendarSyncEnabled) {
            state.googleUpcomingEvents.map { GoogleCalendarSyncManager.toLocalDate(it) }.toSet()
        } else emptySet()
        (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            val lunar = LunarCalendarEngine.convertSolarToLunar(date)
            DayCell(
                date = date,
                lunarText = if (lunar.day == 1 || day == 1) "${lunar.day}/${lunar.month}" else "${lunar.day}",
                isSpecialLunar = lunar.isSpecialDay(),
                isHoliday = settings.isSolarHolidaysShown() && LunarCalendarEngine.getVietnameseSolarHoliday(date) != null,
                hasLunarEvent = settings.safeLunarEvents().any { LunarCalendarEngine.matchesLunarEvent(lunar, it) },
                hasSolarEvent = date in googleDays ||
                    settings.shownSolarEvents().any { LunarCalendarEngine.matchesSolarEventOnDate(date, it) }
            )
        }
    }
    val lunarSpan = remember(month) {
        val a = LunarCalendarEngine.convertSolarToLunar(month.atDay(1))
        val b = LunarCalendarEngine.convertSolarToLunar(month.atEndOfMonth())
        val names = if (a.month == b.month) "Tháng ${a.monthName()}" else "Tháng ${a.monthName()} và ${b.monthName()}"
        "$names, năm ${b.canChiYear}"
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth().pointerInput(Unit) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = { if (abs(total) > 56.dp.toPx()) change(if (total < 0) 1 else -1) }
            ) { pointer, amount ->
                pointer.consume()
                total += amount
            }
        },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonthChange(-1) }) { Icon(SolunaIcons.ChevronLeft, contentDescription = "Tháng trước") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Tháng ${month.monthValue}, ${month.year}", style = SolunaType.Headline)
                Text(lunarSpan, style = SolunaType.Label, color = SolunaColors.Lunar, textAlign = TextAlign.Center)
            }
            IconButton(onClick = { onMonthChange(1) }) { Icon(SolunaIcons.ChevronRight, contentDescription = "Tháng sau") }
        }

        Row {
            val names = listOf("T2", "T3", "T4", "T5", "T6", "T7")
            (if (sundayFirst) listOf("CN") + names else names + "CN").forEach { name ->
                Text(
                    name, style = SolunaType.Label, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    color = if (name == "CN") SolunaColors.Danger else SolunaColors.TextSoft
                )
            }
        }

        val rows = (offset + cells.size + 6) / 7
        for (r in 0 until rows) {
            Row {
                for (c in 0 until 7) {
                    val cell = cells.getOrNull(r * 7 + c - offset)
                    if (cell == null) Spacer(Modifier.weight(1f))
                    else DayCellView(cell, cell.date == selected, cell.date == today, Modifier.weight(1f)) { onSelect(cell.date) }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(SolunaColors.Lunar, "Âm lịch")
            Spacer(Modifier.width(14.dp))
            LegendDot(SolunaColors.Solar, "Dương lịch")
            Spacer(Modifier.weight(1f))
            if (YearMonth.from(today) != month || selected != today) {
                ChoiceChip("Hôm nay", selected = false, onClick = onToday, icon = SolunaIcons.Today)
            }
        }
    }
}

@Composable
private fun DayCellView(cell: DayCell, isSelected: Boolean, isToday: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val isSunday = cell.date.dayOfWeek.value == 7
    val solarInk = when {
        isSelected -> SolunaColors.Ink
        cell.isHoliday || isSunday -> SolunaColors.Danger
        else -> Color.White
    }
    val lunarInk = when {
        isSelected -> if (cell.isSpecialLunar) SolunaColors.PaperGold else SolunaColors.Ink.copy(alpha = 0.7f)
        cell.isSpecialLunar -> SolunaColors.Lunar
        else -> SolunaColors.TextFaint
    }
    Column(
        modifier = modifier
            .padding(1.5.dp)
            .clip(shape)
            .background(if (isSelected) Color.White else Color.Transparent)
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, Color.White, shape) else Modifier)
            .selectable(selected = isSelected, onClick = onClick)
            .padding(vertical = 5.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Ngày ${cell.date.dayOfMonth} tháng ${cell.date.monthValue}, Âm lịch ${cell.lunarText}" +
                    (if (cell.hasLunarEvent || cell.hasSolarEvent) ", có sự kiện" else "") + if (isToday) ", hôm nay" else ""
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "${cell.date.dayOfMonth}",
            style = SolunaType.Section.copy(fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium),
            color = solarInk
        )
        Text(cell.lunarText, style = SolunaType.Caption, color = lunarInk, maxLines = 1)
        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (cell.hasLunarEvent) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) SolunaColors.PaperGold else SolunaColors.Lunar))
            if (cell.hasSolarEvent) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFF2E6FC4) else SolunaColors.Solar))
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = SolunaType.Label, color = SolunaColors.TextSoft)
    }
}
