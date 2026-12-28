package com.soluna.weather.widget

import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.WidgetInk
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.util.WallpaperGlassHelper
import kotlin.math.roundToInt

/** Kiểu nền và màu mực của một widget. Mọi loại widget cùng tính ở đây để không loại nào bị quên. */
internal class WidgetLook(
    /** Kính trong: bỏ luôn nền của khay dự báo và các viên nhỏ, không chỉ nền ngoài cùng. */
    val isClear: Boolean,
    val darkInk: Boolean
) {
    val primary: Int = if (darkInk) 0xFF111827.toInt() else Color.WHITE
    val secondary: Int = if (darkInk) 0xFF374151.toInt() else 0xEBF2FAFF.toInt()

    // Trên kính trong, chữ phụ nằm thẳng trên hình nền nên phải đậm hơn thì mới đọc được
    val muted: Int = when {
        darkInk -> if (isClear) 0xFF374151.toInt() else 0xFF6B7280.toInt()
        isClear -> 0xE6FFFFFF.toInt()
        else -> 0xB3FFFFFF.toInt()
    }
    val rain: Int = if (darkInk) 0xFF0369A1.toInt() else 0xFF7DD3FC.toInt()
    val rainDim: Int = when {
        darkInk -> if (isClear) 0xC4374151.toInt() else 0x7A374151
        isClear -> 0xC8FFFFFF.toInt()
        else -> 0x75FFFFFF
    }

    /** Màu của chỉ số AQI. Các màu nhạt chỉ hợp nền tối; chữ đen trên nền trong cần sắc đậm. */
    fun aqi(value: Int): Int {
        if (!(darkInk && isClear)) return WeatherAnalyzer.aqiLabelAndColor(value).second.toInt()
        return when {
            value < 0 -> 0xFF374151.toInt()
            value <= 50 -> 0xFF166534.toInt()
            value <= 100 -> 0xFF854D0E.toInt()
            value <= 150 -> 0xFF9A3412.toInt()
            value <= 200 -> 0xFFB91C1C.toInt()
            value <= 300 -> 0xFF7E22CE.toInt()
            else -> 0xFF9F1239.toInt()
        }
    }

    /**
     * Viên không còn nền thì bỏ lề hai bên, để chữ thẳng hàng với các dòng khác.
     * Phải đặt lại cả khi có nền: launcher dùng lại khung cũ, nên lề đã bỏ sẽ không tự quay về.
     */
    fun setPillPadding(context: Context, rv: RemoteViews, viewId: Int, sideDp: Float, verticalDp: Float) {
        val density = context.resources.displayMetrics.density
        val side = if (isClear) 0 else (sideDp * density).roundToInt()
        val vertical = (verticalDp * density).roundToInt()
        rv.setViewPadding(viewId, side, vertical, side, vertical)
    }

    companion object {
        fun of(context: Context, style: WidgetStyleConfig, isDay: Boolean): WidgetLook {
            val mode = WeatherAnalyzer.resolveEffectiveGlassMode(style, isDay)
            if (!mode.isClear) return WidgetLook(isClear = false, darkInk = mode == GlassSurfaceMode.FROSTED_LIGHT)
            return WidgetLook(
                isClear = true,
                darkInk = when (style.safeClearInk()) {
                    WidgetInk.BLACK -> true
                    WidgetInk.WHITE -> false
                    WidgetInk.AUTO -> WallpaperGlassHelper.wallpaperPrefersDarkText(context)
                }
            )
        }
    }
}
