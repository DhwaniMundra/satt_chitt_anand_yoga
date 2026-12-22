package com.sattchittanand.yoga

import com.sattchittanand.yoga.ui.batchStarts
import com.sattchittanand.yoga.ui.batchTimeParts
import com.sattchittanand.yoga.ui.daysFromToday
import com.sattchittanand.yoga.ui.timeParts
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Days and times on the student's own calendar: a student in California is 13 and a half hours behind India. */
class DatesTest {
    private val california = ZoneId.of("America/Los_Angeles")
    private val india = ZoneId.of("Asia/Kolkata")
    private val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    @Test fun aClassTimeAbroadHasItsIndiaTimeApartForItsOwnLine() {
        val sevenInIndia = Instant.parse("2026-11-23T01:30:00Z") // Monday 7:00 AM in India
        assertEquals("5:30 PM" to "7:00 AM IST", timeParts(sevenInIndia, california, clock))
        assertEquals("7:00 AM" to null, timeParts(sevenInIndia, india, clock))
    }

    // ---------- a batch's days and time: India's, shown where the student is ----------

    private val day = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    private val batch1 = BatchInfo("batch_1", "Batch 1", "", "07:00", listOf("tue", "thu", "sat"), 60)
    private val batch3 = BatchInfo("batch_3", "Batch 3", "", "19:00", listOf("mon", "wed", "fri"), 60)

    /** 7:00 AM on Tuesday in India is Monday evening in California: the days move with the time. */
    @Test fun aBatchMeetsOnOtherDaysAndAtAnotherTimeAbroadWithIndiasBeside() {
        val winter = Instant.parse("2026-12-21T06:00:00Z") // Monday 11:30 AM in India, Sunday 10 PM in California
        assertEquals("Mon, Wed, Fri 5:30 PM" to "Tue, Thu, Sat 7:00 AM IST", batchTimeParts(batch1, winter, california, day, clock))
        assertEquals("Mon, Wed, Fri 5:30 AM" to "Mon, Wed, Fri 7:00 PM IST", batchTimeParts(batch3, winter, california, day, clock))
        assertEquals("in India, the one line", "Tue, Thu, Sat 7:00 AM" to null, batchTimeParts(batch1, winter, india, day, clock))
    }

    /** India keeps one time all year; California's clocks go forward in March. The class that was at 5:30 PM is at
     *  6:30 PM, and the app says so without the student working it out: what went wrong before the app. */
    @Test fun theSameClassIsAnHourLaterAbroadOnceTheClocksThereGoForward() {
        val summer = Instant.parse("2027-06-14T06:00:00Z") // a Monday
        assertEquals("Mon, Wed, Fri 6:30 PM" to "Tue, Thu, Sat 7:00 AM IST", batchTimeParts(batch1, summer, california, day, clock))
        // In the week the clocks change (Sunday 14 March 2027), each day's next class has its own time: Saturday's class
        // is before the change, Tuesday's and Thursday's after it.
        val friday = Instant.parse("2027-03-12T06:30:00Z") // Friday noon in India
        assertEquals("Mon, Wed 6:30 PM; Fri 5:30 PM" to "Tue, Thu, Sat 7:00 AM IST", batchTimeParts(batch1, friday, california, day, clock))
    }

    @Test fun eachDaysNextClassIsTheOneNotYetStarted() {
        val tuesdayAfterItStarted = Instant.parse("2026-12-22T02:00:00Z") // Tuesday 7:30 AM in India: today's class has begun
        assertEquals(listOf("2026-12-29T01:30:00Z", "2026-12-24T01:30:00Z", "2026-12-26T01:30:00Z").map(Instant::parse), batchStarts(batch1, tuesdayAfterItStarted))
        val beforeIt = Instant.parse("2026-12-22T01:00:00Z") // 6:30 AM: today's is still to come
        assertEquals(Instant.parse("2026-12-22T01:30:00Z"), batchStarts(batch1, beforeIt).first())
    }

    @Test fun aBatchWithNoDaysOrNoTimeHasNothingToShow() {
        val now = Instant.parse("2026-12-21T06:00:00Z")
        assertNull(batchTimeParts(batch1.copy(days = emptyList()), now, california, day, clock))
        assertNull(batchTimeParts(batch1.copy(time = null), now, india, day, clock))
        assertEquals(emptyList<Instant>(), batchStarts(batch1.copy(time = "soon"), now))
    }

    /** "You can change it until …": twelve hours after a class that ended at 7:55 AM in India. */
    @Test fun theLastMomentToChangeIsTomorrowInIndiaButTodayInCalifornia() {
        val closes = Instant.parse("2026-11-20T14:25:00Z") // Friday 7:55 PM in India, 6:25 AM in California
        val now = Instant.parse("2026-11-20T03:00:00Z") // Friday 8:30 AM in India, Thursday 7:00 PM in California
        assertEquals(0L, daysFromToday(closes, now, india))
        assertEquals(1L, daysFromToday(closes, now, california))
    }

    /** The first time an item was practised: an evening class in California is the next morning's date in India. */
    @Test fun anItemsFirstTimeIsTheDayOfItsOldestEntryWhereTheStudentIs() {
        val history = ItemHistory.from(JSONObject("""{"item": "vajrasana", "in_class": 2, "solo": 0, "first": "2026-11-23", "reaction_trend": null,
            "holds": null, "strain_or_pain": {"times": 0, "last": null}, "feedback": [], "entries": [
              {"date": "2026-11-24", "at": "2026-11-24T01:30:00Z", "kind": "class", "hold_s": null, "reaction": 3, "pain": 0, "note": null},
              {"date": "2026-11-23", "at": "2026-11-23T01:30:00Z", "kind": "class", "hold_s": null, "reaction": 2, "pain": 0, "note": null}]}"""))
        val oldest = history.entries.last().at
        assertEquals(LocalDate.parse("2026-11-22"), oldest.atZone(california).toLocalDate()) // Sunday evening there
        assertEquals(LocalDate.parse("2026-11-23"), oldest.atZone(india).toLocalDate())
        val mondayInCalifornia = Instant.parse("2026-11-23T17:00:00Z") // Monday 9 AM there, Monday 10:30 PM in India
        assertEquals("yesterday in California, not today as India's date would say", -1L, daysFromToday(oldest, mondayInCalifornia, california))
    }
}
