package com.soluna.weather.data.model

enum class AppIconVariant(val id: String, val label: String) {
    DEFAULT("default", "Liquid Azure (Mặc định)"),
    DARK("dark", "Obsidian Glass (Tối)"),
    FROSTED("frosted", "Frosted Pearl (Kính mờ)")
}

data class WidgetStyleConfig(
    val glassOpacity: Float = 0.72f,
    val blurRadius: Int = 18,
    val cornerRadiusDp: Int = 26,
    val useWallpaperGlass: Boolean = false,
    val showLunarDate: Boolean = true,
    val showAqiBadge: Boolean = true,
    val showYesterdayDiff: Boolean = true,
    val showCommuteBanner: Boolean = true,
    val showUvIndex: Boolean = true,
    val fontScale: Float = 1.0f
)

data class SolunaSettings(
    val savedLocations: List<SavedLocation> = listOf(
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
    val morningCommuteHour: Int = 7,
    val morningCommuteMinute: Int = 30,
    val eveningCommuteHour: Int = 17,
    val eveningCommuteMinute: Int = 30,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 5,
    val earlyRainAqiAlerts: Boolean = true,
    val statusBarTempEnabled: Boolean = false,
    val waqiToken: String = "",
    val refreshIntervalMinutes: Int = 30,
    val iconVariant: AppIconVariant = AppIconVariant.DEFAULT,
    val widgetStyle: WidgetStyleConfig = WidgetStyleConfig(),
    val lunarEvents: List<LunarEvent> = listOf(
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
    fun currentLocation(): SavedLocation {
        if (savedLocations.isEmpty()) {
            return SavedLocation("hanoi_default", "Hà Nội", "Việt Nam", 21.0285, 105.8542)
        }
        return savedLocations[activeLocationIndex.coerceIn(0, savedLocations.lastIndex)]
    }
}

data class SolunaBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: SolunaSettings
)
