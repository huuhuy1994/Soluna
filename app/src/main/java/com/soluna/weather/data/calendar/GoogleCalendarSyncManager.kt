package com.soluna.weather.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.soluna.weather.data.model.LunarEvent
import com.soluna.weather.data.model.SolarEvent
import com.soluna.weather.domain.EventTidy
import com.soluna.weather.domain.LunarCalendarEngine
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

data class GoogleCalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val isPrimary: Boolean,
    val isWritable: Boolean = true
)

data class GoogleUpcomingCalendarItem(
    val title: String,
    val startMillis: Long,
    val isAllDay: Boolean,
    val location: String,
    val calendarId: Long = 1L,
    val eventId: Long = -1L,
    /** Sự kiện lặp: mỗi lần lặp dùng chung một eventId. */
    val isRecurring: Boolean = false
)

data class CalendarSyncResult(
    val pulledEvents: List<GoogleUpcomingCalendarItem>,
    val updatedLinkedSolarEvents: List<SolarEvent>?,
    val pushedLunarCount: Int,
    val pushedSolarCount: Int,
    val statusSummary: String
)

object GoogleCalendarSyncManager {

    private const val LUNAR_TAG = "[SolunaLunar]"
    private const val SOLAR_TAG = "[SolunaSolar]"

    fun hasCalendarPermissions(context: Context): Boolean {
        val readOk = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        val writeOk = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
        return readOk && writeOk
    }

    fun getAvailableCalendars(context: Context): List<GoogleCalendarInfo> {
        if (!hasCalendarPermissions(context)) return emptyList()
        val result = mutableListOf<GoogleCalendarInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )
        val cursor: Cursor? = runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.IS_PRIMARY} DESC"
            )
        }.getOrNull()

        cursor?.use {
            val idIdx = it.getColumnIndex(CalendarContract.Calendars._ID)
            val nameIdx = it.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
            val accIdx = it.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
            val priIdx = it.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)
            val accessIdx = it.getColumnIndex(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
            while (it.moveToNext()) {
                val id = if (idIdx >= 0) it.getLong(idIdx) else -1L
                val name = if (nameIdx >= 0) it.getString(nameIdx).orEmpty() else "Lịch"
                val acc = if (accIdx >= 0) it.getString(accIdx).orEmpty() else ""
                val isPri = if (priIdx >= 0) it.getInt(priIdx) != 0 else false
                val writable = accessIdx < 0 ||
                    it.getInt(accessIdx) >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
                if (id > 0L) {
                    result.add(GoogleCalendarInfo(id, name, acc, isPri, writable))
                }
            }
        }
        return result
    }

    fun resolveTargetCalendarIds(context: Context, preferredIds: List<Long>): List<Long> {
        val available = getAvailableCalendars(context)
        if (available.isEmpty()) return emptyList()
        val availSet = available.map { it.id }.toSet()
        val matched = preferredIds.filter { it in availSet }.distinct()
        if (matched.isNotEmpty()) return matched
        val primary = available.firstOrNull { it.isPrimary }?.id ?: available.first().id
        return listOf(primary)
    }

    fun syncWithGoogleCalendar(
        context: Context,
        calendarIds: List<Long>,
        lunarEvents: List<LunarEvent>,
        solarEvents: List<SolarEvent>,
        pushLunarEvents: Boolean,
        pushSolarEvents: Boolean,
        pullUpcomingEvents: Boolean,
        filterKeyword: String = ""
    ): Result<CalendarSyncResult> {
        if (!hasCalendarPermissions(context)) {
            return Result.failure(SecurityException("Chưa cấp quyền đọc/ghi Lịch"))
        }
        // Worker nền và giao diện có thể cùng đồng bộ một lúc
        return synchronized(this) { runCatching {
            val targets = resolveTargetCalendarIds(context, calendarIds)
            // Lịch ngày lễ, sinh nhật... chỉ đọc được, ghi vào sẽ thất bại
            val writable = getAvailableCalendars(context).filter { it.isWritable }
            val writeTargetId = targets.firstOrNull { id -> writable.any { it.id == id } }
                ?: writable.firstOrNull { it.isPrimary }?.id
                ?: writable.firstOrNull()?.id
                ?: throw IllegalStateException("Máy chưa có lịch nào ghi được. Hãy thêm tài khoản Google.")
            var pushedLunar = 0
            var pushedSolar = 0

            // Vừa đổi sang lịch khác: bản đã đẩy vào lịch cũ phải dọn đi, nếu không mỗi sự kiện hiện hai lần
            val otherCalendars = writable.map { it.id }.filter { it != writeTargetId }
            if (pushLunarEvents) removeTagged(context, otherCalendars, LUNAR_TAG)
            if (pushSolarEvents) removeTagged(context, otherCalendars, SOLAR_TAG)

            if (pushLunarEvents) {
                val (p, u) = pushLunarEventsToCalendar(context, writeTargetId, lunarEvents)
                pushedLunar = p + u
            }

            if (pushSolarEvents) {
                val (p, u) = pushSolarEventsToCalendar(context, writeTargetId, solarEvents)
                pushedSolar = p + u
            }

            val pulled = if (pullUpcomingEvents) {
                fetchUpcomingGoogleEvents(context, targets, daysAhead = 45, filterKeyword = filterKeyword)
            } else {
                emptyList()
            }

            // Reconcile any SolarEvent linked to an imported Google event if modified on Google Calendar
            val reconciledSolar = reconcileLinkedSolarEvents(context, solarEvents)

            val summary = buildString {
                append("Đã đồng bộ với Lịch Google")
                val pushed = pushedLunar + pushedSolar
                if (pushed > 0) append(", đẩy lên $pushed sự kiện")
                if (pullUpcomingEvents) append(", lấy về ${pulled.size} lịch sắp tới")
            }

            CalendarSyncResult(
                pulledEvents = pulled,
                updatedLinkedSolarEvents = reconciledSolar,
                pushedLunarCount = pushedLunar,
                pushedSolarCount = pushedSolar,
                statusSummary = summary
            )
        } }
    }

    private fun removeTagged(context: Context, calendarIds: List<Long>, tag: String) {
        for (calId in calendarIds) {
            for (rowId in queryTaggedEvents(context, calId, tag).values) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, rowId)
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }
    }

    private fun reconcileLinkedSolarEvents(
        context: Context,
        solarEvents: List<SolarEvent>
    ): List<SolarEvent>? {
        val linked = solarEvents.filter { !it.googleEventId.isNullOrBlank() }
        if (linked.isEmpty()) return null

        var changed = false
        val updatedList = solarEvents.map { ev ->
            val gId = ev.googleEventId?.toLongOrNull() ?: return@map ev
            val remote = querySingleGoogleEvent(context, gId) ?: return@map ev
            if (remote.isRecurring) return@map ev // DTSTART của sự kiện lặp là lần đầu tiên, không phải lần đã lưu
            val zone = if (remote.isAllDay) ZoneOffset.UTC else ZoneId.systemDefault()
            val dt = Instant.ofEpochMilli(remote.startMillis).atZone(zone)
            val newEv = ev.copy(
                title = remote.title.ifBlank { ev.title },
                day = dt.dayOfMonth,
                month = dt.monthValue,
                year = dt.year,
                isAllDay = remote.isAllDay,
                hour = if (remote.isAllDay) ev.hour else dt.hour,
                minute = if (remote.isAllDay) ev.minute else dt.minute
            )
            if (newEv != ev) changed = true
            newEv
        }
        return if (changed) updatedList else null
    }

    private fun querySingleGoogleEvent(context: Context, eventId: Long): GoogleUpcomingCalendarItem? {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        val projection = arrayOf(
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.ALL_DAY,
            CalendarContract.Events.EVENT_LOCATION,
            CalendarContract.Events.CALENDAR_ID,
            CalendarContract.Events.RRULE
        )
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val title = c.getString(0).orEmpty()
                val start = c.getLong(1)
                val allDay = c.getInt(2) != 0
                val loc = c.getString(3).orEmpty()
                val calId = c.getLong(4)
                GoogleUpcomingCalendarItem(title, start, allDay, loc, calId, eventId, !c.getString(5).isNullOrBlank())
            }
        }.getOrNull()
    }

    private fun pushLunarEventsToCalendar(
        context: Context,
        calendarId: Long,
        lunarEvents: List<LunarEvent>
    ): Pair<Int, Int> {
        val today = LocalDate.now()
        var pushed = 0
        var updated = 0

        val existingMap = queryTaggedEvents(context, calendarId, LUNAR_TAG)
        val activeIds = lunarEvents.map { it.id }.toSet()

        for ((evId, rowId) in existingMap) {
            if (evId !in activeIds) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, rowId)
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }

        for (ev in lunarEvents) {
            val solarDate = LunarCalendarEngine.nextLunarOccurrence(today, ev) ?: continue
            val startMillis = solarDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val endMillis = solarDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val tagKey = "$LUNAR_TAG:${ev.id}"
            val desc = buildString {
                append(tagKey)
                append(" • Ngày ${ev.lunarDay}/${ev.lunarMonth} Âm lịch")
                if (ev.note.isNotBlank()) append(" • ${ev.note}")
            }

            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, "${ev.title} (${ev.lunarDay}/${ev.lunarMonth} ÂL)")
                put(CalendarContract.Events.DESCRIPTION, desc)
                put(CalendarContract.Events.DTSTART, startMillis)
                put(CalendarContract.Events.DTEND, endMillis)
                put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                put(CalendarContract.Events.ALL_DAY, 1)
            }

            val existingId = existingMap[ev.id]
            if (existingId != null) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                context.contentResolver.update(uri, values, null, null)
                replaceReminder(context, existingId, ev.remindDaysBefore)
                updated++
            } else {
                val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                if (inserted != null) {
                    val newId = ContentUris.parseId(inserted)
                    replaceReminder(context, newId, ev.remindDaysBefore)
                    pushed++
                }
            }
        }
        return pushed to updated
    }

    private fun pushSolarEventsToCalendar(
        context: Context,
        calendarId: Long,
        solarEvents: List<SolarEvent>
    ): Pair<Int, Int> {
        val localTz = TimeZone.getDefault().id
        val localZone = ZoneId.systemDefault()
        val today = LocalDate.now()
        var pushed = 0
        var updated = 0

        val existingMap = queryTaggedEvents(context, calendarId, SOLAR_TAG)
        // Only push events that were created in Soluna (not pulled from Google)
        val ownedSolarEvents = solarEvents.filter { it.googleEventId.isNullOrBlank() && !EventTidy.isLunarDateLabel(it) }
        val activeIds = ownedSolarEvents.map { it.id }.toSet()

        for ((evId, rowId) in existingMap) {
            if (evId !in activeIds) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, rowId)
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }

        for (ev in ownedSolarEvents) {
            val rrule = recurrenceRule(ev)
            val targetDate = if (rrule != null) {
                LunarCalendarEngine.nextOccurrenceForSolarEvent(today, ev) ?: continue
            } else {
                LunarCalendarEngine.safeSolarDate(ev.year, ev.month, ev.day)
            }

            val startMillis: Long
            val endMillis: Long
            val eventTz: String
            if (ev.isAllDay) {
                startMillis = targetDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                endMillis = targetDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                eventTz = "UTC"
            } else {
                val startLdt = targetDate.atTime(ev.hour.coerceIn(0, 23), ev.minute.coerceIn(0, 59))
                startMillis = startLdt.atZone(localZone).toInstant().toEpochMilli()
                endMillis = startLdt.plusHours(1).atZone(localZone).toInstant().toEpochMilli()
                eventTz = localTz
            }

            val tagKey = "$SOLAR_TAG:${ev.id}"
            val desc = buildString {
                append(tagKey)
                append(" • ${ev.dateShortLabel()} (${ev.timeLabel()})")
                if (ev.note.isNotBlank()) append(" • ${ev.note}")
            }

            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, ev.title)
                put(CalendarContract.Events.DESCRIPTION, desc)
                put(CalendarContract.Events.DTSTART, startMillis)
                put(CalendarContract.Events.EVENT_TIMEZONE, eventTz)
                put(CalendarContract.Events.ALL_DAY, if (ev.isAllDay) 1 else 0)
                // Android bắt buộc: sự kiện lặp dùng DURATION, sự kiện một lần dùng DTEND, không được có cả hai
                if (rrule != null) {
                    put(CalendarContract.Events.RRULE, rrule)
                    put(CalendarContract.Events.DURATION, if (ev.isAllDay) "P1D" else "PT1H")
                    putNull(CalendarContract.Events.DTEND)
                } else {
                    putNull(CalendarContract.Events.RRULE)
                    putNull(CalendarContract.Events.DURATION)
                    put(CalendarContract.Events.DTEND, endMillis)
                }
            }

            val existingId = existingMap[ev.id]
            if (existingId != null) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                context.contentResolver.update(uri, values, null, null)
                replaceReminder(context, existingId, ev.remindDaysBefore)
                updated++
            } else {
                val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                if (inserted != null) {
                    val newId = ContentUris.parseId(inserted)
                    replaceReminder(context, newId, ev.remindDaysBefore)
                    pushed++
                }
            }
        }
        return pushed to updated
    }

    private fun recurrenceRule(ev: SolarEvent): String? = when (ev.effectiveRecurrence()) {
        "YEARLY" -> "FREQ=YEARLY"
        // -1 = ngày cuối tháng, để sự kiện ngày 31 không bị bỏ qua ở tháng ngắn
        "MONTHLY" -> if (ev.day >= 31) "FREQ=MONTHLY;BYMONTHDAY=-1" else "FREQ=MONTHLY;BYMONTHDAY=${ev.day}"
        else -> null
    }

    /** Đổi số ngày nhắc trước thì lời nhắc cũ trên Google cũng phải đổi theo. */
    private fun replaceReminder(context: Context, eventId: Long, remindDaysBefore: Int) {
        runCatching {
            context.contentResolver.delete(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = ?",
                arrayOf(eventId.toString())
            )
        }
        if (remindDaysBefore <= 0) return
        val reminderVals = ContentValues().apply {
            put(CalendarContract.Reminders.EVENT_ID, eventId)
            put(CalendarContract.Reminders.MINUTES, remindDaysBefore * 24 * 60)
            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
        }
        runCatching {
            context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderVals)
        }
    }

    fun deleteSolunaEventById(context: Context, calendarIds: List<Long>, lunarEventId: String) {
        deleteTaggedEventById(context, calendarIds, LUNAR_TAG, lunarEventId)
    }

    fun deleteSolunaSolarEventById(context: Context, calendarIds: List<Long>, solarEventId: String) {
        deleteTaggedEventById(context, calendarIds, SOLAR_TAG, solarEventId)
    }

    private fun deleteTaggedEventById(context: Context, calendarIds: List<Long>, tag: String, id: String) {
        if (!hasCalendarPermissions(context)) return
        val targets = resolveTargetCalendarIds(context, calendarIds)
        for (calId in targets) {
            val map = queryTaggedEvents(context, calId, tag)
            map[id]?.let { rowId ->
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, rowId)
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }
    }

    fun deleteAllSolunaEvents(context: Context): Result<Int> {
        if (!hasCalendarPermissions(context)) {
            return Result.failure(SecurityException("Chưa cấp quyền đọc/ghi Lịch"))
        }
        return runCatching {
            val idsToDelete = mutableListOf<Long>()
            val projection = arrayOf(CalendarContract.Events._ID)
            val selection = "${CalendarContract.Events.DESCRIPTION} LIKE ? OR ${CalendarContract.Events.DESCRIPTION} LIKE ?"
            val args = arrayOf("%$LUNAR_TAG:%", "%$SOLAR_TAG:%")
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                null
            )?.use { c ->
                val idIdx = c.getColumnIndex(CalendarContract.Events._ID)
                while (c.moveToNext()) {
                    if (idIdx >= 0) idsToDelete.add(c.getLong(idIdx))
                }
            }
            var deleted = 0
            for (rowId in idsToDelete) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, rowId)
                deleted += runCatching { context.contentResolver.delete(uri, null, null) }.getOrDefault(0)
            }
            deleted
        }
    }

    private fun queryTaggedEvents(context: Context, calendarId: Long, tag: String): Map<String, Long> {
        val map = mutableMapOf<String, Long>()
        val projection = arrayOf(CalendarContract.Events._ID, CalendarContract.Events.DESCRIPTION)
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DESCRIPTION} LIKE ? " +
            "AND ${CalendarContract.Events.DELETED} != 1"
        val args = arrayOf(calendarId.toString(), "%$tag:%")
        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            args,
            null
        )?.use { c ->
            val idIdx = c.getColumnIndex(CalendarContract.Events._ID)
            val descIdx = c.getColumnIndex(CalendarContract.Events.DESCRIPTION)
            while (c.moveToNext()) {
                val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                val desc = if (descIdx >= 0) c.getString(descIdx).orEmpty() else ""
                val idx = desc.indexOf("$tag:")
                if (idx >= 0) {
                    val after = desc.substring(idx + tag.length + 1)
                    val evId = after.substringBefore(" ").substringBefore("•").trim()
                    if (evId.isNotEmpty()) map[evId] = id
                }
            }
        }
        return map
    }

    fun fetchUpcomingGoogleEvents(
        context: Context,
        calendarIds: List<Long>,
        daysAhead: Int = 45,
        filterKeyword: String = ""
    ): List<GoogleUpcomingCalendarItem> {
        if (!hasCalendarPermissions(context) || calendarIds.isEmpty()) return emptyList()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val startMillis = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = today.plusDays(daysAhead.toLong()).atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        return queryEventsInRange(context, calendarIds, startMillis, endMillis, filterKeyword)
            .filterNot { toLocalDate(it).isBefore(today) }
            .take(60)
    }

    fun fetchGoogleEventsForMonth(
        context: Context,
        calendarIds: List<Long>,
        month: YearMonth,
        filterKeyword: String = ""
    ): List<GoogleUpcomingCalendarItem> {
        if (!hasCalendarPermissions(context) || calendarIds.isEmpty()) return emptyList()
        val zone = ZoneId.systemDefault()
        val startMillis = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = month.atEndOfMonth().atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
        return queryEventsInRange(context, calendarIds, startMillis, endMillis, filterKeyword)
            .filter { YearMonth.from(toLocalDate(it)) == month }
    }

    /**
     * Đọc bảng Instances thay vì Events: Events chỉ lưu lần đầu của sự kiện lặp,
     * nên sinh nhật hàng năm hay họp hàng tuần trước đây không bao giờ hiện ra.
     */
    private fun queryEventsInRange(
        context: Context,
        calendarIds: List<Long>,
        startMillis: Long,
        endMillis: Long,
        filterKeyword: String
    ): List<GoogleUpcomingCalendarItem> {
        val list = mutableListOf<GoogleUpcomingCalendarItem>()
        val placeholders = calendarIds.joinToString(",") { "?" }
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.RRULE
        )
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().let {
            ContentUris.appendId(it, startMillis)
            ContentUris.appendId(it, endMillis)
            it.build()
        }
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN ($placeholders)"
        val args = calendarIds.map { it.toString() }.toTypedArray()
        val kw = filterKeyword.trim().lowercase()

        runCatching {
            context.contentResolver.query(
                uri, projection, selection, args, "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val desc = c.getString(5).orEmpty()
                    if (desc.contains(LUNAR_TAG) || desc.contains(SOLAR_TAG)) continue
                    val title = c.getString(1).orEmpty()
                    if (title.isBlank()) continue
                    if (kw.isNotEmpty() && !title.lowercase().contains(kw) && !desc.lowercase().contains(kw)) continue
                    list.add(
                        GoogleUpcomingCalendarItem(
                            title = title,
                            startMillis = c.getLong(2),
                            isAllDay = c.getInt(3) != 0,
                            location = c.getString(4).orEmpty(),
                            calendarId = c.getLong(6),
                            eventId = c.getLong(0),
                            isRecurring = !c.getString(7).isNullOrBlank()
                        )
                    )
                }
            }
        }
        return tidy(list)
    }

    /** Bỏ mục trùng và mục chỉ ghi ngày Âm; để lại thì chúng chiếm hết chỗ của lịch hẹn thật. */
    fun tidy(items: List<GoogleUpcomingCalendarItem>): List<GoogleUpcomingCalendarItem> =
        items.distinctBy { Triple(it.title.trim().lowercase(), it.startMillis, it.isAllDay) }
            .filterNot { EventTidy.isLunarDateLabel(it.title, toLocalDate(it)) }

    fun toLocalDate(item: GoogleUpcomingCalendarItem): LocalDate {
        val zone = if (item.isAllDay) ZoneOffset.UTC else ZoneId.systemDefault()
        return Instant.ofEpochMilli(item.startMillis).atZone(zone).toLocalDate()
    }

    fun formatEventTimeShort(item: GoogleUpcomingCalendarItem): String {
        val zone = if (item.isAllDay) ZoneOffset.UTC else ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(item.startMillis).atZone(zone)
        return if (item.isAllDay) {
            "${dt.dayOfMonth}/${dt.monthValue} (Cả ngày)"
        } else {
            "${dt.dayOfMonth}/${dt.monthValue} · ${"%02d:%02d".format(dt.hour, dt.minute)}"
        }
    }
}
