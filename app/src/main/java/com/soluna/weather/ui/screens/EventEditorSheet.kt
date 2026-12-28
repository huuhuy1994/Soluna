package com.soluna.weather.ui.screens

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

    SolunaSheet(title = if (new != null) "Thêm sự kiện" else "Sửa sự kiện", onDismiss = onDismiss) {
        if (new != null) {
            SegmentedPicker(listOf(false to "Dương lịch", true to "Âm lịch"), isLunar, { isLunar = it })
        }

        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("Tên sự kiện") },
            placeholder = { Text(if (isLunar) "Ví dụ: Giỗ ông nội" else "Ví dụ: Sinh nhật mẹ", style = SolunaType.Body, color = SolunaColors.TextFaint) },
            singleLine = true, textStyle = SolunaType.Body, shape = InnerShape, colors = solunaTextFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )

        if (!isLunar) {
            SegmentedPicker(listOf(YEARLY to "Hàng năm", MONTHLY to "Hàng tháng", ONCE to "Một lần"), recurrence, { recurrence = it })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isLunar) {
                NumberField("Ngày Âm", lunarDay, 2, !check.isValid, Modifier.weight(1f)) { lunarDay = it }
                NumberField("Tháng Âm", lunarMonth, 2, !check.isValid, Modifier.weight(1f)) { lunarMonth = it }
            } else {
                NumberField("Ngày", solarDay, 2, !check.isValid, Modifier.weight(1f)) { solarDay = it }
                if (recurrence != MONTHLY) NumberField("Tháng", solarMonth, 2, !check.isValid, Modifier.weight(1f)) { solarMonth = it }
                if (recurrence == ONCE) NumberField("Năm", solarYear, 4, !check.isValid, Modifier.weight(1.3f)) { solarYear = it }
            }
        }
        Text(
            check.message, style = SolunaType.Label,
            color = if (!check.isValid) SolunaColors.Danger else if (isLunar) SolunaColors.Lunar else SolunaColors.Solar
        )

        if (!isLunar) {
            ToggleRow("Cả ngày", allDay, { allDay = it })
            if (!allDay) ActionRow("Giờ bắt đầu", { pickingTime = true }, value = "%02d:%02d".format(hour, minute))
        }

        Text("Nhắc trước", style = SolunaType.Label, color = SolunaColors.TextSoft)
        LazyRow(
            modifier = Modifier.bleed(20.dp), contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items((0..7).toList()) { days ->
                ChoiceChip(if (days == 0) "Đúng ngày" else "$days ngày", remind == days, { remind = days })
            }
        }

        OutlinedTextField(
            value = note, onValueChange = { note = it },
            label = { Text("Ghi chú (không bắt buộc)") },
            textStyle = SolunaType.Body, shape = InnerShape, colors = solunaTextFieldColors(), maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth()
        )

        SolunaButton(
            text = if (title.isBlank()) "Nhập tên sự kiện để lưu" else "Lưu sự kiện",
            enabled = title.isNotBlank() && check.isValid,
            onClick = {
                if (isLunar) {
                    onSaveLunar(title, lunarDay.toInt(), lunarMonth.toInt(), remind, note)
                } else {
                    onSaveSolar(
                        title, solarDay.toInt(), solarMonth.toIntOrNull()?.takeIf { it in 1..12 } ?: today.monthValue,
                        solarYear.toIntOrNull()?.takeIf { it in 1900..2100 } ?: today.year,
                        recurrence, allDay, hour, minute, remind, note
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (onDelete != null) {
            SolunaButton("Xoá sự kiện", onDelete, tone = ButtonTone.GLASS, icon = SolunaIcons.Delete, modifier = Modifier.fillMaxWidth())
        }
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
private fun NumberField(label: String, value: String, maxLength: Int, isError: Boolean, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(maxLength)) },
        label = { Text(label, maxLines = 1) },
        isError = isError,
        singleLine = true, textStyle = SolunaType.Section, shape = InnerShape, colors = solunaTextFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier
    )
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

    SolunaSheet(title = "Đổi ngày", onDismiss = onDismiss) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField("Ngày", day, 2, solar == null, Modifier.weight(1f)) { day = it }
            NumberField("Tháng", month, 2, solar == null, Modifier.weight(1f)) { month = it }
            NumberField("Năm", year, 4, solar == null, Modifier.weight(1.3f)) { year = it }
        }
        if (hasLeapVariant) ToggleRow("Tháng $m nhuận", leap, { leap = it })

        if (solar != null) {
            val lunar = remember(solar) { LunarCalendarEngine.convertSolarToLunar(solar) }
            Column(
                modifier = Modifier.fillMaxWidth().clip(InnerShape).background(Color.White.copy(alpha = 0.09f)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (fromLunar) {
                    Text("${solar.dayOfMonth}/${solar.monthValue}/${solar.year}", style = SolunaType.Screen, color = SolunaColors.Solar)
                    Text("${WeatherAnalyzer.longWeekday(solar.dayOfWeek.value)}, Dương lịch", style = SolunaType.Body)
                } else {
                    Text(
                        "${lunar.day}/${lunar.month}/${lunar.year}" + if (lunar.isLeapMonth) " (nhuận)" else "",
                        style = SolunaType.Screen, color = SolunaColors.Lunar
                    )
                    Text("Âm lịch, ngày ${lunar.canChiDay}", style = SolunaType.Body)
                }
                Text(
                    "Năm ${lunar.canChiYear}, tiết ${lunar.solarTerm}" + (lunar.holidayName?.let { ". $it" } ?: ""),
                    style = SolunaType.Label, color = SolunaColors.TextSoft
                )
            }
            SolunaButton("Mở tờ lịch ngày này", { onOpenDate(solar) }, icon = SolunaIcons.Calendar, modifier = Modifier.fillMaxWidth())
        } else {
            Text(
                if (fromLunar) "Ngày Âm lịch này không tồn tại. Tháng thiếu chỉ có 29 ngày." else "Ngày này không có trong Dương lịch.",
                style = SolunaType.Body, color = SolunaColors.Danger
            )
        }
    }
}
