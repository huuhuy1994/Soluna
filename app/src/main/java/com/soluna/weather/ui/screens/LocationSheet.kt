package com.soluna.weather.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soluna.weather.data.model.SavedLocation
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.ui.SolunaUiState
import com.soluna.weather.ui.components.InnerShape
import com.soluna.weather.ui.components.SolunaButton
import com.soluna.weather.ui.components.SolunaSheet
import com.soluna.weather.ui.components.insetGlass
import com.soluna.weather.ui.components.solunaTextFieldColors
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import kotlin.math.roundToInt

@Composable
fun LocationSheet(state: SolunaUiState, actions: WeatherActions, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { actions.onPrefetchAllLocations() }
    fun close() {
        actions.onSearchCities("")
        onDismiss()
    }

    SolunaSheet(title = "Địa điểm", onDismiss = ::close) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                actions.onSearchCities(it)
            },
            placeholder = { Text("Tìm quận, huyện, thành phố", style = SolunaType.Body, color = SolunaColors.TextFaint) },
            leadingIcon = { Icon(SolunaIcons.Search, contentDescription = null) },
            trailingIcon = {
                when {
                    state.isSearching -> CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    query.isNotEmpty() -> IconButton(onClick = { query = ""; actions.onSearchCities("") }) {
                        Icon(SolunaIcons.Close, contentDescription = "Xoá nội dung tìm")
                    }
                }
            },
            singleLine = true,
            textStyle = SolunaType.Body,
            shape = InnerShape,
            colors = solunaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (query.trim().length >= 2) {
            when {
                state.searchFailed -> Text(
                    "Không tìm được vì mất kết nối. Kiểm tra mạng rồi gõ lại.",
                    style = SolunaType.Body, color = SolunaColors.Warn
                )
                state.searchResults.isEmpty() && !state.isSearching -> Text(
                    "Không có nơi nào khớp với \"${query.trim()}\". Thử tên quận, huyện hoặc bỏ bớt chữ.",
                    style = SolunaType.Body, color = SolunaColors.TextSoft
                )
                else -> Column {
                    state.searchResults.take(8).forEach { found ->
                        SearchResultRow(found) {
                            actions.onAddLocation(found)
                            close()
                        }
                    }
                }
            }
        } else {
            SolunaButton(
                text = if (state.isLocating) "Đang định vị" else "Dùng vị trí hiện tại",
                onClick = {
                    actions.onDetectGps()
                    close()
                },
                enabled = !state.isLocating,
                icon = SolunaIcons.MyLocation,
                modifier = Modifier.fillMaxWidth()
            )
            val locations = state.settings.safeLocations()
            locations.forEachIndexed { index, loc ->
                SavedLocationRow(
                    location = loc,
                    snapshot = state.locationSnapshots[loc.id],
                    active = index == state.settings.safeActiveIndex(),
                    onSelect = {
                        actions.onSelectLocation(index)
                        close()
                    },
                    onRemove = if (locations.size > 1) ({ actions.onRemoveLocation(index) }) else null
                )
            }
            if (locations.size > 1) {
                Text(
                    "Chạm tên địa điểm trên widget để chuyển lần lượt giữa các nơi này.",
                    style = SolunaType.Label, color = SolunaColors.TextFaint
                )
            }
        }
    }
}

@Composable
private fun SearchResultRow(location: SavedLocation, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(SolunaIcons.Place, contentDescription = null, tint = SolunaColors.TextSoft, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(location.name, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (location.adminArea.isNotBlank()) {
                Text(location.adminArea, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(SolunaIcons.Add, contentDescription = "Thêm", modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SavedLocationRow(
    location: SavedLocation,
    snapshot: WeatherSnapshot?,
    active: Boolean,
    onSelect: () -> Unit,
    onRemove: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .insetGlass(active = active)
            .clickable(onClick = onSelect)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (location.isGps) {
                    Icon(SolunaIcons.NearMe, contentDescription = "Vị trí của bạn", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(location.name, style = SolunaType.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                snapshot?.let {
                    WeatherAnalyzer.weatherCodeToDescription(it.weatherCode, it.isDay) +
                        if (it.airQuality.isAvailable()) ", AQI ${it.airQuality.usAqi}" else ""
                } ?: "Chưa có số liệu",
                style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (snapshot != null) {
            Image(
                painterResource(WeatherAnalyzer.weatherCodeToDrawable(snapshot.weatherCode, snapshot.isDay)),
                contentDescription = null, modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("${snapshot.currentTemp.roundToInt()}°", style = SolunaType.Value)
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(SolunaIcons.Close, contentDescription = "Xoá ${location.name}", tint = SolunaColors.TextSoft, modifier = Modifier.size(18.dp))
            }
        } else {
            Spacer(Modifier.width(10.dp))
        }
    }
}
