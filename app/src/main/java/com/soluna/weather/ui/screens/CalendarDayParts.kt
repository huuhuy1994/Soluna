package com.soluna.weather.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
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
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.CardHeader
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.MoonDisc
import com.soluna.weather.ui.components.insetGlass
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

private val SheetShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 26.dp, bottomEnd = 26.dp)

/**
 * Tờ lịch bloc treo tường: số ngày Dương lớn ở giữa, Chủ Nhật và ngày lễ in đỏ,
 * phần Âm lịch và Can Chi ở dưới. Vuốt ngang hoặc bấm mũi tên để lật ngày.
 */
@Composable
internal fun BlocCalendarSheet(
    date: LocalDate,
    today: LocalDate,
    settings: SolunaSettings,
    onChange: (LocalDate) -> Unit
) {
    val current by rememberUpdatedState(date)
    val change by rememberUpdatedState(onChange)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (abs(total) > 56.dp.toPx()) change(current.plusDays(if (total < 0) 1 else -1))
                        }
                    ) { pointer, amount ->
                        pointer.consume()
                        total += amount
                    }
                }
        ) {
            // Mép các tờ còn lại bên dưới
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(60.dp).align(Alignment.BottomCenter)
                    .clip(SheetShape).background(SolunaColors.PaperEdge.copy(alpha = 0.55f))
            )
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 7.dp).padding(bottom = 6.dp).height(60.dp).align(Alignment.BottomCenter)
                    .clip(SheetShape).background(SolunaColors.PaperEdge)
            )
            AnimatedContent(
                targetState = date,
                transitionSpec = {
                    if (targetState > initialState) {
                        // Xé tờ cũ lên trên, lộ tờ mới ở dưới
                        (fadeIn(tween(200)) + scaleIn(tween(260), initialScale = 0.97f))
                            .togetherWith(slideOutVertically(tween(300)) { -it / 2 } + fadeOut(tween(260)))
                            .apply { targetContentZIndex = -1f }
                    } else {
                        (slideInVertically(tween(300)) { -it / 2 } + fadeIn(tween(200)))
                            .togetherWith(fadeOut(tween(260)))
                            .apply { targetContentZIndex = 1f }
                    }
                },
                label = "bloc",
                modifier = Modifier.padding(bottom = 12.dp)
            ) { shown -> BlocPage(shown, today, settings) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onChange(date.minusDays(1)) }) {
                Icon(SolunaIcons.ChevronLeft, contentDescription = "Ngày trước")
            }
            if (date != today) {
                Text(
                    "Về hôm nay", style = SolunaType.BodyStrong,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onChange(today) }
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                )
            } else {
                Text("Vuốt ngang để lật ngày", style = SolunaType.Label, color = SolunaColors.TextFaint)
            }
            IconButton(onClick = { onChange(date.plusDays(1)) }) {
                Icon(SolunaIcons.ChevronRight, contentDescription = "Ngày sau")
            }
        }
    }
}

@Composable
private fun BlocPage(date: LocalDate, today: LocalDate, settings: SolunaSettings) {
    val lunar = remember(date) { LunarCalendarEngine.convertSolarToLunar(date) }
    val holiday = lunar.holidayName
        ?: if (settings.isSolarHolidaysShown()) LunarCalendarEngine.getVietnameseSolarHoliday(date) else null
    val isRedDay = date.dayOfWeek.value == 7 || holiday != null
    val main = if (isRedDay) SolunaColors.PaperRed else SolunaColors.PaperInk

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, SheetShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(SheetShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFDF8), SolunaColors.Paper)))
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BindingStrip(date, today)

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
            maxLines = 2,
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
    Box(modifier = Modifier.fillMaxWidth().height(44.dp).background(SolunaColors.PaperRed)) {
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
internal fun LuckyHoursCard(date: LocalDate, now: Instant, isToday: Boolean) {
    val lunar = remember(date) { LunarCalendarEngine.convertSolarToLunar(date) }
    val hours = remember(date) { LunarCalendarEngine.hoursOfDay(lunar) }
    val currentIndex = if (isToday) LunarCalendarEngine.hourIndex(now.atZone(ZoneId.systemDefault()).hour) else -1

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Giờ Hoàng đạo", icon = SolunaIcons.Schedule)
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
            if (isToday) "Ô vàng là giờ tốt. Ô viền trắng là giờ hiện tại." else "Ô vàng là giờ tốt theo lịch cổ truyền.",
            style = SolunaType.Label, color = SolunaColors.TextFaint
        )
    }
}

private class DayEntry(val title: String, val note: String, val tint: Color, val draft: EventDraft?)

/** Mọi thứ diễn ra trong ngày đang xem: lễ, ngày giỗ, sinh nhật và Lịch Google. */
@Composable
internal fun DayEventsCard(
    date: LocalDate,
    state: SolunaUiState,
    onEdit: (EventDraft) -> Unit,
    onAdd: () -> Unit
) {
    val settings = state.settings
    val entries = remember(date, settings, state.googleUpcomingEvents) {
        val lunar = LunarCalendarEngine.convertSolarToLunar(date)
        buildList {
            settings.safeLunarEvents().filter { LunarCalendarEngine.matchesLunarEvent(lunar, it) }.forEach {
                add(DayEntry(it.title, it.note.ifBlank { "${it.lunarDay}/${it.lunarMonth} Âm lịch" }, SolunaColors.Lunar, EventDraft.EditLunar(it)))
            }
            settings.safeSolarEvents().filter { LunarCalendarEngine.matchesSolarEventOnDate(date, it) }.forEach {
                add(DayEntry(it.title, listOf(it.timeLabel(), it.note).filter(String::isNotBlank).joinToString(", "), SolunaColors.Solar, EventDraft.EditSolar(it)))
            }
            if (settings.googleCalendarSyncEnabled) {
                state.googleUpcomingEvents.filter { GoogleCalendarSyncManager.toLocalDate(it) == date }.forEach {
                    add(DayEntry(it.title, "Lịch Google, " + GoogleCalendarSyncManager.formatEventTimeShort(it), Color.White, null))
                }
            }
        }
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardHeader("Trong ngày", icon = SolunaIcons.Event) {
            Text(
                "Thêm", style = SolunaType.BodyStrong, color = SolunaColors.Solar,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAdd).padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            )
        }
        if (entries.isEmpty()) {
            Text("Chưa có sự kiện nào. Thêm ngày giỗ, sinh nhật hay lịch hẹn để được nhắc.", style = SolunaType.Body, color = SolunaColors.TextSoft)
        }
        entries.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .insetGlass()
                    .then(if (entry.draft != null) Modifier.clickable { onEdit(entry.draft) } else Modifier)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(4.dp).height(30.dp).clip(CircleShape).background(entry.tint))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(entry.note, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (entry.draft != null) {
                    Icon(SolunaIcons.Edit, contentDescription = "Sửa", tint = SolunaColors.TextFaint, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
internal fun DaySummaryCard(date: LocalDate, settings: SolunaSettings, onOpen: () -> Unit) {
    val lunar = remember(date) { LunarCalendarEngine.convertSolarToLunar(date) }
    val holiday = lunar.holidayName
        ?: if (settings.isSolarHolidaysShown()) LunarCalendarEngine.getVietnameseSolarHoliday(date) else null
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${WeatherAnalyzer.longWeekday(date.dayOfWeek.value)}, ${date.dayOfMonth}/${date.monthValue}/${date.year}",
                    style = SolunaType.Section
                )
                Text(
                    "Ngày ${lunar.day} tháng ${lunar.monthName()}, ${lunar.canChiDay}",
                    style = SolunaType.Body, color = SolunaColors.Lunar
                )
                Text(
                    holiday ?: (if (lunar.isAuspiciousDay) "Ngày Hoàng đạo" else "Ngày Hắc đạo") + ", tiết ${lunar.solarTerm}",
                    style = SolunaType.Label, color = SolunaColors.TextSoft
                )
            }
            MoonDisc(lunar, size = 46.dp)
        }
    }
}
