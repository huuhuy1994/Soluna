package com.soluna.weather.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import com.soluna.weather.MainActivity
import com.soluna.weather.R
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.util.WallpaperGlassHelper
import java.time.LocalDate
import kotlin.math.roundToInt

object WidgetRenderer {

    const val ACTION_REFRESH_WIDGET = "com.soluna.weather.ACTION_REFRESH_WIDGET"
    const val ACTION_CYCLE_LOCATION = "com.soluna.weather.ACTION_CYCLE_LOCATION"
    const val EXTRA_OPEN_TAB = "extra_open_tab"

    fun updateAllWidgets(
        context: Context,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings
    ) {
        val mgr = AppWidgetManager.getInstance(context)

        val providers = listOf(
            SolunaWidget4x2Provider::class.java to WidgetSize.SIZE_4X2,
            SolunaWidget4x3Provider::class.java to WidgetSize.SIZE_4X3,
            SolunaWidget2x2Provider::class.java to WidgetSize.SIZE_2X2,
            SolunaWidget2x1Provider::class.java to WidgetSize.SIZE_2X1
        )

        for ((cls, size) in providers) {
            val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
            for (id in ids) {
                val rv = buildRemoteViews(context, size, snapshot, settings, cls)
                mgr.updateAppWidget(id, rv)
            }
        }
    }

    enum class WidgetSize { SIZE_4X2, SIZE_4X3, SIZE_2X2, SIZE_2X1 }

    fun buildRemoteViews(
        context: Context,
        size: WidgetSize,
        rawSnapshot: WeatherSnapshot?,
        settings: SolunaSettings,
        providerClass: Class<*>
    ): RemoteViews {
        val layoutId = when (size) {
            WidgetSize.SIZE_4X2 -> R.layout.widget_soluna_4x2
            WidgetSize.SIZE_4X3 -> R.layout.widget_soluna_4x3
            WidgetSize.SIZE_2X2 -> R.layout.widget_soluna_2x2
            WidgetSize.SIZE_2X1 -> R.layout.widget_soluna_2x1
        }
        val rv = RemoteViews(context.packageName, layoutId)
        val snapshot = rawSnapshot?.let { WeatherAnalyzer.resolveLiveSnapshot(it) }
        val today = LocalDate.now()
        val lunar = LunarCalendarEngine.convertSolarToLunar(today)
        val upcomingEvent = LunarCalendarEngine.findUpcomingLunarEvents(today, settings.lunarEvents, 3).firstOrNull()

        val style = settings.widgetStyle
        val code = snapshot?.weatherCode ?: 1
        val isDay = snapshot?.isDay ?: true

        // Render Liquid Glass background dynamically based on Widget Studio settings
        val (bgW, bgH, isCapsule) = when (size) {
            WidgetSize.SIZE_4X2 -> Triple(720, 340, false)
            WidgetSize.SIZE_4X3 -> Triple(720, 520, false)
            WidgetSize.SIZE_2X2 -> Triple(380, 380, false)
            WidgetSize.SIZE_2X1 -> Triple(440, 140, true)
        }
        val glassBmp = WallpaperGlassHelper.renderLiquidGlassBitmap(
            context, bgW, bgH, style, code, isDay, isCapsule
        )
        rv.setImageViewBitmap(R.id.iv_glass_bg, glassBmp)

        val tempText = snapshot?.let { "${it.currentTemp.roundToInt()}°" } ?: "--°"
        val locName = snapshot?.location?.name ?: settings.currentLocation().name
        val desc = WeatherAnalyzer.weatherCodeToDescription(code)
        val iconRes = WeatherAnalyzer.weatherCodeToDrawable(code, isDay)
        val aqiVal = snapshot?.airQuality?.usAqi ?: 42
        val (aqiLabel, aqiColorLong) = WeatherAnalyzer.aqiLabelAndColor(aqiVal)
        val aqiColorInt = aqiColorLong.toInt()

        val lunarText = when {
            upcomingEvent != null && upcomingEvent.daysRemaining == 0 -> "★ ${upcomingEvent.event.title}"
            upcomingEvent != null && upcomingEvent.daysRemaining <= upcomingEvent.event.remindDaysBefore ->
                "Còn ${upcomingEvent.daysRemaining}n • ${upcomingEvent.event.title}"
            lunar.holidayName != null -> "★ ${lunar.shortLabel()}"
            lunar.day == 1 -> "Mùng 1 • ${lunar.shortLabel()}"
            lunar.day == 15 -> "Rằm • ${lunar.shortLabel()}"
            else -> lunar.shortLabel()
        }

        val weekday = when (today.dayOfWeek.value) {
            1 -> "Th 2"; 2 -> "Th 3"; 3 -> "Th 4"; 4 -> "Th 5"; 5 -> "Th 6"; 6 -> "Th 7"; else -> "CN"
        }
        val gregDate = "$weekday, ${today.dayOfMonth}/${today.monthValue}"

        // Common weather views
        rv.setImageViewResource(R.id.iv_weather_icon, iconRes)
        rv.setTextViewText(R.id.tv_temp, tempText)

        // Tap Zone: Open Main Weather App
        val openWeatherPi = createOpenAppPendingIntent(context, 0, 100)
        rv.setOnClickPendingIntent(R.id.zone_weather, openWeatherPi)

        // Size-specific population & Tap Zones
        when (size) {
            WidgetSize.SIZE_4X2, WidgetSize.SIZE_4X3 -> {
                rv.setTextViewText(R.id.tv_gregorian_date, gregDate)
                rv.setTextViewText(R.id.tv_lunar_badge, lunarText)
                rv.setViewVisibility(R.id.tv_lunar_badge, if (style.showLunarDate) View.VISIBLE else View.GONE)

                rv.setTextViewText(R.id.tv_aqi_badge, "● AQI $aqiVal • $aqiLabel")
                rv.setTextColor(R.id.tv_aqi_badge, aqiColorInt)
                rv.setViewVisibility(R.id.tv_aqi_badge, if (style.showAqiBadge) View.VISIBLE else View.GONE)

                rv.setTextViewText(R.id.tv_location, "$locName • $desc")

                val subParts = mutableListOf<String>()
                if (snapshot != null) {
                    if (style.showYesterdayDiff) {
                        subParts.add(WeatherAnalyzer.yesterdayDiffText(snapshot.currentTemp, snapshot.yesterdaySameHourTemp))
                    }
                    if (style.showUvIndex) {
                        subParts.add("UV ${snapshot.uvIndex.roundToInt()}")
                    }
                    val nom = WeatherAnalyzer.analyzeNomAm(snapshot.currentTemp, snapshot.humidity, snapshot.dewPoint)
                    if (nom.isNomAmRisk) {
                        subParts.add("⚠ ${nom.levelLabel}")
                    }
                }
                rv.setTextViewText(
                    R.id.tv_sub_info,
                    subParts.joinToString(" • ").ifBlank { "Chạm để xem chi tiết" }
                )

                // Tap Zone: Clock -> System Alarm/Clock App
                val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val clockPi = PendingIntent.getActivity(
                    context, 101, clockIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.zone_clock, clockPi)

                // Tap Zone: Lunar Badge -> Open Lunar Tab in Soluna
                rv.setOnClickPendingIntent(R.id.zone_lunar, createOpenAppPendingIntent(context, 1, 102))

                // Tap Zone: Location Text -> Cycle Saved Locations
                val cycleIntent = Intent(context, providerClass).apply { action = ACTION_CYCLE_LOCATION }
                val cyclePi = PendingIntent.getBroadcast(
                    context, 103, cycleIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.tv_location, cyclePi)

                // Tap Zone: Refresh Button
                val refreshIntent = Intent(context, providerClass).apply { action = ACTION_REFRESH_WIDGET }
                val refreshPi = PendingIntent.getBroadcast(
                    context, 104, refreshIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.btn_refresh, refreshPi)

                if (size == WidgetSize.SIZE_4X3 && snapshot != null) {
                    val commutes = WeatherAnalyzer.buildCommuteAdvices(snapshot, settings)
                    val commuteSummary = commutes.joinToString("  •  ") {
                        "${it.slotLabel}: ${it.rainProbability}% (${it.badge})"
                    }
                    rv.setTextViewText(R.id.tv_commute_banner, commuteSummary)
                    rv.setViewVisibility(R.id.tv_commute_banner, if (style.showCommuteBanner) View.VISIBLE else View.GONE)

                    val hours = WeatherAnalyzer.nextHourlyItems(snapshot, 4)
                    val slots = listOf(
                        Triple(R.id.tv_h1_time, R.id.iv_h1_icon, Pair(R.id.tv_h1_temp, R.id.tv_h1_rain)),
                        Triple(R.id.tv_h2_time, R.id.iv_h2_icon, Pair(R.id.tv_h2_temp, R.id.tv_h2_rain)),
                        Triple(R.id.tv_h3_time, R.id.iv_h3_icon, Pair(R.id.tv_h3_temp, R.id.tv_h3_rain)),
                        Triple(R.id.tv_h4_time, R.id.iv_h4_icon, Pair(R.id.tv_h4_temp, R.id.tv_h4_rain))
                    )
                    hours.forEachIndexed { idx, item ->
                        val (tId, iId, pair) = slots[idx]
                        rv.setTextViewText(tId, item.hourLabel)
                        rv.setImageViewResource(iId, WeatherAnalyzer.weatherCodeToDrawable(item.weatherCode, item.isDay))
                        rv.setTextViewText(pair.first, "${item.temperature.roundToInt()}°")
                        rv.setTextViewText(pair.second, "${item.rainProbability}%")
                    }
                }
            }

            WidgetSize.SIZE_2X2 -> {
                rv.setTextViewText(R.id.tv_location, locName)
                rv.setTextViewText(R.id.tv_lunar_badge, "${lunar.shortLabel()} • AQI $aqiVal")
            }

            WidgetSize.SIZE_2X1 -> {
                rv.setTextViewText(R.id.tv_lunar_badge, lunarText)
                rv.setTextViewText(R.id.tv_aqi_badge, "● AQI $aqiVal • $locName")
                rv.setTextColor(R.id.tv_aqi_badge, if (aqiVal > 100) aqiColorInt else Color.WHITE)
            }
        }

        return rv
    }

    private fun createOpenAppPendingIntent(context: Context, tabIndex: Int, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_TAB, tabIndex)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, reqCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
