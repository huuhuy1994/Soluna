package com.soluna.weather.data.model

import kotlin.math.max

enum class AppIconVariant(val id: String, val label: String) {
    DEFAULT("default", "Liquid Azure (Mặc định)"),
    DARK("dark", "Obsidian Glass (Tối)"),
    FROSTED("frosted", "Frosted Pearl (Kính mờ)")
}

enum class GlassSurfaceMode(val id: String, val label: String) {
    SMOKED("smoked", "Kính khói"),
    ATMOSPHERIC("atmospheric", "Khí quyển"),
    FROSTED_LIGHT("frosted_light", "Kính sáng"),
    CRYSTAL("crystal", "Kính trong"),
    /** Có từ bản 1.x. Từ 2.1 "Kính trong" đã trong hẳn nên hai kiểu là một; giữ lại để đọc được cài đặt cũ. */
    PURE_FLOATING("pure_floating", "Kính trong");

    /** Không có lớp nền nào, nhìn thẳng xuống hình nền. */
    val isClear: Boolean get() = this == CRYSTAL || this == PURE_FLOATING
}

enum class WidgetInk(val id: String, val label: String) {
    AUTO("auto", "Tự động"),
    WHITE("white", "Trắng"),
    BLACK("black", "Đen")
}

enum class GlassTintTone(val id: String, val label: String) {
    NEUTRAL("neutral", "Trung tính"),
    WARM("warm", "Ấm dịu"),
    COOL("cool", "Mát lạnh")
}

enum class ClockFontStyle(val id: String, val label: String) {
    LIGHT("light", "Thanh mảnh"),
    MEDIUM("medium", "Hiện đại"),
    BOLD("bold", "Đậm khối")
}

enum class WidgetForecastMode(val id: String, val label: String) {
    HOURLY("hourly", "Theo giờ"),
    DAILY("daily", "Theo ngày")
}

data class BalancedWidgetMetrics(
    val clockScale: Float,
    val weatherScale: Float,
    val metaScale: Float,
    val forecastScale: Float,
    val tierGapDp: Int
)

data class WidgetStyleConfig(
    val glassOpacity: Float = 0.74f,
    val blurRadius: Int = 18,
    val cornerRadiusDp: Int = 28,
    val useWallpaperGlass: Boolean = false,
    val glassSurfaceMode: GlassSurfaceMode? = GlassSurfaceMode.SMOKED,
    val glassTintTone: GlassTintTone? = GlassTintTone.NEUTRAL,
    val clockFontStyle: ClockFontStyle? = ClockFontStyle.MEDIUM,
    val showGlassBorder: Boolean = false,
    val showForecastDock: Boolean? = true,
    val showForecastHeader: Boolean? = true,
    val showMonthBottomSummary: Boolean? = true,
    val autoAdaptiveGlass: Boolean = false,
    val forecastMode: WidgetForecastMode? = WidgetForecastMode.HOURLY,
    val use24HourClock: Boolean? = true,
    val textShadowStrength: Float = 0.65f,
    val showLunarDate: Boolean = true,
    val showAqiBadge: Boolean = true,
    val showYesterdayDiff: Boolean = true,
    val showCommuteBanner: Boolean = true,
    val showUvIndex: Boolean = true,
    val fontScale: Float = 1.0f,
    val clockGroupScale: Float? = null,
    val weatherGroupScale: Float? = null,
    val metaGroupScale: Float? = null,
    val forecastGroupScale: Float? = null,
    /** Lớp phủ thêm cho kính trong. Mặc định 0: trong hẳn. */
    val crystalTint: Float? = null,
    /** Màu chữ khi dùng kính trong, vì chữ nằm thẳng trên hình nền. */
    val clearInk: WidgetInk? = null
) {
    fun safeCrystalTint(): Float = (crystalTint ?: 0f).coerceIn(0f, 0.6f)
    fun safeClearInk(): WidgetInk = clearInk ?: WidgetInk.AUTO
    fun safeOpacity(): Float = if (glassOpacity <= 0.05f) 0.74f else glassOpacity.coerceIn(0.28f, 0.96f)
    fun safeCornerDp(): Int = if (cornerRadiusDp <= 0) 28 else cornerRadiusDp.coerceIn(14, 34)
    fun safeBaseScale(): Float = if (fontScale <= 0.1f) 1.0f else fontScale.coerceIn(0.85f, 1.15f)
    fun safeShadow(): Float = textShadowStrength.coerceIn(0f, 1f)
    fun shadowStrength(): Float = safeShadow()
    fun isForecastDockShown(): Boolean = showForecastDock != false
    fun isMonthSummaryShown(): Boolean = showMonthBottomSummary != false

    fun rawClockScale(): Float = (clockGroupScale ?: safeBaseScale()).coerceIn(0.85f, 1.15f)
    fun rawWeatherScale(): Float = (weatherGroupScale ?: safeBaseScale()).coerceIn(0.85f, 1.15f)
    fun rawMetaScale(): Float = (metaGroupScale ?: safeBaseScale()).coerceIn(0.85f, 1.15f)
    fun rawForecastScale(): Float = (forecastGroupScale ?: safeBaseScale()).coerceIn(0.85f, 1.15f)

    fun computeBalancedMetrics(isMultiTierGrid: Boolean, hasCommute: Boolean, hasForecast: Boolean): BalancedWidgetMetrics {
        var cS = rawClockScale()
        var wS = rawWeatherScale()
        var mS = rawMetaScale()
        var fS = rawForecastScale()

        val horizPressure = ((cS - 1.0f).coerceAtLeast(0f) * 0.55f) +
            ((mS - 1.0f).coerceAtLeast(0f) * 0.45f) +
            ((wS - 1.0f).coerceAtLeast(0f) * 0.60f)
        if (horizPressure > 0.16f) {
            val excess = (horizPressure - 0.16f) * 0.72f
            cS = (cS - excess * 0.45f).coerceAtLeast(0.85f)
            wS = (wS - excess * 0.55f).coerceAtLeast(0.85f)
        }

        var estHeightDp = 20f + (78f * max(cS * 0.85f, wS * 0.90f)) + (24f * mS)
        if (isMultiTierGrid) {
            if (hasCommute) estHeightDp += 36f * mS
            if (hasForecast) estHeightDp += 108f * fS
        }

        val maxBudgetDp = if (isMultiTierGrid) 252f else 156f
        var gapDp = 6

        if (estHeightDp > maxBudgetDp) {
            val overflowRatio = maxBudgetDp / estHeightDp
            gapDp = if (estHeightDp > maxBudgetDp * 1.08f) 2 else 4
            cS = (cS * overflowRatio).coerceAtLeast(0.85f)
            wS = (wS * overflowRatio).coerceAtLeast(0.85f)
            mS = (mS * (0.5f + 0.5f * overflowRatio)).coerceAtLeast(0.85f)
            fS = (fS * overflowRatio).coerceAtLeast(0.85f)
        }

        return BalancedWidgetMetrics(
            clockScale = cS,
            weatherScale = wS,
            metaScale = mS,
            forecastScale = fS,
            tierGapDp = gapDp
        )
    }
}

data class SolunaSettings(
    val savedLocations: List<SavedLocation>? = listOf(
        SavedLocation(
            id = "hanoi_default",
            name = "Hà Nội",
            adminArea = "Việt Nam",
            latitude = 21.0285,
            longitude = 105.8542,
            isGps = false
        )
    ),
    val activeLocationIndex: Int = 0,
    val useGpsLocation: Boolean = true,
    val commuteEnabled: Boolean? = true,
    val morningCommuteHour: Int = 7,
    val morningCommuteMinute: Int = 30,
    val eveningCommuteHour: Int = 17,
    val eveningCommuteMinute: Int = 30,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 23,
    val quietStartMinute: Int = 0,
    val quietEndHour: Int = 5,
    val quietEndMinute: Int = 0,
    val earlyRainAqiAlerts: Boolean = true,
    val rainAlertThreshold: Int = 65,
    val aqiAlertThreshold: Int = 150,
    val coldDropThreshold: Int = 5,
    val morningBriefEnabled: Boolean = false,
    val morningBriefHour: Int? = 6,
    val morningBriefMinute: Int? = 45,
    val statusBarTempEnabled: Boolean = false,
    val eventReminderEnabled: Boolean? = true,
    val eventReminderHour: Int? = 7,
    val eventReminderMinute: Int? = 0,
    val fullMoonReminderEnabled: Boolean? = false,
    val gpsPromptDismissed: Boolean? = false,
    val liveAtmosphereEnabled: Boolean? = true,
    val windUnitMs: Boolean = false,
    val weekStartsSunday: Boolean = false,
    val showVietnameseSolarHolidays: Boolean? = true,
    val googleCalendarSyncEnabled: Boolean = false,
    val googleCalendarPushLunar: Boolean = true,
    val googleCalendarPushSolar: Boolean? = true,
    val googleCalendarPullEvents: Boolean = true,
    val googleCalendarId: Long = 1L,
    val selectedGoogleCalendarIds: List<Long>? = null,
    val googleCalendarFilterKeyword: String? = "",
    val preferredClockPackage: String? = "",
    val waqiToken: String? = "",
    val refreshIntervalMinutes: Int = 30,
    val iconVariant: AppIconVariant? = AppIconVariant.DEFAULT,
    val widgetStyle: WidgetStyleConfig? = WidgetStyleConfig(),
    val lunarEvents: List<LunarEvent>? = listOf(
        LunarEvent(
            id = "sample_tet",
            title = "Tết Nguyên Đán",
            lunarDay = 1,
            lunarMonth = 1,
            remindDaysBefore = 3,
            note = "Chúc mừng năm mới"
        )
    ),
    val solarEvents: List<SolarEvent>? = emptyList()
) {
    fun safeLocations(): List<SavedLocation> = savedLocations?.takeIf { it.isNotEmpty() } ?: listOf(
        SavedLocation("hanoi_default", "Hà Nội", "Việt Nam", 21.0285, 105.8542)
    )

    fun currentLocation(): SavedLocation {
        val list = safeLocations()
        return list[activeLocationIndex.coerceIn(0, list.lastIndex)]
    }

    fun isCommuteEnabled(): Boolean = commuteEnabled != false
    fun isPushSolarEnabled(): Boolean = googleCalendarPushSolar != false
    fun isSolarHolidaysShown(): Boolean = showVietnameseSolarHolidays != false
    fun safeGoogleCalendarId(): Long = if (googleCalendarId <= 0L) 1L else googleCalendarId
    fun safeSelectedCalendarIds(): List<Long> =
        selectedGoogleCalendarIds?.filter { it > 0L }?.takeIf { it.isNotEmpty() } ?: listOf(safeGoogleCalendarId())
    fun safeCalendarFilterKeyword(): String = googleCalendarFilterKeyword.orEmpty()
    fun isLiveAtmosphereEnabled(): Boolean = liveAtmosphereEnabled != false
    fun safeBriefHour(): Int = (morningBriefHour ?: 6).coerceIn(0, 23)
    fun safeBriefMinute(): Int = (morningBriefMinute ?: 45).coerceIn(0, 59)
    fun isEventReminderEnabled(): Boolean = eventReminderEnabled != false
    fun isFullMoonReminderEnabled(): Boolean = fullMoonReminderEnabled == true
    fun safeReminderHour(): Int = (eventReminderHour ?: 7).coerceIn(0, 23)
    fun safeReminderMinute(): Int = (eventReminderMinute ?: 0).coerceIn(0, 59)
    fun isGpsPromptDismissed(): Boolean = gpsPromptDismissed == true
    fun hasGpsLocation(): Boolean = safeLocations().any { it.isGps }
    fun safeActiveIndex(): Int = activeLocationIndex.coerceIn(0, safeLocations().lastIndex)
    fun safeClockPackage(): String = preferredClockPackage.orEmpty()
    fun safeWaqiToken(): String = waqiToken.orEmpty()
    fun safeIconVariant(): AppIconVariant = iconVariant ?: AppIconVariant.DEFAULT
    fun safeWidgetStyle(): WidgetStyleConfig = widgetStyle ?: WidgetStyleConfig()
    fun safeLunarEvents(): List<LunarEvent> = lunarEvents.orEmpty()
    fun safeSolarEvents(): List<SolarEvent> = solarEvents.orEmpty()

    /** Ghép thay đổi từ lần đồng bộ theo id, để không ghi đè sự kiện vừa thêm hoặc xoá trong lúc đồng bộ. */
    fun mergeSolarEvents(changed: List<SolarEvent>): SolunaSettings {
        val byId = changed.associateBy { it.id }
        return copy(solarEvents = safeSolarEvents().map { byId[it.id] ?: it })
    }
}

data class SolunaBackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: SolunaSettings? = null
) {
    companion object {
        const val CURRENT_VERSION = 20
    }
}
