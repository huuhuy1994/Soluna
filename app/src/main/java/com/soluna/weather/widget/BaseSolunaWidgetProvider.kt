package com.soluna.weather.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.worker.WeatherSyncWorker

abstract class BaseSolunaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val repo = WeatherRepository(context)
        WidgetRenderer.updateAllWidgets(context, repo.getSmartCachedWeather(), repo.getSettings())
        WeatherSyncWorker.enqueueImmediate(context, forceNetwork = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WidgetRenderer.ACTION_REFRESH_WIDGET -> {
                val repo = WeatherRepository(context)
                WidgetRenderer.updateAllWidgets(
                    context, repo.getSmartCachedWeather(), repo.getSettings(), transientStatus = "Đang cập nhật..."
                )
                WeatherSyncWorker.enqueueImmediate(context, forceNetwork = true)
            }
            WidgetRenderer.ACTION_CYCLE_LOCATION -> {
                val repo = WeatherRepository(context)
                val updated = repo.cycleNextLocation()
                WidgetRenderer.updateAllWidgets(
                    context, repo.getSmartCachedWeather(), updated, transientStatus = "Đang chuyển vị trí..."
                )
                WeatherSyncWorker.enqueueImmediate(context, forceNetwork = true)
            }
            WidgetRenderer.ACTION_TOGGLE_FORECAST_MODE -> {
                val repo = WeatherRepository(context)
                val updated = repo.toggleWidgetForecastMode()
                WidgetRenderer.updateAllWidgets(context, repo.getSmartCachedWeather(), updated)
            }
            CalendarWidgetRenderer.ACTION_MONTH_PREV -> {
                val repo = WeatherRepository(context)
                val nextOffset = repo.storage.getMonthWidgetOffset() - 1
                repo.storage.setMonthWidgetOffset(nextOffset)
                CalendarWidgetRenderer.updateAllCalendarWidgets(context, repo.getSmartCachedWeather(), repo.getSettings())
            }
            CalendarWidgetRenderer.ACTION_MONTH_NEXT -> {
                val repo = WeatherRepository(context)
                val nextOffset = repo.storage.getMonthWidgetOffset() + 1
                repo.storage.setMonthWidgetOffset(nextOffset)
                CalendarWidgetRenderer.updateAllCalendarWidgets(context, repo.getSmartCachedWeather(), repo.getSettings())
            }
            CalendarWidgetRenderer.ACTION_MONTH_TODAY -> {
                val repo = WeatherRepository(context)
                repo.storage.setMonthWidgetOffset(0)
                CalendarWidgetRenderer.updateAllCalendarWidgets(context, repo.getSmartCachedWeather(), repo.getSettings())
            }
        }
    }
}
