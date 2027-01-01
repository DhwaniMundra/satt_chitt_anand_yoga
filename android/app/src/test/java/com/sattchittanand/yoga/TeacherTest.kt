package com.sattchittanand.yoga

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** What the teacher's screens work out before they show or send anything. */
class TeacherTest {
    private fun at(text: String) = Instant.parse(text)
    private fun batch(key: String) = BatchInfo(key, key, "", "07:00", listOf("tue", "thu", "sat"), 60)

    private fun session(id: Int, batch: String, startsAt: String, joined: List<Int> = emptyList(), curriculum: String? = "beginner") =
        ClassSession(id, at(startsAt), 60, batch(batch), null, hasLink = true, checkedIn = false, ownLink = false, joined = joined.size, curriculum = curriculum,
            byTag = true, joinedIds = joined)

    private fun day(sessions: List<ClassSession>, earlier: List<ClassSession> = emptyList()) =
        TeacherHome(sessions, emptyList(), TeacherSettings(null, null), 0, earlier)

    private fun student(id: Int, batch: String?, tag: String? = null, status: String = "approved", name: String = "Student $id", phone: String = "+919800000001") =
        Student(User(id, name, phone, "student", status, batch, null, tag), 0, null)

    private fun plan(key: String, vararg items: String) = Curriculum(key, key, "", items.map { PlanItem(it, 5, "breaths", "") })

    // ---------- a class ----------

    @Test fun aClassUnderWayOrWithinTwoHoursIsNear() {
        val home = day(listOf(session(1, "batch_2", "2027-01-05T05:00:00Z"), session(2, "batch_3", "2027-01-05T13:30:00Z")))
        assertNull("three hours before", home.classNear("batch_2", at("2027-01-05T02:00:00Z")))
        assertEquals(1, home.classNear("batch_2", at("2027-01-05T03:00:00Z"))?.id)
        assertEquals("under way", 1, home.classNear("batch_2", at("2027-01-05T05:59:00Z"))?.id)
        assertNull("over", home.classNear("batch_2", at("2027-01-05T06:00:00Z")))
        assertNull("another batch's", home.classNear("batch_3", at("2027-01-05T05:30:00Z")))
    }

    @Test fun aDayKeptOnThePhoneKeepsTodaysClassesOnceTheyEnd() {
        val kept = day(listOf(session(2, "batch_2", "2027-01-05T05:00:00Z"), session(3, "batch_3", "2027-01-05T13:30:00Z")),
            earlier = listOf(session(1, "batch_1", "2027-01-05T01:30:00Z")))
        val noon = kept.at(at("2027-01-05T06:30:00Z"))
        assertEquals(listOf(3), noon.sessions.map { it.id })
        assertEquals(listOf(1, 2), noon.earlier.map { it.id })
        assertEquals(listOf(1, 2, 3), noon.classes.map { it.id })
        assertEquals("the next day in India", emptyList<Int>(), kept.at(at("2027-01-05T19:00:00Z")).classes.map { it.id })
    }

    @Test fun theMembersOfAClassAreItsBatchAndWhoeverCheckedIn() {
        val students = listOf(student(1, "batch_2"), student(2, "batch_2"), student(3, "batch_1"), student(4, "batch_1"), student(5, "batch_2", status = "rejected"),
            student(6, null))
        assertEquals("those checked in first, one moved since among them", listOf(2, 3, 1),
            session(1, "batch_2", "2027-01-05T05:00:00Z", joined = listOf(2, 3)).members(students).map { it.user.id })
    }

    @Test fun eachTagInTheClassHasItsLineAndNoTagItsOwn() {
        val curricula = Curricula(emptyMap(), listOf(plan("beginner"), plan("intermediate"), plan("advanced")))
        val s = session(1, "batch_2", "2027-01-05T05:00:00Z")
        val members = listOf(student(1, "batch_2", "advanced"), student(2, "batch_2", "beginner"), student(3, "batch_2"), student(4, "batch_2", "beginner"),
            student(5, "batch_2", "a tag no longer there"))
        assertEquals(listOf(Triple("beginner", true, 2), Triple("advanced", true, 1), Triple("beginner", false, 2)),
            curricula.followed(s, members).map { Triple(it.plan.key, it.tag, it.students) })
        assertEquals(emptyList<Followed>(), curricula.followed(s, emptyList()))
    }

    @Test fun theFacesOfASequenceAreItsPosesFirst() {
        fun item(key: String, type: String) = key to LibraryItem(key, type, "", key, "", emptyList())
        val curricula = Curricula(mapOf(item("omkar", "meditation"), item("tadasana", "asana"), item("halasana", "asana")), emptyList())
        assertEquals(listOf("tadasana", "halasana"), curricula.faces(plan("x", "omkar", "tadasana", "omkar", "halasana"), 2))
        assertEquals(listOf("tadasana", "halasana", "omkar"), curricula.faces(plan("x", "omkar", "tadasana", "omkar", "halasana"), 5))
    }

    // ---------- the students ----------

    @Test fun aStudentIsFoundByNameOrNumber() {
        val asha = student(1, null, name = "Asha Kulkarni", phone = "+919800012345").user
        listOf("asha", "KUL", "98000", "98000 12345", "+91 98000", "09800012345", "१२३४५").forEach { assertTrue(it, asha.matches(it)) }
        listOf("sha", "98001", "99999").forEach { assertFalse(it, asha.matches(it)) }
        assertTrue(student(2, null, name = "आशा कुलकर्णी").user.matches("कुल"))
        assertTrue("a foreign number", student(3, null, phone = "+16505550123").user.matches("650 555"))
    }

    @Test fun aBatchPickedForAStudentStaysPicked() {
        val open = listOf("batch_1", "batch_2", "batch_3")
        assertEquals("the one she asked for", "batch_2", pickedOr(null, open, "batch_2"))
        assertEquals("she asks for another meanwhile", "batch_1", pickedOr("batch_1", open, "batch_3"))
        assertEquals("the one picked has closed", "batch_2", pickedOr("batch_1", open.drop(1), "batch_2"))
        assertNull(pickedOr(null, open, null))
    }

    // ---------- a batch ----------

    private val batch2 = BatchLink(BatchInfo("batch_2", "Batch 2", "", "7:00", listOf("sat", "tue", "thu"), 60), "https://meet.google.com/abc-defg-hij", 8)

    @Test fun onlyWhatWasChangedInABatchIsSent() {
        val before = BatchForm.of(batch2)
        assertEquals(listOf("tue", "thu", "sat") to "07:00", before.days to before.time)
        assertEquals("shown without its https://, and not sent for that", "meet.google.com/abc-defg-hij" to 0, before.link to before.changes(before).length())
        assertEquals("""{"days":["tue","wed","thu","sat"]}""", before.toggled("wed").changes(before).toString())
        assertEquals("an emptied link is sent, to be removed", "", before.copy(link = " ").changes(before).getString("meet_link"))
    }

    @Test fun aNewBatchNeedsANameADayAndATime() {
        val form = BatchForm(name = " Batch 4 ").toggled("fri").toggled("mon")
        assertFalse(form.complete)
        val complete = form.copy(time = "18:30")
        assertTrue(complete.complete)
        assertFalse(complete.toggled("fri").toggled("mon").complete)
        val sent = complete.changes(null)
        assertEquals("Batch 4", sent.getString("name"))
        assertEquals(listOf("mon", "fri"), sent.getJSONArray("days").strings())
        assertEquals("18:30" to 60, sent.getString("time") to sent.getInt("duration_min"))
        assertEquals("as the phone keeps it while it is filled", form, BatchForm.restore(form.saved()))
    }

    @Test fun everyStudentOfADeletedBatchNeedsAPlace() {
        assertEquals(mapOf(3 to "batch_1", 8 to "batch_1"), moves(listOf(3, 8), "batch_1", emptyMap()))
        assertNull(moves(listOf(3, 8), null, mapOf(3 to "batch_1")))
        assertEquals(mapOf(3 to "batch_1", 8 to "batch_3"), moves(listOf(3, 8), null, mapOf(3 to "batch_1", 8 to "batch_3", 9 to "batch_1")))
        assertEquals("an empty batch", emptyMap<Int, String>(), moves(emptyList(), null, emptyMap()))
    }

    // ---------- the library ----------

    @Test fun anItemWithWordsNotConfirmedIsADraft() {
        fun entry(words: String, confirmed: Boolean) = LibraryEntry.from(JSONObject("""{"key": "x", "type": "asana", "name": "X", "confirmed": $confirmed, $words}"""))
        assertTrue(entry(""""benefits": ["Calms"]""", false).draft)
        assertFalse(entry(""""benefits": ["Calms"]""", true).draft)
        assertFalse("nothing written yet", entry(""""benefits": []""", false).draft)
    }

    @Test fun aListIsTypedALineAnEntry() {
        assertEquals(listOf("Opens the chest", "Calms"), entries(" Opens the chest \n\n Calms\n"))
        assertTrue(entriesFit(List(12) { "x".repeat(200) }.joinToString("\n")))
        assertFalse(entriesFit(List(13) { "x" }.joinToString("\n")))
        assertFalse(entriesFit("x".repeat(201)))
    }

    // ---------- the chart ----------

    /** Fourteen days up to a day, with [came] on those given. */
    private fun days(last: String, vararg came: Pair<String, Int>) = LocalDate.parse(last).let { today ->
        (13L downTo 0L).map(today::minusDays).map { DayJoined(it, came.toMap()[it.toString()] ?: 0) }
    }

    @Test fun theChartHasLastWeekAndThisWithoutTheDaysNobodyComes() {
        // A Wednesday; classes on Tuesdays and Saturdays.
        val weeks = chartWeeks(days("2027-01-06", "2026-12-24" to 9, "2026-12-29" to 5, "2027-01-02" to 14, "2027-01-05" to 6))
        assertEquals(listOf("2026-12-29", "2027-01-02"), weeks[0].map { it.date.toString() })
        assertEquals(listOf(5, 14), weeks[0].map { it.joined })
        assertEquals("Saturday is still to come", listOf(6, null), weeks[1].map { it.joined })
        assertEquals("on a Sunday the week is whole", 7, chartWeeks(days("2027-01-10", *(4..10).map { "2027-01-%02d".format(it) to 1 }.toTypedArray()))[1].size)
        assertEquals(emptyList<List<ChartDay>>(), chartWeeks(days("2027-01-06")))
    }

    @Test fun theChartsLinesAreAtRoundNumbers() {
        assertEquals(listOf(5, 10, 15), chartLines(14))
        assertEquals(listOf(2, 4, 6), chartLines(6))
        assertEquals(listOf(1), chartLines(1))
        assertEquals(listOf(10, 20, 30), chartLines(21))
    }
}
