package com.sattchittanand.yoga

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** The student's month: which day of their own calendar each class and practice falls on, and which months there are to
 *  look at. */
class MonthTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val california = ZoneId.of("America/Los_Angeles")

    private fun came(at: String, vararg strain: String) = JoinedClass(Instant.parse(at), "Batch 1", "beginner", 3, 4, strain.toList())
    private fun alone(at: String, vararg strain: String) = SoloSession(Instant.parse(at), 20, listOf("Vajrasana", "Tadasana"), strain = strain.toList())
    private fun date(text: String) = LocalDate.parse(text)

    // ---------- the day a class falls on ----------

    /** Tuesday 1 December, 7:00 AM in India is Monday 30 November, 5:30 PM in California: another day, in another month. */
    /** The month's classes, practices on one's own and days with strain or pain. */
    private fun done(month: PracticeMonth) = month.days.values.let { days -> Triple(days.sumOf { it.classes.size }, days.sumOf { it.alone.size }, days.count { it.strain }) }

    @Test fun aMorningClassInIndiaIsOnTheDayBeforeInCalifornia() {
        val classes = listOf(came("2026-12-01T01:30:00Z"))
        assertEquals(setOf(date("2026-12-01")), practiceDays(classes, emptyList(), india).keys)
        assertEquals(setOf(date("2026-11-30")), practiceDays(classes, emptyList(), california).keys)
        assertEquals(1, PracticeMonth(YearMonth.of(2026, 11), practiceDays(classes, emptyList(), california)).days.size)
        assertEquals(0, PracticeMonth(YearMonth.of(2026, 12), practiceDays(classes, emptyList(), california)).days.size)
    }

    /** The day California's clocks go back has 25 hours, and the day they go forward has 23: what was done from its first
     *  minute to its last is on it, and nothing of the days beside it. */
    @Test fun aDayTheClocksChangeKeepsWhatWasDoneFromMidnightToMidnight() {
        val back = listOf("2026-11-01T06:59:00Z", "2026-11-01T07:00:00Z", "2026-11-01T09:30:00Z", "2026-11-02T07:59:00Z", "2026-11-02T08:00:00Z")
        val sunday = practiceDays(emptyList(), back.map { alone(it) }, california)
        assertEquals(mapOf(date("2026-10-31") to 1, date("2026-11-01") to 3, date("2026-11-02") to 1), sunday.mapValues { it.value.alone.size })
        val forward = listOf("2027-03-14T07:59:00Z", "2027-03-14T08:00:00Z", "2027-03-15T06:59:00Z", "2027-03-15T07:00:00Z")
        val spring = practiceDays(emptyList(), forward.map { alone(it) }, california)
        assertEquals(mapOf(date("2027-03-13") to 1, date("2027-03-14") to 2, date("2027-03-15") to 1), spring.mapValues { it.value.alone.size })
    }

    @Test fun aClassAndPracticeOnOnesOwnWithStrainShareTheirDay() {
        val days = practiceDays(listOf(came("2026-12-08T01:30:00Z")),
            listOf(alone("2026-12-08T13:30:00Z", "Vajrasana"), alone("2026-12-08T03:30:00Z"), alone("2026-12-09T13:30:00Z")), india)
        val tuesday = days.getValue(date("2026-12-08"))
        assertEquals(1 to 2, tuesday.classes.size to tuesday.alone.size)
        assertEquals("in the order of the day", listOf(emptyList(), listOf("Vajrasana")), tuesday.alone.map { it.strain })
        assertTrue(tuesday.strain)
        assertFalse(days.getValue(date("2026-12-09")).strain)
        val month = PracticeMonth(YearMonth.of(2026, 12), days)
        assertEquals(Triple(1, 3, 1), done(month))
    }

    @Test fun strainInAClassAndAloneOnOneDayIsOneDay() {
        val days = practiceDays(listOf(came("2026-12-08T01:30:00Z", "Vajrasana", "Ushtrasana")), listOf(alone("2026-12-08T13:30:00Z", "Vajrasana")), india)
        assertEquals(1, done(PracticeMonth(YearMonth.of(2026, 12), days)).third)
    }

    // ---------- the month ----------

    @Test fun aMonthTakesItsFirstAndLastDaysAndNoOthers() {
        val days = practiceDays(listOf("2026-11-30T18:29:00Z", "2026-11-30T18:30:00Z", "2026-12-31T18:29:00Z", "2026-12-31T18:30:00Z").map { came(it) },
            emptyList(), india) // a minute before and at midnight in India, at both ends of December
        assertEquals(setOf(date("2026-12-01"), date("2026-12-31")), PracticeMonth(YearMonth.of(2026, 12), days).days.keys)
    }

    @Test fun theWeeksRunMondayToSundayWithOtherMonthsDaysLeftEmpty() {
        val december = PracticeMonth(YearMonth.of(2026, 12), emptyMap()).weeks // begins on a Tuesday, ends on a Thursday
        assertEquals(listOf(null, 1, 2, 3, 4, 5, 6), december.first().map { it?.dayOfMonth })
        assertEquals(listOf(28, 29, 30, 31, null, null, null), december.last().map { it?.dayOfMonth })
        assertTrue(december.all { it.size == 7 })
        assertEquals((1..31).toList(), december.flatten().mapNotNull { it?.dayOfMonth })
        assertEquals("February 2027 is four whole weeks", 4 to 28, PracticeMonth(YearMonth.of(2027, 2), emptyMap()).weeks.let { it.size to it.flatten().filterNotNull().size })
        assertEquals("August 2026 touches six", 6, PracticeMonth(YearMonth.of(2026, 8), emptyMap()).weeks.size)
    }

    @Test fun aMonthWithNothingInItHasNoDays() {
        val month = PracticeMonth(YearMonth.of(2026, 12), practiceDays(listOf(came("2026-11-10T01:30:00Z")), emptyList(), india))
        assertEquals(emptyMap<LocalDate, PracticeDay>(), month.days)
        assertEquals(Triple(0, 0, 0), done(month))
    }

    // ---------- how far back ----------

    private fun months(now: String, zone: ZoneId) = monthsToShow(Instant.parse(now), zone).let { it.start.toString() to it.endInclusive.toString() }

    /** 90 days before 5 January is 7 October, so November is the oldest month read whole. */
    @Test fun theOldestMonthIsTheLastOneTheNinetyDaysHoldWholeAcrossTheYearsEnd() {
        assertEquals("2026-11" to "2027-01", months("2027-01-05T06:30:00Z", india))
        assertEquals("90 days before is 1 November at midnight", "2026-11" to "2027-01", months("2027-01-29T18:30:00Z", india))
        assertEquals("and a second later, no longer the whole of it", "2026-12" to "2027-01", months("2027-01-29T18:30:01Z", india))
    }

    /** At one moment it is already the new year in India and still the old one in California. */
    @Test fun theCurrentMonthIsTheStudentsOwn() {
        assertEquals("2026-11" to "2027-01", months("2026-12-31T20:00:00Z", india))
        assertEquals("2026-11" to "2026-12", months("2026-12-31T20:00:00Z", california))
    }

    /** 30 January in California, 90 days of 24 hours after 1 November at 12:00 AM: November began before the clocks went
     *  back there, so its midnight is an hour earlier than 90 of today's midnights ago. */
    @Test fun aMonthTheClocksChangedInIsWholeOnlyFromItsOwnMidnight() {
        assertEquals("2026-11", months("2027-01-30T07:00:00Z", california).first)
        assertEquals("2026-12", months("2027-01-30T08:00:00Z", california).first)
    }

    // ---------- what the server and the phone give ----------

    @Test fun theServerNamesTheItemsWithStrainAndAnOlderOneDoesNot() {
        val c = JSONObject("""{"at": "2026-12-08T01:30:00Z", "class": "Batch 1", "curriculum": "beginner", "mood_before": 3, "mood_after": 4}""")
        val s = JSONObject("""{"id": 7, "at": "2026-12-08T13:30:00Z", "minutes": 20, "items": ["Vajrasana", "Tadasana"]}""")
        assertEquals(emptyList<String>() to emptyList<String>(), JoinedClass.from(c).strain to SoloSession.from(s).strain)
        listOf(c, s).forEach { it.put("strain", org.json.JSONArray(listOf("Vajrasana"))) }
        assertEquals(listOf("Vajrasana") to listOf("Vajrasana"), JoinedClass.from(c).strain to SoloSession.from(s).strain)
    }

    /** What the outbox holds of a practice until the server lists it; one kept before the app wrote down its strain
     *  opens as well. */
    @Test fun aPracticeKeptOnThePhoneIsOnItsDayBeforeItIsSent() {
        val at = Instant.parse("2026-12-08T13:30:00Z")
        val kept = """{"at": ${at.toEpochMilli()}, "minutes": 12, "items": ["Vajrasana"], "run": "{}""""
        val waiting = SoloSession.kept(JSONObject("""$kept, "strain": ["Vajrasana"]}"""), notSent = true)
        assertEquals(SoloSession(at, 12, listOf("Vajrasana"), notSent = true, strain = listOf("Vajrasana")), waiting)
        assertTrue(practiceDays(emptyList(), listOf(waiting), india).getValue(date("2026-12-08")).strain)
        assertEquals(SoloSession(at, 12, listOf("Vajrasana")), SoloSession.kept(JSONObject("$kept}"), notSent = false))
    }

    private fun home(said: String) = Home.from(JSONObject("""{"user": {"id": 2, "name": "Asha", "phone": "", "role": "student", "status": "approved", "batch": "batch_1"},
        "batch": null, "studio": {"tagline": "", "teacher": {}}, "sessions": [], "group_link": null, "after_class": {"id": 4, "starts_at": "2026-12-08T01:30:00Z",
        "duration_min": 60, "batch": {"key": "batch_1", "name": "Batch 1"}, "checked_in": true, "curriculum": "beginner", "said": $said}}"""))

    @Test fun whatWasJustSaidOfAClassShowsBeforeTheServerHasIt() {
        val before = JoinedClass(Instant.parse("2026-12-05T01:30:00Z"), "Batch 1", "beginner", 3, 4)
        val today = JoinedClass(Instant.parse("2026-12-08T01:30:00Z"), "Batch 1", "beginner", 2, null)
        val said = home("""{"mood": 5, "items": [{"item": "vajrasana", "pain": 1}, {"item": "tadasana", "reaction": 3, "pain": 0}]}""")
        val shown = today.copy(moodAfter = 5, strain = listOf("VAJRASANA"))
        assertEquals("the mood before stays as read", listOf(shown, before), listOf(today, before).asSaid(said) { it.uppercase() })
        assertEquals("a class the server does not list yet", listOf(shown.copy(moodBefore = null), before), listOf(before).asSaid(said) { it.uppercase() })
        assertEquals("nothing said: as read", listOf(today, before), listOf(today, before).asSaid(home("null")) { it })
        assertEquals("the day not read", listOf(before), listOf(before).asSaid(null) { it })
    }

    @Test fun aClassCheckedInToAfterwardsShowsBeforeTheServerListsItAndOneNotCheckedInToDoesNot() {
        val day = home("null")
        val came = JoinedClass(Instant.parse("2026-12-08T01:30:00Z"), "Batch 1", "beginner", null, null)
        assertEquals(listOf(came), emptyList<JoinedClass>().asSaid(day) { it })
        assertEquals("a class the student was not in is never marked", emptyList<JoinedClass>(), emptyList<JoinedClass>().asSaid(day.checkedIn(4, false)) { it })
    }
}
