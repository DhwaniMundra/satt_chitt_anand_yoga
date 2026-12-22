package com.sattchittanand.yoga

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sattchittanand.yoga.ui.IST
import com.sattchittanand.yoga.ui.timeParts
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle

/*
 * A reminder before each class, shown by the phone itself, at the class's moment whatever the phone's time zone and
 * whatever its clocks do. The phone works the classes out from what it last read of the Today tab, kept in the app's
 * preferences ([ReminderFacts]), and sets one alarm at a time, for the next reminder: after every read of the Today
 * tab, when the setting changes, when the phone starts or the app is updated (both drop the alarm), and after each
 * reminder. Nothing runs in between, and nothing is asked of the server.
 *
 * What is worked out (which classes, which reminder is next) is plain Kotlin, so the JVM unit tests run it;
 * [Reminders] is the part that talks to the phone.
 */

/** A class as the reminders know it: when it starts and how long it is. */
data class ClassTime(val start: Instant, val minutes: Int) {
    val end: Instant get() = start.plusSeconds(minutes * 60L)
}

/** The reminder to set: [at], for the class [of]. */
data class Reminder(val at: Instant, val of: ClassTime)

/** A read of the Today tab lists the classes of this many days in India, its own day first. */
const val READ_DAYS = 7L

/** How long after a read the batch's weekly pattern is still taken as true, in days: by then the app has been opened
 *  again, or the reminders stop rather than go on for classes that may have changed. */
const val PATTERN_DAYS = 28L

/** The classes to remind of, soonest first. For the days a read of the Today tab covers (the day of [readAt] in India
 *  and the six after) they are the classes it listed ([sessions]): one the teacher moved has its own time there, and
 *  one called off is not there. After those days they follow the batch's weekly pattern ([days] and [time], in India;
 *  [minutes] long), up to [PATTERN_DAYS] days after the read. */
fun classesAhead(sessions: List<ClassTime>, readAt: Instant, days: List<DayOfWeek>, time: LocalTime?, minutes: Int): List<ClassTime> {
    val readDay = readAt.atZone(IST).toLocalDate()
    val covered = readDay.plusDays(READ_DAYS - 1)
    val listed = sessions.maxOfOrNull { it.start }?.atZone(IST)?.toLocalDate() // a server may list more days than seven
    val from = (if (listed != null && listed.isAfter(covered)) listed else covered).plusDays(1)
    val until = readAt.plus(Duration.ofDays(PATTERN_DAYS))
    val pattern = if (time == null || days.isEmpty()) emptyList() else generateSequence(from) { it.plusDays(1) }
        .takeWhile { !it.isAfter(readDay.plusDays(PATTERN_DAYS)) }.filter { it.dayOfWeek in days }
        .map { ClassTime(it.atTime(time).atZone(IST).toInstant(), minutes) }.filter { it.start <= until }.toList()
    return (sessions + pattern).sortedBy { it.start }
}

/** The next reminder at [now], [lead] minutes before a class: for the soonest class whose time to remind has not
 *  passed. A class whose time to remind has passed gets none (the phone was off, the reminders were switched on late,
 *  or the student has just had the app open), so no reminder ever comes twice or late. Null with reminders off ([lead]
 *  0) or no class ahead. */
fun nextReminder(now: Instant, sessions: List<ClassTime>, readAt: Instant, days: List<DayOfWeek>, time: LocalTime?, minutes: Int, lead: Int): Reminder? {
    if (lead <= 0) return null
    return classesAhead(sessions, readAt, days, time, minutes).firstNotNullOfOrNull { c ->
        c.start.minusSeconds(lead * 60L).takeIf { it > now }?.let { Reminder(it, c) }
    }
}

/** What the reminders are worked out from, kept on the phone for the signed-in student ([userId]): the batch as last
 *  read (its name, and its days, time and length for the weekly pattern), when ([readAt]), and the classes that read
 *  listed. */
data class ReminderFacts(val userId: Int, val readAt: Instant, val batch: BatchInfo, val minutes: Int, val sessions: List<ClassTime>) {
    fun classes(): List<ClassTime> = classesAhead(sessions, readAt, batch.weekdays, batch.start, minutes)

    fun next(now: Instant, lead: Int): Reminder? = nextReminder(now, sessions, readAt, batch.weekdays, batch.start, minutes, lead)

    /** The class starting at [start], if a reminder set for it is still to be shown at [now]: reminders are on, the class
     *  still stands as the phone knows it, and it has not started. */
    fun due(start: Instant, now: Instant, lead: Int): ClassTime? = if (lead <= 0 || now >= start) null else classes().firstOrNull { it.start == start }

    fun saved(): String = JSONObject().put("user", userId).put("read_at", readAt.toEpochMilli()).put("batch", batch.name)
        .put("days", JSONArray(batch.days)).put("time", batch.time ?: JSONObject.NULL).put("minutes", minutes)
        .put("sessions", JSONArray(sessions.map { JSONArray().put(it.start.toEpochMilli()).put(it.minutes) })).toString()

    companion object {
        /** The facts of a day read at [readAt]; null for a student in no batch (not yet placed, or removed), who has no
         *  classes to be reminded of. */
        fun of(day: Home, readAt: Instant): ReminderFacts? {
            val batch = day.batch ?: return null
            return ReminderFacts(day.user.id, readAt, batch, classMinutes(batch, day.sessions), day.sessions.map { ClassTime(it.startsAt, it.minutes) })
        }

        /** The facts [saved] wrote; null if the text is missing or not theirs. */
        fun restore(text: String?): ReminderFacts? = try {
            if (text == null) null else JSONObject(text).let { o ->
                val days = o.getJSONArray("days").strings()
                val sessions = o.getJSONArray("sessions").let { a -> (0 until a.length()).map { a.getJSONArray(it) } }
                    .map { ClassTime(Instant.ofEpochMilli(it.getLong(0)), it.getInt(1)) }
                ReminderFacts(o.getInt("user"), Instant.ofEpochMilli(o.getLong("read_at")), BatchInfo("", o.getString("batch"), "", o.str("time"), days),
                    o.getInt("minutes"), sessions)
            }
        } catch (e: JSONException) {
            null
        }
    }
}

/** The phone's side of the reminders: the one alarm, and the notification it shows. */
object Reminders {
    /** How many minutes before class the phone reminds, unless the student chooses otherwise. */
    const val DEFAULT_LEAD = 30

    /** What the student may choose: no reminder, or so many minutes before class. */
    val LEADS = listOf(0, 10, 30, 60)

    const val ACTION = "com.sattchittanand.yoga.CLASS_REMINDER"
    const val START = "start"
    private const val CHANNEL = "class_reminders"
    private const val NOTIFICATION = 1

    /** Whether a reminder can show: the student has allowed the app's notifications, and has not switched the class
     *  reminders off in the phone's settings. */
    fun canNotify(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Sets the alarm for the next reminder, in place of the one before, or takes it away when there is none to come:
     *  no reminder wanted, no student signed in, no batch, or no class the phone knows of. Exact where the phone lets
     *  the app be; else as near as the phone allows, even while it idles. */
    fun schedule(context: Context, now: Instant = Instant.now()) {
        val prefs = Prefs(context)
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val next = ReminderFacts.restore(prefs.reminderFacts)?.next(now, prefs.reminderLead)
        val alarm = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION)
            .putExtra(START, next?.of?.start?.toEpochMilli() ?: 0L), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (next == null) return alarms.cancel(alarm)
        val at = next.at.toEpochMilli()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
        } catch (e: SecurityException) { // exact alarms taken away between the question and the call
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
        }
    }

    /** Shows the reminder for the class starting at [start], unless it is no longer due ([ReminderFacts.due]) or the
     *  phone may not show it. In the language chosen in the app: the class's time on the phone's clock, and India's too
     *  when they differ, then "<batch> starts in N minutes", N counted from now. A tap opens the app; the reminder
     *  goes by itself when the class ends. */
    fun show(context: Context, start: Instant, now: Instant = Instant.now()) {
        val prefs = Prefs(context)
        val facts = ReminderFacts.restore(prefs.reminderFacts) ?: return
        val due = facts.due(start, now, prefs.reminderLead) ?: return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val words = context.inAppLanguage()
        manager.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH))
        if (!canNotify(context)) return
        val locale = words.resources.configuration.locales[0]
        val clock = DateTimeFormatter.ofPattern("h:mm a", locale).withDecimalStyle(DecimalStyle.of(locale))
        val left = ((Duration.between(now, due.start).seconds + 59) / 60).toInt().coerceAtLeast(1) // whole minutes, rounded up
        // As the launcher opens the app: the app as it stands comes to the front, or it starts.
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val open = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val reminder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(timeParts(due.start, ZoneId.systemDefault(), clock).toList().filterNotNull().joinToString(" · "))
            .setContentText(words.resources.getQuantityString(R.plurals.reminder_starts_in, left, facts.batch.name, left))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setTimeoutAfter(Duration.between(now, due.end).toMillis())
            .build()
        manager.notify(NOTIFICATION, reminder)
    }
}

/** Hears the alarm, and the phone starting or the app being updated, both of which drop the alarm: shows the reminder
 *  that is due, if any, and sets the next. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Reminders.ACTION -> Reminders.show(context, Instant.ofEpochMilli(intent.getLongExtra(Reminders.START, 0L)))
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            else -> return
        }
        Reminders.schedule(context)
    }
}
