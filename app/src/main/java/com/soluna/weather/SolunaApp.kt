package com.soluna.weather

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.worker.NotificationHelper
import com.soluna.weather.worker.ScreenUnlockReceiver
import com.soluna.weather.worker.WeatherSyncWorker

class SolunaApp : Application() {

    private var unlockReceiver: ScreenUnlockReceiver? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        val settings = WeatherRepository(this).getSettings()
        WeatherSyncWorker.schedulePeriodic(this, settings.refreshIntervalMinutes)

        // Tự làm mới nhẹ khi mở khóa màn hình
        unlockReceiver = ScreenUnlockReceiver()
        registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))
    }
}
