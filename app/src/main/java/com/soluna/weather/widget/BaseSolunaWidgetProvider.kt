package com.soluna.weather.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.worker.BackgroundScope
import com.soluna.weather.worker.WeatherSyncWorker

abstract class BaseSolunaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext
        BackgroundScope.run(this) {
            val repo = WeatherRepository(app)
            val settings = repo.getSettings()
            // Hệ thống gọi onUpdate riêng cho từng loại widget, nên chỉ vẽ lại đúng loại này
            WidgetRenderer.updateProvider(app, this::class.java, repo.getSmartCachedWeather(settings), settings)
            WeatherSyncWorker.enqueueImmediate(app, forceNetwork = false)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        // Kéo giãn widget: vẽ lại nền kính theo kích thước mới để bo góc không bị méo
        val app = context.applicationContext
        BackgroundScope.run(this) {
            val repo = WeatherRepository(app)
            val settings = repo.getSettings()
            WidgetRenderer.updateProvider(app, this::class.java, repo.getSmartCachedWeather(settings), settings)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (val action = intent.action) {
            WidgetRenderer.ACTION_REFRESH_WIDGET,
            WidgetRenderer.ACTION_CYCLE_LOCATION,
            WidgetRenderer.ACTION_TOGGLE_FORECAST_MODE,
            CalendarWidgetRenderer.ACTION_MONTH_PREV,
            CalendarWidgetRenderer.ACTION_MONTH_NEXT,
            CalendarWidgetRenderer.ACTION_MONTH_TODAY -> {
                val app = context.applicationContext
                BackgroundScope.run(this) { handleTap(app, action) }
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun handleTap(context: Context, action: String) {
        val repo = WeatherRepository(context)
        when (action) {
            WidgetRenderer.ACTION_REFRESH_WIDGET -> {
                val settings = repo.getSettings()
                WidgetRenderer.updateAllWidgets(
                    context, repo.getSmartCachedWeather(settings), settings, transientStatus = "Đang cập nhật..."
                )
                WeatherSyncWorker.enqueueImmediate(context, forceNetwork = true)
            }
            WidgetRenderer.ACTION_CYCLE_LOCATION -> {
                val settings = repo.cycleNextLocation()
                val cached = repo.getSmartCachedWeather(settings)
                WidgetRenderer.updateAllWidgets(
                    context, cached, settings, transientStatus = if (cached == null) "Đang tải..." else null
                )
                // Đã có số liệu mới của nơi này thì không cần tải lại mỗi lần chuyển
                WeatherSyncWorker.enqueueImmediate(context, forceNetwork = cached == null)
            }
            WidgetRenderer.ACTION_TOGGLE_FORECAST_MODE -> {
                val settings = repo.toggleWidgetForecastMode()
                WidgetRenderer.updateAllWidgets(context, repo.getSmartCachedWeather(settings), settings)
            }
            else -> {
                val offset = when (action) {
                    CalendarWidgetRenderer.ACTION_MONTH_PREV -> repo.storage.getMonthWidgetOffset() - 1
                    CalendarWidgetRenderer.ACTION_MONTH_NEXT -> repo.storage.getMonthWidgetOffset() + 1
                    else -> 0
                }
                repo.storage.setMonthWidgetOffset(offset)
                val settings = repo.getSettings()
                CalendarWidgetRenderer.updateAllCalendarWidgets(context, repo.getSmartCachedWeather(settings), settings)
            }
        }
    }
}
