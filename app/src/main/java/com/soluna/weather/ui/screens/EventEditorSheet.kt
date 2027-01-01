package com.soluna.weather.ui.screens

import com.soluna.weather.ui.components.GlassField
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.GlassRow
import com.soluna.weather.ui.components.Hairline
import com.soluna.weather.ui.components.RowPadding
import com.soluna.weather.ui.components.SheetActions
import com.soluna.weather.ui.components.Wheel
import com.soluna.weather.ui.components.WheelGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.components.ActionRow
import com.soluna.weather.ui.components.ButtonTone
import com.soluna.weather.ui.components.ChoiceChip
import com.soluna.weather.ui.components.InnerShape
import com.soluna.weather.ui.components.SegmentedPicker
import com.soluna.weather.ui.components.SolunaButton
import com.soluna.weather.ui.components.SolunaSheet
import com.soluna.weather.ui.components.SolunaTimePicker
import com.soluna.weather.ui.components.ToggleRow
import com.soluna.weather.ui.components.bleed
import com.soluna.weather.ui.components.solunaTextFieldColors
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.LocalDate
import java.time.YearMonth

private const val MONTHLY = "MONTHLY"
private const val YEARLY = "YEARLY"
private const val ONCE = "NONE"

/** Kết quả kiểm tra ngày người dùng gõ: câu xác nhận ngày sẽ được nhắc, hoặc lý do chưa hợp lệ. */
internal data class DateCheck(val isValid: Boolean, val message: String)

internal fun checkLunarDate(day: Int?, month: Int?, today: LocalDate): DateCheck {
    if (day == null || month == null) return DateCheck(false, "Nhập ngày và tháng Âm lịch")
    if (month !in 1..12) return DateCheck(false, "Tháng phải từ 1 đến 12")
    if (day !in 1..30) return DateCheck(false, "Ngày Âm lịch phải từ 1 đến 30")
    val next = LunarCalendarEngine.nextLunarOccurrence(today, LunarEvent("", "", day, month))
        ?: return DateCheck(false, "Không tìm được ngày này trong lịch")
    return DateCheck(true, "Lần tới: ${WeatherAnalyzer.longWeekday(next.dayOfWeek.value)}, ${next.dayOfMonth}/${next.monthValue}/${next.year}")
}

internal fun checkSolarDate(day: Int?, month: Int?, year: Int?, recurrence: String): DateCheck {
    if (day == null || (month == null && recurrence != MONTHLY)) return DateCheck(false, "Nhập đủ ngày và tháng")
    if (recurrence == MONTHLY) {
        return if (day in 1..31) DateCheck(true, if (day > 28) "Tháng ngắn hơn sẽ tính vào ngày cuối tháng" else "Lặp vào ngày $day mỗi tháng")
        else DateCheck(false, "Ngày phải từ 1 đến 31")
    }
    if (month !in 1..12) return DateCheck(false, "Tháng phải từ 1 đến 12")
    if (recurrence == ONCE && (year == null || year !in 1900..2100)) return DateCheck(false, "Năm phải từ 1900 đến 2100")
    // Sự kiện hàng năm được phép là 29/2; năm thường sẽ nhắc vào 28/2
    val length = if (recurrence == ONCE) YearMonth.of(year!!, month!!).lengthOfMonth() else YearMonth.of(2024, month!!).lengthOfMonth()
    if (day !in 1..length) return DateCheck(false, "Tháng $month chỉ có $length ngày")
    val shown = if (recurrence == ONCE) LocalDate.of(year!!, month, day) else null
    val lunar = shown?.let { LunarCalendarEngine.convertSolarToLunar(it) }
    return DateCheck(
        true,
        if (shown != null && lunar != null) "${WeatherAnalyzer.longWeekday(shown.dayOfWeek.value)}, Âm lịch ${lunar.day}/${lunar.month}"
        else "Lặp vào $day/$month hàng năm"
    )
}

@Composable
internal fun EventEditorSheet(
    draft: EventDraft,
    today: LocalDate,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSaveLunar: (String, Int, Int, Int, String) -> Unit,
    onSaveSolar: (String, Int, Int, Int, String, Boolean, Int, Int, Int, String) -> Unit
) {
    val lunarEdit = (draft as? EventDraft.EditLunar)?.event
    val solarEdit = (draft as? EventDraft.EditSolar)?.event
    val new = draft as? EventDraft.New
    val newLunar = remember(draft) { new?.let { LunarCalendarEngine.convertSolarToLunar(it.date) } }

    var isLunar by remember(draft) { mutableStateOf(lunarEdit != null || new?.asLunar == true) }
    var title by remember(draft) { mutableStateOf(lunarEdit?.title ?: solarEdit?.title ?: new?.title.orEmpty()) }
    var note by remember(draft) { mutableStateOf(lunarEdit?.note ?: solarEdit?.note ?: new?.note.orEmpty()) }
    // Giữ riêng ngày Âm và ngày Dương, nên chuyển qua lại không biến 28/12 Dương thành 28/12 Âm
    var solarDay by remember(draft) { mutableStateOf((solarEdit?.day ?: new?.date?.dayOfMonth ?: today.dayOfMonth).toString()) }
    var solarMonth by remember(draft) { mutableStateOf((solarEdit?.month ?: new?.date?.monthValue ?: today.monthValue).toString()) }
    var solarYear by remember(draft) { mutableStateOf((solarEdit?.year ?: new?.date?.year ?: today.year).toString()) }
    var lunarDay by remember(draft) { mutableStateOf((lunarEdit?.lunarDay ?: newLunar?.day ?: 1).toString()) }
    var lunarMonth by remember(draft) { mutableStateOf((lunarEdit?.lunarMonth ?: newLunar?.month ?: 1).toString()) }
    var recurrence by remember(draft) { mutableStateOf(solarEdit?.effectiveRecurrence() ?: YEARLY) }
    var allDay by remember(draft) { mutableStateOf(solarEdit?.isAllDay ?: true) }
    var hour by remember(draft) { mutableIntStateOf(solarEdit?.hour ?: 9) }
    var minute by remember(draft) { mutableIntStateOf(solarEdit?.minute ?: 0) }
    var remind by remember(draft) { mutableIntStateOf(solarEdit?.remindDaysBefore ?: lunarEdit?.remindDaysBefore ?: 3) }
    var pickingTime by remember { mutableStateOf(false) }

    val check = if (isLunar) checkLunarDate(lunarDay.toIntOrNull(), lunarMonth.toIntOrNull(), today)
    else checkSolarDate(solarDay.toIntOrNull(), solarMonth.toIntOrNull(), solarYear.toIntOrNull(), recurrence)

    fun save() {
        if (isLunar) {
            onSaveLunar(title, lunarDay.toInt(), lunarMonth.toInt(), remind, note)
        } else {
            onSaveSolar(
                title, solarDay.toInt(), solarMonth.toIntOrNull()?.takeIf { it in 1..12 } ?: today.monthValue,
                solarYear.toIntOrNull()?.takeIf { it in 1900..2100 } ?: today.year,
                recurrence, allDay, hour, minute, remind, note
            )
        }
    }

    SolunaSheet(
        title = if (new != null) "Thêm sự kiện" else "Sửa sự kiện", onDismiss = onDismiss,
        actions = {
            SheetActions(
                if (title.isBlank()) "Đặt tên để lưu" else "Lưu sự kiện", ::save, onDismiss,
                icon = if (title.isBlank()) null else SolunaIcons.Check, enabled = title.isNotBlank() && check.isValid,
                extra = if (onDelete == null) null else ({
                    Box(Modifier.size(52.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                        Icon(SolunaIcons.Delete, contentDescription = "Xoá sự kiện", tint = SolunaColors.Danger, modifier = Modifier.size(23.dp))
                    }
                })
            )
        }
    ) {
        GlassField(
            title, { title = it }, if (isLunar) "Tên, ví dụ: Giỗ ông nội" else "Tên, ví dụ: Sinh nhật mẹ",
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)
        )
        if (new != null) SegmentedPicker(listOf(false to "Dương lịch", true to "Âm lịch"), isLunar, { isLunar = it })

        if (isLunar) WheelGroup {
            val d = lunarDay.toIntOrNull() ?: 1; val m = lunarMonth.toIntOrNull() ?: 1
            Wheel(30, d - 1, "Ngày Âm", Modifier.weight(1f), { "%02d".format(it + 1) }) { lunarDay = "${it + 1}" }
            Wheel(12, m - 1, "Tháng Âm", Modifier.weight(1.5f), { "Tháng ${it + 1}" }) { lunarMonth = "${it + 1}" }
        } else {
            val d = solarDay.toIntOrNull() ?: 1; val m = solarMonth.toIntOrNull() ?: 1; val y = solarYear.toIntOrNull() ?: today.year
            val length = when (recurrence) { MONTHLY -> 31; ONCE -> YearMonth.of(y, m).lengthOfMonth(); else -> YearMonth.of(2024, m).lengthOfMonth() }
            LaunchedEffect(length) { if (d > length) solarDay = "$length" }
            WheelGroup {
                Wheel(length, d.coerceAtMost(length) - 1, "Ngày", Modifier.weight(1f), { "%02d".format(it + 1) }) { solarDay = "${it + 1}" }
                if (recurrence != MONTHLY) Wheel(12, m - 1, "Tháng", Modifier.weight(1.5f), { "Tháng ${it + 1}" }) { solarMonth = "${it + 1}" }
                if (recurrence == ONCE) Wheel(201, y - 1900, "Năm", Modifier.weight(1.2f), { "${1900 + it}" }) { solarYear = "${1900 + it}" }
            }
        }
        Text(
            check.message, style = SolunaType.Note, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            color = if (!check.isValid) SolunaColors.Danger else if (isLunar) SolunaColors.Lunar else SolunaColors.Solar
        )
        if (!isLunar) SegmentedPicker(listOf(YEARLY to "Hằng năm", MONTHLY to "Hằng tháng", ONCE to "Một lần"), recurrence, { recurrence = it })

        GlassCard(Modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
            if (!isLunar) {
                ToggleRow("Cả ngày", allDay, { allDay = it }, icon = SolunaIcons.Calendar, modifier = Modifier.heightIn(min = 62.dp))
                if (!allDay) {
                    Hairline()
                    GlassRow("Giờ bắt đầu", icon = SolunaIcons.Schedule, onClick = { pickingTime = true }, trailing = {
                        Text("%02d:%02d".format(hour, minute), style = SolunaType.Row, color = SolunaColors.Lunar)
                    })
                }
                Hairline()
            }
            GlassRow("Nhắc trước", subtitle = if (remind == 0) "Nhắc đúng ngày" else "Nhắc trước $remind ngày", icon = SolunaIcons.Bell, trailing = {
                StepButton(SolunaIcons.Remove, "Bớt một ngày", remind > 0) { remind-- }
                Text("$remind", style = SolunaType.Number.copy(fontSize = 22.sp), color = SolunaColors.Lunar, textAlign = TextAlign.Center, modifier = Modifier.width(30.dp))
                StepButton(SolunaIcons.Add, "Thêm một ngày", remind < 7) { remind++ }
            })
        }
        GlassField(note, { note = it }, "Ghi chú (không bắt buộc)", maxLines = 3, style = SolunaType.Body, keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    }

    if (pickingTime) {
        SolunaTimePicker("Giờ bắt đầu", hour, minute, onDismiss = { pickingTime = false }) { h, m ->
            hour = h
            minute = m
            pickingTime = false
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = if (enabled) 0.13f else 0.05f)).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = label, tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(20.dp)) }
}

/** Đổi ngày hai chiều. Bản cũ chỉ đổi được từ Dương sang Âm. */
@Composable
internal fun DateConverterSheet(initial: LocalDate, onDismiss: () -> Unit, onOpenDate: (LocalDate) -> Unit) {
    val initialLunar = remember { LunarCalendarEngine.convertSolarToLunar(initial) }
    var fromLunar by remember { mutableStateOf(false) }
    var day by remember { mutableStateOf(initial.dayOfMonth.toString()) }
    var month by remember { mutableStateOf(initial.monthValue.toString()) }
    var year by remember { mutableStateOf(initial.year.toString()) }
    var leap by remember { mutableStateOf(false) }

    val d = day.toIntOrNull() ?: 0
    val m = month.toIntOrNull() ?: 0
    val y = year.toIntOrNull() ?: 0
    val hasLeapVariant = remember(fromLunar, m, y) {
        fromLunar && LunarCalendarEngine.convertLunarToSolar(1, m, y, leap = true) != null
    }
    val solar = remember(fromLunar, d, m, y, leap, hasLeapVariant) {
        if (fromLunar) LunarCalendarEngine.convertLunarToSolar(d, m, y, leap && hasLeapVariant)
        else if (y in 1900..2100) runCatching { LocalDate.of(y, m, d) }.getOrNull() else null
    }

    SolunaSheet(
        title = "Đổi ngày", onDismiss = onDismiss,
        actions = { SheetActions("Mở ngày này", { solar?.let(onOpenDate) }, onDismiss, icon = SolunaIcons.Calendar, enabled = solar != null) }
    ) {
        SegmentedPicker(
            options = listOf(false to "Dương sang Âm", true to "Âm sang Dương"),
            selected = fromLunar,
            onSelect = { toLunarInput ->
                if (toLunarInput != fromLunar) {
                    // Mang theo ngày đang xem sang phía bên kia
                    val base = solar ?: initial
                    val lunar = if (solar == null) initialLunar else LunarCalendarEngine.convertSolarToLunar(base)
                    day = (if (toLunarInput) lunar.day else base.dayOfMonth).toString()
                    month = (if (toLunarInput) lunar.month else base.monthValue).toString()
                    year = (if (toLunarInput) lunar.year else base.year).toString()
                    leap = toLunarInput && lunar.isLeapMonth
                    fromLunar = toLunarInput
                }
            }
        )
        val length = if (fromLunar || m !in 1..12) 30 else YearMonth.of(y.coerceIn(1900, 2100), m).lengthOfMonth()
        LaunchedEffect(length) { if (d > length) day = "$length" }
        WheelGroup {
            Wheel(length, (d - 1).coerceIn(0, length - 1), "Ngày", Modifier.weight(1f), { "%02d".format(it + 1) }) { day = "${it + 1}" }
            Wheel(12, (m - 1).coerceIn(0, 11), "Tháng", Modifier.weight(1.5f), { "Tháng ${it + 1}" }) { month = "${it + 1}" }
            Wheel(201, (y - 1900).coerceIn(0, 200), "Năm", Modifier.weight(1.2f), { "${1900 + it}" }) { year = "${1900 + it}" }
        }
        if (hasLeapVariant) ToggleRow("Tháng $m nhuận", leap, { leap = it })

        if (solar != null) {
            val lunar = remember(solar) { LunarCalendarEngine.convertSolarToLunar(solar) }
            GlassCard(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val center = Modifier.fillMaxWidth()
                Text(if (fromLunar) "Dương lịch" else "Âm lịch", style = SolunaType.Label, color = SolunaColors.TextSoft, textAlign = TextAlign.Center, modifier = center)
                Text(
                    if (fromLunar) "${solar.dayOfMonth} tháng ${solar.monthValue}, ${solar.year}"
                    else "${lunar.day} tháng ${lunar.monthName()}" + if (lunar.isLeapMonth) " nhuận" else "",
                    style = SolunaType.Number, color = if (fromLunar) SolunaColors.Solar else SolunaColors.Lunar, textAlign = TextAlign.Center, modifier = center
                )
                Text(
                    (if (fromLunar) WeatherAnalyzer.longWeekday(solar.dayOfWeek.value) + ", ngày ${lunar.canChiDay}" else "Năm ${lunar.canChiYear}, ngày ${lunar.canChiDay}") +
                        (lunar.holidayName?.let { ", $it" } ?: ""),
                    style = SolunaType.Note, textAlign = TextAlign.Center, modifier = center
                )
            }
        } else {
            Text(
                if (fromLunar) "Ngày Âm lịch này không tồn tại. Tháng thiếu chỉ có 29 ngày." else "Ngày này không có trong Dương lịch.",
                style = SolunaType.Body, color = SolunaColors.Danger
            )
        }
    }
}
