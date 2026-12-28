package com.soluna.weather.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.soluna.weather.data.repository.WeatherRepository
import com.soluna.weather.worker.WeatherSyncWorker
import kotlin.math.roundToInt

class SolunaQsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        renderTile()
    }

    override fun onClick() {
        super.onClick()
        qsTile?.apply {
            state = Tile.STATE_ACTIVE
            label = "Đang cập nhật..."
            updateTile()
        }
        WeatherSyncWorker.enqueueImmediate(applicationContext, forceNetwork = true)
    }

    private fun renderTile() {
        val tile = qsTile ?: return
        val snap = WeatherRepository(applicationContext).getSmartCachedWeather()
        if (snap != null) {
            tile.state = Tile.STATE_ACTIVE
            tile.label = buildString {
                append("${snap.currentTemp.roundToInt()}°")
                if (snap.airQuality.isAvailable()) append(" · AQI ${snap.airQuality.usAqi}")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = snap.location.name
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "Soluna"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Chạm để làm mới"
            }
        }
        tile.updateTile()
    }
}
