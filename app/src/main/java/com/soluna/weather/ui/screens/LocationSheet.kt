package com.soluna.weather.ui.screens

import com.soluna.weather.ui.components.GlassField
import com.soluna.weather.ui.components.GlassCard
import com.soluna.weather.ui.components.GlassRow
import com.soluna.weather.ui.components.Hairline
import com.soluna.weather.ui.components.RowPadding
import com.soluna.weather.ui.components.solGlass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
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

    SolunaSheet(
        title = "Địa điểm", onDismiss = ::close,
        actions = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    GlassField(
                        query, { query = it; actions.onSearchCities(it) }, "Tìm tỉnh, quận, phường", icon = SolunaIcons.Search,
                        keyboard = KeyboardOptions(imeAction = ImeAction.Search),
                        trailing = when {
                            state.isSearching -> ({ CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.padding(end = 12.dp).size(20.dp)) })
                            query.isNotEmpty() -> ({
                                IconButton(onClick = { query = ""; actions.onSearchCities("") }) { Icon(SolunaIcons.Close, contentDescription = "Xoá nội dung tìm", modifier = Modifier.size(20.dp)) }
                            })
                            else -> null
                        }
                    )
                }
                Box(
                    Modifier.size(60.dp).solGlass(CircleShape).clickable(enabled = !state.isLocating, role = Role.Button) { actions.onDetectGps(); close() },
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isLocating) CircularProgressIndicator(color = SolunaColors.Ink, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    else Icon(SolunaIcons.MyLocation, contentDescription = "Dùng vị trí hiện tại", tint = SolunaColors.Ink, modifier = Modifier.size(25.dp))
                }
            }
        }
    ) {
        if (query.trim().length >= 2) {
            when {
                state.searchFailed -> Text(
                    "Không tìm được vì mất kết nối. Kiểm tra mạng rồi gõ lại.",
                    style = SolunaType.Body, color = SolunaColors.Warn, modifier = Modifier.padding(horizontal = 8.dp)
                )
                state.searchResults.isEmpty() && !state.isSearching -> Text(
                    "Không có nơi nào khớp với \"${query.trim()}\". Thử tên quận, huyện hoặc bỏ bớt chữ.",
                    style = SolunaType.Body, color = SolunaColors.TextSoft, modifier = Modifier.padding(horizontal = 8.dp)
                )
                state.searchResults.isNotEmpty() -> GlassCard(Modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    state.searchResults.take(8).forEachIndexed { i, found ->
                        if (i > 0) Hairline()
                        GlassRow(found.name, subtitle = found.adminArea, icon = SolunaIcons.Place, onClickLabel = "Thêm", onClick = { actions.onAddLocation(found); close() }, trailing = {
                            Icon(SolunaIcons.Add, contentDescription = null, tint = SolunaColors.Lunar, modifier = Modifier.size(22.dp))
                        })
                    }
                }
            }
        } else {
            val locations = state.settings.safeLocations()
            GlassCard(Modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                locations.forEachIndexed { index, loc ->
                    if (index > 0) Hairline()
                    val snapshot = state.locationSnapshots[loc.id]
                    val active = index == state.settings.safeActiveIndex()
                    GlassRow(
                        loc.name,
                        subtitle = when {
                            loc.isGps -> "Vị trí hiện tại"
                            snapshot == null -> "Chưa có số liệu"
                            else -> WeatherAnalyzer.weatherCodeToDescription(snapshot.weatherCode, snapshot.isDay) +
                                if (snapshot.airQuality.isAvailable()) ", AQI ${snapshot.airQuality.usAqi}" else ""
                        },
                        icon = if (loc.isGps) SolunaIcons.NearMe else SolunaIcons.Place, tint = if (active) SolunaColors.Sol else SolunaColors.Solar,
                        onClickLabel = "Xem nơi này", onClick = { actions.onSelectLocation(index); close() },
                        trailing = {
                            if (snapshot != null) Text("${snapshot.currentTemp.roundToInt()}°", style = SolunaType.Number, color = if (active) SolunaColors.Sol else Color.White)
                            if (locations.size > 1) IconButton(onClick = { actions.onRemoveLocation(index) }) {
                                Icon(SolunaIcons.Close, contentDescription = "Xoá ${loc.name}", tint = SolunaColors.TextSoft, modifier = Modifier.size(18.dp))
                            }
                        }
                    )
                }
            }
            if (locations.size > 1) Text(
                "Chạm tên địa điểm trên widget để chuyển lần lượt giữa các nơi này.",
                style = SolunaType.Label, color = SolunaColors.TextFaint, modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}
