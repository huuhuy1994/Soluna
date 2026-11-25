package com.soluna.weather.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.soluna.weather.data.calendar.GoogleUpcomingCalendarItem
import com.soluna.weather.data.model.SolunaBackupPayload
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot

class SolunaStorage(context: Context) {

    private val prefs = context.getSharedPreferences("soluna_prefs_v1", Context.MODE_PRIVATE)
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun loadSettings(): SolunaSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return SolunaSettings()
        return runCatching { gson.fromJson(raw, SolunaSettings::class.java) }
            .getOrDefault(SolunaSettings())
    }

    fun saveSettings(settings: SolunaSettings) {
        prefs.edit().putString(KEY_SETTINGS, gson.toJson(settings)).apply()
    }

    fun loadCachedWeather(locationId: String): WeatherSnapshot? {
        val raw = prefs.getString("$KEY_CACHE_PREFIX$locationId", null) ?: return null
        return runCatching { gson.fromJson(raw, WeatherSnapshot::class.java) }.getOrNull()
    }

    fun saveCachedWeather(snapshot: WeatherSnapshot) {
        prefs.edit()
            .putString("$KEY_CACHE_PREFIX${snapshot.location.id}", gson.toJson(snapshot))
            .putString(KEY_LAST_ACTIVE_CACHE, gson.toJson(snapshot))
            .apply()
    }

    fun loadLastActiveWeather(): WeatherSnapshot? {
        val raw = prefs.getString(KEY_LAST_ACTIVE_CACHE, null) ?: return null
        return runCatching { gson.fromJson(raw, WeatherSnapshot::class.java) }.getOrNull()
    }

    fun saveCachedGoogleEvents(events: List<GoogleUpcomingCalendarItem>) {
        prefs.edit().putString(KEY_GOOGLE_EVENTS, gson.toJson(events)).apply()
    }

    fun loadCachedGoogleEvents(): List<GoogleUpcomingCalendarItem> {
        val raw = prefs.getString(KEY_GOOGLE_EVENTS, null) ?: return emptyList()
        val type = object : TypeToken<List<GoogleUpcomingCalendarItem>>() {}.type
        return runCatching { gson.fromJson<List<GoogleUpcomingCalendarItem>>(raw, type) }
            .getOrNull()
            .orEmpty()
    }

    fun getMonthWidgetOffset(): Int = prefs.getInt(KEY_MONTH_OFFSET, 0)

    fun setMonthWidgetOffset(offset: Int) {
        prefs.edit().putInt(KEY_MONTH_OFFSET, offset.coerceIn(-24, 24)).apply()
    }

    fun exportBackupJson(): String {
        val payload = SolunaBackupPayload(
            version = 13,
            exportedAtMillis = System.currentTimeMillis(),
            settings = loadSettings()
        )
        return gson.toJson(payload)
    }

    fun importBackupJson(json: String): Result<SolunaSettings> {
        return runCatching {
            val payload = gson.fromJson(json, SolunaBackupPayload::class.java)
                ?: throw IllegalArgumentException("Dữ liệu sao lưu không hợp lệ")
            saveSettings(payload.settings)
            payload.settings
        }
    }

    fun getLastAlertTimestamp(): Long = prefs.getLong(KEY_LAST_ALERT_TS, 0L)

    fun setLastAlertTimestamp(ts: Long) {
        prefs.edit().putLong(KEY_LAST_ALERT_TS, ts).apply()
    }

    fun getLastMorningBriefDate(): String = prefs.getString(KEY_LAST_BRIEF_DATE, "") ?: ""

    fun setLastMorningBriefDate(isoDate: String) {
        prefs.edit().putString(KEY_LAST_BRIEF_DATE, isoDate).apply()
    }

    companion object {
        private const val KEY_SETTINGS = "soluna_settings"
        private const val KEY_CACHE_PREFIX = "weather_cache_"
        private const val KEY_LAST_ACTIVE_CACHE = "weather_last_active"
        private const val KEY_GOOGLE_EVENTS = "google_events_cache"
        private const val KEY_MONTH_OFFSET = "month_widget_offset"
        private const val KEY_LAST_ALERT_TS = "last_alert_ts"
        private const val KEY_LAST_BRIEF_DATE = "last_brief_date"
    }
}
