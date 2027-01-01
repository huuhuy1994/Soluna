package com.soluna.weather

import android.app.Application
import android.app.WallpaperManager
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.soluna.weather.core.update.AutoUpdate
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.widget.WidgetRenderer
import com.soluna.weather.worker.NotificationHelper
import com.soluna.weather.worker.ScreenUnlockReceiver
import com.soluna.weather.worker.SolunaAlarms
import com.soluna.weather.worker.WeatherSyncWorker
import kotlin.concurrent.thread

class SolunaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AutoUpdate.start(this)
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
        watchWallpaper()
    }

    /** Chữ trên widget kính trong nằm thẳng trên hình nền, nên đổi hình nền thì phải xét lại màu chữ. */
    private fun watchWallpaper() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        runCatching {
            WallpaperManager.getInstance(this).addOnColorsChangedListener({ _, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) refreshClearWidgets()
            }, Handler(Looper.getMainLooper()))
        }
    }

    private fun refreshClearWidgets() {
        thread(name = "soluna-wallpaper") {
            runCatching {
                val repo = WeatherRepository(this)
                val settings = repo.getSettings()
                if (settings.safeWidgetStyle().glassSurfaceMode?.isClear == true) {
                    WidgetRenderer.updateAllWidgets(this, repo.getSmartCachedWeather(settings), settings)
                }
            }
        }
    }
}
