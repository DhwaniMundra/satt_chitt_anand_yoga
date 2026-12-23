package com.sattchittanand.yoga

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A class whose list of poses the teacher changes while it runs: what becomes of the answers a student has given, and
 *  the teacher's changes themselves. */
class ClassSequenceTest {
    private fun said(pose: String, reaction: Int? = 3, pain: Boolean = false, note: String = "") = ItemFeedback(pose, reaction, pain, note)
    private val knee = said("vajrasana", 2, pain = true, note = "Left knee")

    /** Tadasana steady, and Vajrasana with effort, a strain and a note; Shavasana not yet answered. */
    private val half = ClassAnswers.open(listOf("tadasana", "vajrasana", "shavasana"), null).changed(said("tadasana")).changed(knee)

    // ---------- the answers, when the class changes ----------

    @Test fun aPoseStillThereKeepsItsAnswerWhereverItMoves() {
        val now = half.following(listOf("vajrasana", "shavasana", "tadasana"))
        assertEquals(listOf("vajrasana", "shavasana", "tadasana"), now.poses)
        assertEquals(listOf(knee, said("tadasana")), listOf(now.of("vajrasana"), now.of("tadasana")))
        assertEquals(emptyList<String>(), now.gone)
    }

    @Test fun aNewPoseIsBlank() {
        val now = half.following(listOf("tadasana", "bhujangasana", "vajrasana", "shavasana"))
        assertFalse(now.of("bhujangasana").said)
        assertEquals("what was said is all that is sent", listOf("tadasana", "vajrasana"), now.toSend.map { it.item })
    }

    @Test fun aPoseTakenOutGoesUnlessItWasAnswered() {
        val now = half.following(listOf("tadasana"))
        assertEquals("shavasana, not answered, is gone; vajrasana comes last", listOf("tadasana") to listOf("vajrasana"), now.poses to now.gone)
        assertEquals("with its strain and its note, and it is still sent", listOf(said("tadasana"), knee), now.toSend)
    }

    @Test fun anAnswerOutlastsTwoChangesInARow() {
        val now = half.following(listOf("tadasana", "bhujangasana")).changed(said("bhujangasana", 4)).following(listOf("trikonasana"))
        assertEquals(listOf("trikonasana") to listOf("tadasana", "vajrasana", "bhujangasana"), now.poses to now.gone)
        assertEquals(listOf(said("tadasana"), knee, said("bhujangasana", 4)), now.toSend)
    }

    @Test fun aPoseTakenOutAndPutBackHasItsAnswerAgain() {
        val back = half.following(listOf("tadasana")).following(listOf("tadasana", "vajrasana", "shavasana"))
        assertEquals(half, back)
    }

    @Test fun aPoseTakenOutCanStillBeChangedOrCleared() {
        val without = half.following(listOf("tadasana"))
        val cleared = without.changed(said("vajrasana", null))
        assertEquals("in view under the finger that cleared it", listOf("vajrasana"), cleared.gone)
        assertEquals("but not sent", listOf("tadasana"), cleared.toSend.map { it.item })
        assertEquals("and gone at the next change", emptyList<String>(), cleared.following(listOf("tadasana", "shavasana")).gone)
        assertEquals("changed, it is sent as changed", 4, without.changed(knee.copy(reaction = 4)).toSend.last().reaction)
    }

    @Test fun aPoseTouchedAndClearedIsNoAnswer() {
        val touched = half.changed(said("shavasana")).changed(said("shavasana", null))
        assertEquals(listOf("vajrasana"), touched.following(listOf("tadasana")).gone)
    }

    @Test fun strainAloneOrANoteAloneIsAnAnswer() {
        val form = ClassAnswers.open(listOf("a", "b", "c"), null).changed(said("a", null, pain = true)).changed(said("b", null, note = "Tight"))
        assertEquals(listOf("a", "b"), form.following(listOf("d")).gone)
    }

    @Test fun theFormKnowsWhenTheClassHasChanged() {
        assertFalse(half.differsFrom(listOf("tadasana", "vajrasana", "shavasana")))
        assertFalse("a pose the format lists twice is one card", half.differsFrom(listOf("tadasana", "vajrasana", "tadasana", "shavasana")))
        assertTrue("another order is a change", half.differsFrom(listOf("vajrasana", "tadasana", "shavasana")))
    }

    /** Sent already, or waiting on the phone to be sent: opened again after a change, it holds all that was said. */
    @Test fun openedAgainAfterItWasSentItShowsWhatWasSaid() {
        val before = Said(4, listOf(said("tadasana"), knee))
        val form = ClassAnswers.open(listOf("tadasana", "bhujangasana"), before)
        assertEquals(listOf("vajrasana"), form.gone)
        assertEquals("sent again as it is, nothing is lost", before.items, form.toSend)
    }

    @Test fun theFormIsKeptAsItIsWhenTheScreenIsMadeAnew() {
        val now = half.following(listOf("tadasana", "bhujangasana"))
        assertEquals(now, ClassAnswers.restore(now.saved()))
        val changing = ClassAnswers.open(listOf("tadasana"), Said(null, listOf(knee))).changed(said("tadasana"))
        assertEquals("with what it changes", changing, ClassAnswers.restore(changing.saved()))
    }

    // ---------- the answers, when the day brings some from the student's other phone ----------

    private fun entries(form: ClassAnswers) = form.body()?.getJSONArray("entries")?.map(ItemFeedback::from)
    private fun seen(body: JSONObject?) = body?.getJSONArray("seen")?.map { it.getString("item") }

    @Test fun answersThatComeWithTheDayFillAFormNothingWasSaidIn() {
        val open = ClassAnswers.open(listOf("tadasana", "vajrasana"), null)
        assertNull("nothing said, nothing sent", open.body())
        val filled = open.over(Said(4, listOf(knee)))
        assertEquals(knee, filled.of("vajrasana"))
        assertEquals("sent as it is, the strain stays", listOf(knee), entries(filled))
        assertEquals(listOf("vajrasana"), seen(filled.body()))
    }

    @Test fun whatWasSaidHereStaysOverWhatComesWithTheDay() {
        val here = ClassAnswers.open(listOf("tadasana", "vajrasana"), null).changed(said("vajrasana", 4)).changed(said("tadasana", 1))
        val both = here.over(Said(null, listOf(knee, said("shavasana", 2))))
        assertEquals("her word here, with the strain and the note she has not taken back", said("vajrasana", 4, pain = true, note = "Left knee"), both.of("vajrasana"))
        assertEquals(1 to 2, both.of("tadasana").reaction to both.of("shavasana").reaction)
        assertEquals("a pose the class does not have", listOf("shavasana"), both.gone)
    }

    @Test fun onlyWhatWasChangedHereOutlastsASecondChangeElsewhere() {
        val here = ClassAnswers.open(listOf("tadasana", "vajrasana"), Said(3, listOf(said("tadasana", 2), knee))).changed(knee.copy(pain = false))
        val both = here.over(Said(3, listOf(said("tadasana", 4), knee.copy(note = "Both knees"))))
        assertEquals("the strain taken back here, the rest as said there", said("vajrasana", 2, note = "Both knees"), both.of("vajrasana"))
        assertEquals(4, both.of("tadasana").reaction)
        assertEquals("taken back there", null, here.over(Said(3, listOf(knee))).of("tadasana").reaction)
    }

    @Test fun whatIsSentSaysWhatItsFormShowed() {
        val fresh = ClassAnswers.open(listOf("tadasana", "vajrasana"), null).changed(knee)
        assertEquals("the form showed no answer: one from her other phone is not hers to lose", emptyList<String>(), seen(fresh.body()))
        val cleared = ClassAnswers.open(listOf("tadasana", "vajrasana"), Said(null, listOf(said("tadasana"), knee))).changed(said("tadasana", null))
        assertEquals(listOf("vajrasana") to listOf("tadasana", "vajrasana"), entries(cleared)!!.map { it.item } to seen(cleared.body()))
        // Not sent yet when she opens it again: the pose cleared then is still said to have been shown.
        val again = ClassAnswers.open(listOf("tadasana", "vajrasana"), Said(null, entries(cleared)!!))
        assertEquals(listOf("vajrasana", "tadasana"), seen(again.body(waiting = cleared.body())))
    }

    @Test fun thePosesAddedSinceSheAnswered() {
        val seen = listOf("tadasana", "vajrasana")
        assertEquals(2, posesAdded(listOf("tadasana", "bhujangasana", "shavasana"), seen))
        assertEquals("taken out or moved, none is added", 0, posesAdded(listOf("vajrasana"), seen))
        assertEquals("answered from another phone", 0, posesAdded(listOf("bhujangasana"), null))
    }

    /** What the outbox holds of her answers does not know of the class's list, so a change leaves it as it was. */
    @Test fun anAnswerWaitingToBeSentIsNotTouchedByAChange() {
        val memory = object : OutboxMemory {
            override var outbox: String? = null
        }
        val body = JSONObject().put("entries", org.json.JSONArray(half.toSend.map { it.json() })).toString()
        val shown = JSONObject().put("until", 1).put("poses", org.json.JSONArray(half.poses)).toString()
        memory.outbox = PendingWrite.saved(listOf(PendingWrite(PendingWrite.AFTER_ITEMS, "7", "/sessions/7/practice", body, "id", "token", shown)))
        val waiting = PendingWrite.restore(memory.outbox).single()
        val sent = JSONObject(waiting.body).getJSONArray("entries").map(ItemFeedback::from)
        assertEquals(listOf(said("tadasana"), knee), sent)
        assertEquals("filled in again over the new list", listOf("vajrasana"), ClassAnswers.open(listOf("tadasana", "trikonasana"), Said(null, sent)).gone)
    }

    // ---------- the class's list, from the server ----------

    private val curricula = Curricula.from(JSONObject("""{
        "library": [{"key": "tadasana", "type": "asana"}, {"key": "vajrasana", "type": "asana"}, {"key": "halasana", "type": "asana"}, {"key": "bhastrika", "type": "pranayama"}],
        "curricula": [
          {"key": "beginner", "name": "Beginner", "about": "Slow", "items": [{"item": "tadasana", "dose": 5, "unit": "breaths", "cue": "Tall"}, {"item": "vajrasana", "dose": 1, "unit": "minutes", "cue": "Sit"}]},
          {"key": "advanced", "name": "Advanced", "items": [{"item": "tadasana", "dose": 8, "unit": "breaths", "cue": "Taller"}]}]}"""))

    private fun session(more: String) = ClassSession.from(JSONObject("""{"id": 4, "starts_at": "2026-12-24T01:30:00Z", "duration_min": 60,
        "batch": {"key": "batch_1", "name": "Batch 1"}, "curriculum": "beginner"$more}"""))

    @Test fun aClassFollowsItsOwnListElseItsFormat() {
        val own = session(""", "own_curriculum": "beginner", "sequence": [{"item": "vajrasana", "dose": 2, "unit": "minutes", "cue": "Sit", "dose_label": "2.5"}]""")
        val plan = curricula.planOf(own)!!
        assertEquals("Beginner" to listOf(PlanItem("vajrasana", 2, "minutes", "Sit", "2.5")), plan.name to plan.items)
        assertTrue(own.changeable)
        val format = session(""", "sequence": null""")
        assertEquals(curricula.find("beginner"), curricula.planOf(format))
        assertTrue("the teacher may change it", format.changeable)
        val old = session("")
        assertEquals(curricula.find("beginner"), curricula.planOf(old))
        assertFalse("a server that knows no such lists", old.changeable)
    }

    // ---------- the teacher's changes ----------

    @Test fun aPoseComesWithItsUsualAmountAndWords() {
        assertEquals(PlanItem("tadasana", 8, "breaths", "Taller"), curricula.usual("tadasana", "advanced"))
        assertEquals("not in that format: the first that has it", PlanItem("vajrasana", 1, "minutes", "Sit"), curricula.usual("vajrasana", "advanced"))
        assertEquals("in none", listOf("5 breaths", "3 minutes"), listOf("halasana", "bhastrika").map { p -> curricula.usual(p, null).let { "${it.dose} ${it.unit}" } })
    }

    @Test fun moreAndLessGoByWholeSteps() {
        fun pose(dose: Int?, unit: String, label: String? = null) = PlanItem("x", dose, unit, "", label)
        fun steps(p: PlanItem) = listOf(p.stepped(more = false).amount, p.stepped(more = true).amount)
        assertEquals(listOf("4", "6"), steps(pose(5, "breaths")))
        assertEquals("never less than one", listOf("1", "2"), steps(pose(1, "rounds")))
        assertEquals("from two and a half", listOf("2", "3"), steps(pose(2, "minutes", "2.5")))
        assertEquals(listOf("30", "50"), steps(pose(40, "seconds")))
        assertEquals(listOf("20", "30"), steps(pose(25, "strokes")))
        assertEquals("with no amount yet", pose(1, "breaths"), pose(null, "").stepped(more = true))
    }

    @Test fun posesMoveAndAreAddedWhereTheTeacherIs() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), list.moved(0, 1))
        assertEquals(listOf("c", "a", "b"), list.moved(2, 0))
        assertEquals(listOf("a", "x", "b", "c"), list.with("x", 1))
        assertEquals(listOf("a", "b", "c", "x"), list.with("x", 3))
    }

    @Test fun theListIsKeptAndSentAsItIs() {
        val list = listOf(PlanItem("vajrasana", 2, "minutes", "Sit", "2.5"), PlanItem("tadasana", null, "", ""))
        assertEquals(list, restoredList(list.saved()))
        val body = list.toSend("beginner")
        assertEquals("beginner", body.getString("curriculum"))
        assertEquals("2.5" to "minutes", body.getJSONArray("items").getJSONObject(0).let { it.getString("dose") to it.getString("unit") })
        assertNull("no amount: the pose's usual one", body.getJSONArray("items").getJSONObject(1).str("dose"))
    }
}
