package com.soluna.weather.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * Thời điểm hiện tại, tự cập nhật đầu mỗi phút. Trước đây các màn hình ghi nhớ "hôm nay"
 * một lần rồi giữ mãi, nên để app mở qua nửa đêm là lịch sai ngày.
 */
@Composable
fun rememberNow(resumeKey: Any? = null): State<Instant> {
    val now = remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(resumeKey) {
        while (true) {
            now.value = Instant.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    return now
}
