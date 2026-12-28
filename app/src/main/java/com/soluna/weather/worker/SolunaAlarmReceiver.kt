package com.soluna.weather.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.widget.WidgetRenderer

class SolunaAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val action = intent.action
        BackgroundScope.run(this) {
            val repo = WeatherRepository(app)
            val settings = repo.getSettings()
            when (action) {
                SolunaAlarms.ACTION_MIDNIGHT -> {
                    repo.storage.setMonthWidgetOffset(0)
                    WidgetRenderer.updateAllWidgets(app, repo.getSmartCachedWeather(settings), settings)
                }
                // Bản tin cần số liệu mới nên giao cho worker tải trước rồi mới gửi
                SolunaAlarms.ACTION_BRIEF -> WeatherSyncWorker.enqueueImmediate(app, forceNetwork = true)
                SolunaAlarms.ACTION_REMINDER -> NotificationHelper.evaluateEventReminders(app, settings, repo.storage)
            }
            SolunaAlarms.scheduleAll(app, settings)
        }
    }
}
