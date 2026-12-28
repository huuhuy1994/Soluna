package com.soluna.weather.worker

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Chạy việc nặng của BroadcastReceiver ngoài luồng chính. Vẽ 9 widget ngay trong onReceive
 * từng làm khựng màn hình mỗi lần mở khoá.
 */
internal object BackgroundScope {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun run(receiver: BroadcastReceiver, block: suspend () -> Unit) {
        val pending = receiver.goAsync()
        scope.launch {
            try {
                withTimeoutOrNull(9_000L) { block() }
            } catch (e: Exception) {
                Log.w("Soluna", "Tác vụ nền lỗi", e)
            } finally {
                pending?.finish()
            }
        }
    }
}
