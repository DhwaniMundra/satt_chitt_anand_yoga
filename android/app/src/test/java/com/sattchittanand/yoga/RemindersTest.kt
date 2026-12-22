package com.sattchittanand.yoga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Which classes the phone reminds of, and when: worked out on the phone from the last read of the Today tab, as
 *  moments, so a reminder comes at the class's own time whatever the phone's zone and clocks. */
class RemindersTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val batch1 = BatchInfo("batch_1", "Batch 1", "", "07:00", listOf("tue", "thu", "sat"), 60)
    private val days = batch1.weekdays
    private val seven = batch1.start

    /** A moment in India: a date, and a time of day (7:00 AM unless said). */
    private fun at(date: String, time: String = "07:00"): Instant = LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(india).toInstant()

    /** The Today tab read on Monday 21 December 2026 at 11:30 AM in India: the week's classes are on the 22nd, 24th and 26th. */
    private val read = Instant.parse("2026-12-21T06:00:00Z")
    private val listed = listOf("2026-12-22", "2026-12-24", "2026-12-26").map { ClassTime(at(it), 60) }

    @Test fun theClassesAheadAreThoseReadThenTheBatchsWeeklyPatternForFourWeeks() {
        val ahead = classesAhead(listed, read, days, seven, 60)
        val expected = listOf("2026-12-22", "2026-12-24", "2026-12-26", "2026-12-29", "2026-12-31", "2027-01-02", "2027-01-05", "2027-01-07", "2027-01-09",
            "2027-01-12", "2027-01-14", "2027-01-16")
        assertEquals(expected.map { at(it) }, ahead.map { it.start })
        assertTrue(ahead.all { it.minutes == 60 })
        assertTrue("each at 7:00 AM in India, as a moment: 1:30 AM UTC", ahead.all { it.start.toString().endsWith("T01:30:00Z") })
    }

    /** Within the week read, only what the server listed counts: the pattern never brings back a class the teacher
     *  moved or called off. */
    @Test fun aClassTheTeacherMovedOrCalledOffIsRemindedOfAsRead() {
        val week = listOf(ClassTime(at("2026-12-22"), 60), ClassTime(at("2026-12-24", "18:30"), 45)) // Thursday moved to the evening, Saturday called off
        val ahead = classesAhead(week, read, days, seven, 60)
        assertEquals(listOf(at("2026-12-22"), at("2026-12-24", "18:30"), at("2026-12-29")), ahead.take(3).map { it.start })
        assertEquals(45, ahead[1].minutes)
        assertFalse(at("2026-12-24") in ahead.map { it.start })
        assertFalse(at("2026-12-26") in ahead.map { it.start })
        assertEquals("Thursday's reminder, for the evening", at("2026-12-24", "18:00"), nextReminder(at("2026-12-22", "09:00"), week, read, days, seven, 60, 30)!!.at)
    }

    @Test fun theNextReminderIsForTheSoonestClassWhoseTimeToRemindHasNotPassed() {
        assertEquals(Reminder(at("2026-12-22", "06:30"), listed[0]), nextReminder(read, listed, read, days, seven, 60, 30))
        // 6:40 AM on Tuesday: the half hour before has begun, so no late reminder; Thursday's is next.
        val late = at("2026-12-22", "06:40")
        assertEquals(Reminder(at("2026-12-24", "06:30"), listed[1]), nextReminder(late, listed, read, days, seven, 60, 30))
        assertEquals("ten minutes before is still to come", at("2026-12-22", "06:50"), nextReminder(late, listed, read, days, seven, 60, 10)!!.at)
        // At the reminder's own moment it is being shown: the next to set is the one after.
        assertEquals(at("2026-12-24", "06:30"), nextReminder(at("2026-12-22", "06:30"), listed, read, days, seven, 60, 30)!!.at)
        assertEquals("an hour before", at("2026-12-22", "06:00"), nextReminder(read, listed, read, days, seven, 60, 60)!!.at)
        assertNull("switched off", nextReminder(read, listed, read, days, seven, 60, 0))
    }

    @Test fun afterTheWeekReadTheRemindersFollowThePatternAndStopFourWeeksOn() {
        // The app not opened since Monday: on Sunday, Tuesday's class comes from the batch's days and time.
        assertEquals(at("2026-12-29", "06:30"), nextReminder(at("2026-12-27", "12:00"), listed, read, days, seven, 60, 30)!!.at)
        assertEquals("the last, on 16 January", at("2027-01-16", "06:30"), nextReminder(at("2027-01-15", "12:00"), listed, read, days, seven, 60, 30)!!.at)
        assertNull("then none, until the app is opened again", nextReminder(at("2027-01-16", "06:31"), listed, read, days, seven, 60, 30))
        // A batch with no time gives no pattern: the classes read, and no more.
        assertNull(nextReminder(at("2026-12-27", "12:00"), listed, read, days, null, 60, 30))
        assertNull(nextReminder(at("2026-12-27", "12:00"), listed, read, emptyList(), seven, 60, 30))
    }

    @Test fun aServerThatListsMoreThanAWeekIsNotCountedTwice() {
        val twoWeeks = listed + listOf("2026-12-29", "2026-12-31", "2027-01-02").map { ClassTime(at(it), 60) }
        val ahead = classesAhead(twoWeeks, read, days, seven, 60)
        assertEquals(ahead.map { it.start }.distinct(), ahead.map { it.start })
        assertEquals(12, ahead.size)
    }

    /** The clocks in California go forward on Sunday 14 March 2027: the reminder is a moment, half an hour before
     *  7:00 AM in India, and so 5:00 PM there one week and 6:00 PM the next. */
    @Test fun aReminderComesAtTheClasssMomentWhateverTheClocksDoWhereThePhoneIs() {
        val california = ZoneId.of("America/Los_Angeles")
        val week = listOf("2027-03-09", "2027-03-11", "2027-03-13").map { ClassTime(at(it), 60) }
        val readThen = at("2027-03-08", "11:30")
        val before = nextReminder(readThen, week, readThen, days, seven, 60, 30)!!.at
        val after = nextReminder(at("2027-03-14", "12:00"), week, readThen, days, seven, 60, 30)!!.at
        assertEquals(listOf("06:30", "06:30"), listOf(before, after).map { it.atZone(india).toLocalTime().toString() })
        assertEquals(listOf("2027-03-08T17:00", "2027-03-15T18:00"), listOf(before, after).map { it.atZone(california).toLocalDateTime().toString() })
    }

    @Test fun theFactsAreKeptOnThePhoneAndRestoredForTheNextAlarm() {
        val facts = ReminderFacts(7, read, batch1, 60, listed)
        val back = ReminderFacts.restore(facts.saved())!!
        assertEquals(7 to read, back.userId to back.readAt)
        assertEquals("Batch 1", back.batch.name)
        assertEquals(days to seven, back.batch.weekdays to back.batch.start)
        assertEquals(60 to listed, back.minutes to back.sessions)
        assertEquals(facts.classes(), back.classes())
        assertEquals(facts.next(read, 30), back.next(read, 30))
        assertNull(ReminderFacts.restore(null))
        assertNull(ReminderFacts.restore("not json"))
        assertNull(ReminderFacts.restore("{}"))
    }

    @Test fun aReminderIsShownOnlyWhileItsClassStillStands() {
        val facts = ReminderFacts(7, read, batch1, 60, listed)
        val tuesday = at("2026-12-22")
        assertEquals(listed[0], facts.due(tuesday, at("2026-12-22", "06:30"), 30))
        assertNull("the class has begun", facts.due(tuesday, tuesday, 30))
        assertNull("reminders switched off since the alarm was set", facts.due(tuesday, at("2026-12-22", "06:30"), 0))
        assertNull("no such class any more", facts.due(at("2026-12-23"), at("2026-12-23", "06:30"), 30))
    }

    @Test fun theChoicesAreOffOrTenThirtyOrSixtyMinutesWithThirtyUnlessChanged() {
        assertEquals(listOf(0, 10, 30, 60), Reminders.LEADS)
        assertEquals(30, Reminders.DEFAULT_LEAD)
    }
}
