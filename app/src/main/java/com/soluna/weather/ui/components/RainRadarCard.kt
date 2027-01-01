package com.soluna.weather.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.soluna.weather.ui.theme.SkyState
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel("Radar mưa")
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(22.dp))) {
                RadarMap(state, Modifier.fillMaxSize().clickable(onClickLabel = "Mở toàn màn hình", onClick = onOpen))
                RadarStatus(state, Modifier.align(Alignment.TopCenter).padding(top = 10.dp))
                GlassIconButton(SolunaIcons.Fullscreen, "Xem toàn màn hình", onClick = onOpen, size = 42.dp, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            }
            Column(Modifier.padding(start = 6.dp, end = 10.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RadarControls(state)
                if (!state.isCovered) NotCoveredNote()
                RainLegend()
            }
        }
    }
}

/** Radar toàn màn hình: kéo để xem nơi khác, chụm hoặc chạm hai lần để phóng to. */
@Composable
fun RadarScreen(placeName: String, latitude: Double, longitude: Double, sky: SkyState, refreshKey: Any?, onClose: () -> Unit) {
    val state = rememberRadarState(latitude, longitude, FULL_ZOOM, refreshKey)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(sky.colors))
            .drawBehind { SkyRibbons.draw(drawContext.canvas.nativeCanvas, size.width, size.height) }
            // Chạm vào khoảng trống không được lọt xuống trang nằm dưới
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding().navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(SolunaIcons.ChevronLeft, "Đóng", onClick = onClose)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Radar mưa", style = SolunaType.Headline)
                Text(placeName, style = SolunaType.Note, color = SolunaColors.TextSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            GlassIconButton(SolunaIcons.MyLocation, "Về nơi đang xem", onClick = state::goHome, enabled = state.isAway)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(30.dp)).border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(30.dp))) {
            RadarMap(state, Modifier.fillMaxSize(), interactive = true)
            RadarStatus(state, Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
            ZoomButtons(state, Modifier.align(Alignment.CenterEnd).padding(6.dp))
        }
        GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val last = state.timeline?.frames.orEmpty().lastIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ảnh mưa lúc", style = SolunaType.Row)
                    Text(frameAge(state), style = SolunaType.Note, color = SolunaColors.TextSoft)
                }
                Text(frameLabel(state), style = SolunaType.Number, color = SolunaColors.Lunar)
            }
            FrameSlider(state, last)
            if (!state.isCovered) NotCoveredNote()
            RainLegend()
        }
        Row(
            Modifier.fillMaxWidth().height(66.dp).liquidGlass(PillShape, depth = 0.16f).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val last = state.timeline?.frames.orEmpty().lastIndex
            BarIcon(SolunaIcons.ChevronLeft, "Ảnh trước", last > 0) { state.playing = false; state.frame = (state.frame - 1).coerceAtLeast(0) }
            SolunaButton(
                if (state.playing) "Dừng" else "Chạy diễn biến", { state.playing = !state.playing }, Modifier.weight(1f).height(54.dp),
                icon = if (state.playing) SolunaIcons.Pause else SolunaIcons.Play, enabled = last > 0
            )
            BarIcon(SolunaIcons.ChevronRight, "Ảnh sau", last > 0) { state.playing = false; state.frame = (state.frame + 1).coerceAtMost(last.coerceAtLeast(0)) }
        }
        Text("Bản đồ: Natural Earth, GeoNames. Radar © RainViewer.", style = SolunaType.Caption, color = SolunaColors.TextFaint, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun BarIcon(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(54.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(25.dp))
    }
}

private fun frameLabel(state: RadarState): String = state.timeline?.frames.orEmpty().let { it.getOrNull(state.frame.coerceIn(0, it.lastIndex.coerceAtLeast(0))) }?.let {
    val at = Instant.ofEpochSecond(it.epochSec).atZone(ZoneId.systemDefault())
    "%02d:%02d".format(at.hour, at.minute)
} ?: "--:--"

private fun frameAge(state: RadarState): String {
    val frames = state.timeline?.frames.orEmpty()
    if (frames.isEmpty()) return "Đang chờ ảnh"
    val behind = (frames.last().epochSec - frames[state.frame.coerceIn(0, frames.lastIndex)].epochSec) / 60
    return if (behind <= 0) "Ảnh mới nhất" else "Trước ảnh mới nhất $behind phút"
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
    val last = state.timeline?.frames.orEmpty().lastIndex
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(48.dp).solGlass(CircleShape).clickable(enabled = last > 0) { state.playing = !state.playing },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (state.playing) SolunaIcons.Pause else SolunaIcons.Play,
                contentDescription = if (state.playing) "Dừng" else "Phát diễn biến mưa",
                tint = SolunaColors.Ink, modifier = Modifier.size(25.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        FrameSlider(state, last, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(frameLabel(state), style = SolunaType.Row)
    }
}

@Composable
private fun FrameSlider(state: RadarState, last: Int, modifier: Modifier = Modifier) {
    LiquidSlider(
        value = state.frame.coerceIn(0, last.coerceAtLeast(0)).toFloat(),
        onValueChange = {
            state.playing = false
            state.frame = it.roundToInt().coerceIn(0, last.coerceAtLeast(0))
        },
        enabled = last > 0,
        valueRange = 0f..last.coerceAtLeast(1).toFloat(),
        steps = (last - 1).coerceAtLeast(0),
        modifier = modifier
    )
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
    activeTrackColor = SolunaColors.Sol,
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
