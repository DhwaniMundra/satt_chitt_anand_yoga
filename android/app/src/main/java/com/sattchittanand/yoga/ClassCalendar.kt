package com.sattchittanand.yoga

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.util.Log
import com.sattchittanand.yoga.ui.IST
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant

/*
 * A batch's classes in the phone's own calendar: one event that repeats every week on the batch's days, fixed to India's
 * time. The calendar then shows each class at the right time on the phone's clock, wherever the student is, and through
 * every change of the clocks there (India has none): the student never converts a time themselves. Written straight
 * into a calendar on the phone, which the student's account keeps in step with their other devices; no e-mail address
 * is asked for, and nothing about it goes to the studio. The app always writes the event itself, so that India's time
 * zone is on it: it is never handed to a calendar app to save, which may drop the zone.
 *
 * What is worked out (the weekly rule, where the event starts, what it was made from) is plain Kotlin, so the JVM unit
 * tests run it; [ClassCalendar] is the part that talks to the phone.
 */

/** India's time zone, as the calendar names it. */
const val INDIA_ZONE = "Asia/Kolkata"

/** How long before a class the calendar's own alert comes, in minutes. */
const val CALENDAR_ALERT_MIN = 10

/** The weekly rule of a batch's classes, "FREQ=WEEKLY;BYDAY=TU,TH,SA": India's weekdays, as the event is in India's
 *  time. Null for a batch with no days. */
fun weeklyRule(batch: BatchInfo): String? =
    batch.weekdays.takeIf { it.isNotEmpty() }?.joinToString(",", prefix = "FREQ=WEEKLY;BYDAY=") { it.name.take(2) }

/** Where the repeating event starts: the batch's first class on or after today in India, as a moment. Null for a batch
 *  with no days or no time. */
fun firstClass(batch: BatchInfo, now: Instant): Instant? {
    val start = batch.start ?: return null
    val days = batch.weekdays.takeIf { it.isNotEmpty() } ?: return null
    val today = now.atZone(IST).toLocalDate()
    return (0L..6L).map { today.plusDays(it) }.first { it.dayOfWeek in days }.atTime(start).atZone(IST).toInstant()
}

/** Whether a student has no weekly classes any more: in no batch, or in one that is closed, which the server gives with
 *  no days. A batch whose time cannot be read for now (the owner is retyping it), or that the server does not find and
 *  so gives with no length either, still has them. */
fun classesOver(batch: BatchInfo?): Boolean = batch == null || (batch.weekdays.isEmpty() && batch.minutes != null)

/** A class's length in minutes, for the calendar and the reminders: the batch's; from a server that gives none, the
 *  next class's; else an hour. */
fun classMinutes(batch: BatchInfo, sessions: List<ClassSession>): Int = batch.minutes ?: sessions.firstOrNull()?.minutes ?: 60

/** A batch's classes as the calendar takes them. [signature] is what the event was made from (the batch, its days, time,
 *  length and name): when any of it changes, the event is written again. */
data class ClassEvent(val title: String, val description: String, val start: Instant, val minutes: Int, val rule: String, val signature: String) {
    companion object {
        /** The classes of [batch] from [now] on, titled "<studio> · <batch>"; null when the batch has no days or no time,
         *  and so no weekly classes to enter. */
        fun of(batch: BatchInfo, sessions: List<ClassSession>, studio: String, description: String, now: Instant): ClassEvent? {
            val rule = weeklyRule(batch) ?: return null
            val start = firstClass(batch, now) ?: return null
            val minutes = classMinutes(batch, sessions)
            val signature = listOf(batch.key, batch.days.joinToString(","), batch.time.orEmpty(), minutes, batch.name).joinToString("|")
            return ClassEvent("$studio · ${batch.name}", description, start, minutes, rule, signature)
        }
    }
}

/** The event this app put in a calendar of the phone, for one student ([userId]): another student signing in on the
 *  same phone neither sees nor changes it. */
data class CalendarRecord(val userId: Int, val calendarId: Long, val eventId: Long, val signature: String) {
    fun saved(): String = JSONObject().put("user", userId).put("calendar", calendarId).put("event", eventId).put("signature", signature).toString()

    companion object {
        /** A record [saved] wrote; null if the text is missing or not one. */
        fun restore(text: String?): CalendarRecord? = try {
            if (text == null) null else JSONObject(text).let { CalendarRecord(it.getInt("user"), it.getLong("calendar"), it.getLong("event"), it.getString("signature")) }
        } catch (e: JSONException) {
            null
        }
    }
}

/** A calendar on the phone that can take the classes. [primaryGoogle]: a Google account's own calendar, the one the
 *  student most likely looks at. */
data class PhoneCalendar(val id: Long, val name: String, val account: String, val primaryGoogle: Boolean)

/** The phone's calendars, read and written through the calendar provider. Every call may fail (no permission, no
 *  calendar provider on the phone) and then answers as if there were nothing; none is made on the main thread by the
 *  app. */
class ClassCalendar(private val context: Context) {

    /** Whether the student has let the app read and write the calendar. */
    val allowed: Boolean get() = PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** The calendars that can take the classes: those the student may add events to, that show in the calendar app and
     *  are kept in step with their account. A Google account's own calendar comes first. */
    fun calendars(): List<PhoneCalendar> = attempt(emptyList()) {
        val columns = arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE, Calendars.IS_PRIMARY,
            Calendars.OWNER_ACCOUNT)
        val where = "${Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${Calendars.VISIBLE} = 1 AND ${Calendars.SYNC_EVENTS} = 1"
        val found = mutableListOf<PhoneCalendar>()
        context.contentResolver.query(Calendars.CONTENT_URI, columns, where, arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString()), null)?.use { rows ->
            while (rows.moveToNext()) {
                val account = rows.getString(2).orEmpty()
                val own = rows.getInt(4) == 1 || account.isNotEmpty() && account.equals(rows.getString(5), ignoreCase = true)
                found += PhoneCalendar(rows.getLong(0), rows.getString(1) ?: account, account, own && rows.getString(3) == GOOGLE)
            }
        }
        found.sortedWith(compareByDescending<PhoneCalendar> { it.primaryGoogle }.thenBy { it.name })
    }

    /** Enters the classes in a calendar, with the calendar's own alert before each; the event's id, or null if the
     *  calendar did not take it. */
    fun add(calendarId: Long, event: ClassEvent): Long? = attempt<Long?>(null) {
        val id = context.contentResolver.insert(Events.CONTENT_URI, values(event).apply { put(Events.CALENDAR_ID, calendarId) })?.let(ContentUris::parseId)
        if (id != null) {
            val alert = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, id)
                put(CalendarContract.Reminders.MINUTES, CALENDAR_ALERT_MIN)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            attempt(Unit) { context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, alert) } // the event stands without it
        }
        id
    }

    /** Writes the event again, for classes that have changed; false if it could not be. */
    fun rewrite(eventId: Long, event: ClassEvent): Boolean = attempt(false) {
        context.contentResolver.update(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), values(event), null, null) > 0
    }

    /** Whether the event is still in the calendar: the student may have deleted it there. True when that cannot be told. */
    fun has(eventId: Long): Boolean = attempt(true) {
        context.contentResolver.query(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), arrayOf(Events._ID, Events.DELETED), null, null, null)
            ?.use { it.moveToFirst() && it.getInt(1) == 0 } ?: true
    }

    /** Takes the event out of the calendar; false if it could not be. */
    fun remove(eventId: Long): Boolean = attempt(false) {
        context.contentResolver.delete(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), null, null)
        true
    }

    private fun values(event: ClassEvent) = ContentValues().apply {
        put(Events.TITLE, event.title)
        put(Events.DESCRIPTION, event.description)
        put(Events.DTSTART, event.start.toEpochMilli())
        put(Events.DURATION, "PT${event.minutes}M") // a repeating event has a length, not an end
        putNull(Events.DTEND)
        put(Events.RRULE, event.rule)
        put(Events.EVENT_TIMEZONE, INDIA_ZONE)
    }

    private fun <T> attempt(otherwise: T, block: () -> T): T = try {
        block()
    } catch (e: RuntimeException) { // SecurityException, or the provider's own: no calendar on the phone, a row gone
        Log.w(TAG, "the phone's calendar: ${e.javaClass.simpleName}")
        otherwise
    }

    companion object {
        private const val TAG = "SCA-Calendar"
        private const val GOOGLE = "com.google"
        val PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
    }
}
