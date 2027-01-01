package com.soluna.weather.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.CommuteAdvice
import com.soluna.weather.data.model.LifestyleIndex
import com.soluna.weather.data.model.LifestyleKind
import com.soluna.weather.data.model.LunarDate
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.ButtonTone
import com.soluna.weather.ui.components.CardHeader
import com.soluna.weather.ui.components.CelestialHero
import com.soluna.weather.ui.components.ChoiceChip
import com.soluna.weather.ui.components.DailyForecastCard
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.GlassIconButton
import com.soluna.weather.ui.components.HourlyForecastCard
import com.soluna.weather.ui.components.MetricGrid
import com.soluna.weather.ui.components.MoonDisc
import com.soluna.weather.ui.components.PillShape
import com.soluna.weather.ui.components.QuickOrbs
import com.soluna.weather.ui.components.RainRadarCard
import com.soluna.weather.ui.components.RowIcon
import com.soluna.weather.ui.components.SolunaButton
import com.soluna.weather.ui.components.SolunaTimePicker
import com.soluna.weather.ui.components.bleed
import com.soluna.weather.ui.components.insetGlass
import com.soluna.weather.ui.components.liquidGlass
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SkyState
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

class WeatherActions(
    val onRefresh: () -> Unit,
    val onPrefetchAllLocations: () -> Unit,
    val onSearchCities: (String) -> Unit,
    val onSelectLocation: (Int) -> Unit,
    val onAddLocation: (SavedLocation) -> Unit,
    val onRemoveLocation: (Int) -> Unit,
    val onDetectGps: () -> Unit,
    val onUpdateSettings: ((SolunaSettings) -> SolunaSettings) -> Unit,
    val onOpenLunarTab: () -> Unit,
    val onOpenRadar: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    state: SolunaUiState,
    sky: SkyState,
    now: Instant,
    actions: WeatherActions
) {
    val weather = state.weather
    val settings = state.settings
    // Ngày Âm theo lịch của máy; giờ trên vòm trời theo địa điểm đang xem
    val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
    val lunar = remember(today) { LunarCalendarEngine.convertSolarToLunar(today) }
    val listState = rememberLazyListState()
    val showCompactHeader by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }
    var showLocations by rememberSaveable { mutableStateOf(false) }
    var editingCommute by remember { mutableStateOf<Boolean?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.isLoading && weather != null,
            onRefresh = actions.onRefresh,
            modifier = Modifier.fillMaxSize().statusBarsPadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "header") {
                    ScreenTop(state, now, onOpenLocations = { showLocations = true }, onRefresh = actions.onRefresh)
                }

                item(key = "hero") {
                    val locations = settings.safeLocations()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (locations.size > 1) {
                            LocationChips(state, onSelect = actions.onSelectLocation)
                        }
                        CelestialHero(
                            weather = weather,
                            lunar = lunar,
                            now = now.atZone(weather?.zone() ?: ZoneId.systemDefault()).toLocalDateTime(),
                            isLoading = state.isLoading
                        )
                    }
                }

                if (weather == null) {
                    item(key = "empty") { EmptyWeather(state.isLoading, actions.onRefresh) }
                } else {
                    item(key = "orbs") {
                        val rain = WeatherAnalyzer.nextHourlyItems(weather, 12, now).maxOfOrNull { it.rainProbability } ?: 0
                        QuickOrbs(
                            listOf(
                                Triple("Mưa", "$rain%", SolunaColors.Rain),
                                Triple("Không khí", if (weather.airQuality.isAvailable()) weather.airQuality.aqiText() else "--", Color(WeatherAnalyzer.aqiLabelAndColor(weather.airQuality.usAqi).second)),
                                Triple("UV", "${weather.uvIndex.roundToInt()}", SolunaColors.Sol),
                                Triple("Ẩm", "${weather.humidity}%", SolunaColors.Solar)
                            ), Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    val hours = WeatherAnalyzer.nextHourlyItems(weather, 24, now)
                    if (hours.size >= 2) {
                        item(key = "hourly") { HourlyForecastCard(hours, settings.windUnitMs) }
                    }
                    item(key = "brief") { BriefCard(weather, lunar) }
                }

                if (!settings.hasGpsLocation() && !settings.isGpsPromptDismissed()) {
                    item(key = "gps") {
                        GpsPrompt(
                            onUse = actions.onDetectGps,
                            onDismiss = { actions.onUpdateSettings { it.copy(gpsPromptDismissed = true) } }
                        )
                    }
                }

                if (weather != null) {
                    if (settings.isCommuteEnabled()) {
                        item(key = "commute") {
                            CommuteCard(WeatherAnalyzer.buildCommuteAdvices(weather, settings, now)) { morning ->
                                editingCommute = morning
                            }
                        }
                    }
                    item(key = "daily") { DailyForecastCard(weather.daily7d, weather.currentTemp, settings.windUnitMs) }
                    item(key = "radar") {
                        RainRadarCard(
                            weather.location.latitude, weather.location.longitude,
                            refreshKey = now.epochSecond / 600, // mỗi 10 phút khi đang mở app
                            onOpen = actions.onOpenRadar
                        )
                    }
                    item(key = "metrics") { MetricGrid(weather, settings.windUnitMs) }
                    item(key = "lifestyle") {
                        LifestyleCard(WeatherAnalyzer.buildLifestyleIndices(weather, settings.windUnitMs))
                    }
                }
                item(key = "event") { NearestEventRow(settings, today, actions.onOpenLunarTab) }
                item(key = "moon") { MoonCard(lunar, today, actions.onOpenLunarTab) }
                item(key = "credits") {
                    Text(
                        "Dữ liệu thời tiết: Open-Meteo.com (CC BY 4.0)" +
                            (weather?.airQuality?.source?.takeIf { it.isNotBlank() }?.let { ". Không khí: $it" } ?: ""),
                        style = SolunaType.Caption, color = SolunaColors.TextFaint,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showCompactHeader && weather != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            if (weather != null) CompactHeader(weather, sky) { showLocations = true }
        }
    }

    if (showLocations) {
        LocationSheet(state = state, actions = actions, onDismiss = { showLocations = false })
    }

    editingCommute?.let { morning ->
        SolunaTimePicker(
            title = if (morning) "Giờ ra đường buổi sáng" else "Giờ ra đường buổi chiều",
            hour = if (morning) settings.morningCommuteHour else settings.eveningCommuteHour,
            minute = if (morning) settings.morningCommuteMinute else settings.eveningCommuteMinute,
            onDismiss = { editingCommute = null },
            onConfirm = { h, m ->
                actions.onUpdateSettings {
                    if (morning) it.copy(morningCommuteHour = h, morningCommuteMinute = m)
                    else it.copy(eveningCommuteHour = h, eveningCommuteMinute = m)
                }
                editingCommute = null
            }
        )
    }
}

private fun freshnessText(state: SolunaUiState, now: Instant): String {
    val weather = state.weather
    if (state.isLoading) return "Đang cập nhật"
    if (weather == null) return if (state.isOffline) "Không có mạng" else ""
    val minutes = ChronoUnit.MINUTES.between(Instant.ofEpochMilli(weather.fetchedAtMillis), now).coerceAtLeast(0)
    val age = when {
        minutes < 2 -> "vừa xong"
        minutes < 60 -> "$minutes phút trước"
        minutes < 24 * 60 -> "${minutes / 60} giờ trước"
        else -> "${minutes / (24 * 60)} ngày trước"
    }
    return if (state.isOffline) "Không có mạng, số liệu $age" else "Cập nhật $age"
}

@Composable
private fun ScreenTop(state: SolunaUiState, now: Instant, onOpenLocations: () -> Unit, onRefresh: () -> Unit) {
    val location = state.settings.currentLocation()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(onClickLabel = "Đổi địa điểm", onClick = onOpenLocations)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (location.isGps) {
                    Icon(SolunaIcons.NearMe, contentDescription = "Vị trí của bạn", modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    location.name, style = SolunaType.Headline, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(SolunaIcons.ExpandMore, contentDescription = null, modifier = Modifier.size(22.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.isOffline) {
                    Icon(
                        SolunaIcons.CloudOff, contentDescription = null, tint = SolunaColors.Warn,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    freshnessText(state, now), style = SolunaType.Label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (state.isOffline) SolunaColors.Warn else SolunaColors.TextSoft
                )
            }
        }
        GlassIconButton(SolunaIcons.Refresh, "Làm mới", onClick = onRefresh, enabled = !state.isLoading)
    }
}

@Composable
private fun LocationChips(state: SolunaUiState, onSelect: (Int) -> Unit) {
    val active = state.settings.safeActiveIndex()
    val row = rememberLazyListState(initialFirstVisibleItemIndex = active)
    LazyRow(
        state = row,
        modifier = Modifier.bleed(16.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(state.settings.safeLocations(), key = { _, loc -> loc.id }) { index, loc ->
            val temp = state.locationSnapshots[loc.id]?.currentTemp?.roundToInt()
            ChoiceChip(
                text = if (temp != null) "${loc.name}  $temp°" else loc.name,
                selected = index == active,
                onClick = { onSelect(index) },
                icon = if (loc.isGps) SolunaIcons.NearMe else null
            )
        }
    }
}

@Composable
private fun CompactHeader(weather: WeatherSnapshot, sky: SkyState, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to sky.top, 0.7f to sky.top.copy(alpha = 0.9f), 1f to Color.Transparent))
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .liquidGlass(PillShape)
                .clickable(onClickLabel = "Đổi địa điểm", onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painterResource(WeatherAnalyzer.weatherCodeToDrawable(weather.weatherCode, weather.isDay)),
                contentDescription = null, modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                weather.location.name, style = SolunaType.BodyStrong, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Text("${weather.currentTemp.roundToInt()}°", style = SolunaType.Headline)
        }
    }
}

@Composable
private fun EmptyWeather(loading: Boolean, onRetry: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(if (loading) "Đang lấy số liệu cho địa điểm này" else "Chưa có số liệu cho địa điểm này", style = SolunaType.Section)
        Text(
            if (loading) "Thường chỉ mất vài giây." else "Kiểm tra Wi-Fi hoặc dữ liệu di động rồi thử lại. Lịch Âm vẫn dùng được khi không có mạng.",
            style = SolunaType.Body, color = SolunaColors.TextSoft
        )
        if (!loading) SolunaButton("Thử lại", onRetry, icon = SolunaIcons.Refresh, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun BriefCard(weather: WeatherSnapshot, lunar: LunarDate) {
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WeatherAnalyzer.yesterdayDiffText(weather.currentTemp, weather.yesterdaySameHourTemp)?.let {
            Text(it, style = SolunaType.Section)
        }
        Text(WeatherAnalyzer.buildSmartDailyBrief(weather, lunar), style = SolunaType.Body, color = SolunaColors.TextSoft)
    }
}

@Composable
private fun GpsPrompt(onUse: () -> Unit, onDismiss: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("Xem thời tiết ngay nơi bạn đứng", style = SolunaType.Section)
        Text(
            "Soluna dùng vị trí để lấy đúng dự báo của phường, quận bạn đang ở. Vị trí chỉ lưu trên máy.",
            style = SolunaType.Body, color = SolunaColors.TextSoft
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SolunaButton("Dùng vị trí", onUse, icon = SolunaIcons.MyLocation, modifier = Modifier.weight(1.3f))
            SolunaButton("Để sau", onDismiss, tone = ButtonTone.GLASS, modifier = Modifier.weight(1f))
        }
    }
}

/** Sự kiện gần nhất; nếu chưa có gì trong tuần thì đếm ngược tới Tết. */
@Composable
private fun NearestEventRow(settings: SolunaSettings, today: LocalDate, onOpen: () -> Unit) {
    val line = remember(settings.lunarEvents, settings.solarEvents, today) {
        val lunar = LunarCalendarEngine.findUpcomingLunarEvents(today, settings.safeLunarEvents(), 14).firstOrNull()
        val solar = LunarCalendarEngine.findUpcomingSolarEvents(today, settings.shownSolarEvents(), 14).firstOrNull()
        fun countdown(days: Int) = when (days) {
            0 -> "Hôm nay"
            1 -> "Ngày mai"
            else -> "Còn $days ngày"
        }
        when {
            solar != null && (lunar == null || solar.daysRemaining <= lunar.daysRemaining) ->
                Triple(solar.event.title, "${countdown(solar.daysRemaining)}, ${solar.targetDate.dayOfMonth}/${solar.targetDate.monthValue}", false)
            lunar != null ->
                Triple(lunar.event.title, "${countdown(lunar.daysRemaining)}, ${lunar.event.lunarDay}/${lunar.event.lunarMonth} Âm lịch", true)
            else -> {
                val tet = LunarCalendarEngine.nextTet(today)
                val days = ChronoUnit.DAYS.between(today, tet).toInt()
                val year = LunarCalendarEngine.canChiOfYear(LunarCalendarEngine.convertSolarToLunar(tet).year)
                Triple("Tết $year", "${countdown(days)}, ${tet.dayOfMonth}/${tet.monthValue}/${tet.year}", true)
            }
        }
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(), onClick = onOpen,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowIcon(SolunaIcons.Celebration, tint = if (line.third) SolunaColors.Lunar else SolunaColors.Solar)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(line.first, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(line.second, style = SolunaType.Label, color = if (line.third) SolunaColors.Lunar else SolunaColors.Solar)
            }
            Icon(SolunaIcons.ChevronRight, contentDescription = null, tint = SolunaColors.TextFaint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CommuteCard(slots: List<CommuteAdvice>, onEdit: (Boolean) -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader("Giờ ra đường", icon = SolunaIcons.TwoWheeler)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            slots.forEachIndexed { index, slot ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .insetGlass()
                        .clickable(onClickLabel = "Đổi giờ") { onEdit(index == 0) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        if (slot.isTomorrow) slot.slotLabel.replaceFirst(" ", " mai ") else slot.slotLabel,
                        style = SolunaType.Label, color = SolunaColors.TextSoft
                    )
                    Text("${slot.temp.roundToInt()}°", style = SolunaType.Value)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (slot.isWarning) SolunaColors.Warn else SolunaColors.Good))
                        Spacer(Modifier.width(6.dp))
                        Text(slot.badge, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("Mưa ${slot.rainProbability}%", style = SolunaType.Label, color = SolunaColors.TextSoft)
                }
            }
        }
    }
}

private fun lifestyleIcon(kind: LifestyleKind): ImageVector = when (kind) {
    LifestyleKind.COMMUTE -> SolunaIcons.TwoWheeler
    LifestyleKind.HEALTH -> SolunaIcons.Masks
    LifestyleKind.LAUNDRY -> SolunaIcons.Checkroom
}

@Composable
private fun LifestyleCard(items: List<LifestyleIndex>) {
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CardHeader("Gợi ý hôm nay", icon = SolunaIcons.AutoAwesome)
        items.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(lifestyleIcon(item.kind), tint = if (item.isAlert) SolunaColors.Warn else Color.White)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${item.title}: ${item.level.lowercase()}", style = SolunaType.BodyStrong)
                    Text(item.advice, style = SolunaType.Label, color = SolunaColors.TextSoft)
                }
            }
        }
    }
}

@Composable
private fun MoonCard(lunar: LunarDate, today: LocalDate, onOpen: () -> Unit) {
    val next = remember(today) {
        (1..30).asSequence()
            .map { it to LunarCalendarEngine.convertSolarToLunar(today.plusDays(it.toLong())) }
            .firstOrNull { it.second.day == 1 || it.second.day == 15 }
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoonDisc(lunar, size = 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(lunar.moonPhaseName, style = SolunaType.Section)
                Text(
                    "Ngày ${lunar.day} tháng ${lunar.monthName()}, năm ${lunar.canChiYear}",
                    style = SolunaType.Label, color = SolunaColors.Lunar
                )
                next?.let { (days, date) ->
                    val name = if (date.day == 15) "Rằm" else "Mùng 1"
                    Text(
                        if (days == 1) "$name là ngày mai" else "Còn $days ngày tới $name",
                        style = SolunaType.Label, color = SolunaColors.TextSoft
                    )
                }
            }
            Text("${lunar.moonIlluminationPercent}%", style = SolunaType.Value)
        }
    }
}
