package com.soluna.weather.ui.screens

import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.calendar.GoogleUpcomingCalendarItem
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.ui.components.LiquidGlassCard
import com.soluna.weather.ui.components.solunaGlassTextFieldColors
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun LunarCalendarScreen(
    events: List<LunarEvent>,
    solarEvents: List<SolarEvent> = emptyList(),
    showVietnameseSolarHolidays: Boolean = true,
    weekStartsSunday: Boolean = false,
    googleSyncEnabled: Boolean = false,
    googleUpcomingEvents: List<GoogleUpcomingCalendarItem> = emptyList(),
    isSyncingCalendar: Boolean = false,
    onToggleShowSolarHolidays: (Boolean) -> Unit = {},
    onSyncGoogleCalendar: () -> Unit = {},
    onImportGoogleAsSolar: (GoogleUpcomingCalendarItem) -> Unit = {},
    onAddEvent: (String, Int, Int, Int, String) -> Unit,
    onEditEvent: (String, String, Int, Int, Int, String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onAddSolarEvent: (String, Int, Int, Int, String, Boolean, Int, Int, Int, String) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onEditSolarEvent: (String, String, Int, Int, Int, String, Boolean, Int, Int, Int, String) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteSolarEvent: (String) -> Unit = {}
) {
    val today = remember { LocalDate.now() }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(today) }

    // Unified Event Editor state
    var showUnifiedDialog by remember { mutableStateOf(false) }
    var dialogIsSolar by remember { mutableStateOf(false) }
    var editingLunar by remember { mutableStateOf<LunarEvent?>(null) }
    var editingSolar by remember { mutableStateOf<SolarEvent?>(null) }
    var prefillTitle by remember { mutableStateOf("") }
    var prefillDay by remember { mutableIntStateOf(today.dayOfMonth) }
    var prefillMonth by remember { mutableIntStateOf(today.monthValue) }
    var prefillYear by remember { mutableIntStateOf(today.year) }
    var prefillNote by remember { mutableStateOf("") }

    var showSolarHolidaySheet by remember { mutableStateOf(false) }
    var showConverterDialog by remember { mutableStateOf(false) }

    val selectedLunar = remember(selectedDate) { LunarCalendarEngine.convertSolarToLunar(selectedDate) }
    val selectedSolarHoliday = remember(selectedDate, showVietnameseSolarHolidays) {
        if (showVietnameseSolarHolidays) LunarCalendarEngine.getVietnameseSolarHoliday(selectedDate) else null
    }
    val upcomingLunar = remember(today, events) { LunarCalendarEngine.findUpcomingLunarEvents(today, events, 60) }
    val upcomingSolar = remember(today, solarEvents) { LunarCalendarEngine.findUpcomingSolarEvents(today, solarEvents, 60) }
    val googleDatesSet = remember(googleUpcomingEvents) {
        googleUpcomingEvents.map { GoogleCalendarSyncManager.toLocalDate(it) }.toSet()
    }
    val isBrowsingOtherMonth = visibleMonth != YearMonth.now() || selectedDate != today

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lịch Âm & Dương",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "GMT+7 ngoại tuyến · Đồng bộ 2 chiều Google",
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = 11.5.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (googleSyncEnabled) Color(0xFF53CCF8).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f))
                            .clickable { onSyncGoogleCalendar() }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Sync, contentDescription = "Đồng bộ Google", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(if (isSyncingCalendar) "Đang..." else "Google", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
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
        }

        // Selected Day Detail Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
                            Text("● Lễ Âm lịch: $hol", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    selectedSolarHoliday?.let { sHol ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x3D53CCF8))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("● Lễ Dương lịch: $sHol", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val matchedLunar = events.filter {
                        !selectedLunar.isLeapMonth && it.lunarDay == selectedLunar.day && it.lunarMonth == selectedLunar.month
                    }
                    matchedLunar.forEach { ev ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x44FFD45A))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("● Sự kiện ÂL: ${ev.title}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val matchedSolar = solarEvents.filter {
                        LunarCalendarEngine.matchesSolarEventOnDate(selectedDate, it)
                    }
                    matchedSolar.forEach { sev ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x3D53CCF8))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("● Sự kiện DL (${sev.timeLabel()}): ${sev.title}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val matchedGoogle = googleUpcomingEvents.filter {
                        GoogleCalendarSyncManager.toLocalDate(it) == selectedDate
                    }
                    matchedGoogle.forEach { g ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x3353CCF8))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("● Lịch Google: ${g.title}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(
                        text = "Năm ${selectedLunar.canChiYear} · Tháng ${selectedLunar.canChiMonth} · Ngày ${selectedLunar.canChiDay}",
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
                        text = "Giờ Hoàng Đạo: ${selectedLunar.hoangDaoHours.joinToString(" · ")}",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Monthly Calendar Grid with Dual-Color Dots (Gold = Lunar, Blue = Solar / Google)
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

                    val headers = if (weekStartsSunday) {
                        listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
                    } else {
                        listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        headers.forEach { h ->
                            Text(
                                text = h,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                color = if (h == "CN") Color(0xFFFFD86B) else Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val firstDay = visibleMonth.atDay(1)
                    val offset = if (weekStartsSunday) {
                        firstDay.dayOfWeek.value % 7
                    } else {
                        firstDay.dayOfWeek.value - 1
                    }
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
                                    val isSpecialLunar = lunar.isSpecialDay()
                                    val isSolarHol = showVietnameseSolarHolidays && LunarCalendarEngine.getVietnameseSolarHoliday(d) != null
                                    val hasLunarDot = !lunar.isLeapMonth && events.any {
                                        it.lunarDay == lunar.day && it.lunarMonth == lunar.month
                                    }
                                    val hasSolarOrGoogleDot = solarEvents.any { LunarCalendarEngine.matchesSolarEventOnDate(d, it) } ||
                                        (googleSyncEnabled && d in googleDatesSet) ||
                                        isSolarHol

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
                                                if (isToday) Modifier.border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                                else Modifier
                                            )
                                            .clickable { selectedDate = d }
                                            .padding(vertical = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            color = if (isSolarHol) Color(0xFF7AD7FF) else Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected || isToday || isSolarHol) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(
                                            text = if (lunar.day == 1) "${lunar.day}/${lunar.month}" else "${lunar.day}",
                                            color = if (isSpecialLunar) Color(0xFFFFD86B) else Color.White.copy(alpha = 0.68f),
                                            fontSize = 10.sp,
                                            fontWeight = if (isSpecialLunar) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.height(6.dp)
                                        ) {
                                            if (hasLunarDot) {
                                                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFFFD86B)))
                                            }
                                            if (hasSolarOrGoogleDot) {
                                                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF53CCF8)))
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFFD86B)))
                        Spacer(Modifier.width(4.dp))
                        Text("Âm lịch", color = Color.White.copy(alpha = 0.72f), fontSize = 10.5.sp)
                        Spacer(Modifier.width(12.dp))
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF53CCF8)))
                        Spacer(Modifier.width(4.dp))
                        Text("Dương lịch / Google", color = Color.White.copy(alpha = 0.72f), fontSize = 10.5.sp)
                    }
                }
            }
        }

        // Google Upcoming Events with 1-Tap "+ DL" and "+ ÂL" Buttons
        if (googleSyncEnabled && googleUpcomingEvents.isNotEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Lịch Google sắp tới (Lưu nhanh vào Soluna)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        googleUpcomingEvents.take(6).forEach { g ->
                            val gSolar = GoogleCalendarSyncManager.toLocalDate(g)
                            val gLunar = LunarCalendarEngine.convertSolarToLunar(gSolar)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(g.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${GoogleCalendarSyncManager.formatEventTimeShort(g)} · ${gLunar.shortLabel()}",
                                        color = Color(0xFF9BDFFF),
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(Color(0x3D53CCF8))
                                            .clickable { onImportGoogleAsSolar(g) }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Text("+ DL", color = Color(0xFF7AD7FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(Color(0x40FFD86B))
                                            .clickable {
                                                editingLunar = null
                                                editingSolar = null
                                                dialogIsSolar = false
                                                prefillTitle = g.title
                                                prefillDay = gLunar.day
                                                prefillMonth = gLunar.month
                                                prefillYear = gSolar.year
                                                prefillNote = g.location.ifBlank { "Chuyển từ Lịch Google" }
                                                showUnifiedDialog = true
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Text("+ ÂL", color = Color(0xFFFFE082), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unified Solar + Lunar Events & Vietnamese Solar Holiday Library Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sự kiện Dương lịch & Âm lịch",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tự đồng bộ 2 chiều Google & nhắc trên Widget",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 11.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .clickable { showSolarHolidaySheet = true }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Celebration, contentDescription = "Lễ VN", tint = Color(0xFF7AD7FF), modifier = Modifier.size(14.dp))
                                    Text("Lễ VN", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            IconButton(onClick = {
                                editingLunar = null
                                editingSolar = null
                                dialogIsSolar = true
                                prefillTitle = ""
                                prefillDay = selectedDate.dayOfMonth
                                prefillMonth = selectedDate.monthValue
                                prefillYear = selectedDate.year
                                prefillNote = ""
                                showUnifiedDialog = true
                            }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Thêm sự kiện", tint = Color.White)
                            }
                        }
                    }

                    if (solarEvents.isEmpty() && events.isEmpty()) {
                        Text(
                            text = "Chưa có sự kiện nào. Bấm + để thêm sinh nhật, ngày kỷ niệm Dương lịch hoặc ngày giỗ Âm lịch.",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                    } else {
                        // Solar Events List
                        solarEvents.forEach { sev ->
                            val match = upcomingSolar.firstOrNull { it.event.id == sev.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable {
                                        editingSolar = sev
                                        editingLunar = null
                                        dialogIsSolar = true
                                        showUnifiedDialog = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x3D53CCF8))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("DL", color = Color(0xFF7AD7FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(sev.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        text = "${sev.dateShortLabel()} · ${sev.timeLabel()}" +
                                            if (match != null) " (Còn ${match.daysRemaining} ngày)" else "",
                                        color = Color(0xFF9BDFFF),
                                        fontSize = 11.5.sp
                                    )
                                }
                                IconButton(onClick = { onDeleteSolarEvent(sev.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Lunar Events List
                        events.forEach { ev ->
                            val match = upcomingLunar.firstOrNull { it.event.id == ev.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable {
                                        editingLunar = ev
                                        editingSolar = null
                                        dialogIsSolar = false
                                        showUnifiedDialog = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x40FFD86B))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("ÂL", color = Color(0xFFFFE082), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(ev.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        text = "Ngày ${ev.lunarDay}/${ev.lunarMonth} ÂL · Nhắc trước ${ev.remindDaysBefore} ngày" +
                                            if (match != null) " (Còn ${match.daysRemaining} ngày)" else "",
                                        color = Color(0xFFFFE082),
                                        fontSize = 11.5.sp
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

    if (showUnifiedDialog) {
        UnifiedEventDialog(
            initialIsSolar = dialogIsSolar,
            editingLunar = editingLunar,
            editingSolar = editingSolar,
            prefillTitle = prefillTitle,
            prefillDay = prefillDay,
            prefillMonth = prefillMonth,
            prefillYear = prefillYear,
            prefillNote = prefillNote,
            onDismiss = {
                showUnifiedDialog = false
                editingLunar = null
                editingSolar = null
            },
            onSaveLunar = { title, day, month, remind, note ->
                val target = editingLunar
                if (target != null) {
                    onEditEvent(target.id, title, day, month, remind, note)
                } else {
                    onAddEvent(title, day, month, remind, note)
                }
                showUnifiedDialog = false
                editingLunar = null
            },
            onSaveSolar = { title, day, month, year, recurring, allDay, hour, minute, remind, note ->
                val target = editingSolar
                if (target != null) {
                    onEditSolarEvent(target.id, title, day, month, year, recurring, allDay, hour, minute, remind, note)
                } else {
                    onAddSolarEvent(title, day, month, year, recurring, allDay, hour, minute, remind, note)
                }
                showUnifiedDialog = false
                editingSolar = null
            }
        )
    }

    if (showSolarHolidaySheet) {
        VietnameseSolarHolidayDialog(
            showHolidaysOnGrid = showVietnameseSolarHolidays,
            existingSolarEvents = solarEvents,
            onToggleShow = onToggleShowSolarHolidays,
            onAddHoliday = { preset ->
                onAddSolarEvent(preset.title, preset.day, preset.month, today.year, "YEARLY", true, 9, 0, 3, "Ngày lễ Dương lịch Việt Nam")
            },
            onDismiss = { showSolarHolidaySheet = false }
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
private fun VietnameseSolarHolidayDialog(
    showHolidaysOnGrid: Boolean,
    existingSolarEvents: List<SolarEvent>,
    onToggleShow: (Boolean) -> Unit,
    onAddHoliday: (com.soluna.weather.data.model.SolarHolidayPreset) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF13223D),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Ngày lễ Dương lịch Việt Nam") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hiện trên Lịch & Tóm tắt sáng", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Switch(checked = showHolidaysOnGrid, onCheckedChange = onToggleShow)
                }
                Text("Chạm + để thêm vào danh sách nhắc việc & đồng bộ Google:", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.74f))
                LunarCalendarEngine.vietnameseSolarHolidays.forEach { preset ->
                    val alreadyAdded = existingSolarEvents.any {
                        it.day == preset.day && it.month == preset.month && it.title.equals(preset.title, ignoreCase = true)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.09f))
                            .clickable(enabled = !alreadyAdded) { onAddHoliday(preset) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            Text("Ngày ${preset.day}/${preset.month} hàng năm", color = Color(0xFF9BDFFF), fontSize = 11.sp)
                        }
                        Text(
                            text = if (alreadyAdded) "✓ Đã thêm" else "+ Thêm",
                            color = if (alreadyAdded) Color(0xFF9BFFB8) else Color(0xFF53CCF8),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng", color = Color(0xFF7AD7FF)) }
        }
    )
}

@Composable
private fun UnifiedEventDialog(
    initialIsSolar: Boolean,
    editingLunar: LunarEvent?,
    editingSolar: SolarEvent?,
    prefillTitle: String,
    prefillDay: Int,
    prefillMonth: Int,
    prefillYear: Int,
    prefillNote: String,
    onDismiss: () -> Unit,
    onSaveLunar: (String, Int, Int, Int, String) -> Unit,
    onSaveSolar: (String, Int, Int, Int, String, Boolean, Int, Int, Int, String) -> Unit
) {
    val context = LocalContext.current
    val isEditing = editingLunar != null || editingSolar != null
    var isSolar by remember(editingLunar, editingSolar, initialIsSolar) {
        mutableStateOf(
            when {
                editingSolar != null -> true
                editingLunar != null -> false
                else -> initialIsSolar
            }
        )
    }

    var title by remember {
        mutableStateOf(editingSolar?.title ?: editingLunar?.title ?: prefillTitle)
    }
    var dayText by remember {
        mutableStateOf((editingSolar?.day ?: editingLunar?.lunarDay ?: prefillDay).toString())
    }
    var monthText by remember {
        mutableStateOf((editingSolar?.month ?: editingLunar?.lunarMonth ?: prefillMonth).toString())
    }
    var yearText by remember {
        mutableStateOf((editingSolar?.year ?: prefillYear).toString())
    }
    var recurrence by remember {
        mutableStateOf(editingSolar?.effectiveRecurrence() ?: "YEARLY")
    }
    var isAllDay by remember {
        mutableStateOf(editingSolar?.isAllDay ?: true)
    }
    var hour by remember {
        mutableIntStateOf(editingSolar?.hour ?: 9)
    }
    var minute by remember {
        mutableIntStateOf(editingSolar?.minute ?: 0)
    }
    var remindText by remember {
        mutableStateOf((editingSolar?.remindDaysBefore ?: editingLunar?.remindDaysBefore ?: 3).toString())
    }
    var note by remember {
        mutableStateOf(editingSolar?.note ?: editingLunar?.note ?: prefillNote)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF13223D),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text(if (!isEditing) "Thêm sự kiện Lịch" else "Sửa sự kiện Lịch") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (!isEditing) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(true to "Dương lịch", false to "Âm lịch").forEach { (solarTab, lbl) ->
                            val active = isSolar == solarTab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (active) Color(0xFF53CCF8) else Color.Transparent)
                                    .clickable { isSolar = solarTab }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (active) Color(0xFF0A1931) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isSolar) "Tên sự kiện (VD: Sinh nhật, Họp...)" else "Tên sự kiện (VD: Ngày giỗ, Rằm...)") },
                    singleLine = true,
                    colors = solunaGlassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (isSolar) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dayText, onValueChange = { dayText = it.filter(Char::isDigit).take(2) }, label = { Text("Ngày") }, modifier = Modifier.weight(1f), singleLine = true, colors = solunaGlassTextFieldColors())
                        OutlinedTextField(value = monthText, onValueChange = { monthText = it.filter(Char::isDigit).take(2) }, label = { Text("Tháng") }, modifier = Modifier.weight(1f), singleLine = true, colors = solunaGlassTextFieldColors())
                        if (recurrence == "NONE") {
                            OutlinedTextField(value = yearText, onValueChange = { yearText = it.filter(Char::isDigit).take(4) }, label = { Text("Năm") }, modifier = Modifier.weight(1.3f), singleLine = true, colors = solunaGlassTextFieldColors())
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MONTHLY" to "Hàng tháng", "YEARLY" to "Hàng năm", "NONE" to "Một lần").forEach { (rec, lbl) ->
                            val sel = recurrence == rec
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.10f))
                                    .clickable { recurrence = rec }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = Color.White, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "Cả ngày", false to "Giờ: ${"%02d:%02d".format(hour, minute)}").forEach { (allD, lbl) ->
                            val sel = isAllDay == allD
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (sel) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.10f))
                                    .clickable {
                                        isAllDay = allD
                                        if (!allD) {
                                            TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                                        }
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = Color.White, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dayText, onValueChange = { dayText = it.filter(Char::isDigit).take(2) }, label = { Text("Ngày ÂL") }, modifier = Modifier.weight(1f), singleLine = true, colors = solunaGlassTextFieldColors())
                        OutlinedTextField(value = monthText, onValueChange = { monthText = it.filter(Char::isDigit).take(2) }, label = { Text("Tháng ÂL") }, modifier = Modifier.weight(1f), singleLine = true, colors = solunaGlassTextFieldColors())
                    }
                }

                OutlinedTextField(
                    value = remindText,
                    onValueChange = { remindText = it.filter(Char::isDigit).take(1) },
                    label = { Text("Nhắc trước (0–7 ngày)") },
                    singleLine = true,
                    colors = solunaGlassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (tùy chọn)") },
                    singleLine = true,
                    colors = solunaGlassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = dayText.toIntOrNull() ?: 1
                val m = monthText.toIntOrNull() ?: 1
                val y = yearText.toIntOrNull() ?: LocalDate.now().year
                val rem = remindText.toIntOrNull() ?: 3
                if (isSolar) {
                    onSaveSolar(title, d, m, y, recurrence, isAllDay, hour, minute, rem, note)
                } else {
                    onSaveLunar(title, d, m, rem, note)
                }
            }) { Text("Lưu", color = Color(0xFF7AD7FF), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy", color = Color.White.copy(alpha = 0.8f)) }
        }
    )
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
                        Text("Năm ${converted.canChiYear} · Ngày ${converted.canChiDay}", color = Color.White, fontSize = 12.5.sp)
                        Text("Tiết khí: ${converted.solarTerm} · ${converted.moonPhaseName}", color = Color(0xFF9BDFFF), fontSize = 12.sp)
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
