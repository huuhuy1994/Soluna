package com.soluna.weather.worker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.soluna.weather.MainActivity
import com.soluna.weather.R
import com.soluna.weather.data.local.SolunaStorage
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import com.soluna.weather.domain.shownSolarEvents
import com.soluna.weather.widget.WidgetRenderer
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

object NotificationHelper {

    private const val CHANNEL_ALERTS = "soluna_alerts"
    private const val CHANNEL_BRIEF = "soluna_morning_brief"
    private const val CHANNEL_STATUS_BAR = "soluna_status_temp"
    private const val CHANNEL_REMINDER = "soluna_event_reminder"
    private const val NOTIF_ID_ALERT = 1001
    private const val NOTIF_ID_STATUS_BAR = 1002
    private const val NOTIF_ID_BRIEF = 1003
    private const val NOTIF_ID_REMINDER = 1004

    private const val HOUR_MS = 3600 * 1000L

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        fun channel(id: String, name: String, importance: Int, desc: String) =
            NotificationChannel(id, name, importance).apply { description = desc }

        nm.createNotificationChannels(
            listOf(
                channel(
                    CHANNEL_ALERTS, "Cảnh báo mưa và không khí", NotificationManager.IMPORTANCE_DEFAULT,
                    "Báo trước khi sắp mưa to, trở lạnh nhanh hoặc không khí xấu"
                ),
                channel(
                    CHANNEL_REMINDER, "Nhắc sự kiện Âm và Dương lịch", NotificationManager.IMPORTANCE_DEFAULT,
                    "Nhắc ngày giỗ, sinh nhật, Rằm và mùng 1"
                ),
                channel(
                    CHANNEL_BRIEF, "Bản tin buổi sáng", NotificationManager.IMPORTANCE_DEFAULT,
                    "Tóm tắt thời tiết và lịch, mỗi sáng một lần"
                ),
                channel(
                    CHANNEL_STATUS_BAR, "Nhiệt độ trên thanh trạng thái", NotificationManager.IMPORTANCE_LOW,
                    "Hiện nhiệt độ hiện tại ngay trên thanh trạng thái"
                ).apply { setShowBadge(false) }
            )
        )
    }

    private fun canPost(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun openApp(context: Context, requestCode: Int, tab: Int): PendingIntent = PendingIntent.getActivity(
        context, requestCode,
        Intent(context, MainActivity::class.java)
            .putExtra(WidgetRenderer.EXTRA_OPEN_TAB, tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** Mọi nơi gọi đều đã qua [canPost]. */
    @SuppressLint("MissingPermission")
    private fun post(context: Context, id: Int, notification: Notification) {
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /**
     * Nhắc đúng số ngày đã đặt và nhắc lại vào chính ngày đó.
     * Trước đây mục "Nhắc trước N ngày" chỉ đổi chữ trên widget, không có thông báo nào được gửi.
     *
     * [catchUp]: gọi ngoài giờ hẹn để nhắc bù, vì mốc hẹn sẽ mất nếu máy đang tắt đúng lúc đó.
     */
    fun evaluateEventReminders(
        context: Context,
        settings: SolunaSettings,
        storage: SolunaStorage,
        catchUp: Boolean = false
    ) {
        if (!settings.isEventReminderEnabled() && !settings.isFullMoonReminderEnabled()) return
        if (!canPost(context)) return
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        if (storage.getLastReminderDate() == today.toString()) return
        if (catchUp) {
            val due = settings.safeReminderHour() * 60 + settings.safeReminderMinute()
            if (now.hour * 60 + now.minute < due || WeatherAnalyzer.isQuietHoursNow(settings, now)) return
        }

        val lines = mutableListOf<Pair<Int, String>>()
        if (settings.isEventReminderEnabled()) {
            LunarCalendarEngine.findUpcomingLunarEvents(today, settings.safeLunarEvents(), 7).forEach { up ->
                if (up.daysRemaining == 0 || up.daysRemaining == up.event.remindDaysBefore) {
                    lines += up.daysRemaining to "${up.event.title} (${up.event.lunarDay}/${up.event.lunarMonth} ÂL)"
                }
            }
            LunarCalendarEngine.findUpcomingSolarEvents(today, settings.shownSolarEvents(), 7).forEach { up ->
                if (up.daysRemaining == 0 || up.daysRemaining == up.event.remindDaysBefore) {
                    val time = if (up.event.isAllDay) "" else " lúc ${up.event.timeLabel()}"
                    lines += up.daysRemaining to "${up.event.title}$time (${up.targetDate.dayOfMonth}/${up.targetDate.monthValue})"
                }
            }
        }
        if (settings.isFullMoonReminderEnabled()) {
            val tomorrow = LunarCalendarEngine.convertSolarToLunar(today.plusDays(1))
            when (tomorrow.day) {
                1 -> lines += 1 to "Mùng 1 tháng ${tomorrow.monthName()} Âm lịch"
                15 -> lines += 1 to "Rằm tháng ${tomorrow.monthName()} Âm lịch"
            }
        }
        // Hôm nay đã xét xong, kể cả khi không có gì để nhắc: sự kiện vừa thêm lúc tối không cần báo lại ngay
        storage.setLastReminderDate(today.toString())
        if (lines.isEmpty()) return

        val sorted = lines.distinct().sortedBy { it.first }.map { (days, text) ->
            when (days) {
                0 -> "Hôm nay: $text"
                1 -> "Ngày mai: $text"
                else -> "Còn $days ngày: $text"
            }
        }
        val style = NotificationCompat.InboxStyle()
        sorted.take(6).forEach { style.addLine(it) }
        val notif = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_qs_soluna)
            .setContentTitle(if (sorted.size == 1) sorted.first() else "${sorted.size} sự kiện sắp tới")
            .setContentText(if (sorted.size == 1) "Chạm để xem trên lịch" else sorted.first())
            .setStyle(if (sorted.size == 1) null else style)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, 4, 1))
            .build()
        post(context, NOTIF_ID_REMINDER, notif)
    }

    fun evaluateMorningBrief(
        context: Context,
        snapshot: WeatherSnapshot,
        settings: SolunaSettings,
        storage: SolunaStorage
    ) {
        if (!settings.morningBriefEnabled || !canPost(context)) return
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        val todayIso = today.toString()
        if (storage.getLastMorningBriefDate() == todayIso) return

        val nowMin = now.hour * 60 + now.minute
        val targetMin = settings.safeBriefHour() * 60 + settings.safeBriefMinute()
        if (nowMin < targetMin || nowMin > targetMin + 180) return

        val lunar = LunarCalendarEngine.convertSolarToLunar(today)
        val upcomingLunar = LunarCalendarEngine.findUpcomingLunarEvents(today, settings.safeLunarEvents(), 3).firstOrNull()
        val upcomingSolar = LunarCalendarEngine.findUpcomingSolarEvents(today, settings.shownSolarEvents(), 3).firstOrNull()
        val solarHolidayToday = if (settings.isSolarHolidaysShown()) LunarCalendarEngine.getVietnameseSolarHoliday(today) else null

        val maxRainToday = snapshot.daily7d.firstOrNull()?.rainProbabilityMax ?: 0
        val air = snapshot.airQuality
        val diff = WeatherAnalyzer.yesterdayShortArrow(snapshot.currentTemp, snapshot.yesterdaySameHourTemp)

        val calendarExtra = when {
            upcomingSolar != null && upcomingSolar.daysRemaining == 0 ->
                " • Hôm nay (${upcomingSolar.event.timeLabel()}): ${upcomingSolar.event.title}"
            upcomingLunar != null && upcomingLunar.daysRemaining == 0 ->
                " • Hôm nay: ${upcomingLunar.event.title}"
            solarHolidayToday != null -> " • $solarHolidayToday"
            lunar.holidayName != null -> " • ${lunar.holidayName}"
            upcomingSolar != null -> " • Còn ${upcomingSolar.daysRemaining} ngày: ${upcomingSolar.event.title}"
            upcomingLunar != null -> " • Còn ${upcomingLunar.daysRemaining} ngày: ${upcomingLunar.event.title}"
            lunar.day == 1 -> " • Mùng 1 Âm lịch"
            lunar.day == 15 -> " • Ngày Rằm"
            else -> " • ${lunar.shortLabel()}"
        }

        val title = "Chào buổi sáng • ${snapshot.location.name} ${snapshot.tempMinToday.roundToInt()}°/${snapshot.tempMaxToday.roundToInt()}°"
        val body = buildString {
            append(WeatherAnalyzer.weatherCodeToDescription(snapshot.daily7d.firstOrNull()?.weatherCode ?: snapshot.weatherCode))
            if (diff != null) append(" ($diff)")
            append(" • Mưa $maxRainToday%")
            if (air.isAvailable()) append(" • AQI ${air.usAqi} (${WeatherAnalyzer.aqiLabelAndColor(air.usAqi).first})")
            append(calendarExtra)
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_BRIEF)
            .setSmallIcon(R.drawable.ic_qs_soluna)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openApp(context, 2, 0))
            .build()

        post(context, NOTIF_ID_BRIEF, notif)
        storage.setLastMorningBriefDate(todayIso)
    }

    fun evaluateEarlyAlerts(
        context: Context,
        snapshot: WeatherSnapshot,
        settings: SolunaSettings,
        storage: SolunaStorage
    ) {
        if (!settings.earlyRainAqiAlerts || !canPost(context)) return
        // Giờ ngủ là giờ ngủ: không báo, kể cả khi dữ liệu cũ vẫn khớp điều kiện
        if (WeatherAnalyzer.isQuietHoursNow(settings)) return
        // Không cảnh báo dựa trên số liệu đã quá cũ
        if (snapshot.ageMillis() > 2 * HOUR_MS) return

        val now = System.currentTimeMillis()
        fun ready(kind: String, cooldownHours: Int) = now - storage.getLastAlertTimestamp(kind) >= cooldownHours * HOUR_MS

        val rainThresh = settings.rainAlertThreshold.takeIf { it > 0 } ?: 65
        val aqiThresh = settings.aqiAlertThreshold.takeIf { it > 0 } ?: 150
        val coldThresh = (settings.coldDropThreshold.takeIf { it > 0 } ?: 5).toDouble()
        val rainHour = WeatherAnalyzer.nextHourlyItems(snapshot, 3)
            .firstOrNull { it.rainProbability >= rainThresh || it.precipitationMm >= 2.0 }
        val alreadyRaining = WeatherAnalyzer.isRainCode(snapshot.weatherCode)
        val air = snapshot.airQuality
        val drop = snapshot.yesterdaySameHourTemp?.let { it - snapshot.currentTemp } ?: 0.0

        val kind: String
        val title: String
        val body: String
        when {
            rainHour != null && !alreadyRaining && ready("rain", 3) -> {
                kind = "rain"
                title = "Sắp mưa ở ${snapshot.location.name}, khoảng ${rainHour.hourLabel}"
                body = "Khả năng mưa ${rainHour.rainProbability}%, ${rainHour.temperature.roundToInt()}°C. Nhớ mang áo mưa."
            }
            air.isAvailable() && air.usAqi >= aqiThresh && ready("aqi", 8) -> {
                kind = "aqi"
                title = "Không khí ${WeatherAnalyzer.aqiLabelAndColor(air.usAqi).first.lowercase()} ở ${snapshot.location.name} (AQI ${air.usAqi})"
                body = "Nên đeo khẩu trang khi ra đường." + (air.pm25Text()?.let { " Bụi mịn $it." } ?: "")
            }
            drop >= coldThresh && ready("cold", 18) -> {
                kind = "cold"
                title = "Trời trở lạnh, còn ${snapshot.currentTemp.roundToInt()}°C"
                body = "Lạnh hơn giờ này hôm qua ${drop.roundToInt()}°. Nhớ mặc thêm áo ấm."
            }
            else -> return
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_qs_soluna)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, 0, 0))
            .build()

        post(context, NOTIF_ID_ALERT, notif)
        storage.setLastAlertTimestamp(kind, now)
    }

    fun updateStatusBarTemperature(context: Context, snapshot: WeatherSnapshot?, enabled: Boolean) {
        val nm = NotificationManagerCompat.from(context)
        if (!enabled || snapshot == null || !canPost(context)) {
            nm.cancel(NOTIF_ID_STATUS_BAR)
            return
        }
        val temp = snapshot.currentTemp.roundToInt()
        val desc = WeatherAnalyzer.weatherCodeToDescription(snapshot.weatherCode, snapshot.isDay)
        val air = snapshot.airQuality
        val details = buildList {
            add("Cảm nhận ${snapshot.feelsLike.roundToInt()}°")
            if (air.isAvailable()) add("AQI ${air.usAqi} (${WeatherAnalyzer.aqiLabelAndColor(air.usAqi).first})")
            add("Ẩm ${snapshot.humidity}%")
        }.joinToString(" • ")
        val notif = NotificationCompat.Builder(context, CHANNEL_STATUS_BAR)
            .setSmallIcon(IconCompat.createWithBitmap(temperatureIcon("$temp°")))
            .setContentTitle("$temp°C • ${snapshot.location.name}, ${desc.lowercase()}")
            .setContentText(details)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openApp(context, 1, 0))
            .build()
        post(context, NOTIF_ID_STATUS_BAR, notif)
    }

    /** Vẽ chính con số nhiệt độ làm biểu tượng, để đọc được ngay trên thanh trạng thái. */
    private fun temperatureIcon(text: String): Bitmap {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textSize = 78f
        }
        val width = paint.measureText(text)
        if (width > size) paint.textSize = 78f * size / width
        val baseline = size / 2f - (paint.descent() + paint.ascent()) / 2f
        Canvas(bmp).drawText(text, size / 2f, baseline, paint)
        return bmp
    }
}
