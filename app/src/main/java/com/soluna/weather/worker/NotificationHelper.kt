package com.soluna.weather.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.soluna.weather.MainActivity
import com.soluna.weather.R
import com.soluna.weather.data.local.SolunaStorage
import com.soluna.weather.data.model.SolunaSettings
import com.soluna.weather.data.model.WeatherSnapshot
import com.soluna.weather.domain.LunarCalendarEngine
import com.soluna.weather.domain.WeatherAnalyzer
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

object NotificationHelper {

    private const val CHANNEL_ALERTS = "soluna_alerts"
    private const val CHANNEL_BRIEF = "soluna_morning_brief"
    private const val CHANNEL_STATUS_BAR = "soluna_status_temp"
    private const val NOTIF_ID_ALERT = 1001
    private const val NOTIF_ID_STATUS_BAR = 1002
    private const val NOTIF_ID_BRIEF = 1003

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Cảnh báo mưa & AQI sớm",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Thông báo cô đọng 1-2 dòng khi sắp mưa to, gió lạnh hoặc AQI xấu"
        }
        val briefChannel = NotificationChannel(
            CHANNEL_BRIEF,
            "Tóm tắt sáng sớm (Morning Brief)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Tóm tắt thời tiết & Lịch Âm/Dương 1 lần mỗi sáng"
        }
        val statusChannel = NotificationChannel(
            CHANNEL_STATUS_BAR,
            "Nhiệt độ thanh trạng thái",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ghim nhanh nhiệt độ hiện tại trên thanh trạng thái"
            setShowBadge(false)
        }
        nm.createNotificationChannel(alertChannel)
        nm.createNotificationChannel(briefChannel)
        nm.createNotificationChannel(statusChannel)
    }

    private fun canPost(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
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
        val upcomingSolar = LunarCalendarEngine.findUpcomingSolarEvents(today, settings.safeSolarEvents(), 3).firstOrNull()
        val solarHolidayToday = if (settings.isSolarHolidaysShown()) LunarCalendarEngine.getVietnameseSolarHoliday(today) else null

        val maxRainToday = snapshot.daily7d.firstOrNull()?.rainProbabilityMax ?: 0
        val (aqiLabel, _) = WeatherAnalyzer.aqiLabelAndColor(snapshot.airQuality.usAqi)
        val diff = WeatherAnalyzer.yesterdayShortArrow(snapshot.currentTemp, snapshot.yesterdaySameHourTemp)

        val calendarExtra = when {
            upcomingSolar != null && upcomingSolar.daysRemaining == 0 ->
                " • Hôm nay (${upcomingSolar.event.timeLabel()}): ${upcomingSolar.event.title}"
            upcomingLunar != null && upcomingLunar.daysRemaining == 0 ->
                " • Hôm nay: ${upcomingLunar.event.title}"
            solarHolidayToday != null -> " • $solarHolidayToday"
            lunar.holidayName != null -> " • ${lunar.holidayName}"
            upcomingSolar != null -> " • Còn ${upcomingSolar.daysRemaining}n: ${upcomingSolar.event.title}"
            upcomingLunar != null -> " • Còn ${upcomingLunar.daysRemaining}n: ${upcomingLunar.event.title}"
            lunar.day == 1 -> " • Mùng 1 ÂL"
            lunar.day == 15 -> " • Ngày Rằm"
            else -> " • ${lunar.shortLabel()}"
        }

        val title = "Chào buổi sáng • ${snapshot.location.name} ${snapshot.tempMinToday.roundToInt()}°/${snapshot.tempMaxToday.roundToInt()}°"
        val body = buildString {
            append("${WeatherAnalyzer.weatherCodeToDescription(snapshot.weatherCode)}")
            if (diff != null) append(" ($diff)")
            append(" • Mưa $maxRainToday% • AQI ${snapshot.airQuality.usAqi} ($aqiLabel)")
            append(calendarExtra)
        }

        val pi = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_BRIEF)
            .setSmallIcon(R.drawable.ic_qs_soluna)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID_BRIEF, notif)
        storage.setLastMorningBriefDate(todayIso)
    }

    fun evaluateEarlyAlerts(
        context: Context,
        snapshot: WeatherSnapshot,
        settings: SolunaSettings,
        storage: SolunaStorage
    ) {
        if (!settings.earlyRainAqiAlerts || !canPost(context)) return
        val now = System.currentTimeMillis()
        if (now - storage.getLastAlertTimestamp() < 3 * 3600 * 1000L) return

        val next2h = WeatherAnalyzer.nextHourlyItems(snapshot, 2)
        val rainThresh = settings.rainAlertThreshold.takeIf { it > 0 } ?: 65
        val aqiThresh = settings.aqiAlertThreshold.takeIf { it > 0 } ?: 150
        val coldThresh = (settings.coldDropThreshold.takeIf { it > 0 } ?: 5).toDouble()
        val rainHour = next2h.firstOrNull { it.rainProbability >= rainThresh || it.precipitationMm >= 2.0 }

        val title: String
        val body: String
        when {
            rainHour != null -> {
                title = "Sắp mưa tại ${snapshot.location.name} (${rainHour.hourLabel})"
                body = "Khả năng mưa ${rainHour.rainProbability}% • ${rainHour.temperature.roundToInt()}°C. Nhớ mang áo mưa."
            }
            snapshot.airQuality.usAqi >= aqiThresh -> {
                val (label, _) = WeatherAnalyzer.aqiLabelAndColor(snapshot.airQuality.usAqi)
                title = "AQI ${snapshot.airQuality.usAqi} ($label) • ${snapshot.location.name}"
                body = "PM2.5 đạt ${snapshot.airQuality.pm25.roundToInt()} µg/m³. Nên đeo khẩu trang khi ra đường."
            }
            snapshot.yesterdaySameHourTemp != null && (snapshot.yesterdaySameHourTemp - snapshot.currentTemp) >= coldThresh -> {
                title = "Trở lạnh nhanh • ${snapshot.currentTemp.roundToInt()}°C"
                body = "Lạnh hơn hôm qua ${(snapshot.yesterdaySameHourTemp - snapshot.currentTemp).roundToInt()}°C. Chú ý giữ ấm."
            }
            else -> return
        }

        val pendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_qs_soluna)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID_ALERT, notif)
        storage.setLastAlertTimestamp(now)
    }

    fun updateStatusBarTemperature(context: Context, snapshot: WeatherSnapshot?, enabled: Boolean) {
        val nm = NotificationManagerCompat.from(context)
        if (!enabled || snapshot == null || !canPost(context)) {
            nm.cancel(NOTIF_ID_STATUS_BAR)
            return
        }
        val desc = WeatherAnalyzer.weatherCodeToDescription(snapshot.weatherCode)
        val (aqiLabel, _) = WeatherAnalyzer.aqiLabelAndColor(snapshot.airQuality.usAqi)
        val pi = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_STATUS_BAR)
            .setSmallIcon(R.drawable.ic_qs_soluna)
            .setContentTitle("${snapshot.currentTemp.roundToInt()}°C • ${snapshot.location.name} ($desc)")
            .setContentText("Cảm nhận ${snapshot.feelsLike.roundToInt()}° • AQI ${snapshot.airQuality.usAqi} ($aqiLabel) • Ẩm ${snapshot.humidity}%")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pi)
            .build()
        nm.notify(NOTIF_ID_STATUS_BAR, notif)
    }
}
