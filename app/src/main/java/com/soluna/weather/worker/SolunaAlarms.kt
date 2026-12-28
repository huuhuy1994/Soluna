package com.soluna.weather.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.soluna.weather.data.model.SolunaSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Hẹn giờ cho những việc phải đúng thời điểm. WorkManager chỉ chạy "khoảng" mỗi 30 phút trở lên
 * và bị ColorOS hoãn khi máy ngủ, nên widget lịch có thể sai ngày cả buổi sáng nếu chỉ dựa vào nó.
 */
object SolunaAlarms {

    const val ACTION_MIDNIGHT = "com.soluna.weather.ACTION_ALARM_MIDNIGHT"
    const val ACTION_BRIEF = "com.soluna.weather.ACTION_ALARM_BRIEF"
    const val ACTION_REMINDER = "com.soluna.weather.ACTION_ALARM_REMINDER"

    fun scheduleAll(context: Context, settings: SolunaSettings) {
        schedule(context, ACTION_MIDNIGHT, 401, LocalDate.now().plusDays(1).atTime(0, 0, 5), wakeUp = false)

        if (settings.morningBriefEnabled) {
            schedule(context, ACTION_BRIEF, 402, nextTimeAt(settings.safeBriefHour(), settings.safeBriefMinute()), wakeUp = true)
        } else {
            cancel(context, ACTION_BRIEF, 402)
        }

        if (settings.isEventReminderEnabled() || settings.isFullMoonReminderEnabled()) {
            schedule(context, ACTION_REMINDER, 403, nextTimeAt(settings.safeReminderHour(), settings.safeReminderMinute()), wakeUp = true)
        } else {
            cancel(context, ACTION_REMINDER, 403)
        }
    }

    private fun nextTimeAt(hour: Int, minute: Int): LocalDateTime {
        val now = LocalDateTime.now()
        val today = now.toLocalDate().atTime(hour, minute)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    private fun schedule(context: Context, action: String, code: Int, at: LocalDateTime, wakeUp: Boolean) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Bản "AndAllowWhileIdle" không cần quyền báo thức chính xác, lệch vài phút là chấp nhận được.
        am.setAndAllowWhileIdle(if (wakeUp) AlarmManager.RTC_WAKEUP else AlarmManager.RTC, millis, pendingIntent(context, action, code))
    }

    private fun cancel(context: Context, action: String, code: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pendingIntent(context, action, code))
    }

    private fun pendingIntent(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code,
        Intent(context, SolunaAlarmReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
