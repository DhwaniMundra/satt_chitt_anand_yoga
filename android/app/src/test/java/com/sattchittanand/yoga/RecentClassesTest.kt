package com.sattchittanand.yoga

import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The classes that are over, for a week after each: which one the Today tab asks about, and what the phone has sent of them. */
class RecentClassesTest {

    private val moods = """{"mood": 4, "items": []}"""

    /** A class of an hour that began at [startsAt], as GET /home gives it in `recent`. */
    private fun recent(id: Int, startsAt: String, checkedIn: Boolean = false, said: String = "null", faces: Boolean = false) =
        """{"id": $id, "starts_at": "$startsAt", "duration_min": 60, "batch": {"key": "batch_1", "name": "Batch 1"}, "checked_in": $checkedIn,
            "curriculum": "beginner", "said": $said, "mood_open": $faces, "closes_at": "${Instant.parse(startsAt).plusSeconds(3600 + SAY_S)}"}"""

    private fun home(vararg recent: String, after: String = "null") = Home.from(JSONObject("""{"user": {"id": 2, "name": "Asha", "phone": "", "role": "student",
        "status": "approved", "batch": "batch_1"}, "batch": null, "studio": {"tagline": "", "teacher": {}}, "sessions": [], "group_link": null,
        "after_class": $after, "recent": [${recent.joinToString()}]}"""))

    private val tuesday = "2027-01-05T01:30:00Z"
    private val thursday = "2027-01-07T01:30:00Z"
    private val saturday = "2027-01-09T01:30:00Z"
    private val saturdayNoon = Instant.parse("2027-01-09T06:30:00Z")
    private val sunday = Instant.parse("2027-01-10T06:30:00Z")

    private fun write(kind: String, session: Int, body: String) = PendingWrite(kind, "$session", "/sessions/$session", body, "r1", "token-a")

    // ---------- the class asked about ----------

    @Test fun theCardAsksAboutTheNewestClassAndNoOther() {
        val day = home(recent(9, saturday, faces = true), recent(8, thursday, checkedIn = true), recent(7, tuesday))
        assertEquals(9, day.toAsk(saturdayNoon, emptySet())!!.id)
        assertNull("put aside: quiet, with two older ones nothing was said of", day.toAsk(saturdayNoon, setOf(9)))
        assertEquals("until the next class ends", 10, home(recent(10, "2027-01-12T01:30:00Z"), recent(9, saturday))
            .toAsk(Instant.parse("2027-01-12T06:30:00Z"), setOf(9))!!.id)
        assertNull(home().toAsk(saturdayNoon, emptySet()))
    }

    @Test fun aClassJustSaidStaysOnTheCardWhileTheFacesAreAsked() {
        val day = home(recent(9, saturday, checkedIn = true, said = moods, faces = true), recent(8, thursday))
        assertEquals(9, day.toAsk(saturdayNoon, emptySet())!!.id)
        assertNull("the next day, quiet", day.toAsk(sunday, emptySet()))
    }

    @Test fun theRowCountsTheOtherClassesNothingWasSaidOfButNotThoseTheStudentWasNotIn() {
        val day = home(recent(9, saturday, faces = true), recent(8, thursday, checkedIn = true), recent(7, tuesday), recent(6, "2027-01-04T01:30:00Z", checkedIn = true, said = moods))
        val asked = day.toAsk(saturdayNoon, emptySet())
        assertEquals("but the one on the card, and the one told about", 2, day.toTell(asked, emptySet()))
        assertEquals("not this time, for Tuesday's", 1, day.toTell(asked, setOf(7)))
        assertEquals("later, for the class checked in to, which still waits", 2, day.toTell(asked, setOf(8)))
        assertEquals("not this time, for the newest", 2, day.toTell(day.toAsk(saturdayNoon, setOf(9)), setOf(9)))
        assertEquals("nothing left to tell", 0, home(recent(9, saturday)).let { it.toTell(it.toAsk(sunday, setOf(9)), setOf(9)) })
    }

    @Test fun aClassClosesAWeekAfterItEnds() {
        val day = home(recent(9, saturday), recent(7, tuesday))
        assertEquals(listOf(9, 7), day.at(Instant.parse("2027-01-12T02:29:59Z")).recent.map { it.id })
        assertEquals(listOf(9), day.at(Instant.parse("2027-01-12T02:30:00Z")).recent.map { it.id })
    }

    // ---------- the faces, for twelve hours ----------

    @Test fun theFacesAreAskedForTwelveHoursAndNoLonger() {
        val c = home(recent(9, saturday, faces = true)).recent.single() // over at 02:30 UTC
        assertTrue(c.asksFaces(Instant.parse("2027-01-09T14:29:59Z")))
        assertFalse("a day kept on the phone goes by its own clock", c.asksFaces(Instant.parse("2027-01-09T14:30:00Z")))
        assertFalse("nor once the server has closed them", home(recent(9, saturday)).recent.single().asksFaces(saturdayNoon))
        assertTrue("the rest stays open", sunday < c.closesAt)
    }

    // ---------- what the server gives ----------

    @Test fun aClassInItsLastMinutesComesFirstAndNoneComesTwice() {
        val day = home(recent(8, thursday), after = recent(9, saturday))
        assertEquals(listOf(9, 8), day.recent.map { it.id })
        assertTrue(day.later)
        val same = home(recent(9, saturday, faces = true), after = recent(9, saturday))
        assertEquals(listOf(9), same.recent.map { it.id })
        assertEquals(Instant.parse("2027-01-16T02:30:00Z"), same.recent.single().closesAt)
    }

    @Test fun aServerWithoutTheWeekGivesOneClassForTwelveHours() {
        val day = Home.from(JSONObject("""{"user": {"id": 2, "name": "Asha", "phone": "", "role": "student", "status": "approved", "batch": "batch_1"},
            "batch": null, "studio": {"tagline": "", "teacher": {}}, "sessions": [], "group_link": null, "after_class": ${recent(9, saturday)}}"""))
        assertFalse(day.later)
        assertEquals(Instant.parse("2027-01-09T14:30:00Z"), day.recent.single().closesAt)
        assertTrue(day.recent.single().asksFaces(saturdayNoon))
    }

    // ---------- what the phone has sent ----------

    @Test fun havingBeenThereShowsBeforeTheServerHasItAndCanBeTakenBack() {
        val c = home(recent(8, thursday)).recent.single()
        assertTrue(c.with(listOf(write(PendingWrite.CAME, 8, """{"came": true}"""))).session.checkedIn)
        assertFalse("another class's", c.with(listOf(write(PendingWrite.CAME, 7, """{"came": true}"""))).session.checkedIn)
        val read = home(recent(8, thursday, checkedIn = true)).recent.single() // read before it was taken back
        assertFalse(read.with(listOf(write(PendingWrite.CAME, 8, """{"came": false}"""))).session.checkedIn)
        assertTrue("nothing sent: as read", read.with(emptyList()).session.checkedIn)
    }

    @Test fun toSayHowAClassWentIsToHaveBeenThere() {
        val c = home(recent(8, thursday)).recent.single()
        val items = write(PendingWrite.AFTER_ITEMS, 8, """{"entries": [{"item": "vajrasana", "reaction": 3, "pain": 1, "note": null}]}""")
        val shown = c.with(listOf(items))
        assertEquals(Said(null, listOf(ItemFeedback("vajrasana", 3, true, ""))), shown.said)
        assertTrue(shown.session.checkedIn)
        val before = home(recent(8, thursday, checkedIn = true, said = moods)).recent.single()
        assertEquals("the mood the server has stays", 4, before.with(listOf(items)).said!!.mood)
        assertNull("refused: as the server has it", c.with(listOf(items.copy(refused = "after_closed"))).said)
    }

    @Test fun whatIsSaidOnAnotherPhoneShowsOnceTheServerHadThisOnes() {
        val here = write(PendingWrite.AFTER_ITEMS, 8, """{"entries": [{"item": "vajrasana", "reaction": 1, "pain": 0, "note": null}]}""").copy(landed = true)
        val other = """{"mood": null, "items": [{"item": "vajrasana", "reaction": 4, "pain": 0, "note": null}]}"""
        val day = home(recent(8, thursday, checkedIn = true, said = other)).recent.single()
        assertEquals("a day perhaps asked for before it landed", 1, day.with(listOf(here)).said!!.items.single().reaction)
        assertEquals("one asked for after", 4, day.with(listOf(here.copy(known = true))).said!!.items.single().reaction)
        val undone = home(recent(8, thursday)).recent.single() // taken back on the other phone
        assertFalse(undone.with(listOf(write(PendingWrite.CAME, 8, """{"came": true}""").copy(landed = true, known = true))).session.checkedIn)
    }
}
