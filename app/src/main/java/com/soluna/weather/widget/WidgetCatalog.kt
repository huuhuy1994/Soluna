package com.soluna.weather.widget

import android.content.Context
import android.widget.RemoteViews
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot

/** Danh sách widget, dùng chung cho Studio (xem trước, ghim) và phần vẽ. Kích thước tính bằng dp cho ô 5 cột phổ biến. */
enum class WidgetKind(
    val label: String,
    val summary: String,
    val widthDp: Float,
    val heightDp: Float,
    val provider: Class<out BaseSolunaWidgetProvider>,
    val isCalendar: Boolean
) {
    WEATHER_5X3("5×3", "Đồng hồ, thời tiết và dự báo 5 cột", 364f, 236f, SolunaWidget5x3Provider::class.java, false),
    WEATHER_4X3("4×3", "Đồng hồ, thời tiết và dự báo 4 cột", 330f, 236f, SolunaWidget4x3Provider::class.java, false),
    WEATHER_4X2("4×2", "Đồng hồ, ngày Âm và thời tiết", 330f, 136f, SolunaWidget4x2Provider::class.java, false),
    WEATHER_2X2("2×2", "Giờ, nhiệt độ và ngày Âm", 160f, 150f, SolunaWidget2x2Provider::class.java, false),
    WEATHER_2X1("2×1", "Nhiệt độ và ngày Âm", 190f, 64f, SolunaWidget2x1Provider::class.java, false),
    LUNAR_2X2("Âm 2×2", "Ngày Âm lớn và Can Chi", 160f, 150f, SolunaLunarWidget2x2Provider::class.java, true),
    LUNAR_4X2("Âm 4×2", "Ngày Âm, Can Chi và tiết khí", 330f, 136f, SolunaLunarWidget4x2Provider::class.java, true),
    MONTH_4X3("Tháng 4×3", "Lịch tháng Dương và Âm", 330f, 250f, SolunaMonthWidget4x3Provider::class.java, true),
    MONTH_5X3("Tháng 5×3", "Lịch tháng kèm sự kiện sắp tới", 364f, 266f, SolunaMonthWidget5x3Provider::class.java, true)
}

object WidgetCatalog {
    fun buildViews(
        context: Context,
        kind: WidgetKind,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings,
        sizePx: Pair<Int, Int>
    ): RemoteViews = when (kind) {
        WidgetKind.WEATHER_5X3 -> weather(context, WidgetRenderer.WidgetSize.SIZE_5X3, kind, snapshot, settings, sizePx)
        WidgetKind.WEATHER_4X3 -> weather(context, WidgetRenderer.WidgetSize.SIZE_4X3, kind, snapshot, settings, sizePx)
        WidgetKind.WEATHER_4X2 -> weather(context, WidgetRenderer.WidgetSize.SIZE_4X2, kind, snapshot, settings, sizePx)
        WidgetKind.WEATHER_2X2 -> weather(context, WidgetRenderer.WidgetSize.SIZE_2X2, kind, snapshot, settings, sizePx)
        WidgetKind.WEATHER_2X1 -> weather(context, WidgetRenderer.WidgetSize.SIZE_2X1, kind, snapshot, settings, sizePx)
        WidgetKind.LUNAR_2X2 -> calendar(context, CalendarWidgetRenderer.CalendarWidgetSize.LUNAR_2X2, kind, snapshot, settings, sizePx)
        WidgetKind.LUNAR_4X2 -> calendar(context, CalendarWidgetRenderer.CalendarWidgetSize.LUNAR_4X2, kind, snapshot, settings, sizePx)
        WidgetKind.MONTH_4X3 -> calendar(context, CalendarWidgetRenderer.CalendarWidgetSize.MONTH_4X3, kind, snapshot, settings, sizePx)
        WidgetKind.MONTH_5X3 -> calendar(context, CalendarWidgetRenderer.CalendarWidgetSize.MONTH_5X3, kind, snapshot, settings, sizePx)
    }

    private fun weather(
        context: Context, size: WidgetRenderer.WidgetSize, kind: WidgetKind,
        snapshot: WeatherSnapshot?, settings: SolunaSettings, sizePx: Pair<Int, Int>
    ) = WidgetRenderer.buildRemoteViews(context, size, snapshot, settings, kind.provider, null, sizePx)

    private fun calendar(
        context: Context, size: CalendarWidgetRenderer.CalendarWidgetSize, kind: WidgetKind,
        snapshot: WeatherSnapshot?, settings: SolunaSettings, sizePx: Pair<Int, Int>
    ) = CalendarWidgetRenderer.buildCalendarRemoteViews(context, size, snapshot, settings, kind.provider, sizePx)
}
