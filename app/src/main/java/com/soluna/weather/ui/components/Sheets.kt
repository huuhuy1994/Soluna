package com.soluna.weather.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType

/**
 * Tấm kính trượt từ dưới lên, dùng chung cho mọi thao tác phụ để tay cầm một bên vẫn với tới.
 * [actions] đứng yên ở đáy, phần còn lại cuộn được.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolunaSheet(
    title: String,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val sky = LocalSky.current
    BlurBehind()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        contentColor = Color.White,
        tonalElevation = 0.dp,
        scrimColor = Color(0x7A060B1D),
        dragHandle = null,
        shape = RoundedCornerShape(0.dp),
        contentWindowInsets = { WindowInsets(0) }
    ) {
        if (sky != null) GlassScene(sky)
        Column(
            modifier = Modifier
                .statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                .widthIn(max = 560.dp).fillMaxWidth()
                .liquidGlass(RoundedCornerShape(36.dp), depth = 0.42f)
                .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = SolunaType.Headline, modifier = Modifier.padding(horizontal = 8.dp))
            Column(
                modifier = Modifier.weight(1f, fill = false).then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                verticalArrangement = Arrangement.spacedBy(14.dp), content = content
            )
            actions?.invoke()
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** Từng việc cần làm, đánh số thứ tự. */
    steps: List<String> = emptyList(),
    danger: Boolean = true
) {
    SolunaSheet(title, onDismiss, actions = { SheetActions(confirmLabel, onConfirm, onDismiss, danger = danger) }) {
        Text(message, style = SolunaType.Body, color = SolunaColors.TextSoft, modifier = Modifier.padding(horizontal = 8.dp))
        if (steps.isNotEmpty()) GlassCard(Modifier.fillMaxWidth(), contentPadding = RowPadding, verticalArrangement = Arrangement.spacedBy(0.dp)) {
            steps.forEachIndexed { i, step ->
                if (i > 0) Hairline(start = 34.dp)
                GlassRow(step, leading = { Text("${i + 1}", style = SolunaType.Number, color = SolunaColors.Lunar) })
            }
        }
    }
}

@Composable
fun SolunaTimePicker(
    title: String,
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var h by remember { mutableIntStateOf(hour.coerceIn(0, 23)) }
    var m by remember { mutableIntStateOf(minute.coerceIn(0, 59)) }
    SolunaSheet(title, onDismiss, scrollable = false, actions = { SheetActions("Chọn %02d:%02d".format(h, m), { onConfirm(h, m) }, onDismiss) }) {
        TimeWheel(h, m) { a, b -> h = a; m = b }
    }
}
