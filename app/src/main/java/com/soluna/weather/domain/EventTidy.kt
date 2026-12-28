package com.soluna.weather.domain

import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.data.model.SolunaSettings
import java.time.LocalDate

/**
 * Dọn những sự kiện làm rối lịch: mục trùng y hệt nhau, và mục chỉ ghi lại ngày Âm.
 *
 * Nhiều người đăng ký một lịch Google mà mỗi ngày có một mục tên "20/11", "21/11"... để xem ngày Âm.
 * Soluna đã tự hiện ngày Âm ở mọi nơi, nên các mục này chỉ che mất sự kiện thật.
 */
object EventTidy {

    private val DateLabel = Regex(
        """^(?:ngày|mùng|mồng|âm lịch|âl)?\s*(\d{1,2})\s*[/.\-]\s*(\d{1,2})(?:\s*[/.\-]\s*\d{4})?\s*\(?(?:âm lịch|âm|âl|al)?\)?$""",
        RegexOption.IGNORE_CASE
    )

    /** Tên sự kiện chỉ là ngày Âm của chính ngày đó. "20/11" đặt vào ngày 20/11 Dương (Nhà giáo) thì không tính. */
    fun isLunarDateLabel(title: String, date: LocalDate): Boolean {
        val match = DateLabel.matchEntire(title.trim()) ?: return false
        val lunar = LunarCalendarEngine.convertSolarToLunar(date)
        return match.groupValues[1].toInt() == lunar.day && match.groupValues[2].toInt() == lunar.month
    }

    fun isLunarDateLabel(event: SolarEvent): Boolean =
        event.effectiveRecurrence() == "NONE" &&
            isLunarDateLabel(event.title, LunarCalendarEngine.safeSolarDate(event.year, event.month, event.day))

    /** Các mục trùng tên, trùng ngày giờ và kiểu lặp được gộp làm một, giữ lại ghi chú và liên kết có ích nhất. */
    fun mergeSolar(events: List<SolarEvent>): List<SolarEvent> =
        events.groupBy { ev ->
            val repeat = ev.effectiveRecurrence()
            listOf(
                ev.title.trim().lowercase(), repeat, ev.day,
                if (repeat == "MONTHLY") 0 else ev.month,
                if (repeat == "NONE") ev.year else 0,
                if (ev.isAllDay) -1 else ev.hour * 60 + ev.minute
            )
        }.values.map { same ->
            if (same.size == 1) same.first() else same.first().copy(
                note = same.map { it.note }.maxByOrNull { if (it.startsWith("Đồng bộ từ")) 0 else it.length + 1 }.orEmpty(),
                remindDaysBefore = same.maxOf { it.remindDaysBefore },
                googleEventId = same.firstNotNullOfOrNull { ev -> ev.googleEventId?.takeIf { it.isNotBlank() } }
            )
        }

    fun mergeLunar(events: List<LunarEvent>): List<LunarEvent> =
        events.groupBy { listOf(it.title.trim().lowercase(), it.lunarDay, it.lunarMonth) }.values.map { same ->
            if (same.size == 1) same.first() else same.first().copy(
                note = same.maxByOrNull { it.note.length }?.note.orEmpty(),
                remindDaysBefore = same.maxOf { it.remindDaysBefore }
            )
        }

    /** Trả về cài đặt đã gộp trùng và số mục bớt đi; không có gì trùng thì số đó là 0. */
    fun merge(settings: SolunaSettings): Pair<SolunaSettings, Int> {
        val solar = settings.safeSolarEvents()
        val lunar = settings.safeLunarEvents()
        val cleanSolar = mergeSolar(solar)
        val cleanLunar = mergeLunar(lunar)
        val removed = solar.size - cleanSolar.size + lunar.size - cleanLunar.size
        return if (removed == 0) settings to 0 else settings.copy(solarEvents = cleanSolar, lunarEvents = cleanLunar) to removed
    }
}

/** Sự kiện Dương lịch đáng để hiện, nhắc và đưa lên widget. */
fun SolunaSettings.shownSolarEvents(): List<SolarEvent> = safeSolarEvents().filterNot(EventTidy::isLunarDateLabel)
