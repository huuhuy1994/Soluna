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

        if (intent.action == Intent.ACTION_DATE_CHANGED ||
            intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            repo.storage.setMonthWidgetOffset(0)
        }

        // Update all 9 widgets (Weather + Lunar + Month) instantaneously
        WidgetRenderer.updateAllWidgets(context, cached, settings)

        val ageMs = if (cached != null) System.currentTimeMillis() - cached.fetchedAtMillis else Long.MAX_VALUE
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_DATE_CHANGED ||
            ageMs > 25 * 60 * 1000L
        ) {
            WeatherSyncWorker.enqueueImmediate(context, forceNetwork = false)
        }
    }
}
