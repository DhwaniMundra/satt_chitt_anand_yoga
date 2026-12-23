package com.sattchittanand.yoga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/** A batch's classes as the phone's calendar takes them: one event repeating on India's weekdays, fixed to India's
 *  time, so the calendar shows each class at the right time wherever the phone is. */
class ClassCalendarTest {
    private val batch1 = BatchInfo("batch_1", "Batch 1", "Early morning in India.", "07:00", listOf("tue", "thu", "sat"), 60)
    private val batch3 = BatchInfo("batch_3", "Batch 3", "Evening in India.", "19:00", listOf("mon", "wed", "fri"), 60)
    private val monday = Instant.parse("2026-12-21T06:00:00Z") // Monday 21 December 2026, 11:30 AM in India

    private fun session(minutes: Int) = ClassSession(1, Instant.parse("2026-12-22T01:30:00Z"), minutes, batch1, null, false, false, false, 0, null)

    @Test fun theWeeklyRuleNamesIndiasWeekdays() {
        assertEquals("FREQ=WEEKLY;BYDAY=TU,TH,SA", weeklyRule(batch1))
        assertEquals("FREQ=WEEKLY;BYDAY=MO,WE,FR", weeklyRule(batch3))
        assertNull("no days, no classes to enter", weeklyRule(batch1.copy(days = emptyList())))
    }

    /** The entry leaves the calendar only then: the server gives a batch whose time the owner is retyping with none. */
    @Test fun theClassesAreOverOnlyInNoBatchOrAClosedOne() {
        assertTrue(classesOver(null))
        assertTrue("closed", classesOver(batch1.copy(days = emptyList())))
        val retyped = batch1.copy(time = null)
        assertNull(ClassEvent.of(retyped, emptyList(), "Satt Chitt Anand", "note", monday))
        assertFalse("no time for now", classesOver(retyped))
        assertFalse("a batch the server does not find", classesOver(BatchInfo("batch_1", "batch_1", "", null)))
        assertFalse(classesOver(batch1))
    }

    @Test fun theEventStartsAtTheFirstClassOnOrAfterTodayInIndia() {
        assertEquals("Tuesday 7:00 AM", Instant.parse("2026-12-22T01:30:00Z"), firstClass(batch1, monday))
        assertEquals("today, 7:00 PM", Instant.parse("2026-12-21T13:30:00Z"), firstClass(batch3, monday))
        // Today's class stays the first even once it has begun: the event is today's, and repeats from it.
        assertEquals(Instant.parse("2026-12-22T01:30:00Z"), firstClass(batch1, Instant.parse("2026-12-22T06:30:00Z")))
        // Sunday evening in California is already Monday in India: India's date decides.
        val sundayEveningInCalifornia = Instant.parse("2026-12-21T04:00:00Z") // Sunday 8 PM there, Monday 9:30 AM in India
        assertEquals(Instant.parse("2026-12-21T13:30:00Z"), firstClass(batch3, sundayEveningInCalifornia))
        assertNull(firstClass(batch1.copy(time = null), monday))
        assertNull(firstClass(batch1.copy(days = emptyList()), monday))
    }

    /** What went wrong before the app: a student in the US joined an hour late after her clocks changed. The event is
     *  in India's time zone, so each week's class is at 7:00 AM there, and the calendar moves it on her clock. */
    @Test fun theClassStaysAtIndiasTimeThroughAChangeOfClocksElsewhere() {
        assertEquals("Asia/Kolkata", INDIA_ZONE)
        val india = ZoneId.of(INDIA_ZONE)
        val california = ZoneId.of("America/Los_Angeles")
        val event = ClassEvent.of(batch1, emptyList(), "Satt Chitt Anand", "note", Instant.parse("2027-03-08T06:00:00Z"))!! // the week before 14 March 2027
        assertEquals(Instant.parse("2027-03-09T01:30:00Z"), event.start)
        // The calendar repeats the event on its own zone's clock: the same India time, a week on.
        val weeks = (0L..1L).map { event.start.atZone(india).plusWeeks(it).toInstant() }
        assertEquals(listOf("07:00", "07:00"), weeks.map { it.atZone(india).toLocalTime().toString() })
        assertEquals("5:30 PM, then 6:30 PM once the clocks there have gone forward", listOf("17:30", "18:30"), weeks.map { it.atZone(california).toLocalTime().toString() })
    }

    @Test fun theEventIsNamedForTheStudioAndTheBatchAndKnowsWhatItWasMadeFrom() {
        val event = ClassEvent.of(batch1, emptyList(), "Satt Chitt Anand", "Your class", monday)!!
        assertEquals("Satt Chitt Anand · Batch 1", event.title)
        assertEquals("Your class", event.description)
        assertEquals("FREQ=WEEKLY;BYDAY=TU,TH,SA", event.rule)
        assertEquals(60, event.minutes)
        // A week on, in other words: the same classes, so nothing to write again.
        val later = ClassEvent.of(batch1, emptyList(), "सत्·चित्·आनन्द", "आपकी कक्षा", monday.plusSeconds(7 * 86_400))!!
        assertEquals(event.signature, later.signature)
        // Another time, other days, another length, another name, another batch: written again.
        for (changed in listOf(batch1.copy(time = "07:30"), batch1.copy(days = listOf("tue", "thu")), batch1.copy(minutes = 75), batch1.copy(name = "Morning"),
            batch3.copy(days = batch1.days, time = batch1.time, name = batch1.name))) {
            assertNotEquals(changed.toString(), event.signature, ClassEvent.of(changed, emptyList(), "Satt Chitt Anand", "Your class", monday)!!.signature)
        }
        assertNull(ClassEvent.of(batch1.copy(time = null), emptyList(), "S", "n", monday))
        assertNull(ClassEvent.of(batch1.copy(days = emptyList()), emptyList(), "S", "n", monday))
    }

    @Test fun aClassIsAsLongAsItsBatchSaysElseAsTheNextClassElseAnHour() {
        assertEquals(75, classMinutes(batch1.copy(minutes = 75), listOf(session(55))))
        assertEquals("a server before v1.1 gives the batch no length", 55, classMinutes(batch1.copy(minutes = null), listOf(session(55))))
        assertEquals(60, classMinutes(batch1.copy(minutes = null), emptyList()))
    }

    @Test fun theCalendarEntryIsRememberedForItsStudent() {
        val record = CalendarRecord(7, 3L, 1_234_567_890_123L, "batch_1|tue,thu,sat|07:00|60|Batch 1")
        assertEquals(record, CalendarRecord.restore(record.saved()))
        assertNull(CalendarRecord.restore(null))
        assertNull(CalendarRecord.restore("not json"))
        assertNull(CalendarRecord.restore("{}"))
    }
}
