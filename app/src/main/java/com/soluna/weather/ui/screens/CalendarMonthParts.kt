package com.soluna.weather.ui.screens

import com.soluna.weather.ui.components.Hairline
import com.soluna.weather.ui.components.liquidLens
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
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

private val CellHeight = 56.dp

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
    onMonthChange: (Int) -> Unit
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(horizontal = 10.dp)) {
            val names = listOf("T2", "T3", "T4", "T5", "T6", "T7")
            (if (sundayFirst) listOf("CN") + names else names + "CN").forEach { name ->
                Text(
                    name, style = SolunaType.Label, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    color = if (name == "CN") SolunaColors.Danger else SolunaColors.TextSoft
                )
            }
        }
        val rows = (offset + cells.size + 6) / 7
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
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            for (r in 0 until rows) {
                if (r > 0) Hairline(start = 0.dp)
                Row {
                    for (c in 0 until 7) {
                        val k = r * 7 + c - offset
                        val cell = cells.getOrNull(k)
                        if (cell == null) {
                            // Ngày của tháng trước và tháng sau, mờ để lưới không trống
                            val date = month.atDay(1).plusDays(k.toLong())
                            OtherDay(date, Modifier.weight(1f)) { onSelect(date) }
                        } else DayCellView(cell, cell.date == selected, cell.date == today, Modifier.weight(1f)) { onSelect(cell.date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtherDay(date: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val lunar = remember(date) { LunarCalendarEngine.convertSolarToLunar(date) }
    Column(
        modifier.height(CellHeight).graphicsLayer { alpha = 0.38f }.clickable(onClick = onClick).padding(top = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("${date.dayOfMonth}", style = SolunaType.Section.copy(fontWeight = FontWeight.Medium))
        Text("${lunar.day}", style = SolunaType.Caption)
    }
}

@Composable
private fun DayCellView(cell: DayCell, isSelected: Boolean, isToday: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val isSunday = cell.date.dayOfWeek.value == 7
    val solarInk = when {
        isToday && !isSelected -> SolunaColors.Sol
        cell.isHoliday || isSunday -> SolunaColors.Danger
        else -> Color.White
    }
    val lunarInk = if (cell.isSpecialLunar) SolunaColors.Lunar else SolunaColors.TextFaint
    Column(
        modifier = modifier
            .height(CellHeight)
            .padding(horizontal = 1.dp, vertical = 2.dp)
            .then(if (isSelected) Modifier.liquidLens(RoundedCornerShape(22.dp)) else Modifier)
            .selectable(selected = isSelected, onClick = onClick)
            .padding(top = 5.dp)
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
            if (cell.hasLunarEvent) Box(Modifier.size(5.dp).clip(CircleShape).background(SolunaColors.Lunar))
            if (cell.hasSolarEvent) Box(Modifier.size(5.dp).clip(CircleShape).background(SolunaColors.Solar))
        }
    }
}
