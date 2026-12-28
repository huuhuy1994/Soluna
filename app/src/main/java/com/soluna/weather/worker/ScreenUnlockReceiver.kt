package com.soluna.weather.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.widget.WidgetRenderer

class ScreenUnlockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val action = intent.action
        BackgroundScope.run(this) {
            val repo = WeatherRepository(app)
            val settings = repo.getSettings()
            val cached = repo.getSmartCachedWeather(settings)
            val clockChanged = action == Intent.ACTION_TIME_CHANGED || action == Intent.ACTION_TIMEZONE_CHANGED

            if (action == Intent.ACTION_DATE_CHANGED || clockChanged) {
                repo.storage.setMonthWidgetOffset(0)
            }
            // Đổi giờ, khởi động lại hay cập nhật app đều làm mất các mốc hẹn cũ
            if (clockChanged || action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                SolunaAlarms.scheduleAll(app, settings)
            }

            WidgetRenderer.updateAllWidgets(app, cached, settings)
            NotificationHelper.evaluateEventReminders(app, settings, repo.storage, catchUp = true)

            val ageMs = cached?.ageMillis() ?: Long.MAX_VALUE
            if (action == Intent.ACTION_BOOT_COMPLETED || ageMs > 25 * 60 * 1000L) {
                WeatherSyncWorker.enqueueImmediate(app, forceNetwork = false)
            }
        }
    }
}
