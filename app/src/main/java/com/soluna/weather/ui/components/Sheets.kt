package com.soluna.weather.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.soluna.weather.ui.theme.SolunaColors
import com.soluna.weather.ui.theme.SolunaType

/** Bảng trượt từ dưới lên, dùng chung cho mọi thao tác phụ để tay cầm một bên vẫn với tới. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolunaSheet(
    title: String,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SolunaColors.Sheet,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        val base = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        Column(
            modifier = (if (scrollable) base.verticalScroll(rememberScrollState()) else base)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = SolunaType.Headline)
            content()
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
    dismissLabel: String = "Giữ lại",
    confirmColor: Color = SolunaColors.Danger
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolunaColors.Sheet,
        titleContentColor = Color.White,
        textContentColor = SolunaColors.TextSoft,
        title = { Text(title, style = SolunaType.Headline) },
        text = { Text(message, style = SolunaType.Body) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, style = SolunaType.BodyStrong, color = confirmColor) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissLabel, style = SolunaType.BodyStrong, color = Color.White) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolunaTimePicker(
    title: String,
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = hour.coerceIn(0, 23), initialMinute = minute.coerceIn(0, 59), is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolunaColors.Sheet,
        titleContentColor = Color.White,
        title = { Text(title, style = SolunaType.Section) },
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = Color.White.copy(alpha = 0.10f),
                    clockDialSelectedContentColor = SolunaColors.Ink,
                    clockDialUnselectedContentColor = Color.White,
                    selectorColor = Color.White,
                    timeSelectorSelectedContainerColor = Color.White,
                    timeSelectorSelectedContentColor = SolunaColors.Ink,
                    timeSelectorUnselectedContainerColor = Color.White.copy(alpha = 0.10f),
                    timeSelectorUnselectedContentColor = Color.White
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text("Chọn giờ này", style = SolunaType.BodyStrong, color = SolunaColors.Solar)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Huỷ", style = SolunaType.BodyStrong, color = Color.White) }
        }
    )
}
