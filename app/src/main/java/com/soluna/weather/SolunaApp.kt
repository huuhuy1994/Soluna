package com.soluna.weather

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.worker.NotificationHelper
import com.soluna.weather.worker.ScreenUnlockReceiver
import com.soluna.weather.worker.SolunaAlarms
import com.soluna.weather.worker.WeatherSyncWorker

class SolunaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        val settings = WeatherRepository(this).getSettings()
        WeatherSyncWorker.schedulePeriodic(this, settings.refreshIntervalMinutes)
        SolunaAlarms.scheduleAll(this, settings)

        // Hai sự kiện này không gửi tới receiver khai báo trong manifest, phải đăng ký khi app đang chạy
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(this, ScreenUnlockReceiver(), filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
