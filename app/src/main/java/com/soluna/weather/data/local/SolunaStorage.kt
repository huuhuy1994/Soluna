package com.soluna.weather.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.soluna.weather.data.calendar.GoogleCalendarSyncManager
import com.soluna.weather.data.calendar.GoogleUpcomingCalendarItem
import com.soluna.weather.data.model.SolunaBackupPayload
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot

class SolunaStorage(context: Context) {

    private val prefs = context.getSharedPreferences("soluna_prefs_v1", Context.MODE_PRIVATE)
    private val gson: Gson = sharedGson

    fun loadSettings(): SolunaSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return SolunaSettings()
        // Gson có thể trả về null với chuỗi "null", nên phải kiểm tra trước khi dùng.
        return runCatching { gson.fromJson(raw, SolunaSettings::class.java) }.getOrNull() ?: SolunaSettings()
    }

    fun saveSettings(settings: SolunaSettings) {
        prefs.edit().putString(KEY_SETTINGS, gson.toJson(settings)).apply()
    }

    fun loadCachedWeather(locationId: String): WeatherSnapshot? {
        val raw = prefs.getString("$KEY_CACHE_PREFIX$locationId", null) ?: return null
        return runCatching { gson.fromJson(raw, WeatherSnapshot::class.java) }.getOrNull()?.takeIf(::isUsable)
    }

    fun saveCachedWeather(snapshot: WeatherSnapshot) {
        prefs.edit()
            .putString("$KEY_CACHE_PREFIX${snapshot.location.id}", gson.toJson(snapshot))
            .apply()
    }

    fun removeCachedWeather(locationId: String) {
        prefs.edit().remove("$KEY_CACHE_PREFIX$locationId").apply()
    }

    /** Gson bỏ qua kiểm tra null của Kotlin; dữ liệu hỏng sẽ gây crash ở nơi khác nếu không lọc tại đây. */
    @Suppress("SENSELESS_COMPARISON", "USELESS_ELVIS")
    private fun isUsable(s: WeatherSnapshot): Boolean =
        s.location != null && s.airQuality != null && s.hourly48h != null && s.daily7d != null &&
            s.sunriseIso != null && s.sunsetIso != null

    fun saveCachedGoogleEvents(events: List<GoogleUpcomingCalendarItem>) {
        prefs.edit().putString(KEY_GOOGLE_EVENTS, gson.toJson(events)).apply()
    }

    fun loadCachedGoogleEvents(): List<GoogleUpcomingCalendarItem> {
        val raw = prefs.getString(KEY_GOOGLE_EVENTS, null) ?: return emptyList()
        val type = object : TypeToken<List<GoogleUpcomingCalendarItem>>() {}.type
        return runCatching { gson.fromJson<List<GoogleUpcomingCalendarItem>>(raw, type) }
            .getOrNull()
            .orEmpty()
            .let(GoogleCalendarSyncManager::tidy)
    }

    fun getMonthWidgetOffset(): Int = prefs.getInt(KEY_MONTH_OFFSET, 0)

    fun setMonthWidgetOffset(offset: Int) {
        prefs.edit().putInt(KEY_MONTH_OFFSET, offset.coerceIn(-24, 24)).apply()
    }

    fun exportBackupJson(): String {
        val payload = SolunaBackupPayload(
            exportedAtMillis = System.currentTimeMillis(),
            settings = loadSettings()
        )
        return gson.toJson(payload)
    }

    fun importBackupJson(json: String): Result<SolunaSettings> = runCatching {
        val payload = gson.fromJson(json, SolunaBackupPayload::class.java)
        val restored = payload?.settings ?: throw IllegalArgumentException("Tệp này không phải bản sao lưu Soluna")
        saveSettings(restored)
        restored
    }

    fun getLastAlertTimestamp(kind: String): Long = prefs.getLong("${KEY_LAST_ALERT_TS}_$kind", 0L)

    fun setLastAlertTimestamp(kind: String, ts: Long) {
        prefs.edit().putLong("${KEY_LAST_ALERT_TS}_$kind", ts).apply()
    }

    fun getLastReminderDate(): String = prefs.getString(KEY_LAST_REMINDER_DATE, "") ?: ""

    fun setLastReminderDate(isoDate: String) {
        prefs.edit().putString(KEY_LAST_REMINDER_DATE, isoDate).apply()
    }

    fun getLastMorningBriefDate(): String = prefs.getString(KEY_LAST_BRIEF_DATE, "") ?: ""

    fun setLastMorningBriefDate(isoDate: String) {
        prefs.edit().putString(KEY_LAST_BRIEF_DATE, isoDate).apply()
    }

    companion object {
        private val sharedGson: Gson = GsonBuilder().create()
        private const val KEY_LAST_REMINDER_DATE = "last_reminder_date"
        private const val KEY_SETTINGS = "soluna_settings"
        private const val KEY_CACHE_PREFIX = "weather_cache_"
        private const val KEY_GOOGLE_EVENTS = "google_events_cache"
        private const val KEY_MONTH_OFFSET = "month_widget_offset"
        private const val KEY_LAST_ALERT_TS = "last_alert_ts"
        private const val KEY_LAST_BRIEF_DATE = "last_brief_date"
    }
}
