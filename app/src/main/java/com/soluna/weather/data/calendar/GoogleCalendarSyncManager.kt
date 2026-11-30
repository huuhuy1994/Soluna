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
    val isPrimary: Boolean
)

data class GoogleUpcomingCalendarItem(
    val title: String,
    val startMillis: Long,
    val isAllDay: Boolean,
    val location: String,
    val calendarId: Long = 1L,
    val eventId: Long = -1L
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
            CalendarContract.Calendars.IS_PRIMARY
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
            while (it.moveToNext()) {
                val id = if (idIdx >= 0) it.getLong(idIdx) else -1L
                val name = if (nameIdx >= 0) it.getString(nameIdx).orEmpty() else "Lịch"
                val acc = if (accIdx >= 0) it.getString(accIdx).orEmpty() else ""
                val isPri = if (priIdx >= 0) it.getInt(priIdx) != 0 else false
                if (id > 0L) {
                    result.add(GoogleCalendarInfo(id, name, acc, isPri))
                }
            }
        }
        return result
    }

    fun resolveTargetCalendarIds(context: Context, preferredIds: List<Long>): List<Long> {
        val available = getAvailableCalendars(context)
        if (available.isEmpty()) return listOf(1L)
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
        return runCatching {
            val targets = resolveTargetCalendarIds(context, calendarIds)
            val writeTargetId = targets.first()
            var pushedLunar = 0
            var pushedSolar = 0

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
                append("Đã đồng bộ Lịch Google")
                if (pushLunarEvents) append(" • $pushedLunar ÂL")
                if (pushSolarEvents) append(" • $pushedSolar DL")
                if (pullUpcomingEvents) append(" • ${pulled.size} lịch sắp tới")
            }

            CalendarSyncResult(
                pulledEvents = pulled,
                updatedLinkedSolarEvents = reconciledSolar,
                pushedLunarCount = pushedLunar,
                pushedSolarCount = pushedSolar,
                statusSummary = summary
            )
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
            CalendarContract.Events.CALENDAR_ID
        )
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val title = c.getString(0).orEmpty()
                val start = c.getLong(1)
                val allDay = c.getInt(2) != 0
                val loc = c.getString(3).orEmpty()
                val calId = c.getLong(4)
                GoogleUpcomingCalendarItem(title, start, allDay, loc, calId, eventId)
            }
        }.getOrNull()
    }

    private fun pushLunarEventsToCalendar(
        context: Context,
        calendarId: Long,
        lunarEvents: List<LunarEvent>
    ): Pair<Int, Int> {
        val zone = ZoneId.systemDefault()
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
            val solarDate = findNextSolarForLunar(today, ev.lunarDay, ev.lunarMonth) ?: continue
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
                updated++
            } else {
                val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                if (inserted != null) {
                    val newId = ContentUris.parseId(inserted)
                    insertReminderIfNeeded(context, newId, ev.remindDaysBefore)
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
        val ownedSolarEvents = solarEvents.filter { it.googleEventId.isNullOrBlank() }
        val activeIds = ownedSolarEvents.map { it.id }.toSet()

        for ((evId, rowId) in existingMap) {
            if (evId !in activeIds) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, rowId)
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }

        for (ev in ownedSolarEvents) {
            val targetDate = if (ev.isYearlyRecurring) {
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
                put(CalendarContract.Events.DTEND, endMillis)
                put(CalendarContract.Events.EVENT_TIMEZONE, eventTz)
                put(CalendarContract.Events.ALL_DAY, if (ev.isAllDay) 1 else 0)
                if (ev.isYearlyRecurring) {
                    put(CalendarContract.Events.RRULE, "FREQ=YEARLY")
                } else {
                    putNull(CalendarContract.Events.RRULE)
                }
            }

            val existingId = existingMap[ev.id]
            if (existingId != null) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                context.contentResolver.update(uri, values, null, null)
                updated++
            } else {
                val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                if (inserted != null) {
                    val newId = ContentUris.parseId(inserted)
                    insertReminderIfNeeded(context, newId, ev.remindDaysBefore)
                    pushed++
                }
            }
        }
        return pushed to updated
    }

    private fun insertReminderIfNeeded(context: Context, eventId: Long, remindDaysBefore: Int) {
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
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DESCRIPTION} LIKE ?"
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
        val startMillis = LocalDate.now().minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = LocalDate.now().plusDays(daysAhead.toLong()).atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        return queryEventsInRange(context, calendarIds, startMillis, endMillis, filterKeyword).take(30)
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
    }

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
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.ALL_DAY,
            CalendarContract.Events.EVENT_LOCATION,
            CalendarContract.Events.DESCRIPTION,
            CalendarContract.Events.CALENDAR_ID
        )
        val selection = "${CalendarContract.Events.CALENDAR_ID} IN ($placeholders) AND ${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
        val args = (calendarIds.map { it.toString() } + listOf(startMillis.toString(), endMillis.toString())).toTypedArray()
        val kw = filterKeyword.trim().lowercase()

        runCatching {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { c ->
                val idIdx = c.getColumnIndex(CalendarContract.Events._ID)
                val tIdx = c.getColumnIndex(CalendarContract.Events.TITLE)
                val sIdx = c.getColumnIndex(CalendarContract.Events.DTSTART)
                val aIdx = c.getColumnIndex(CalendarContract.Events.ALL_DAY)
                val lIdx = c.getColumnIndex(CalendarContract.Events.EVENT_LOCATION)
                val dIdx = c.getColumnIndex(CalendarContract.Events.DESCRIPTION)
                val cIdx = c.getColumnIndex(CalendarContract.Events.CALENDAR_ID)
                while (c.moveToNext()) {
                    val desc = if (dIdx >= 0) c.getString(dIdx).orEmpty() else ""
                    if (desc.contains(LUNAR_TAG) || desc.contains(SOLAR_TAG)) continue
                    val title = if (tIdx >= 0) c.getString(tIdx).orEmpty() else ""
                    if (title.isBlank()) continue
                    if (kw.isNotEmpty() && !title.lowercase().contains(kw) && !desc.lowercase().contains(kw)) continue
                    val evId = if (idIdx >= 0) c.getLong(idIdx) else -1L
                    val start = if (sIdx >= 0) c.getLong(sIdx) else startMillis
                    val allDay = if (aIdx >= 0) c.getInt(aIdx) != 0 else false
                    val loc = if (lIdx >= 0) c.getString(lIdx).orEmpty() else ""
                    val calId = if (cIdx >= 0) c.getLong(cIdx) else 1L
                    list.add(GoogleUpcomingCalendarItem(title, start, allDay, loc, calId, evId))
                }
            }
        }
        return list
    }

    private fun findNextSolarForLunar(today: LocalDate, targetDay: Int, targetMonth: Int): LocalDate? {
        for (offset in 0..420) {
            val candidate = today.plusDays(offset.toLong())
            val lunar = LunarCalendarEngine.convertSolarToLunar(candidate)
            if (!lunar.isLeapMonth && lunar.month == targetMonth && lunar.day == targetDay) {
                return candidate
            }
        }
        return null
    }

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
