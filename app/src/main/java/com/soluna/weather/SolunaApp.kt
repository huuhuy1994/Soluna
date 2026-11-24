package com.soluna.weather

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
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

        unlockReceiver = ScreenUnlockReceiver()
        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_EXPORTED
        )
    }
}
