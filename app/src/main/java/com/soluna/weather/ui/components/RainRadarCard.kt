package com.soluna.weather.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.icons.SolunaIcons
import com.soluna.weather.ui.map.MapCamera
import com.soluna.weather.ui.map.RadarMap
import com.soluna.weather.ui.map.RadarState
import com.soluna.weather.ui.map.rememberRadarState
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

private const val CARD_ZOOM = 6.8f
private const val FULL_ZOOM = 7f

/** Thẻ radar trong trang Thời tiết. Chạm vào bản đồ để mở toàn màn hình. */
@Composable
fun RainRadarCard(
    latitude: Double,
    longitude: Double,
    modifier: Modifier = Modifier,
    /** Đổi giá trị này để xin ảnh mới; ảnh còn mới thì vẫn dùng lại. */
    refreshKey: Any? = null,
    onOpen: () -> Unit = {}
) {
    val state = rememberRadarState(latitude, longitude, CARD_ZOOM, refreshKey)
    GlassCard(modifier = modifier.fillMaxWidth()) {
        CardHeader("Radar mưa", icon = SolunaIcons.Radar) {
            GlassIconButton(SolunaIcons.Fullscreen, "Xem toàn màn hình", onClick = onOpen, size = 36.dp)
        }
        Box(modifier = Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(20.dp))) {
            RadarMap(state, Modifier.fillMaxSize().clickable(onClickLabel = "Mở toàn màn hình", onClick = onOpen))
            RadarStatus(state, Modifier.align(Alignment.TopCenter).padding(top = 10.dp))
            ZoomButtons(state, Modifier.align(Alignment.BottomEnd).padding(4.dp))
        }
        RadarControls(state)
        if (!state.isCovered) NotCoveredNote()
        RainLegend()
        Text("Bản đồ: Natural Earth, GeoNames. Radar © RainViewer.", style = SolunaType.Caption, color = SolunaColors.TextFaint)
    }
}

/** Radar toàn màn hình: kéo để xem nơi khác, chụm hoặc chạm hai lần để phóng to. */
@Composable
fun RadarScreen(placeName: String, latitude: Double, longitude: Double, refreshKey: Any?, onClose: () -> Unit) {
    val state = rememberRadarState(latitude, longitude, FULL_ZOOM, refreshKey)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SolunaColors.Ink)
            // Chạm vào khoảng trống không được lọt xuống trang nằm dưới
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        RadarMap(state, Modifier.fillMaxSize(), interactive = true, showScale = false)
        Box(
            Modifier.fillMaxWidth().height(150.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xE6081126), Color.Transparent)))
        )
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 10.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Radar mưa", style = SolunaType.Headline)
                Text(placeName, style = SolunaType.Label, color = SolunaColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            GlassIconButton(SolunaIcons.Close, "Đóng", onClick = onClose)
        }
        RadarStatus(state, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 74.dp))

        Column(
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(state.isAway, enter = fadeIn(), exit = fadeOut()) {
                GlassIconButton(SolunaIcons.MyLocation, "Về nơi đang xem", onClick = state::goHome)
            }
            ZoomButtons(state)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xF2102040))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RadarControls(state)
                if (!state.isCovered) NotCoveredNote()
                RainLegend()
                Text("Bản đồ: Natural Earth, GeoNames. Radar © RainViewer.", style = SolunaType.Caption, color = SolunaColors.TextFaint)
            }
        }
    }
}

@Composable
private fun RadarStatus(state: RadarState, modifier: Modifier) {
    val busy = state.loading && state.overlays.isEmpty()
    if (!state.failed && !busy) return
    // Viên nhỏ ở mép trên, không che vị trí của người dùng ở giữa bản đồ
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(Color(0xE6081126))
            .then(if (state.failed) Modifier.clickable(onClick = state::retry) else Modifier)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.failed) {
            Text("Chưa tải được ảnh mưa", style = SolunaType.Label)
            Text("Thử lại", style = SolunaType.Label, color = SolunaColors.Solar)
        } else {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            Text("Đang tải ảnh mưa", style = SolunaType.Label)
        }
    }
}

@Composable
private fun ZoomButtons(state: RadarState, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        GlassIconButton(
            SolunaIcons.Add, "Phóng to", onClick = { state.zoomBy(1f) },
            enabled = state.camera.zoom < MapCamera.MAX_ZOOM, size = 38.dp
        )
        GlassIconButton(
            SolunaIcons.Remove, "Thu nhỏ", onClick = { state.zoomBy(-1f) },
            enabled = state.camera.zoom > MapCamera.MIN_ZOOM, size = 38.dp
        )
    }
}

@Composable
private fun RadarControls(state: RadarState) {
    val frames = state.timeline?.frames.orEmpty()
    val last = frames.lastIndex
    val index = state.frame.coerceIn(0, last.coerceAtLeast(0))
    val label = frames.getOrNull(index)?.let {
        val at = Instant.ofEpochSecond(it.epochSec).atZone(ZoneId.systemDefault())
        "%02d:%02d".format(at.hour, at.minute)
    } ?: "--:--"
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White)
                .clickable(enabled = last > 0) { state.playing = !state.playing },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (state.playing) SolunaIcons.Pause else SolunaIcons.Play,
                contentDescription = if (state.playing) "Dừng" else "Phát diễn biến mưa",
                tint = SolunaColors.Ink, modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Slider(
            value = index.toFloat(),
            onValueChange = {
                state.playing = false
                state.frame = it.roundToInt().coerceIn(0, last.coerceAtLeast(0))
            },
            enabled = last > 0,
            valueRange = 0f..last.coerceAtLeast(1).toFloat(),
            steps = (frames.size - 2).coerceAtLeast(0),
            colors = solunaSliderColors(),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Text(label, style = SolunaType.BodyStrong)
    }
}

@Composable
private fun NotCoveredNote() {
    Text(
        "Khu vực này nằm ngoài vùng phủ của radar. Bản đồ trống không có nghĩa là trời không mưa, hãy xem dự báo theo giờ.",
        style = SolunaType.Label, color = SolunaColors.Warn
    )
}

@Composable
fun solunaSliderColors() = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = Color.White,
    inactiveTrackColor = Color.White.copy(alpha = 0.20f),
    activeTickColor = SolunaColors.Ink.copy(alpha = 0.35f),
    inactiveTickColor = Color.White.copy(alpha = 0.35f)
)

@Composable
private fun RainLegend() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Nhỏ", style = SolunaType.Caption, color = SolunaColors.TextSoft)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .height(6.dp)
                .clip(PillShape)
                .background(
                    // Bảng màu "Universal Blue" của RainViewer
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF88DDEE), Color(0xFF0099CC), Color(0xFF005588),
                            Color(0xFFFFEE00), Color(0xFFFF9900), Color(0xFFFF4400), Color(0xFFC10000)
                        )
                    )
                )
        )
        Text("Rất to", style = SolunaType.Caption, color = SolunaColors.TextSoft)
    }
}
