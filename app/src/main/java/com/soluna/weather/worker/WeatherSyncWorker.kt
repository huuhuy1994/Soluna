package com.soluna.weather.worker

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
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
        val force = inputData.getBoolean(KEY_FORCE, false)

        val outcome = repo.refreshWeather(forceNetwork = force)
        syncCalendarIfEnabled(repo)

        // Đọc lại sau khi tải xong: người dùng có thể đã đổi cài đặt trong lúc chờ mạng
        val settings = repo.getSettings()
        // Chuyển địa điểm trên widget đúng lúc đang tải: đừng ghi số liệu nơi cũ dưới tên nơi mới
        val snapshot = outcome.snapshot?.takeIf { it.location.id == settings.currentLocation().id }
            ?: repo.getSmartCachedWeather(settings)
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
        }
        NotificationHelper.evaluateEventReminders(applicationContext, settings, repo.storage, catchUp = true)
        NotificationHelper.updateStatusBarTemperature(applicationContext, snapshot, settings.statusBarTempEnabled)
        SolunaAlarms.scheduleAll(applicationContext, settings)

        // Mất mạng thoáng qua thì thử lại với thời gian giãn dần thay vì chờ tới chu kỳ sau
        return if (outcome.error != null && runAttemptCount < 3) Result.retry() else Result.success()
    }

    private fun syncCalendarIfEnabled(repo: WeatherRepository) {
        val settings = repo.getSettings()
        if (!settings.googleCalendarSyncEnabled || !GoogleCalendarSyncManager.hasCalendarPermissions(applicationContext)) return
        GoogleCalendarSyncManager.syncWithGoogleCalendar(
            context = applicationContext,
            calendarIds = settings.safeSelectedCalendarIds(),
            lunarEvents = settings.safeLunarEvents(),
            solarEvents = settings.safeSolarEvents(),
            pushLunarEvents = settings.googleCalendarPushLunar,
            pushSolarEvents = settings.isPushSolarEnabled(),
            pullUpcomingEvents = settings.googleCalendarPullEvents,
            filterKeyword = settings.safeCalendarFilterKeyword()
        ).onSuccess { out ->
            repo.storage.saveCachedGoogleEvents(out.pulledEvents)
            out.updatedLinkedSolarEvents?.let { reconciled ->
                repo.updateSettings { it.mergeSolarEvents(reconciled) }
            }
        }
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
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun enqueueImmediate(context: Context, forceNetwork: Boolean = true) {
            val req = OneTimeWorkRequestBuilder<WeatherSyncWorker>()
                .setInputData(workDataOf(KEY_FORCE to forceNetwork))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE,
                // Yêu cầu tự động không được cắt ngang lần tải mà người dùng vừa bấm
                if (forceNetwork) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                req
            )
        }
    }
}
