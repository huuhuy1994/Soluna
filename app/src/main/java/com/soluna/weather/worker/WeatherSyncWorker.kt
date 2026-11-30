package com.soluna.weather.worker

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.tile.SolunaQsTileService
import com.soluna.weather.widget.WidgetRenderer
import java.util.concurrent.TimeUnit

class WeatherSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = WeatherRepository(applicationContext)
        var settings = repo.getSettings()
        val force = inputData.getBoolean(KEY_FORCE, false)

        val result = repo.refreshWeather(forceNetwork = force)
        val snapshot = result.getOrNull() ?: repo.getSmartCachedWeather()

        if (settings.googleCalendarSyncEnabled && GoogleCalendarSyncManager.hasCalendarPermissions(applicationContext)) {
            runCatching {
                val calRes = GoogleCalendarSyncManager.syncWithGoogleCalendar(
                    context = applicationContext,
                    calendarIds = settings.safeSelectedCalendarIds(),
                    lunarEvents = settings.safeLunarEvents(),
                    solarEvents = settings.safeSolarEvents(),
                    pushLunarEvents = settings.googleCalendarPushLunar,
                    pushSolarEvents = settings.isPushSolarEnabled(),
                    pullUpcomingEvents = settings.googleCalendarPullEvents,
                    filterKeyword = settings.safeCalendarFilterKeyword()
                )
                calRes.getOrNull()?.let { syncOut ->
                    repo.storage.saveCachedGoogleEvents(syncOut.pulledEvents)
                    syncOut.updatedLinkedSolarEvents?.let { reconciled ->
                        settings = repo.updateSettings { it.copy(solarEvents = reconciled) }
                    }
                }
            }
        }

        WidgetRenderer.updateAllWidgets(applicationContext, snapshot, settings)
        runCatching {
            TileService.requestListeningState(
                applicationContext,
                ComponentName(applicationContext, SolunaQsTileService::class.java)
            )
        }

        if (snapshot != null) {
            NotificationHelper.evaluateMorningBrief(applicationContext, snapshot, settings, repo.storage)
            NotificationHelper.evaluateEarlyAlerts(applicationContext, snapshot, settings, repo.storage)
            NotificationHelper.updateStatusBarTemperature(
                applicationContext, snapshot, settings.statusBarTempEnabled
            )
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_PERIODIC = "soluna_weather_periodic"
        private const val UNIQUE_IMMEDIATE = "soluna_weather_immediate"
        const val KEY_FORCE = "force_network"

        fun schedulePeriodic(context: Context, intervalMinutes: Int) {
            val safeMinutes = intervalMinutes.coerceAtLeast(15).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<WeatherSyncWorker>(safeMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun enqueueImmediate(context: Context, forceNetwork: Boolean = true) {
            val req = OneTimeWorkRequestBuilder<WeatherSyncWorker>()
                .setInputData(androidx.work.workDataOf(KEY_FORCE to forceNetwork))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
