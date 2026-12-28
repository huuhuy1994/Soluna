package com.soluna.weather.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.soluna.weather.MainActivity
import com.soluna.weather.R
import com.soluna.weather.data.model.ClockFontStyle
import com.soluna.weather.data.model.CommuteAdvice
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.data.model.WidgetForecastMode
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.util.ClockAppHelper
import com.soluna.weather.util.WallpaperGlassHelper
import java.time.LocalDate
import kotlin.math.roundToInt

object WidgetRenderer {

    const val ACTION_REFRESH_WIDGET = "com.soluna.weather.ACTION_REFRESH_WIDGET"
    const val ACTION_CYCLE_LOCATION = "com.soluna.weather.ACTION_CYCLE_LOCATION"
    const val ACTION_TOGGLE_FORECAST_MODE = "com.soluna.weather.ACTION_TOGGLE_FORECAST_MODE"
    const val EXTRA_OPEN_TAB = "extra_open_tab"

    /** Dài hơn một đêm yên lặng, để sáng dậy không thấy báo cũ oan. */
    private const val OLD_DATA_MS = 8 * 3_600_000L

    private val providers: List<Pair<Class<out BaseSolunaWidgetProvider>, WidgetSize>> = listOf(
        SolunaWidget5x3Provider::class.java to WidgetSize.SIZE_5X3,
        SolunaWidget4x3Provider::class.java to WidgetSize.SIZE_4X3,
        SolunaWidget4x2Provider::class.java to WidgetSize.SIZE_4X2,
        SolunaWidget2x2Provider::class.java to WidgetSize.SIZE_2X2,
        SolunaWidget2x1Provider::class.java to WidgetSize.SIZE_2X1
    )

    private val renderLock = Any()

    fun updateAllWidgets(
        context: Context,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings,
        transientStatus: String? = null
    ) {
        synchronized(renderLock) {
            providers.forEach { (cls, size) -> updateWeatherProvider(context, cls, size, snapshot, settings, transientStatus) }
        }
        CalendarWidgetRenderer.updateAllCalendarWidgets(context, snapshot, settings)
    }

    /** Chỉ vẽ lại các widget thuộc một loại. */
    fun updateProvider(
        context: Context,
        providerClass: Class<out BaseSolunaWidgetProvider>,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings
    ) {
        val match = providers.firstOrNull { it.first == providerClass }
        if (match != null) {
            synchronized(renderLock) { updateWeatherProvider(context, match.first, match.second, snapshot, settings, null) }
        } else {
            CalendarWidgetRenderer.updateProvider(context, providerClass, snapshot, settings)
        }
    }

    private fun updateWeatherProvider(
        context: Context,
        cls: Class<out BaseSolunaWidgetProvider>,
        size: WidgetSize,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings,
        transientStatus: String?
    ) {
        val mgr = AppWidgetManager.getInstance(context) ?: return
        for (id in mgr.getAppWidgetIds(ComponentName(context, cls))) {
            runCatching {
                val rv = buildRemoteViews(
                    context, size, snapshot, settings, cls, transientStatus, actualSizePx(context, mgr, id)
                )
                mgr.updateAppWidget(id, rv)
            }.onFailure { Log.w("Soluna", "Không vẽ được widget $size", it) }
        }
    }

    /** Kích thước thật của widget trên màn hình chính (dọc), hoặc null nếu launcher chưa báo. */
    fun actualSizePx(context: Context, mgr: AppWidgetManager, id: Int): Pair<Int, Int>? {
        val options = mgr.getAppWidgetOptions(id) ?: return null
        val wDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val hDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (wDp <= 0 || hDp <= 0) return null
        val density = context.resources.displayMetrics.density
        return (wDp * density).roundToInt() to (hDp * density).roundToInt()
    }

    /** Trước Android 12, RemoteViews không đổi được kích thước view; khi đó giữ cỡ khai báo trong layout. */
    private fun setViewSizeDp(rv: RemoteViews, viewId: Int, widthDp: Float, heightDp: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rv.setViewLayoutWidth(viewId, widthDp, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(viewId, heightDp, TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    /** Dùng lề thật thay cho padding: padding ghi đè cả lề trong hai bên và làm khay dự báo dính mép. */
    private fun setTopMarginDp(rv: RemoteViews, viewId: Int, topDp: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rv.setViewLayoutMargin(viewId, RemoteViews.MARGIN_TOP, topDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    enum class WidgetSize { SIZE_5X3, SIZE_4X3, SIZE_4X2, SIZE_2X2, SIZE_2X1 }

    fun buildRemoteViews(
        context: Context,
        size: WidgetSize,
        rawSnapshot: WeatherSnapshot?,
        settings: SolunaSettings,
        providerClass: Class<*>,
        transientStatus: String? = null,
        actualSizePx: Pair<Int, Int>? = null
    ): RemoteViews {
        val snapshot = rawSnapshot?.let { WeatherAnalyzer.resolveLiveSnapshot(it) }
        val style = settings.safeWidgetStyle()
        val code = snapshot?.weatherCode ?: 3
        val isDay = snapshot?.isDay ?: true
        val look = WidgetLook.of(context, style, isDay)
        val layoutId = when (size) {
            WidgetSize.SIZE_5X3 -> if (look.darkInk) R.layout.widget_soluna_5x3_light else R.layout.widget_soluna_5x3
            WidgetSize.SIZE_4X3 -> if (look.darkInk) R.layout.widget_soluna_4x3_light else R.layout.widget_soluna_4x3
            WidgetSize.SIZE_4X2 -> if (look.darkInk) R.layout.widget_soluna_4x2_light else R.layout.widget_soluna_4x2
            WidgetSize.SIZE_2X2 -> if (look.darkInk) R.layout.widget_soluna_2x2_light else R.layout.widget_soluna_2x2
            WidgetSize.SIZE_2X1 -> if (look.darkInk) R.layout.widget_soluna_2x1_light else R.layout.widget_soluna_2x1
        }
        val rv = RemoteViews(context.packageName, layoutId)
        val today = LocalDate.now()
        val lunar = LunarCalendarEngine.convertSolarToLunar(today)
        val upcomingEvent = LunarCalendarEngine.findUpcomingLunarEvents(today, settings.safeLunarEvents(), 7).firstOrNull()
        val upcomingSolarEv = LunarCalendarEngine.findUpcomingSolarEvents(today, settings.shownSolarEvents(), 7).firstOrNull()

        val isMultiTier = size == WidgetSize.SIZE_5X3 || size == WidgetSize.SIZE_4X3
        val hasCommute = isMultiTier && settings.isCommuteEnabled() && style.showCommuteBanner && snapshot != null
        val hasForecast = isMultiTier && style.isForecastDockShown()
        val balanced = style.computeBalancedMetrics(isMultiTier, hasCommute, hasForecast)

        val cScale = balanced.clockScale
        val wScale = balanced.weatherScale
        val mScale = balanced.metaScale
        val fScale = balanced.forecastScale

        val isLightSurface = look.darkInk
        val isPureFloating = look.isClear
        val primaryInk = look.primary
        val secondaryInk = look.secondary
        val mutedInk = look.muted
        val rainBrightInk = look.rain
        val rainDimInk = look.rainDim

        val (bgW, bgH, isCapsule) = when (size) {
            WidgetSize.SIZE_5X3 -> Triple(920, 540, false)
            WidgetSize.SIZE_4X3 -> Triple(760, 540, false)
            WidgetSize.SIZE_4X2 -> Triple(760, 340, false)
            WidgetSize.SIZE_2X2 -> Triple(400, 400, false)
            WidgetSize.SIZE_2X1 -> Triple(480, 150, true)
        }
        val glassBmp = WallpaperGlassHelper.renderLiquidGlassBitmap(
            context, actualSizePx?.first ?: bgW, actualSizePx?.second ?: bgH, style, code, isDay, isCapsule, look.darkInk
        )
        rv.setImageViewBitmap(R.id.iv_glass_bg, glassBmp)

        if (size != WidgetSize.SIZE_2X1) {
            rv.setViewVisibility(R.id.zone_clock, View.VISIBLE)
            val fontStyle = style.clockFontStyle ?: ClockFontStyle.MEDIUM
            val use24 = style.use24HourClock != false
            val baseClockSp = when (size) {
                WidgetSize.SIZE_5X3 -> 50f
                WidgetSize.SIZE_4X3 -> 46f
                WidgetSize.SIZE_4X2 -> 46f
                else -> 25f
            }
            val fmt = if (use24) "HH:mm" else "hh:mm"
            val clockIds = listOf(
                ClockFontStyle.LIGHT to R.id.tv_clock_light,
                ClockFontStyle.MEDIUM to R.id.tv_clock_medium,
                ClockFontStyle.BOLD to R.id.tv_clock_bold
            )
            clockIds.forEach { (st, viewId) ->
                val isSelected = st == fontStyle
                rv.setViewVisibility(viewId, if (isSelected) View.VISIBLE else View.GONE)
                if (isSelected) {
                    rv.setCharSequence(viewId, "setFormat24Hour", fmt)
                    rv.setCharSequence(viewId, "setFormat12Hour", fmt)
                    rv.setTextColor(viewId, primaryInk)
                    rv.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, baseClockSp * cScale)
                }
            }

            val clockLaunchIntent = ClockAppHelper.buildClockLaunchIntent(context, settings.safeClockPackage())
            val clockPi = PendingIntent.getActivity(
                context, 201, clockLaunchIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            rv.setOnClickPendingIntent(R.id.zone_clock, clockPi)
        }

        val tempText = snapshot?.let { "${it.currentTemp.roundToInt()}°" } ?: "--°"
        val locName = snapshot?.location?.name ?: settings.currentLocation().name
        val desc = if (snapshot != null) WeatherAnalyzer.weatherCodeToDescription(code, isDay) else "Chưa có dữ liệu"
        val iconRes = WeatherAnalyzer.weatherCodeToDrawable(code, isDay, look.darkInk)
        // Không có số liệu thì để trống, không điền một con số AQI bịa
        val hasAqi = snapshot?.airQuality?.isAvailable() == true
        val aqiVal = snapshot?.airQuality?.usAqi ?: -1
        val aqiColorInt = look.aqi(aqiVal)

        val pickSolarBadge = upcomingSolarEv != null &&
            upcomingSolarEv.daysRemaining <= upcomingSolarEv.event.remindDaysBefore &&
            (upcomingEvent == null || upcomingSolarEv.daysRemaining <= upcomingEvent.daysRemaining)
        val pickLunarBadge = upcomingEvent != null && upcomingEvent.daysRemaining <= upcomingEvent.event.remindDaysBefore
        val isSpecialLunar = lunar.isSpecialDay() || pickLunarBadge || pickSolarBadge
        val lunarRaw = when {
            pickSolarBadge && upcomingSolarEv != null && upcomingSolarEv.daysRemaining == 0 -> upcomingSolarEv.event.title
            pickSolarBadge && upcomingSolarEv != null ->
                "${upcomingSolarEv.daysRemaining} ngày · ${upcomingSolarEv.event.title}"
            upcomingEvent != null && upcomingEvent.daysRemaining == 0 -> upcomingEvent.event.title
            upcomingEvent != null && upcomingEvent.daysRemaining <= upcomingEvent.event.remindDaysBefore ->
                "${upcomingEvent.daysRemaining} ngày · ${upcomingEvent.event.title}"
            lunar.holidayName != null -> lunar.shortLabel()
            lunar.day == 1 -> "Mùng 1 · ${lunar.shortLabel()}"
            lunar.day == 15 -> "Rằm · ${lunar.shortLabel()}"
            else -> lunar.shortLabel()
        }
        val lunarStyled: CharSequence = if (isSpecialLunar) {
            SpannableString("● $lunarRaw").apply {
                setSpan(ForegroundColorSpan(Color.parseColor("#FFD86B")), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } else lunarRaw

        val weekday = WeatherAnalyzer.shortWeekday(today.dayOfWeek.value)
        val gregDate = "$weekday, ${today.dayOfMonth}/${today.monthValue}"

        rv.setImageViewResource(R.id.iv_weather_icon, iconRes)
        rv.setTextViewText(R.id.tv_temp, tempText)
        rv.setTextColor(R.id.tv_temp, primaryInk)

        val openWeatherPi = createOpenAppPendingIntent(context, 0, 100)
        rv.setOnClickPendingIntent(R.id.zone_weather, openWeatherPi)

        when (size) {
            WidgetSize.SIZE_4X2, WidgetSize.SIZE_4X3, WidgetSize.SIZE_5X3 -> {
                val baseTempSp = if (size == WidgetSize.SIZE_5X3) 42f else 38f
                val baseHeroIconDp = if (size == WidgetSize.SIZE_5X3) 42f else 38f
                val basePinDp = if (size == WidgetSize.SIZE_5X3) 12f else 11f
                val baseRefreshDp = if (size == WidgetSize.SIZE_5X3) 30f else 28f

                rv.setTextViewTextSize(R.id.tv_temp, TypedValue.COMPLEX_UNIT_SP, baseTempSp * wScale)
                setViewSizeDp(rv, R.id.iv_weather_icon, baseHeroIconDp * wScale, baseHeroIconDp * wScale)
                setViewSizeDp(rv, R.id.btn_refresh, baseRefreshDp * wScale, baseRefreshDp * wScale)
                setViewSizeDp(rv, R.id.iv_pin_icon, basePinDp * mScale, basePinDp * mScale)

                rv.setViewVisibility(R.id.tv_gregorian_date, View.VISIBLE)
                rv.setTextViewText(R.id.tv_gregorian_date, gregDate)
                rv.setTextColor(R.id.tv_gregorian_date, primaryInk)
                rv.setTextViewTextSize(R.id.tv_gregorian_date, TypedValue.COMPLEX_UNIT_SP, 12.5f * cScale)

                rv.setTextViewText(R.id.tv_lunar_badge, lunarStyled)
                rv.setViewVisibility(R.id.tv_lunar_badge, if (style.showLunarDate) View.VISIBLE else View.GONE)
                rv.setTextViewTextSize(R.id.tv_lunar_badge, TypedValue.COMPLEX_UNIT_SP, 10.5f * mScale)
                rv.setInt(
                    R.id.tv_lunar_badge, "setBackgroundResource",
                    when {
                        isPureFloating -> R.drawable.bg_transparent_pill
                        isSpecialLunar && !isLightSurface -> R.drawable.bg_lunar_pill_gold
                        isLightSurface -> R.drawable.bg_lunar_pill_light
                        else -> R.drawable.bg_lunar_pill
                    }
                )
                rv.setTextColor(R.id.tv_lunar_badge, primaryInk)

                rv.setImageViewResource(R.id.iv_pin_icon, if (isLightSurface) R.drawable.ic_pin_mono_dark else R.drawable.ic_pin_mono)
                val locLine = when {
                    transientStatus != null -> "$locName · $transientStatus"
                    // Mất mạng lâu: nói rõ thay vì để người xem tưởng là số liệu vừa lấy
                    snapshot != null && snapshot.ageMillis() > OLD_DATA_MS ->
                        "$locName · Cũ ${snapshot.ageMillis() / 3_600_000L} giờ"
                    snapshot != null && style.showYesterdayDiff -> {
                        val arrow = WeatherAnalyzer.yesterdayShortArrow(snapshot.currentTemp, snapshot.yesterdaySameHourTemp)
                        if (arrow != null) "$locName · $arrow" else locName
                    }
                    else -> locName
                }
                rv.setTextViewText(R.id.tv_location, locLine)
                rv.setTextColor(R.id.tv_location, secondaryInk)
                rv.setTextViewTextSize(R.id.tv_location, TypedValue.COMPLEX_UNIT_SP, 11.5f * mScale)

                val condHiLo = if (snapshot != null) {
                    "$desc · ${snapshot.tempMinToday.roundToInt()}°/${snapshot.tempMaxToday.roundToInt()}°"
                } else desc
                rv.setTextViewText(R.id.tv_condition_hilo, condHiLo)
                rv.setTextColor(R.id.tv_condition_hilo, primaryInk)
                rv.setTextViewTextSize(R.id.tv_condition_hilo, TypedValue.COMPLEX_UNIT_SP, 12f * wScale)

                rv.setTextViewText(R.id.tv_aqi_badge, "● AQI $aqiVal")
                rv.setTextColor(R.id.tv_aqi_badge, aqiColorInt)
                rv.setTextViewTextSize(R.id.tv_aqi_badge, TypedValue.COMPLEX_UNIT_SP, 10.5f * mScale)
                rv.setInt(
                    R.id.tv_aqi_badge, "setBackgroundResource",
                    when {
                        isPureFloating -> R.drawable.bg_transparent_pill
                        isLightSurface -> R.drawable.bg_aqi_pill_light
                        else -> R.drawable.bg_aqi_pill
                    }
                )
                rv.setViewVisibility(R.id.tv_aqi_badge, if (style.showAqiBadge && hasAqi) View.VISIBLE else View.GONE)

                val secondaryPillText = if (snapshot != null) {
                    val nom = WeatherAnalyzer.analyzeNomAm(snapshot.currentTemp, snapshot.humidity, snapshot.dewPoint)
                    when {
                        nom.isNomAmRisk -> "Nồm ${snapshot.humidity}%"
                        style.showUvIndex && snapshot.uvIndex >= 6.0 -> "UV ${snapshot.uvIndex.roundToInt()}"
                        else -> "Ẩm ${snapshot.humidity}%"
                    }
                } else "Ẩm --%"
                rv.setTextViewText(R.id.tv_secondary_pill, secondaryPillText)
                rv.setTextColor(R.id.tv_secondary_pill, primaryInk)
                rv.setTextViewTextSize(R.id.tv_secondary_pill, TypedValue.COMPLEX_UNIT_SP, 10.5f * mScale)
                rv.setInt(
                    R.id.tv_secondary_pill, "setBackgroundResource",
                    when {
                        isPureFloating -> R.drawable.bg_transparent_pill
                        isLightSurface -> R.drawable.bg_meta_pill_light
                        else -> R.drawable.bg_meta_pill
                    }
                )

                rv.setImageViewResource(R.id.btn_refresh, if (isLightSurface) R.drawable.ic_refresh_widget_dark else R.drawable.ic_refresh_widget)

                rv.setOnClickPendingIntent(R.id.zone_lunar, createOpenAppPendingIntent(context, 1, 102))

                val cycleIntent = Intent(context, providerClass).apply { action = ACTION_CYCLE_LOCATION }
                rv.setOnClickPendingIntent(
                    R.id.zone_location,
                    PendingIntent.getBroadcast(context, 103, cycleIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                )
                val refreshIntent = Intent(context, providerClass).apply { action = ACTION_REFRESH_WIDGET }
                rv.setOnClickPendingIntent(
                    R.id.btn_refresh,
                    PendingIntent.getBroadcast(context, 104, refreshIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                )

                if (isMultiTier) {
                    setTopMarginDp(rv, R.id.zone_commute_row, balanced.tierGapDp)
                    setTopMarginDp(rv, R.id.zone_forecast_dock, balanced.tierGapDp)

                    rv.setViewVisibility(R.id.zone_commute_row, if (hasCommute) View.VISIBLE else View.GONE)

                    if (hasCommute && snapshot != null) {
                        val commutes = WeatherAnalyzer.buildCommuteAdvices(snapshot, settings)
                        val pillBg = when {
                            isPureFloating -> R.drawable.bg_transparent_pill
                            isLightSurface -> R.drawable.bg_commute_pill_light
                            else -> R.drawable.bg_commute_pill
                        }
                        rv.setInt(R.id.tv_commute_morning, "setBackgroundResource", pillBg)
                        rv.setInt(R.id.tv_commute_evening, "setBackgroundResource", pillBg)
                        val pillSide = if (size == WidgetSize.SIZE_5X3) 9f else 8f
                        look.setPillPadding(context, rv, R.id.tv_commute_morning, pillSide, 4.5f)
                        look.setPillPadding(context, rv, R.id.tv_commute_evening, pillSide, 4.5f)
                        rv.setTextColor(R.id.tv_commute_morning, primaryInk)
                        rv.setTextColor(R.id.tv_commute_evening, primaryInk)
                        rv.setTextViewTextSize(R.id.tv_commute_morning, TypedValue.COMPLEX_UNIT_SP, 11f * mScale)
                        rv.setTextViewTextSize(R.id.tv_commute_evening, TypedValue.COMPLEX_UNIT_SP, 11f * mScale)

                        commutes.getOrNull(0)?.let { rv.setTextViewText(R.id.tv_commute_morning, formatCommuteSpannable(it)) }
                        commutes.getOrNull(1)?.let { rv.setTextViewText(R.id.tv_commute_evening, formatCommuteSpannable(it)) }
                        rv.setOnClickPendingIntent(R.id.zone_commute_row, openWeatherPi)
                    }

                    rv.setViewVisibility(R.id.zone_forecast_dock, if (hasForecast) View.VISIBLE else View.GONE)
                    val forecastMode = style.forecastMode ?: WidgetForecastMode.HOURLY
                    val slotCount = if (size == WidgetSize.SIZE_5X3) 5 else 4
                    rv.setInt(
                        R.id.zone_forecast_dock, "setBackgroundResource",
                        when {
                            isPureFloating -> R.drawable.bg_transparent_pill
                            isLightSurface -> R.drawable.bg_unified_dock_light
                            else -> R.drawable.bg_unified_dock
                        }
                    )
                    rv.setInt(
                        R.id.slot_h1, "setBackgroundResource",
                        when {
                            isPureFloating -> R.drawable.bg_transparent_pill
                            isLightSurface -> R.drawable.bg_active_slot_pill_light
                            else -> R.drawable.bg_active_slot_pill
                        }
                    )

                    val showHeader = style.showForecastHeader != false
                    rv.setViewVisibility(R.id.zone_dock_header, if (showHeader) View.VISIBLE else View.GONE)
                    if (showHeader) {
                        rv.setInt(
                            R.id.btn_toggle_forecast, "setBackgroundResource",
                            when {
                                isPureFloating -> R.drawable.bg_transparent_pill
                                isLightSurface -> R.drawable.bg_forecast_toggle_pill_light
                                else -> R.drawable.bg_forecast_toggle_pill
                            }
                        )
                        rv.setTextViewTextSize(R.id.btn_toggle_forecast, TypedValue.COMPLEX_UNIT_SP, 10.5f * fScale)
                        rv.setTextViewText(
                            R.id.btn_toggle_forecast,
                            formatSegmentedToggle(forecastMode == WidgetForecastMode.HOURLY, primaryInk, mutedInk)
                        )
                    }

                    val toggleIntent = Intent(context, providerClass).apply { action = ACTION_TOGGLE_FORECAST_MODE }
                    val togglePi = PendingIntent.getBroadcast(
                        context, 105, toggleIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    rv.setOnClickPendingIntent(R.id.btn_toggle_forecast, togglePi)
                    rv.setOnClickPendingIntent(R.id.zone_forecast_dock, togglePi)

                    val slots = listOf(
                        Triple(R.id.tv_h1_time, R.id.iv_h1_icon, Pair(R.id.tv_h1_temp, R.id.tv_h1_rain)),
                        Triple(R.id.tv_h2_time, R.id.iv_h2_icon, Pair(R.id.tv_h2_temp, R.id.tv_h2_rain)),
                        Triple(R.id.tv_h3_time, R.id.iv_h3_icon, Pair(R.id.tv_h3_temp, R.id.tv_h3_rain)),
                        Triple(R.id.tv_h4_time, R.id.iv_h4_icon, Pair(R.id.tv_h4_temp, R.id.tv_h4_rain)),
                        Triple(R.id.tv_h5_time, R.id.iv_h5_icon, Pair(R.id.tv_h5_temp, R.id.tv_h5_rain))
                    )

                    val slotIconDp = 22f * fScale
                    if (snapshot != null) {
                        if (forecastMode == WidgetForecastMode.HOURLY) {
                            val hours = WeatherAnalyzer.nextHourlyItems(snapshot, slotCount)
                            hours.forEachIndexed { idx, item ->
                                if (idx < slotCount) {
                                    val (tId, iId, pair) = slots[idx]
                                    val shortHour = item.hourLabel.substringBefore(":") + "h"
                                    rv.setTextViewText(tId, if (idx == 0) "Hiện tại" else shortHour)
                                    rv.setTextColor(tId, if (idx == 0) primaryInk else mutedInk)
                                    rv.setImageViewResource(iId, WeatherAnalyzer.weatherCodeToDrawable(item.weatherCode, item.isDay, look.darkInk))
                                    setViewSizeDp(rv, iId, slotIconDp, slotIconDp)
                                    rv.setTextViewTextSize(tId, TypedValue.COMPLEX_UNIT_SP, 11.5f * fScale)
                                    rv.setTextViewTextSize(pair.first, TypedValue.COMPLEX_UNIT_SP, 15.0f * fScale)
                                    rv.setTextViewTextSize(pair.second, TypedValue.COMPLEX_UNIT_SP, 11.0f * fScale)
                                    rv.setTextViewText(pair.first, "${item.temperature.roundToInt()}°")
                                    rv.setTextColor(pair.first, primaryInk)
                                    rv.setTextViewText(pair.second, "${item.rainProbability}%")
                                    rv.setTextColor(pair.second, smartRainColor(item.rainProbability, rainBrightInk, rainDimInk, mutedInk))
                                }
                            }
                        } else {
                            val days = snapshot.daily7d.take(slotCount)
                            days.forEachIndexed { idx, d ->
                                if (idx < slotCount) {
                                    val (tId, iId, pair) = slots[idx]
                                    val shortDay = if (idx == 0) "H.nay" else d.dayLabel.replace("Th ", "T")
                                    rv.setTextViewText(tId, shortDay)
                                    rv.setTextColor(tId, if (idx == 0) primaryInk else mutedInk)
                                    rv.setImageViewResource(iId, WeatherAnalyzer.weatherCodeToDrawable(d.weatherCode, true, look.darkInk))
                                    setViewSizeDp(rv, iId, slotIconDp, slotIconDp)
                                    rv.setTextViewTextSize(tId, TypedValue.COMPLEX_UNIT_SP, 11.5f * fScale)
                                    rv.setTextViewTextSize(pair.first, TypedValue.COMPLEX_UNIT_SP, 14.2f * fScale)
                                    rv.setTextViewTextSize(pair.second, TypedValue.COMPLEX_UNIT_SP, 11.0f * fScale)
                                    rv.setTextViewText(
                                        pair.first,
                                        formatDailyHiLoSpannable(d.tempMax.roundToInt(), d.tempMin.roundToInt(), primaryInk, mutedInk)
                                    )
                                    rv.setTextViewText(pair.second, "${d.rainProbabilityMax}%")
                                    rv.setTextColor(pair.second, smartRainColor(d.rainProbabilityMax, rainBrightInk, rainDimInk, mutedInk))
                                }
                            }
                        }
                    }
                }
            }

            WidgetSize.SIZE_2X2 -> {
                rv.setTextViewTextSize(R.id.tv_temp, TypedValue.COMPLEX_UNIT_SP, 32f * wScale)
                setViewSizeDp(rv, R.id.iv_weather_icon, 28f * wScale, 28f * wScale)
                rv.setTextViewText(R.id.tv_location, locName)
                rv.setTextColor(R.id.tv_location, primaryInk)
                rv.setTextViewTextSize(R.id.tv_location, TypedValue.COMPLEX_UNIT_SP, 12f * mScale)
                rv.setTextViewText(
                    R.id.tv_lunar_badge,
                    if (hasAqi && style.showAqiBadge) "${lunar.shortLabel()} · AQI $aqiVal" else lunar.shortLabel()
                )
                rv.setTextColor(R.id.tv_lunar_badge, secondaryInk)
                rv.setTextViewTextSize(R.id.tv_lunar_badge, TypedValue.COMPLEX_UNIT_SP, 10.5f * mScale)
            }

            WidgetSize.SIZE_2X1 -> {
                rv.setTextViewTextSize(R.id.tv_temp, TypedValue.COMPLEX_UNIT_SP, 23f * wScale)
                setViewSizeDp(rv, R.id.iv_weather_icon, 28f * wScale, 28f * wScale)
                rv.setTextViewText(R.id.tv_lunar_badge, lunarStyled)
                rv.setTextColor(R.id.tv_lunar_badge, primaryInk)
                rv.setTextViewTextSize(R.id.tv_lunar_badge, TypedValue.COMPLEX_UNIT_SP, 12f * mScale)
                rv.setTextViewText(R.id.tv_aqi_badge, if (hasAqi && style.showAqiBadge) "● AQI $aqiVal" else locName)
                rv.setTextColor(R.id.tv_aqi_badge, if (aqiVal > 50 && (!isLightSurface || look.isClear)) aqiColorInt else secondaryInk)
                rv.setTextViewTextSize(R.id.tv_aqi_badge, TypedValue.COMPLEX_UNIT_SP, 10.5f * mScale)
            }
        }

        return rv
    }

    private fun smartRainColor(prob: Int, bright: Int, dim: Int, mid: Int): Int = when {
        prob >= 30 -> bright
        prob >= 15 -> mid
        else -> dim
    }

    private fun formatDailyHiLoSpannable(hi: Int, lo: Int, hiColor: Int, loColor: Int): CharSequence {
        val hiStr = "${hi}°"
        val loStr = "/${lo}°"
        return SpannableString("$hiStr$loStr").apply {
            setSpan(ForegroundColorSpan(hiColor), 0, hiStr.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(loColor), hiStr.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(RelativeSizeSpan(0.88f), hiStr.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun formatCommuteSpannable(advice: CommuteAdvice): CharSequence {
        val dotColor = when {
            advice.rainProbability >= 55 -> Color.parseColor("#67CEFF")
            advice.rainProbability >= 35 -> Color.parseColor("#FDBA74")
            advice.isWarning -> Color.parseColor("#FDE047")
            else -> Color.parseColor("#6EE7B7")
        }
        // Ô này chỉ rộng nửa widget: ngày mai thì bỏ giờ, và chỉ giữ một cảnh báo ngắn
        val status = when {
            advice.rainProbability >= 55 -> "Áo mưa"
            !advice.isWarning || advice.rainProbability >= 35 -> "Mưa ${advice.rainProbability}%"
            else -> advice.badge
        }
        val label = if (advice.isTomorrow) advice.slotLabel.substringBefore(" ") + " mai" else advice.slotLabel
        val text = "● $label · $status"
        return SpannableString(text).apply {
            setSpan(ForegroundColorSpan(dotColor), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun formatSegmentedToggle(isHourly: Boolean, activeColor: Int, mutedColor: Int): CharSequence {
        val text = "Giờ  |  Ngày"
        return SpannableString(text).apply {
            val hColor = if (isHourly) activeColor else mutedColor
            val dColor = if (!isHourly) activeColor else mutedColor
            setSpan(ForegroundColorSpan(hColor), 0, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(mutedColor), 4, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(dColor), 8, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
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
