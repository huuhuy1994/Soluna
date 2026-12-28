package com.soluna.weather.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.soluna.weather.MainActivity
import com.soluna.weather.R
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.local.SolunaStorage
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.util.WallpaperGlassHelper
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

object CalendarWidgetRenderer {

    const val ACTION_MONTH_PREV = "com.soluna.weather.ACTION_MONTH_PREV"
    const val ACTION_MONTH_NEXT = "com.soluna.weather.ACTION_MONTH_NEXT"
    const val ACTION_MONTH_TODAY = "com.soluna.weather.ACTION_MONTH_TODAY"

    enum class CalendarWidgetSize {
        LUNAR_2X2,
        LUNAR_4X2,
        MONTH_4X3,
        MONTH_5X3
    }

    private val weekdayIds = intArrayOf(
        R.id.tv_wd_0, R.id.tv_wd_1, R.id.tv_wd_2, R.id.tv_wd_3,
        R.id.tv_wd_4, R.id.tv_wd_5, R.id.tv_wd_6
    )

    /** Hàng tuần thứ 5 và thứ 6, có tháng không dùng tới. */
    private val rowIds = intArrayOf(R.id.row_week_4, R.id.row_week_5)

    private val cellIds = intArrayOf(
        R.id.cell_0, R.id.cell_1, R.id.cell_2, R.id.cell_3, R.id.cell_4, R.id.cell_5, R.id.cell_6,
        R.id.cell_7, R.id.cell_8, R.id.cell_9, R.id.cell_10, R.id.cell_11, R.id.cell_12, R.id.cell_13,
        R.id.cell_14, R.id.cell_15, R.id.cell_16, R.id.cell_17, R.id.cell_18, R.id.cell_19, R.id.cell_20,
        R.id.cell_21, R.id.cell_22, R.id.cell_23, R.id.cell_24, R.id.cell_25, R.id.cell_26, R.id.cell_27,
        R.id.cell_28, R.id.cell_29, R.id.cell_30, R.id.cell_31, R.id.cell_32, R.id.cell_33, R.id.cell_34,
        R.id.cell_35, R.id.cell_36, R.id.cell_37, R.id.cell_38, R.id.cell_39, R.id.cell_40, R.id.cell_41
    )

    private val solarIds = intArrayOf(
        R.id.tv_s_0, R.id.tv_s_1, R.id.tv_s_2, R.id.tv_s_3, R.id.tv_s_4, R.id.tv_s_5, R.id.tv_s_6,
        R.id.tv_s_7, R.id.tv_s_8, R.id.tv_s_9, R.id.tv_s_10, R.id.tv_s_11, R.id.tv_s_12, R.id.tv_s_13,
        R.id.tv_s_14, R.id.tv_s_15, R.id.tv_s_16, R.id.tv_s_17, R.id.tv_s_18, R.id.tv_s_19, R.id.tv_s_20,
        R.id.tv_s_21, R.id.tv_s_22, R.id.tv_s_23, R.id.tv_s_24, R.id.tv_s_25, R.id.tv_s_26, R.id.tv_s_27,
        R.id.tv_s_28, R.id.tv_s_29, R.id.tv_s_30, R.id.tv_s_31, R.id.tv_s_32, R.id.tv_s_33, R.id.tv_s_34,
        R.id.tv_s_35, R.id.tv_s_36, R.id.tv_s_37, R.id.tv_s_38, R.id.tv_s_39, R.id.tv_s_40, R.id.tv_s_41
    )

    private val lunarIds = intArrayOf(
        R.id.tv_l_0, R.id.tv_l_1, R.id.tv_l_2, R.id.tv_l_3, R.id.tv_l_4, R.id.tv_l_5, R.id.tv_l_6,
        R.id.tv_l_7, R.id.tv_l_8, R.id.tv_l_9, R.id.tv_l_10, R.id.tv_l_11, R.id.tv_l_12, R.id.tv_l_13,
        R.id.tv_l_14, R.id.tv_l_15, R.id.tv_l_16, R.id.tv_l_17, R.id.tv_l_18, R.id.tv_l_19, R.id.tv_l_20,
        R.id.tv_l_21, R.id.tv_l_22, R.id.tv_l_23, R.id.tv_l_24, R.id.tv_l_25, R.id.tv_l_26, R.id.tv_l_27,
        R.id.tv_l_28, R.id.tv_l_29, R.id.tv_l_30, R.id.tv_l_31, R.id.tv_l_32, R.id.tv_l_33, R.id.tv_l_34,
        R.id.tv_l_35, R.id.tv_l_36, R.id.tv_l_37, R.id.tv_l_38, R.id.tv_l_39, R.id.tv_l_40, R.id.tv_l_41
    )

    private val dotIds = intArrayOf(
        R.id.tv_d_0, R.id.tv_d_1, R.id.tv_d_2, R.id.tv_d_3, R.id.tv_d_4, R.id.tv_d_5, R.id.tv_d_6,
        R.id.tv_d_7, R.id.tv_d_8, R.id.tv_d_9, R.id.tv_d_10, R.id.tv_d_11, R.id.tv_d_12, R.id.tv_d_13,
        R.id.tv_d_14, R.id.tv_d_15, R.id.tv_d_16, R.id.tv_d_17, R.id.tv_d_18, R.id.tv_d_19, R.id.tv_d_20,
        R.id.tv_d_21, R.id.tv_d_22, R.id.tv_d_23, R.id.tv_d_24, R.id.tv_d_25, R.id.tv_d_26, R.id.tv_d_27,
        R.id.tv_d_28, R.id.tv_d_29, R.id.tv_d_30, R.id.tv_d_31, R.id.tv_d_32, R.id.tv_d_33, R.id.tv_d_34,
        R.id.tv_d_35, R.id.tv_d_36, R.id.tv_d_37, R.id.tv_d_38, R.id.tv_d_39, R.id.tv_d_40, R.id.tv_d_41
    )

    private val providers: List<Pair<Class<out BaseSolunaWidgetProvider>, CalendarWidgetSize>> = listOf(
        SolunaLunarWidget2x2Provider::class.java to CalendarWidgetSize.LUNAR_2X2,
        SolunaLunarWidget4x2Provider::class.java to CalendarWidgetSize.LUNAR_4X2,
        SolunaMonthWidget4x3Provider::class.java to CalendarWidgetSize.MONTH_4X3,
        SolunaMonthWidget5x3Provider::class.java to CalendarWidgetSize.MONTH_5X3
    )

    private val renderLock = Any()

    fun updateAllCalendarWidgets(context: Context, snapshot: WeatherSnapshot?, settings: SolunaSettings) {
        synchronized(renderLock) {
            providers.forEach { (cls, size) -> updateCalendarProvider(context, cls, size, snapshot, settings) }
        }
    }

    fun updateProvider(
        context: Context,
        providerClass: Class<out BaseSolunaWidgetProvider>,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings
    ) {
        val match = providers.firstOrNull { it.first == providerClass } ?: return
        synchronized(renderLock) { updateCalendarProvider(context, match.first, match.second, snapshot, settings) }
    }

    private fun updateCalendarProvider(
        context: Context,
        cls: Class<out BaseSolunaWidgetProvider>,
        size: CalendarWidgetSize,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings
    ) {
        val mgr = AppWidgetManager.getInstance(context) ?: return
        for (id in mgr.getAppWidgetIds(ComponentName(context, cls))) {
            runCatching {
                val rv = buildCalendarRemoteViews(
                    context, size, snapshot, settings, cls, WidgetRenderer.actualSizePx(context, mgr, id)
                )
                mgr.updateAppWidget(id, rv)
            }.onFailure { Log.w("Soluna", "Không vẽ được widget $size", it) }
        }
    }

    fun buildCalendarRemoteViews(
        context: Context,
        size: CalendarWidgetSize,
        snapshot: WeatherSnapshot?,
        settings: SolunaSettings,
        providerClass: Class<*>,
        actualSizePx: Pair<Int, Int>? = null
    ): RemoteViews {
        val style = settings.safeWidgetStyle()
        val code = snapshot?.weatherCode ?: 3
        val isDay = snapshot?.isDay ?: true
        val look = WidgetLook.of(context, style, isDay)
        val layoutId = when (size) {
            CalendarWidgetSize.LUNAR_2X2 -> if (look.darkInk) R.layout.widget_soluna_lunar_2x2_light else R.layout.widget_soluna_lunar_2x2
            CalendarWidgetSize.LUNAR_4X2 -> if (look.darkInk) R.layout.widget_soluna_lunar_4x2_light else R.layout.widget_soluna_lunar_4x2
            CalendarWidgetSize.MONTH_4X3 -> if (look.darkInk) R.layout.widget_soluna_month_4x3_light else R.layout.widget_soluna_month_4x3
            CalendarWidgetSize.MONTH_5X3 -> if (look.darkInk) R.layout.widget_soluna_month_5x3_light else R.layout.widget_soluna_month_5x3
        }
        val rv = RemoteViews(context.packageName, layoutId)
        val storage = SolunaStorage(context)
        val isLight = look.darkInk
        val isPureFloating = look.isClear
        val primaryInk = look.primary
        val secondaryInk = look.secondary
        val mutedInk = look.muted
        val goldInk = if (isLight) Color.parseColor("#B45309") else Color.parseColor("#FFD86B")
        val googleBlueInk = if (isLight) Color.parseColor("#0284C7") else Color.parseColor("#53CCF8")

        val (bgW, bgH) = when (size) {
            CalendarWidgetSize.LUNAR_2X2 -> 420 to 420
            CalendarWidgetSize.LUNAR_4X2 -> 760 to 340
            CalendarWidgetSize.MONTH_4X3 -> 760 to 560
            CalendarWidgetSize.MONTH_5X3 -> 920 to 560
        }
        val glassBmp = WallpaperGlassHelper.renderLiquidGlassBitmap(
            context, actualSizePx?.first ?: bgW, actualSizePx?.second ?: bgH, style, code, isDay, false, look.darkInk
        )
        rv.setImageViewBitmap(R.id.iv_glass_bg, glassBmp)

        val openLunarPi = PendingIntent.getActivity(
            context,
            301,
            Intent(context, MainActivity::class.java).apply {
                putExtra(WidgetRenderer.EXTRA_OPEN_TAB, 1)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val refreshPi = PendingIntent.getBroadcast(
            context,
            302,
            Intent(context, providerClass).apply { action = WidgetRenderer.ACTION_REFRESH_WIDGET },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        rv.setImageViewResource(R.id.btn_refresh, if (isLight) R.drawable.ic_refresh_widget_dark else R.drawable.ic_refresh_widget)
        rv.setOnClickPendingIntent(R.id.btn_refresh, refreshPi)

        val today = LocalDate.now()
        val lunarToday = LunarCalendarEngine.convertSolarToLunar(today)
        val lunarEvents = settings.safeLunarEvents()
        val solarEvents = settings.shownSolarEvents()
        val upcomingLunar = LunarCalendarEngine.findUpcomingLunarEvents(today, lunarEvents, 60).firstOrNull()
        val upcomingSolar = LunarCalendarEngine.findUpcomingSolarEvents(today, solarEvents, 60).firstOrNull()
        val cachedGoogle = if (settings.googleCalendarSyncEnabled && settings.googleCalendarPullEvents) {
            storage.loadCachedGoogleEvents()
        } else emptyList()

        val summarySpannable = buildNearestSummary(
            today, lunarToday, upcomingLunar, upcomingSolar, cachedGoogle,
            settings.isSolarHolidaysShown(), goldInk, googleBlueInk, primaryInk
        )

        when (size) {
            CalendarWidgetSize.LUNAR_2X2, CalendarWidgetSize.LUNAR_4X2 -> {
                val wd = WeatherAnalyzer.shortWeekday(today.dayOfWeek.value)
                val mScale = style.rawMetaScale()
                val cScale = style.rawClockScale()
                val leapMark = if (lunarToday.isLeapMonth) "N" else ""

                rv.setOnClickPendingIntent(R.id.zone_lunar_main, openLunarPi)
                rv.setTextViewText(
                    R.id.tv_lunar_solar_top,
                    if (size == CalendarWidgetSize.LUNAR_4X2) "$wd, ${today.dayOfMonth}/${today.monthValue}/${today.year}"
                    else "$wd, ${today.dayOfMonth}/${today.monthValue}"
                )
                rv.setTextColor(R.id.tv_lunar_solar_top, secondaryInk)
                rv.setTextViewTextSize(R.id.tv_lunar_solar_top, TypedValue.COMPLEX_UNIT_SP, 11.5f * mScale)

                val heroLabel = if (size == CalendarWidgetSize.LUNAR_4X2) {
                    "${lunarToday.day}/${lunarToday.month}$leapMark ÂL"
                } else {
                    "${lunarToday.day}/${lunarToday.month}$leapMark"
                }
                rv.setTextViewText(R.id.tv_lunar_hero, heroLabel)
                rv.setTextColor(R.id.tv_lunar_hero, if (lunarToday.isSpecialDay()) goldInk else primaryInk)
                rv.setTextViewTextSize(R.id.tv_lunar_hero, TypedValue.COMPLEX_UNIT_SP, 34f * cScale)

                if (size == CalendarWidgetSize.LUNAR_2X2) {
                    rv.setTextViewText(R.id.tv_lunar_canchi, "${lunarToday.canChiDay} · ☾ ${lunarToday.moonIlluminationPercent}%")
                    rv.setTextColor(R.id.tv_lunar_canchi, secondaryInk)
                    rv.setTextViewTextSize(R.id.tv_lunar_canchi, TypedValue.COMPLEX_UNIT_SP, 11f * mScale)
                } else {
                    rv.setTextViewText(R.id.tv_lunar_year_can_chi, "Năm ${lunarToday.canChiYear}")
                    rv.setTextColor(R.id.tv_lunar_year_can_chi, mutedInk)

                    rv.setTextViewText(R.id.tv_lunar_moon, "☾ ${lunarToday.moonIlluminationPercent}% · ${lunarToday.moonPhaseName}")
                    rv.setTextColor(R.id.tv_lunar_moon, goldInk)

                    rv.setTextViewText(R.id.tv_lunar_canchi, "Ngày ${lunarToday.canChiDay} · ${if (lunarToday.isAuspiciousDay) "Hoàng đạo" else "Hắc đạo"}")
                    rv.setTextColor(R.id.tv_lunar_canchi, primaryInk)

                    rv.setTextViewText(R.id.tv_lunar_term, "Tiết ${lunarToday.solarTerm} · Xung ${lunarToday.clashChi}")
                    rv.setTextColor(R.id.tv_lunar_term, secondaryInk)
                }

                val pillBg = when {
                    isPureFloating -> R.drawable.bg_transparent_pill
                    lunarToday.isSpecialDay() && !isLight -> R.drawable.bg_lunar_pill_gold
                    isLight -> R.drawable.bg_commute_pill_light
                    else -> R.drawable.bg_commute_pill
                }
                rv.setInt(R.id.tv_lunar_event_pill, "setBackgroundResource", pillBg)
                if (size == CalendarWidgetSize.LUNAR_2X2) look.setPillPadding(context, rv, R.id.tv_lunar_event_pill, 7f, 2.5f)
                else look.setPillPadding(context, rv, R.id.tv_lunar_event_pill, 10f, 4.5f)
                rv.setTextViewText(R.id.tv_lunar_event_pill, summarySpannable)
                rv.setTextColor(R.id.tv_lunar_event_pill, primaryInk)
            }

            CalendarWidgetSize.MONTH_4X3, CalendarWidgetSize.MONTH_5X3 -> {
                val monthOffset = storage.getMonthWidgetOffset()
                val visibleMonth = YearMonth.now().plusMonths(monthOffset.toLong())
                val firstOfMonth = visibleMonth.atDay(1)
                val midLunar = LunarCalendarEngine.convertSolarToLunar(visibleMonth.atDay(15))
                val isCurrentMonth = monthOffset == 0

                val titleSuffix = if (isCurrentMonth) " · Tháng ${midLunar.month} ÂL" else " · Về hôm nay"
                rv.setTextViewText(R.id.tv_month_title, "Tháng ${visibleMonth.monthValue}/${visibleMonth.year}$titleSuffix")
                rv.setTextColor(R.id.tv_month_title, primaryInk)

                rv.setImageViewResource(R.id.btn_month_prev, if (isLight) R.drawable.ic_chevron_left_widget_dark else R.drawable.ic_chevron_left_widget)
                rv.setImageViewResource(R.id.btn_month_next, if (isLight) R.drawable.ic_chevron_right_widget_dark else R.drawable.ic_chevron_right_widget)

                val prevPi = PendingIntent.getBroadcast(
                    context, 310,
                    Intent(context, providerClass).apply { action = ACTION_MONTH_PREV },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val nextPi = PendingIntent.getBroadcast(
                    context, 311,
                    Intent(context, providerClass).apply { action = ACTION_MONTH_NEXT },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val todayPi = PendingIntent.getBroadcast(
                    context, 312,
                    Intent(context, providerClass).apply { action = ACTION_MONTH_TODAY },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.btn_month_prev, prevPi)
                rv.setOnClickPendingIntent(R.id.btn_month_next, nextPi)
                rv.setOnClickPendingIntent(R.id.tv_month_title, todayPi)
                rv.setOnClickPendingIntent(R.id.zone_month_grid, openLunarPi)

                // Weekday headers (Monday-first or Sunday-first)
                val headers = if (settings.weekStartsSunday) {
                    arrayOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
                } else {
                    arrayOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                }
                for (c in 0 until 7) {
                    rv.setTextViewText(weekdayIds[c], headers[c])
                    rv.setTextColor(weekdayIds[c], if (headers[c] == "CN") goldInk else mutedInk)
                }

                // Collect Google event dates in visible month (from live ContentResolver if permitted, else cache)
                val googleDatesInMonth: Set<LocalDate> = if (settings.googleCalendarSyncEnabled && settings.googleCalendarPullEvents) {
                    val liveList = if (GoogleCalendarSyncManager.hasCalendarPermissions(context)) {
                        val targets = GoogleCalendarSyncManager.resolveTargetCalendarIds(context, settings.safeSelectedCalendarIds())
                        GoogleCalendarSyncManager.fetchGoogleEventsForMonth(
                            context, targets, visibleMonth, settings.safeCalendarFilterKeyword()
                        )
                    } else cachedGoogle
                    liveList.map { GoogleCalendarSyncManager.toLocalDate(it) }.toSet()
                } else emptySet()

                val startOffset = if (settings.weekStartsSunday) {
                    firstOfMonth.dayOfWeek.value % 7
                } else {
                    firstOfMonth.dayOfWeek.value - 1
                }
                val daysInMonth = visibleMonth.lengthOfMonth()
                // Ẩn hàng trống cuối để các ô còn lại cao và dễ đọc hơn
                val rowsNeeded = (startOffset + daysInMonth + 6) / 7
                rowIds.forEachIndexed { r, rowId ->
                    rv.setViewVisibility(rowId, if (r + 4 < rowsNeeded) View.VISIBLE else View.GONE)
                }

                for (i in 0 until 42) {
                    val dayNum = i - startOffset + 1
                    if (dayNum in 1..daysInMonth) {
                        val d = visibleMonth.atDay(dayNum)
                        val l = LunarCalendarEngine.convertSolarToLunar(d)
                        val isToday = d == today
                        val isSpecial = l.isSpecialDay()
                        val hasLunarPersonal = lunarEvents.any { LunarCalendarEngine.matchesLunarEvent(l, it) }
                        val hasGoogleEvent = d in googleDatesInMonth ||
                            solarEvents.any { LunarCalendarEngine.matchesSolarEventOnDate(d, it) } ||
                            (settings.isSolarHolidaysShown() && LunarCalendarEngine.getVietnameseSolarHoliday(d) != null)

                        rv.setViewVisibility(cellIds[i], View.VISIBLE)
                        rv.setInt(
                            cellIds[i], "setBackgroundResource",
                            if (isToday) (if (isLight) R.drawable.bg_today_cell_light else R.drawable.bg_today_cell)
                            else R.drawable.bg_transparent_pill
                        )
                        rv.setTextViewText(solarIds[i], "$dayNum")
                        rv.setTextColor(solarIds[i], primaryInk)

                        val lText = if (l.day == 1) "1/${l.month}" else "${l.day}"
                        rv.setTextViewText(lunarIds[i], lText)
                        rv.setTextColor(lunarIds[i], if (isSpecial) goldInk else mutedInk)

                        // Dual-color dots: Warm Gold (Lunar personal event) + Cyan-Blue (Google event)
                        val dotSpannable: CharSequence = when {
                            hasLunarPersonal && hasGoogleEvent -> SpannableString("● ●").apply {
                                setSpan(ForegroundColorSpan(goldInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                setSpan(ForegroundColorSpan(googleBlueInk), 2, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            hasLunarPersonal -> SpannableString("●").apply {
                                setSpan(ForegroundColorSpan(goldInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            hasGoogleEvent -> SpannableString("●").apply {
                                setSpan(ForegroundColorSpan(googleBlueInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            else -> ""
                        }
                        rv.setTextViewText(dotIds[i], dotSpannable)
                    } else {
                        rv.setViewVisibility(cellIds[i], View.INVISIBLE)
                    }
                }

                // Bottom upcoming event summary bar (on 5x3 by default, toggleable in Studio)
                val showSummary = size == CalendarWidgetSize.MONTH_5X3 && style.isMonthSummaryShown()
                rv.setViewVisibility(R.id.tv_month_summary, if (showSummary) View.VISIBLE else View.GONE)
                if (showSummary) {
                    val sumBg = when {
                        isPureFloating -> R.drawable.bg_transparent_pill
                        isLight -> R.drawable.bg_commute_pill_light
                        else -> R.drawable.bg_commute_pill
                    }
                    rv.setInt(R.id.tv_month_summary, "setBackgroundResource", sumBg)
                    look.setPillPadding(context, rv, R.id.tv_month_summary, 9f, 3.5f)
                    rv.setTextViewText(R.id.tv_month_summary, summarySpannable)
                    rv.setTextColor(R.id.tv_month_summary, primaryInk)
                    rv.setOnClickPendingIntent(R.id.tv_month_summary, openLunarPi)
                }
            }
        }

        return rv
    }

    private fun buildNearestSummary(
        today: LocalDate,
        lunarToday: com.soluna.weather.data.model.LunarDate,
        upcomingLunar: com.soluna.weather.data.model.UpcomingLunarEvent?,
        upcomingSolar: com.soluna.weather.data.model.UpcomingSolarEvent?,
        googleEvents: List<com.soluna.weather.data.calendar.GoogleUpcomingCalendarItem>,
        showSolarHolidays: Boolean,
        goldInk: Int,
        blueInk: Int,
        primaryInk: Int
    ): CharSequence {
        val nowMillis = System.currentTimeMillis()
        // Sự kiện cả ngày lưu mốc 0h UTC (7h sáng giờ Việt Nam), so theo ngày để không bị coi là đã qua
        val nextGoogle = googleEvents.firstOrNull {
            if (it.isAllDay) !GoogleCalendarSyncManager.toLocalDate(it).isBefore(today)
            else it.startMillis >= nowMillis - 3600_000L
        }
        val googleDays = nextGoogle?.let {
            val gDate = GoogleCalendarSyncManager.toLocalDate(it)
            ChronoUnit.DAYS.between(today, gDate).toInt().coerceAtLeast(0)
        }
        val lunarDays = upcomingLunar?.daysRemaining ?: Int.MAX_VALUE
        val solarDays = upcomingSolar?.daysRemaining ?: Int.MAX_VALUE
        val gDays = googleDays ?: Int.MAX_VALUE
        val minDays = minOf(lunarDays, solarDays, gDays)

        val solarHolidayToday = if (showSolarHolidays) LunarCalendarEngine.getVietnameseSolarHoliday(today) else null

        return when {
            minDays != Int.MAX_VALUE && solarDays == minDays && upcomingSolar != null -> {
                val prefix = if (upcomingSolar.daysRemaining == 0) "Hôm nay (${upcomingSolar.event.timeLabel()})" else "Còn ${upcomingSolar.daysRemaining} ngày"
                val txt = "● $prefix · ${upcomingSolar.event.title}"
                SpannableString(txt).apply {
                    setSpan(ForegroundColorSpan(blueInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(primaryInk), 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            minDays != Int.MAX_VALUE && gDays == minDays && nextGoogle != null -> {
                val timeLbl = GoogleCalendarSyncManager.formatEventTimeShort(nextGoogle)
                val txt = "● $timeLbl · ${nextGoogle.title}"
                SpannableString(txt).apply {
                    setSpan(ForegroundColorSpan(blueInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(primaryInk), 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            minDays != Int.MAX_VALUE && upcomingLunar != null -> {
                val prefix = if (upcomingLunar.daysRemaining == 0) "Hôm nay" else "Còn ${upcomingLunar.daysRemaining} ngày"
                val txt = "● $prefix · ${upcomingLunar.event.title} (${upcomingLunar.event.lunarDay}/${upcomingLunar.event.lunarMonth} ÂL)"
                SpannableString(txt).apply {
                    setSpan(ForegroundColorSpan(goldInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(primaryInk), 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            solarHolidayToday != null -> {
                val txt = "● Hôm nay: $solarHolidayToday"
                SpannableString(txt).apply {
                    setSpan(ForegroundColorSpan(blueInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            lunarToday.holidayName != null -> {
                val txt = "● Hôm nay: ${lunarToday.holidayName}"
                SpannableString(txt).apply {
                    setSpan(ForegroundColorSpan(goldInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            else -> {
                val txt = "● Tiết ${lunarToday.solarTerm} · ${lunarToday.moonPhaseName}"
                SpannableString(txt).apply {
                    setSpan(ForegroundColorSpan(goldInk), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
    }
}
