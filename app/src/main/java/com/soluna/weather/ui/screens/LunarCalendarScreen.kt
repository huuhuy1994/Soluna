package com.soluna.weather.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.ui.components.solunaGlassTextFieldColors
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun LunarCalendarScreen(
    events: List<LunarEvent>,
    onAddEvent: (String, Int, Int, Int, String) -> Unit,
    onEditEvent: (String, String, Int, Int, Int, String) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(today) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<LunarEvent?>(null) }
    var showConverterDialog by remember { mutableStateOf(false) }

    val selectedLunar = remember(selectedDate) { LunarCalendarEngine.convertSolarToLunar(selectedDate) }
    val upcoming = remember(today, events) { LunarCalendarEngine.findUpcomingLunarEvents(today, events, 60) }
    val isBrowsingOtherMonth = visibleMonth != YearMonth.now() || selectedDate != today

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lịch Âm Việt Nam (GMT+7)",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "100% ngoại tuyến • Can Chi, 24 Tiết khí & Giờ Hoàng Đạo",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                        .clickable { showConverterDialog = true }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Đổi ngày", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Đổi ngày", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Selected Day Lunar Detail Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Ngày ${selectedDate.dayOfMonth}/${selectedDate.monthValue}/${selectedDate.year} (Dương)",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${selectedLunar.day} Tháng ${selectedLunar.month}${if (selectedLunar.isLeapMonth) " (Nhuận)" else ""} Âm lịch",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "☾ ${selectedLunar.moonIlluminationPercent}%",
                                color = Color(0xFFFFE082),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = selectedLunar.moonPhaseName,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.sp
                            )
                        }
                    }

                    selectedLunar.holidayName?.let { hol ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x44FFD45A))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(hol, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val matchedCustom = events.filter {
                        !selectedLunar.isLeapMonth && it.lunarDay == selectedLunar.day && it.lunarMonth == selectedLunar.month
                    }
                    matchedCustom.forEach { ev ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x4053CCF8))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("Sự kiện của bạn: ${ev.title}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(
                        text = "Năm ${selectedLunar.canChiYear} • Tháng ${selectedLunar.canChiMonth} • Ngày ${selectedLunar.canChiDay}",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Tiết khí: ${selectedLunar.solarTerm}",
                        color = Color(0xFF9BDFFF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Giờ Hoàng Đạo: ${selectedLunar.hoangDaoHours.joinToString(" • ")}",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Monthly Calendar Grid with Custom Event Dots + Explicit "Hôm nay" Pill
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Tháng trước", tint = Color.White)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Tháng ${visibleMonth.monthValue} / ${visibleMonth.year}",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isBrowsingOtherMonth) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(0xFF53CCF8))
                                        .clickable {
                                            visibleMonth = YearMonth.now()
                                            selectedDate = today
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Hôm nay", color = Color(0xFF0A1931), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Tháng sau", tint = Color.White)
                        }
                    }

                    val headers = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                    Row(modifier = Modifier.fillMaxWidth()) {
                        headers.forEach { h ->
                            Text(
                                text = h,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val firstDay = visibleMonth.atDay(1)
                    val offset = firstDay.dayOfWeek.value - 1
                    val daysInMonth = visibleMonth.lengthOfMonth()
                    val totalCells = ((offset + daysInMonth + 6) / 7) * 7

                    for (row in 0 until (totalCells / 7)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cell = row * 7 + col
                                val dayNum = cell - offset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val d = visibleMonth.atDay(dayNum)
                                    val lunar = LunarCalendarEngine.convertSolarToLunar(d)
                                    val isSelected = d == selectedDate
                                    val isToday = d == today
                                    val isSpecial = lunar.isSpecialDay()
                                    val hasCustomEvent = !lunar.isLeapMonth && events.any {
                                        it.lunarDay == lunar.day && it.lunarMonth == lunar.month
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSelected -> Color.White.copy(alpha = 0.34f)
                                                    isToday -> Color(0x4053CCF8)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                if (isToday) Modifier.border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                                else Modifier
                                            )
                                            .clickable { selectedDate = d }
                                            .padding(vertical = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(
                                            text = if (lunar.day == 1) "${lunar.day}/${lunar.month}" else "${lunar.day}",
                                            color = if (isSpecial) Color(0xFFFFD86B) else Color.White.copy(alpha = 0.68f),
                                            fontSize = 10.sp,
                                            fontWeight = if (isSpecial) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(if (hasCustomEvent) Color(0xFFFFD86B) else Color.Transparent)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Lunar Event Reminders
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Sự kiện & Nhắc việc Lịch Âm",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Chạm vào sự kiện để sửa • Tự đếm ngược lên Widget",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { showAddEventDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Thêm sự kiện", tint = Color.White)
                        }
                    }

                    if (events.isEmpty()) {
                        Text(
                            text = "Chưa có sự kiện nào. Bấm dấu + để thêm ngày giỗ hoặc ngày lễ âm lịch.",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                    } else {
                        events.forEach { ev ->
                            val match = upcoming.firstOrNull { it.event.id == ev.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable { editingEvent = ev }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Ngày ${ev.lunarDay}/${ev.lunarMonth} ÂL • Nhắc trước ${ev.remindDaysBefore} ngày" +
                                            if (match != null) " (Còn ${match.daysRemaining} ngày)" else "",
                                        color = Color(0xFFFFE082),
                                        fontSize = 12.sp
                                    )
                                }
                                IconButton(onClick = { onDeleteEvent(ev.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEventDialog) {
        AddLunarEventDialog(
            initialEvent = null,
            onDismiss = { showAddEventDialog = false },
            onSave = { title, day, month, remind, note ->
                onAddEvent(title, day, month, remind, note)
                showAddEventDialog = false
            }
        )
    }
    editingEvent?.let { target ->
        AddLunarEventDialog(
            initialEvent = target,
            onDismiss = { editingEvent = null },
            onSave = { title, day, month, remind, note ->
                onEditEvent(target.id, title, day, month, remind, note)
                editingEvent = null
            }
        )
    }
    if (showConverterDialog) {
        QuickSolarToLunarDialog(
            initialDate = selectedDate,
            onDismiss = { showConverterDialog = false },
            onJumpToDate = { picked ->
                selectedDate = picked
                visibleMonth = YearMonth.of(picked.year, picked.monthValue)
                showConverterDialog = false
            }
        )
    }
}

@Composable
private fun QuickSolarToLunarDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit
) {
    var dText by remember { mutableStateOf(initialDate.dayOfMonth.toString()) }
    var mText by remember { mutableStateOf(initialDate.monthValue.toString()) }
    var yText by remember { mutableStateOf(initialDate.year.toString()) }

    val parsedDate = remember(dText, mText, yText) {
        runCatching {
            LocalDate.of(
                (yText.toIntOrNull() ?: initialDate.year).coerceIn(1900, 2100),
                (mText.toIntOrNull() ?: 1).coerceIn(1, 12),
                (dText.toIntOrNull() ?: 1).coerceIn(1, 31)
            )
        }.getOrNull()
    }
    val converted = remember(parsedDate) {
        parsedDate?.let { LunarCalendarEngine.convertSolarToLunar(it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF13223D),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Quy đổi nhanh Dương → Âm") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dText, onValueChange = { dText = it.filter(Char::isDigit).take(2) }, label = { Text("Ngày") }, singleLine = true, colors = solunaGlassTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = mText, onValueChange = { mText = it.filter(Char::isDigit).take(2) }, label = { Text("Tháng") }, singleLine = true, colors = solunaGlassTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = yText, onValueChange = { yText = it.filter(Char::isDigit).take(4) }, label = { Text("Năm") }, singleLine = true, colors = solunaGlassTextFieldColors(), modifier = Modifier.weight(1.3f))
                }
                if (converted != null && parsedDate != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${converted.day}/${converted.month}${if (converted.isLeapMonth) " (Nhuận)" else ""}/${converted.year} Âm lịch",
                            color = Color(0xFFFFE082),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("Năm ${converted.canChiYear} • Ngày ${converted.canChiDay}", color = Color.White, fontSize = 12.5.sp)
                        Text("Tiết khí: ${converted.solarTerm} • ${converted.moonPhaseName}", color = Color(0xFF9BDFFF), fontSize = 12.sp)
                    }
                } else {
                    Text("Ngày dương lịch không hợp lệ.", color = Color(0xFFFCA5A5), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            if (parsedDate != null) {
                TextButton(onClick = { onJumpToDate(parsedDate) }) {
                    Text("Xem trên lịch", color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng", color = Color.White.copy(alpha = 0.8f)) }
        }
    )
}

@Composable
private fun AddLunarEventDialog(
    initialEvent: LunarEvent?,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, Int, String) -> Unit
) {
    var title by remember(initialEvent) { mutableStateOf(initialEvent?.title ?: "") }
    var dayText by remember(initialEvent) { mutableStateOf((initialEvent?.lunarDay ?: 15).toString()) }
    var monthText by remember(initialEvent) { mutableStateOf((initialEvent?.lunarMonth ?: 8).toString()) }
    var remindText by remember(initialEvent) { mutableStateOf((initialEvent?.remindDaysBefore ?: 3).toString()) }
    var note by remember(initialEvent) { mutableStateOf(initialEvent?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF13223D),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text(if (initialEvent == null) "Thêm sự kiện Lịch Âm" else "Sửa sự kiện Lịch Âm") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tên sự kiện (VD: Ngày giỗ, Rằm...)") }, singleLine = true, colors = solunaGlassTextFieldColors())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dayText, onValueChange = { dayText = it.filter(Char::isDigit).take(2) }, label = { Text("Ngày ÂL") }, modifier = Modifier.weight(1f), singleLine = true, colors = solunaGlassTextFieldColors())
                    OutlinedTextField(value = monthText, onValueChange = { monthText = it.filter(Char::isDigit).take(2) }, label = { Text("Tháng ÂL") }, modifier = Modifier.weight(1f), singleLine = true, colors = solunaGlassTextFieldColors())
                }
                OutlinedTextField(value = remindText, onValueChange = { remindText = it.filter(Char::isDigit).take(1) }, label = { Text("Nhắc trước (ngày)") }, singleLine = true, colors = solunaGlassTextFieldColors())
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Ghi chú (tùy chọn)") }, singleLine = true, colors = solunaGlassTextFieldColors())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    title,
                    dayText.toIntOrNull() ?: 1,
                    monthText.toIntOrNull() ?: 1,
                    remindText.toIntOrNull() ?: 3,
                    note
                )
            }) { Text("Lưu", color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy", color = Color.White.copy(alpha = 0.8f)) }
        }
    )
}
