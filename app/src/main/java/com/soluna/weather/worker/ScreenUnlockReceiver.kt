package com.soluna.weather.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.widget.WidgetRenderer

class ScreenUnlockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = WeatherRepository(context)
        val settings = repo.getSettings()
        val cached = repo.getSmartCachedWeather()

        // Cập nhật tức thì từ Smart Offline Cache (đảm bảo ngày âm & giờ thời tiết luôn khớp)
        WidgetRenderer.updateAllWidgets(context, cached, settings)

        // Nếu dữ liệu cũ hơn 25 phút và ngoài giờ ngủ đêm, đồng bộ nhẹ dưới nền
        val ageMs = if (cached != null) System.currentTimeMillis() - cached.fetchedAtMillis else Long.MAX_VALUE
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || ageMs > 25 * 60 * 1000L) {
            WeatherSyncWorker.enqueueImmediate(context, forceNetwork = false)
        }
    }
}
