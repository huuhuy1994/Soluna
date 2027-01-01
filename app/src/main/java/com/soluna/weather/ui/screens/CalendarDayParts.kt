package com.soluna.weather.ui.screens

import com.soluna.weather.ui.components.ChoiceChip
import com.soluna.weather.ui.components.GlassRow
import com.soluna.weather.ui.components.Hairline
import com.soluna.weather.ui.components.RowPadding
import com.soluna.weather.data.model.LunarHour
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.model.LunarDate
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.CardHeader
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.MoonDisc
import com.soluna.weather.ui.components.PageTurner
import com.soluna.weather.ui.components.insetGlass
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val SheetCorner = 26.dp
private val SheetShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = SheetCorner, bottomEnd = SheetCorner)

/**
 * Tờ lịch bloc treo tường: gáy đỏ đứng yên, từng tờ giấy bên dưới lật và xé đi theo ngón tay.
 * Số ngày Dương lớn ở giữa, Chủ Nhật và ngày lễ in đỏ, phần Âm lịch và Can Chi ở dưới.
 */
@Composable
internal fun BlocCalendarSheet(
    date: LocalDate,
    today: LocalDate,
    settings: SolunaSettings,
    onChange: (LocalDate) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Mép các tờ còn lại bên dưới
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(60.dp).align(Alignment.BottomCenter)
                    .clip(SheetShape).background(SolunaColors.PaperEdge.copy(alpha = 0.55f))
            )
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 7.dp).padding(bottom = 6.dp).height(60.dp).align(Alignment.BottomCenter)
                    .clip(SheetShape).background(SolunaColors.PaperEdge)
            )
            // Bóng của cả tập lịch; từng tờ giấy tự vẽ lấy hình của mình ở trên
            Box(
                Modifier.matchParentSize().padding(bottom = 12.dp)
                    .shadow(16.dp, SheetShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .background(SolunaColors.PaperEdge)
            )
            Column(modifier = Modifier.padding(bottom = 12.dp)) {
                BindingStrip(date, today)
                PageTurner(date = date, onDateChange = onChange, corner = SheetCorner, modifier = Modifier.fillMaxWidth()) { shown ->
                    BlocPage(shown, settings)
                }
            }
        }

        if (date != today) Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
            ChoiceChip("Về hôm nay", selected = false, onClick = { onChange(today) }, icon = SolunaIcons.Today)
        }
    }
}

@Composable
private fun BlocPage(date: LocalDate, settings: SolunaSettings) {
    val lunar = remember(date) { LunarCalendarEngine.convertSolarToLunar(date) }
    val holiday = lunar.holidayName
        ?: if (settings.isSolarHolidaysShown()) LunarCalendarEngine.getVietnameseSolarHoliday(date) else null
    val isRedDay = date.dayOfWeek.value == 7 || holiday != null
    val main = if (isRedDay) SolunaColors.PaperRed else SolunaColors.PaperInk

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFDF8), SolunaColors.Paper)))
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val bigNumber = with(LocalDensity.current) {
            SolunaType.Hero.copy(
                fontSize = 124.dp.toSp(), lineHeight = 128.dp.toSp(),
                fontWeight = FontWeight.SemiBold, letterSpacing = (-6).dp.toSp()
            )
        }
        Text(
            "${date.dayOfMonth}",
            style = bigNumber,
            color = main,
            modifier = Modifier.padding(top = 6.dp, end = 6.dp)
        )
        Text(WeatherAnalyzer.longWeekday(date.dayOfWeek.value), style = SolunaType.Headline, color = main)
        Text(
            holiday ?: if (lunar.isAuspiciousDay) "Ngày Hoàng đạo (${lunar.dayGod})" else "Ngày Hắc đạo (${lunar.dayGod})",
            style = SolunaType.Body,
            color = if (holiday != null) SolunaColors.PaperRed else SolunaColors.PaperSoft,
            textAlign = TextAlign.Center,
            // Mọi tờ phải cao bằng nhau thì lật mới không giật
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
        )

        Box(
            Modifier.padding(horizontal = 20.dp).padding(top = 12.dp).fillMaxWidth().height(1.dp)
                .background(SolunaColors.PaperInk.copy(alpha = 0.14f))
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Âm lịch", style = SolunaType.Label, color = SolunaColors.PaperSoft)
                Text(
                    "${lunar.day}",
                    style = SolunaType.Screen.copy(fontSize = 38.sp, lineHeight = 42.sp),
                    color = if (lunar.isSpecialDay()) SolunaColors.PaperRed else SolunaColors.PaperGold
                )
                Text("Tháng ${lunar.monthName()}", style = SolunaType.BodyStrong, color = SolunaColors.PaperGold)
            }
            MoonDisc(lunar, size = 54.dp, shade = Color(0xFF2B3750), light = Color(0xFFFFF6D9))
            CanChiColumn(lunar, Modifier.weight(1f))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SolunaColors.PaperEdge.copy(alpha = 0.7f))
                .padding(horizontal = 18.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tiết ${lunar.solarTerm}", style = SolunaType.Label, color = SolunaColors.PaperInk)
            Text("Xung tuổi ${lunar.clashChi}", style = SolunaType.Label, color = SolunaColors.PaperInk)
        }
    }
}

/** Dải gáy màu đỏ với hai lỗ treo và đường răng cưa để xé. */
@Composable
private fun BindingStrip(date: LocalDate, today: LocalDate) {
    Box(
        modifier = Modifier.fillMaxWidth().height(44.dp)
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(SolunaColors.PaperRed)
    ) {
        Canvas(Modifier.fillMaxWidth().height(44.dp)) {
            val y = 9.dp.toPx()
            listOf(0.36f, 0.64f).forEach { x ->
                drawCircle(Color(0xFF7D1713), 4.dp.toPx(), Offset(size.width * x, y))
            }
            drawLine(
                Color.White.copy(alpha = 0.75f), Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()),
                strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(horizontal = 18.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tháng ${date.monthValue}", style = SolunaType.BodyStrong, color = Color.White)
            if (date == today) Text("Hôm nay", style = SolunaType.BodyStrong, color = Color.White)
            Text("${date.year}", style = SolunaType.BodyStrong, color = Color.White)
        }
    }
}

@Composable
private fun CanChiColumn(lunar: LunarDate, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        listOf("Ngày" to lunar.canChiDay, "Tháng" to lunar.canChiMonth, "Năm" to lunar.canChiYear).forEach { (label, value) ->
            Text(label + " " + value, style = SolunaType.Label, color = SolunaColors.PaperInk, maxLines = 1, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

@Composable
private fun LuckyHourGrid(hours: List<LunarHour>, currentIndex: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            hours.chunked(4).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEachIndexed { c, hour ->
                        val index = r * 4 + c
                        val isNow = index == currentIndex
                        val status = if (hour.isAuspicious) "Hoàng đạo" else "Hắc đạo"
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (hour.isAuspicious) SolunaColors.Lunar.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.05f))
                                .then(if (isNow) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(14.dp)) else Modifier)
                                .padding(vertical = 9.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Giờ ${hour.chi}, ${hour.range}, $status" + if (isNow) ", hiện tại" else ""
                                },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                hour.chi, style = SolunaType.BodyStrong,
                                color = if (hour.isAuspicious) SolunaColors.Lunar else SolunaColors.TextFaint
                            )
                            Text(
                                hour.range, style = SolunaType.Caption,
                                color = if (hour.isAuspicious) Color.White else SolunaColors.TextFaint
                            )
                        }
                    }
                }
            }
        }
        Text(
            if (currentIndex >= 0) "Ô vàng là giờ tốt. Ô viền trắng là giờ hiện tại." else "Ô vàng là giờ tốt theo lịch cổ truyền.",
            style = SolunaType.Label, color = SolunaColors.TextFaint
        )
    }
}

private class DayEntry(val title: String, val note: String, val tint: Color, val draft: EventDraft?)

/** Mọi thứ của ngày đang xem trong một tấm kính: giờ tốt, lễ, ngày giỗ, sinh nhật và Lịch Google. */
@Composable
internal fun DayRows(
    date: LocalDate,
    now: Instant,
    isToday: Boolean,
    state: SolunaUiState,
    onEdit: (EventDraft) -> Unit,
    onAdd: () -> Unit
) {
    val settings = state.settings
    val lunar = remember(date) { LunarCalendarEngine.convertSolarToLunar(date) }
    val hours = remember(date) { LunarCalendarEngine.hoursOfDay(lunar) }
    val currentIndex = if (isToday) LunarCalendarEngine.hourIndex(now.atZone(ZoneId.systemDefault()).hour) else -1
    var showHours by rememberSaveable { mutableStateOf(false) }
    val entries = remember(date, settings, state.googleUpcomingEvents) {
        buildList {
            settings.safeLunarEvents().filter { LunarCalendarEngine.matchesLunarEvent(lunar, it) }.forEach {
                add(DayEntry(it.title, it.note.ifBlank { "${it.lunarDay}/${it.lunarMonth} Âm lịch" }, SolunaColors.Lunar, EventDraft.EditLunar(it)))
            }
            settings.shownSolarEvents().filter { LunarCalendarEngine.matchesSolarEventOnDate(date, it) }.forEach {
                add(DayEntry(it.title, listOf(it.timeLabel(), it.note).filter(String::isNotBlank).joinToString(", "), SolunaColors.Solar, EventDraft.EditSolar(it)))
            }
            if (settings.googleCalendarSyncEnabled) {
                state.googleUpcomingEvents.filter { GoogleCalendarSyncManager.toLocalDate(it) == date }.forEach {
                    add(DayEntry(it.title, "Lịch Google, " + GoogleCalendarSyncManager.formatEventTimeShort(it), Color.White, null))
                }
            }
        }
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        GlassRow(
            "Giờ Hoàng đạo", subtitle = hours.filter { it.isAuspicious }.joinToString(", ") { it.chi }, icon = SolunaIcons.Schedule,
            expanded = showHours, onClick = { showHours = !showHours }
        )
        AnimatedVisibility(showHours, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Box(Modifier.padding(bottom = 14.dp)) { LuckyHourGrid(hours, currentIndex) }
        }
        Hairline()
        if (entries.isEmpty()) GlassRow("Chưa có sự kiện", subtitle = "Thêm ngày giỗ, sinh nhật", icon = SolunaIcons.Bell, onClick = onAdd)
        entries.forEachIndexed { i, entry ->
            if (i > 0) Hairline()
            GlassRow(
                entry.title, subtitle = entry.note, icon = SolunaIcons.Event, tint = entry.tint,
                onClickLabel = "Sửa", onClick = entry.draft?.let { d -> ({ onEdit(d) }) }
            )
        }
    }
}

/** Ngày đang chọn trên lưới tháng: số lớn màu nắng, lễ và ngày Âm. Chạm để mở tờ lịch. */
@Composable
internal fun DayHeadline(date: LocalDate, settings: SolunaSettings, onOpen: () -> Unit) {
    val lunar = remember(date) { LunarCalendarEngine.convertSolarToLunar(date) }
    val holiday = lunar.holidayName
        ?: if (settings.isSolarHolidaysShown()) LunarCalendarEngine.getVietnameseSolarHoliday(date) else null
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(20.dp)).clickable(onClickLabel = "Mở tờ lịch", onClick = onOpen).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${date.dayOfMonth}", style = SolunaType.Number.copy(fontSize = 46.sp, lineHeight = 52.sp), color = SolunaColors.Lunar)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(WeatherAnalyzer.longWeekday(date.dayOfWeek.value) + (holiday?.let { ", $it" } ?: ""), style = SolunaType.Row, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${lunar.day} tháng ${lunar.monthName()}, ngày ${lunar.canChiDay}", style = SolunaType.Note, color = SolunaColors.TextSoft)
        }
        MoonDisc(lunar, size = 38.dp)
    }
}
