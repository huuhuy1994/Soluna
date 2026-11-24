package com.soluna.weather.data.model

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
    PURE_FLOATING("pure_floating", "Không nền 0%")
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

data class WidgetStyleConfig(
    val glassOpacity: Float = 0.74f,
    val blurRadius: Int = 18,
    val cornerRadiusDp: Int = 28,
    val useWallpaperGlass: Boolean = false,
    val glassSurfaceMode: GlassSurfaceMode? = GlassSurfaceMode.SMOKED,
    val glassTintTone: GlassTintTone? = GlassTintTone.NEUTRAL,
    val clockFontStyle: ClockFontStyle? = ClockFontStyle.MEDIUM,
    val showGlassBorder: Boolean = false,
    val showForecastHeader: Boolean? = true,
    val autoAdaptiveGlass: Boolean = false,
    val forecastMode: WidgetForecastMode? = WidgetForecastMode.HOURLY,
    val use24HourClock: Boolean? = true,
    val textShadowStrength: Float = 0.65f,
    val showLunarDate: Boolean = true,
    val showAqiBadge: Boolean = true,
    val showYesterdayDiff: Boolean = true,
    val showCommuteBanner: Boolean = true,
    val showUvIndex: Boolean = true,
    val fontScale: Float = 1.0f
) {
    fun safeOpacity(): Float = if (glassOpacity <= 0.05f) 0.74f else glassOpacity.coerceIn(0.28f, 0.96f)
    fun safeCornerDp(): Int = if (cornerRadiusDp <= 0) 28 else cornerRadiusDp.coerceIn(14, 34)
    fun safeFontScale(): Float = if (fontScale <= 0.1f) 1.0f else fontScale.coerceIn(0.85f, 1.20f)
    fun safeShadow(): Float = textShadowStrength.coerceIn(0f, 1f)
    fun shadowStrength(): Float = safeShadow()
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
    val liveAtmosphereEnabled: Boolean? = true,
    val windUnitMs: Boolean = false,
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
    )
) {
    fun safeLocations(): List<SavedLocation> = savedLocations?.takeIf { it.isNotEmpty() } ?: listOf(
        SavedLocation("hanoi_default", "Hà Nội", "Việt Nam", 21.0285, 105.8542)
    )

    fun currentLocation(): SavedLocation {
        val list = safeLocations()
        return list[activeLocationIndex.coerceIn(0, list.lastIndex)]
    }

    fun isCommuteEnabled(): Boolean = commuteEnabled != false
    fun isLiveAtmosphereEnabled(): Boolean = liveAtmosphereEnabled != false
    fun safeBriefHour(): Int = (morningBriefHour ?: 6).coerceIn(0, 23)
    fun safeBriefMinute(): Int = (morningBriefMinute ?: 45).coerceIn(0, 59)
    fun safeClockPackage(): String = preferredClockPackage.orEmpty()
    fun safeWaqiToken(): String = waqiToken.orEmpty()
    fun safeIconVariant(): AppIconVariant = iconVariant ?: AppIconVariant.DEFAULT
    fun safeWidgetStyle(): WidgetStyleConfig = widgetStyle ?: WidgetStyleConfig()
    fun safeLunarEvents(): List<LunarEvent> = lunarEvents.orEmpty()
}

data class SolunaBackupPayload(
    val version: Int = 6,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: SolunaSettings
)
