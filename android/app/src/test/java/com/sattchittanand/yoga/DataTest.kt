package com.sattchittanand.yoga

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

/** The server's JSON as the app reads it: a cell the owner left empty or wrote words in never stops a screen. */
class DataTest {
    private fun json(text: String) = JSONObject(text)

    @Test fun aCurriculumWithAnEmptyOrWordedDoseShowsTheRest() {
        val c = Curricula.from(json("""{
            "library": [{"key": "tadasana", "type": "asana", "level": null, "sanskrit": "ताड़ासन", "name": "Tadasana", "english": null},
                        {"key": "omkar", "type": null, "sanskrit": "ओंकार", "name": "Omkar", "english": "Om", "aliases": ["om"]}],
            "curricula": [{"key": "beginner", "name": "Beginner", "about": null, "items": [
                {"item": "tadasana", "dose": null, "unit": "breaths", "cue": "Stand tall."},
                {"item": "omkar", "dose": 3, "unit": null, "cue": null},
                {"item": "omkar", "dose": "5"},
                {"item": "tadasana", "dose": 0, "unit": "breaths", "cue": "Slowly."},
                {"item": "omkar", "dose": 2, "dose_label": "2.5", "unit": "minutes", "cue": "Easy."}]},
              {"key": "empty", "name": null}]
        }"""))
        val items = c.find("beginner")!!.items
        assertEquals("0 is no count, as null is", listOf(null, 3, 5, null, 2), items.map { it.dose })
        assertEquals("a count that is not whole, as written", listOf(null, null, null, null, "2.5"), items.map { it.doseLabel })
        assertEquals(listOf("breaths", "", "", "breaths", "minutes"), items.map { it.unit })
        assertEquals(listOf("Stand tall.", "", "", "Slowly.", "Easy."), items.map { it.cue })
        assertEquals("", c.find("beginner")!!.about)
        assertEquals(emptyList<PlanItem>(), c.find("empty")!!.items)
        assertEquals("", c.library.getValue("tadasana").english)
        assertEquals(emptyList<String>(), c.library.getValue("tadasana").aliases)
        assertEquals(listOf("om"), c.library.getValue("omkar").aliases)
    }

    private val studio = """{"tagline": "Truth", "teacher": {"name": "Ramit", "title": null, "bio": "Teaches"}}"""
    private val user = """{"id": 2, "name": "Asha", "phone": "+919000000002", "role": "student", "status": "approved", "batch": "beginner", "batch_since": null}"""
    private fun session(id: Int, extra: String = "") =
        """{"id": $id, "starts_at": "2026-11-18T01:30:00Z", "duration_min": 55, "batch": {"key": "beginner", "name": "Beginner", "about": null, "time": "07:00"},
            "meet_link": null, "has_link": false$extra}"""

    @Test fun theTodayTabOffersTheClassToSayHowItWentEvenWithoutACheckIn() {
        val home = Home.from(json("""{"user": $user, "batch": null, "studio": $studio, "sessions": [${session(5, ", \"checked_in\": false")}],
            "after_checkin": null, "after_class": ${session(4, ", \"checked_in\": false, \"curriculum\": \"beginner\", \"said\": null")}, "group_link": null}"""))
        val over = home.recent.single()
        assertEquals(4, over.id)
        assertFalse(over.session.checkedIn)
        assertNull(over.said)
        assertEquals("", home.studio.teacherTitle)
        assertEquals(true, home.checkedIn(5, true).sessions.single().checkedIn)
        assertEquals("the class to say how it went too", true, home.checkedIn(4, true).recent.single().session.checkedIn)
    }

    @Test fun aCheckInNotYetConfirmedIsKeptWithItsRequestId() {
        val pending = listOf(PendingCheckin(5, 3, "a1", "token-a"), PendingCheckin(9, 5, "b2", "token-b"))
        assertEquals(pending, PendingCheckin.restore(PendingCheckin.saved(pending)))
        assertEquals(emptyList<PendingCheckin>(), PendingCheckin.restore(null))
        assertEquals(emptyList<PendingCheckin>(), PendingCheckin.restore("not json"))
    }

    @Test fun aServerWithoutAfterClassGivesTheClassCheckedInTo() {
        val home = Home.from(json("""{"user": $user, "batch": null, "studio": $studio, "sessions": [],
            "after_checkin": ${session(4, ", \"said\": {\"mood\": 4, \"items\": [{\"item\": \"tadasana\", \"reaction\": null, \"pain\": 1, \"note\": null}]}")},
            "group_link": "https://t.me/x"}"""))
        assertTrue(home.recent.single().session.checkedIn)
        assertEquals(Said(4, listOf(ItemFeedback("tadasana", null, true, ""))), home.recent.single().said)
        assertEquals("https://t.me/x", home.groupLink)
    }

    @Test fun aClassSaidWithoutACheckInHasNoMoodBefore() {
        val c = JoinedClass.from(json("""{"date": "2026-11-18", "at": "2026-11-18T01:30:00Z", "class": "Beginner", "curriculum": null, "mood_before": null, "mood_after": 4}"""))
        assertNull(c.moodBefore)
        assertEquals(4, c.moodAfter)
    }

    @Test fun aClassReviewKeepsAStudentNoLongerInTheSheet() {
        val r = ClassReview.from(json("""{"curriculum": "beginner", "joined": 2, "answered": 2, "items": [{"item": "tadasana", "reactions": [0, 1, 0, 0],
            "pain": [{"note": "knee"}, {"name": "Meera", "note": null}], "notes": [{"name": null, "text": "Steady"}]}]}"""))
        assertEquals(listOf(null to "knee", "Meera" to null), r.items.single().pain)
        assertEquals(listOf(null to "Steady"), r.items.single().notes)
    }

    @Test fun theTeacherHomeWithTheGroupCodeClearedInTheSheet() {
        val t = TeacherHome.from(json("""{"sessions": [${session(1, ", \"own_link\": false, \"joined\": 0, \"curriculum\": \"beginner\"")}],
            "batches": [{"key": "beginner", "name": "Beginner", "about": "x", "days": [], "time": null, "meet_link": null}],
            "settings": {"group_link": null, "group_code": null}, "pending_students": 0}"""))
        assertNull(t.settings.groupCode)
        assertEquals("beginner", t.sessions.single().curriculum)
    }

    @Test fun theTeacherHomeWithTodaysClassesOverAndAClassTimeOfItsOwn() {
        val t = TeacherHome.from(json("""{"sessions": [${session(2, ", \"time_set\": true")}], "earlier": [${session(1, "")}],
            "batches": [], "settings": {}, "pending_students": 0}"""))
        assertEquals(listOf(2 to true), t.sessions.map { it.id to it.timeSet })
        assertEquals(listOf(1 to false), t.earlier.map { it.id to it.timeSet })
        val before = TeacherHome.from(json("""{"sessions": [], "batches": [], "settings": {}}"""))
        assertEquals("a server without them: none", emptyList<ClassSession>(), before.earlier)
    }

    // ---------- v1.1: batches by day and time, the batch asked for, tags, answers that are all optional ----------

    private val batch2 = """{"key": "batch_2", "name": "Batch 2", "about": "Mid-morning in India.", "days": ["tue", "thu", "sat"], "time": "10:30", "duration_min": 60}"""

    @Test fun aBatchMeetsOnItsDaysAtItsTimeInIndia() {
        val b = BatchInfo.from(json(batch2))
        assertEquals(listOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY), b.weekdays)
        assertEquals(LocalTime.of(10, 30), b.start)
        assertEquals(60, b.minutes)
        // What the owner types in the Sheet is read kindly; what is no day is left out, and a day is counted once.
        val typed = BatchInfo.from(json("""{"key": "b", "name": "B", "about": null, "days": ["Tue", " saturday ", "funday", "tue"], "time": "7:00", "duration_min": 0}"""))
        assertEquals(listOf(DayOfWeek.TUESDAY, DayOfWeek.SATURDAY), typed.weekdays)
        assertEquals(LocalTime.of(7, 0), typed.start)
        assertNull("0 is no length", typed.minutes)
        // A server before v1.1 gives no length; a batch whose days and time are yet to be written has none.
        val old = BatchInfo.from(json("""{"key": "beginner", "name": "Beginner", "about": "x", "days": [], "time": null}"""))
        assertEquals(emptyList<DayOfWeek>(), old.weekdays)
        assertNull(old.start)
        assertNull(old.minutes)
        assertNull("words where the time goes", BatchInfo.from(json("""{"key": "b", "name": "B", "time": "soon"}""")).start)
    }

    private fun student(more: String) = """{"id": 7, "name": "Neha", "phone": "+919800000007", "role": "student", $more}"""

    @Test fun aStudentCarriesTheirTagAndTheBatchTheyAskedFor() {
        val neha = User.from(json(student(""""status": "pending", "batch": null, "batch_since": null, "tag": null, "tag_since": null, "preferred_batch": "batch_2"""")))
        assertEquals("batch_2", neha.preferredBatch)
        assertNull(neha.tag)
        assertTrue("signed up, and waiting for the teacher to confirm the batch", neha.isWaiting)

        val placed = User.from(json(student(""""status": "approved", "batch": "batch_1", "batch_since": "2026-12-01T04:00:00Z", "tag": "intermediate",
            "tag_since": "2026-12-02T05:30:00Z", "preferred_batch": null""")))
        assertEquals("intermediate" to Instant.parse("2026-12-02T05:30:00Z"), placed.tag to placed.tagSince)
        assertNull("placing clears what was asked for", placed.preferredBatch)
        assertFalse(placed.isWaiting)

        // Approved before the batches went by day and time: in no batch yet, the old batch kept as the tag.
        val before = User.from(json(student(""""status": "approved", "batch": null, "batch_since": null, "tag": "beginner", "tag_since": "some day", "preferred_batch": null""")))
        assertTrue(before.isApproved && before.isWaiting)
        assertEquals("beginner", before.tag)
        assertNull("a moment that is none", before.tagSince)

        val old = User.from(json(user)) // a server before v1.1 says none of the three
        assertEquals(Triple(null, null, null), Triple(old.tag, old.tagSince, old.preferredBatch))
        assertFalse("removed: waiting for no one", User.from(json(student(""""status": "rejected", "batch": null"""))).isWaiting)
        assertFalse(User.from(json("""{"id": 1, "name": "Ramit", "phone": "", "role": "teacher", "status": "approved", "batch": null}""")).isWaiting)
    }

    @Test fun theStudioListsTheBatchesAStudentMayAskFor() {
        val s = Studio.from(json("""{"name": "Satt Chitt Anand", "tagline": "Truth", "since": 1994, "teacher": {"name": "Ramit", "title": "Teacher", "bio": "Teaches"},
            "batches": [$batch2, {"key": "", "name": "A row with no key"}]}"""))
        assertEquals("Satt Chitt Anand", s.name)
        assertEquals(listOf("batch_2"), s.batches.map { it.key })
        assertEquals("Batch 2", s.batch("batch_2")?.name)
        assertNull("a batch that has closed is no longer listed", s.batch("beginner"))
        assertNull(s.batch(null))
        val old = Studio.from(json(studio))
        assertEquals("a server before v1.1: no name, no batches", "" to emptyList<BatchInfo>(), old.name to old.batches)
    }

    @Test fun aStudentNotYetPlacedHasNoClassesButTheBatchesToAskFor() {
        val waiting = student(""""status": "pending", "batch": null, "preferred_batch": "batch_2"""")
        val home = Home.from(json("""{"user": $waiting, "batch": null, "studio": {"name": "S", "tagline": "t", "teacher": {}, "batches": [$batch2]}, "sessions": [],
            "after_class": null, "group_link": null}"""))
        assertNull(home.batch)
        assertTrue(home.user.isWaiting)
        assertEquals("Batch 2", home.studio.batch(home.user.preferredBatch)?.name)
        assertNull("no classes to be reminded of", ReminderFacts.of(home, Instant.parse("2026-12-21T06:00:00Z")))
    }

    @Test fun everyAnswerAboutOneselfIsOptional() {
        val read = Intake.from(json("""{"age": null, "height_cm": null, "weight_kg": 58, "food": null, "meals": "", "pain": ["knee"], "pain_note": null,
            "ratings": [{"item": "tadasana", "reaction": 3, "pain": 0}], "updated_at": "2026-12-01T04:00:00Z", "suggested_batch": "beginner",
            "suggested_tag": "pain_management"}"""))
        assertEquals(Intake(null, null, 58, null, null, listOf("knee"), null, listOf(IntakeRating("tadasana", 3, false)), "pain_management"), read)

        // Sent: the answers given and no others, and of the poses those something was said about.
        val sent = Intake(34, null, null, "vegetarian", null, listOf("knee", "back"), null,
            listOf(IntakeRating("tadasana", null, false), IntakeRating("vajrasana", null, true), IntakeRating("setu_bandhasana", 2, false))).json()
        assertEquals(setOf("age", "food", "pain", "ratings"), sent.keys().asSequence().toSet())
        assertEquals(34 to "vegetarian", sent.getInt("age") to sent.getString("food"))
        assertEquals("knee, back", sent.getString("pain"))
        assertEquals(listOf("vajrasana", "setu_bandhasana"), sent.getJSONArray("ratings").map { it.getString("item") })

        val nothing = Intake(null, null, null, null, null, emptyList(), null, listOf(IntakeRating("tadasana", null, false))).json()
        assertEquals("answers taken back: a send with none", setOf("ratings"), nothing.keys().asSequence().toSet())
        assertEquals(0, nothing.getJSONArray("ratings").length())
    }

    @Test fun aStudentOnTheTeachersListCarriesWhatTheyAskedForAndTheTagTheirAnswersPointTo() {
        val s = Student.from(json(student(""""status": "pending", "batch": null, "tag": null, "preferred_batch": "batch_2", "joined": 0,
            "intake": {"age": null, "pain": [], "ratings": [], "suggested_batch": null, "suggested_tag": "beginner"}""")))
        assertEquals("batch_2", s.user.preferredBatch)
        assertTrue(s.user.isWaiting)
        assertEquals("beginner", s.intake?.suggestedTag)
        assertNull(s.intake?.age)
        assertNull("no answers yet", Student.from(json(student(""""status": "pending", "batch": null, "joined": 0, "intake": null"""))).intake)
    }

    @Test fun aClassFollowsEachStudentsTagUnlessTheTeacherChoseOneSequenceForIt() {
        val t = TeacherHome.from(json("""{"sessions": [
            ${session(1, ", \"curriculum\": \"beginner\", \"own_curriculum\": null")},
            ${session(2, ", \"curriculum\": \"advanced\", \"own_curriculum\": \"advanced\"")},
            ${session(3, ", \"curriculum\": \"beginner\"")}],
            "batches": [${batch2.dropLast(1)}, "meet_link": "https://meet.google.com/abc-defg-hij"}], "settings": {}, "pending_students": 2}"""))
        assertEquals("a server before v1.1 says nothing of whose sequence", listOf(true, true, false), t.sessions.map { it.byTag })
        assertEquals(listOf(null, "advanced", null), t.sessions.map { it.ownCurriculum })
        assertEquals("what a student with no tag sees, still a sequence", listOf("beginner", "advanced", "beginner"), t.sessions.map { it.curriculum })
        assertEquals(2, t.pendingStudents)
        assertEquals(LocalTime.of(10, 30), t.batch("batch_2")!!.info.start)
        assertEquals("https://meet.google.com/abc-defg-hij", t.batch("batch_2")!!.meetLink)
    }

    @Test fun aClassReviewNamesEverySequenceFollowedInIt() {
        val r = ClassReview.from(json("""{"curriculum": "beginner", "curricula": ["beginner", "pain_management", ""], "joined": 2, "answered": 0, "items": []}"""))
        assertEquals(listOf("beginner", "pain_management"), r.curricula)
        assertEquals(0, r.cameLater)
        assertEquals(1, ClassReview.from(json("""{"curriculum": "beginner", "joined": 2, "answered": 1, "came_later": 1, "items": []}""")).cameLater)
        val old = ClassReview.from(json("""{"curriculum": "beginner", "joined": 0, "answered": 0, "items": []}"""))
        assertEquals("a server before v1.1: the one", emptyList<String>() to "beginner", old.curricula to old.curriculum)
    }

    @Test fun aRefusedInputIsNamedByItsField() {
        fun problem(text: String) = problemCode(JSONArray(text))
        assertEquals("too_long:pain_note:600", problem("""[{"type": "string_too_long", "loc": ["body", "pain_note"], "msg": "", "ctx": {"max_length": 600}}]"""))
        assertEquals("too_long:note:1000", problem("""[{"type": "string_too_long", "loc": ["body", "entries", 0, "note"], "ctx": {"max_length": 1000}}]"""))
        assertEquals("range:height_cm", problem("""[{"type": "less_than_equal", "loc": ["body", "height_cm"]}, {"type": "missing", "loc": ["body", "age"]}]"""))
        assertEquals("invalid:lang", problem("""[{"type": "literal_error", "loc": ["query", "lang"]}]"""))
        assertEquals("generic", problem("[]"))
    }

    @Test fun devanagariDigitsReadAsLatinOnes() {
        assertEquals("18:30", latinDigits("१८:३०"))
        assertEquals("7:05 pm", latinDigits("७:०५ pm"))
        assertEquals("55", latinDigits("55"))
    }

    @Test fun lengthsAreCountedInCodePointsAsTheServerCountsThem() {
        val hindi = "घुटने में दर्द" // Devanagari is all in the BMP: as many code points as chars
        assertEquals(14, hindi.codePointLength())
        assertEquals(14, hindi.length)
        assertEquals("घुटने", hindi.limitedTo(5))
        val faces = "🙂🙂🙂" // outside the BMP: two chars each, one code point each
        assertEquals(3, faces.codePointLength())
        assertEquals("🙂🙂", faces.limitedTo(2))
        assertEquals(hindi, hindi.limitedTo(600))
    }

    @Test fun aPracticeOnOnesOwnCarriesItsIdWhenTheServerGivesOne() {
        val o = json("""{"id": 7, "date": "2026-11-20", "at": "2026-11-20T03:00:00Z", "minutes": 20, "items": ["Vajrasana"]}""")
        assertEquals(7, SoloSession.from(o).id)
        o.remove("id")
        assertNull(SoloSession.from(o).id)
    }

    @Test fun theStopwatchStopsAtAnHour() {
        val start = 1_000_000L
        var run = SoloRun.start(listOf("vajrasana"), null, start).toggled(start)
        assertEquals(SoloRun.MAX_HOLD_MS, run.held(start + 2 * SoloRun.MAX_HOLD_MS))
        run = run.stopped(start + 2 * SoloRun.MAX_HOLD_MS)
        assertEquals(listOf(3600), run.entries().map { it.heldSeconds })
    }

    @Test fun aPracticeOpenedAgainKeepsTheLengthAndTheEndItWasFirstFinishedWith() {
        val run = SoloRun.start(listOf("vajrasana"), null, 1_000).copy(firstMinutes = 20, firstEndedAt = 1_763_700_000_000)
        val back = SoloRun.restore(run.saved())!!
        assertEquals(20 to 1_763_700_000_000L, back.firstMinutes to back.firstEndedAt)
        assertEquals("moved after a restart, the end on the wall clock stays", 1_763_700_000_000L, back.shifted(-5_000).firstEndedAt)
        val fresh = SoloRun.restore(SoloRun.start(listOf("vajrasana"), null, 1_000).saved())!!
        assertEquals(null to null, fresh.firstMinutes to fresh.firstEndedAt)
    }

    @Test fun aRunInProgressIsKeptAndRestoredAsTyped() {
        val start = 5_000L
        val run = SoloRun.start(listOf("vajrasana", "tadasana"), "beginner", start).toggled(start + 1_000)
            .changed(ItemFeedback("vajrasana", 3, true, "  knee ")).moved(1, start + 31_000).toggled(start + 40_000)
        val back = SoloRun.restore(run.saved())!!
        assertEquals(run, back)
        assertEquals(run.copy(startedAt = start - 12_000, runningSince = start + 28_000), back.shifted(-12_000))
        assertNull(SoloRun.restore("not json"))
        assertNull(SoloRun.restore("""{"started_at": 1, "at": 3, "held_ms": [0], "said": [{"item": "x"}]}"""))
    }

    @Test fun aUsersPhotoAndWhetherTheServerKeepsPhotos() {
        fun user(more: String) = User.from(json("""{"id": 3, "name": "Asha", "phone": "+91", "role": "student", "status": "approved", "batch": null, "batch_since": null$more}"""))
        val with = user(""", "photo_at": "2027-01-01T04:00:00Z", "status_since": "2026-12-24T04:00:00Z"""")
        assertEquals(Instant.parse("2027-01-01T04:00:00Z"), with.photoAt)
        assertEquals(Instant.parse("2026-12-24T04:00:00Z"), with.statusSince)
        assertEquals(null to true, user(""", "photo_at": null""").let { it.photoAt to it.canHavePhoto })
        assertEquals("a server that knows no photos", null to false, user("").let { it.photoAt to it.canHavePhoto })
    }

    @Test fun anItemsBenefitsAreThereOnceConfirmedAndADeletedOneIsNoChoice() {
        val c = Curricula.from(json("""{"library": [
            {"key": "tadasana", "type": "asana", "sanskrit": "", "name": "Tadasana", "english": "", "body_parts": ["Legs"], "benefits": ["Steadies", " "], "cautions": []},
            {"key": "vakrasana", "type": "asana", "sanskrit": "", "name": "Vakrasana", "english": "", "hidden": true}], "curricula": []}"""))
        assertEquals(listOf("Legs") to listOf("Steadies"), c.library.getValue("tadasana").let { it.bodyParts to it.benefits })
        assertEquals(emptyList<String>(), c.library.getValue("vakrasana").benefits)
        assertEquals("it still names past practice", listOf("tadasana"), c.choices.map { it.key })
    }

    @Test fun theTeachersLibrarySaysWhatIsConfirmedAndWhereEachItemIsUsed() {
        val entry = LibraryEntry.from(json("""{"key": "tadasana", "type": "asana", "level": 1, "sanskrit": "", "name": "Tadasana", "english": "", "body_parts": [],
            "benefits": ["Steadies"], "cautions": [], "confirmed": false, "used_in": ["beginner", "pain_management"]}"""))
        assertEquals(listOf("beginner", "pain_management"), entry.usedIn)
        assertEquals(listOf("Steadies") to false, entry.item.benefits to entry.confirmed)
    }

    @Test fun insightsWithAndWithoutTheTwoWeeks() {
        val before = """{"students": {"approved": 2}, "mood_change": 0.4, "mood_pairs": 90, "sessions": [], "feedback": []"""
        val old = Insights.from(json("$before}"))
        assertEquals(null to null, old.days to old.strains)
        assertEquals("the moods of every class so far are not shown as two weeks'", null to 0, old.moodChange to old.moodPairs)
        val now = Insights.from(json("""$before, "mood_change_14d": 1.1, "mood_pairs_14d": 34, "days": [{"date": "2026-12-31", "joined": 0}, {"date": "2027-01-01", "joined": 4}],
            "strains": [{"student_id": 3, "name": "Asha", "item": "vajrasana", "at": "2027-01-01T04:00:00Z", "note": null}]}"""))
        assertEquals(1.1 to 34, now.moodChange to now.moodPairs)
        assertEquals(listOf(0, 4), now.days!!.map { it.joined })
        assertEquals(StrainReport(3, "Asha", "vajrasana", Instant.parse("2027-01-01T04:00:00Z"), null), now.strains!!.single())
    }

    @Test fun theStudiosWordsAreThereInEachLanguage() {
        val studio = JSONObject(File("../../content/studio.json").readText())
        listOf("en", "hi", "mr").map { StudioWords.from(studio, it) }.forEach { words ->
            assertEquals(3, words.name.size)
            assertEquals(4, words.teacherKnownFor.filter { it.isNotBlank() }.size)
        }
    }
}
