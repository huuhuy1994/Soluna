package com.soluna.weather.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.theme.SolunaType
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs

private val ItemHeight = 50.dp

/** Lúc bánh xe đã tới đầu hoặc cuối, lực kéo dư không được đẩy cả tấm kính trượt theo. */
private val KeepDrag = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/** Khung chứa các bánh xe số, giọt kính nằm ngang ở giữa đánh dấu giá trị đang chọn. */
@Composable
fun WheelGroup(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Box(modifier.fillMaxWidth().height(ItemHeight * 3)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(56.dp).liquidLens())
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** Bánh xe số: vuốt để quay, chạm một số để quay tới số đó. */
@Composable
fun Wheel(count: Int, selected: Int, name: String, modifier: Modifier = Modifier, label: (Int) -> String, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, (count - 1).coerceAtLeast(0)))
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val pick by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selected)

    LaunchedEffect(state) {
        snapshotFlow {
            val first = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 1
            state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > first / 2) 1 else 0
        }.drop(1).collect { at ->
            if (at != current && state.isScrollInProgress) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pick(at)
            }
        }
    }
    // Giá trị bị đổi từ nơi khác, ví dụ tháng mới ít ngày hơn
    LaunchedEffect(selected, count) {
        if (!state.isScrollInProgress && state.firstVisibleItemIndex != selected) state.scrollToItem(selected.coerceIn(0, (count - 1).coerceAtLeast(0)))
    }

    LazyColumn(
        state = state,
        modifier = modifier.height(ItemHeight * 3).nestedScroll(KeepDrag)
            .semantics { contentDescription = name; stateDescription = label(selected.coerceIn(0, count - 1)) },
        contentPadding = PaddingValues(vertical = ItemHeight),
        flingBehavior = rememberSnapFlingBehavior(state)
    ) {
        items(count) { i ->
            Box(
                Modifier.fillMaxWidth().height(ItemHeight)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { pick(i); scope.launch { state.animateScrollToItem(i) } }
                    .graphicsLayer {
                        val away = abs(i - state.firstVisibleItemIndex - state.firstVisibleItemScrollOffset / size.height.coerceAtLeast(1f)).coerceAtMost(1.5f)
                        alpha = 1f - 0.58f * away.coerceAtMost(1f)
                        val k = 1f - 0.20f * away.coerceAtMost(1f)
                        scaleX = k; scaleY = k
                    },
                contentAlignment = Alignment.Center
            ) { Text(label(i), style = SolunaType.Number, maxLines = 1, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
fun TimeWheel(hour: Int, minute: Int, onChange: (Int, Int) -> Unit) {
    WheelGroup {
        Wheel(24, hour, "Giờ", Modifier.weight(1f), { "%02d".format(it) }) { onChange(it, minute) }
        Text(":", style = SolunaType.Number)
        Wheel(60, minute, "Phút", Modifier.weight(1f), { "%02d".format(it) }) { onChange(hour, it) }
    }
}
