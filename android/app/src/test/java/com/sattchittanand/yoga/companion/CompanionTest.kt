package com.sattchittanand.yoga.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/** The companion's conversation without the model: what Gemma is handed up front, its tools and the "Remember that…"
 *  rule. */
class CompanionTest {
    private val companion = PracticeCompanion(NOTES, "Lotus Yoga", "Teacher One")
    private val now = Instant.parse("2026-11-19T02:00:00Z") // Thursday 19 November, 7:30 in India

    /** The server, as the tools see it, with a fixed week of classes. */
    private companion object {
        val LIBRARY = listOf(
            ItemName("vajrasana", "वज्रासन", "Vajrasana", "Thunderbolt pose", listOf("vajrasan", "vajra", "kneeling pose")),
            ItemName("ardha_matsyendrasana", "अर्धमत्स्येन्द्रासन", "Ardha Matsyendrasana", "Half spinal twist", emptyList()),
            ItemName("matsyasana", "मत्स्यासन", "Matsyasana", "Fish pose", emptyList()),
            ItemName("setu_bandhasana", "सेतुबन्धासन", "Setu Bandhasana", "Bridge pose", listOf("bridge")),
            ItemName("shashankasana", "शशांकासन", "Shashankasana", "Hare pose", listOf("child's pose", "balasana")),
            ItemName("dhyana", "ध्यान", "Dhyana", "Meditation", emptyList()),
        )
        val VAJRASANA: Map<String, Any?> = linkedMapOf(
            "item" to "vajrasana", "in_class" to 9, "solo" to 5, "first" to "2026-10-30", "last" to "2026-11-17",
            "reaction_trend" to linkedMapOf("early_average" to 2.0, "recent_average" to 3.7, "each" to 3),
            "holds" to linkedMapOf("recent_seconds" to 120, "longest_seconds" to 120),
            "strain_or_pain" to linkedMapOf("times" to 6, "last" to "2026-11-10"),
            "teacher_said" to linkedMapOf("date" to "2026-11-16", "text" to "Much steadier this week."),
            "your_notes" to listOf(linkedMapOf("date" to "2026-11-14", "text" to "Cushion helped")),
            "entries" to emptyList<Any>(), "feedback" to emptyList<Any>(),
        )
    }

    private class Server(val classes: List<UpcomingClass>, val reachable: Boolean = true) : StudentData {
        val saved = mutableListOf<String>()
        var practiceAsked: Pair<Int, String>? = null
        override fun practice(days: Int, lang: String): Map<String, Any?> {
            if (!reachable) error("no network")
            practiceAsked = days to lang
            return linkedMapOf("period_days" to days, "classes_joined" to 3, "average_mood_before" to 3.0, "average_mood_after" to 4.0,
                "classes" to listOf(linkedMapOf("date" to "2026-11-16", "class" to "Intermediate", "mood_before" to 3, "mood_after" to 4)),
                "solo" to listOf(linkedMapOf("date" to "2026-11-17", "minutes" to 20, "items" to listOf("Vajrasana"))),
                "by_class" to linkedMapOf("Intermediate" to linkedMapOf("times" to 1, "average_mood_before" to 3.0, "average_mood_after" to 4.0)),
                "items_in_class" to listOf(linkedMapOf("asana" to "Setu Bandhasana", "times" to 2, "average_reaction" to 2.0, "pain_times" to 1),
                    linkedMapOf("asana" to "Vajrasana", "times" to 1, "average_reaction" to 3.0, "pain_times" to 0)),
                "items_on_own" to listOf(linkedMapOf("asana" to "Vajrasana", "times" to 4, "average_reaction" to 2.5, "pain_times" to 1)))
        }
        override fun upcoming(lang: String): List<UpcomingClass> = if (reachable) classes else error("no network")
        override fun saveNote(text: String) { saved += text }
        override fun notes() = saved.map { KeptNote(it, Instant.parse("2026-11-18T08:00:00Z")) }
        override fun library() = LIBRARY
        override fun itemProgress(key: String): Map<String, Any?> = if (!reachable) error("no network") else VAJRASANA
    }

    private val week = listOf(
        UpcomingClass(Instant.parse("2026-11-19T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-20T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-21T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-23T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-24T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-25T02:30:00Z"), "Intermediate", "For a steady practice."),
    )

    private fun tools(server: StudentData = Server(week), lang: String = "en") = Tools(server, NOTES, lang, ZoneId.of("Asia/Kolkata")) { now }

    @Test fun matchingNotesAreHandedOverUpFront() {
        val used = mutableListOf<String>()
        assertTrue("पाठीवर" in companion.preloadedNotes("पाठदुखीसाठी योग?", "mr", used))
        assertEquals(listOf("search_studio_notes"), used)
        assertEquals("", companion.preloadedNotes("How was my practice this week?", "en", mutableListOf()))
        assertTrue("### Pregnancy" in companion.preloadedNotes("I am pregnant, can I join?", "en", mutableListOf()))
        assertTrue("### Diabetes" in companion.preloadedNotes("Can I lower my metformin dose?", "en", mutableListOf()))
        // With the schedule handed over, "class" names no topic of its own; "back" still does.
        assertEquals("", companion.preloadedNotes("कल कौन सी कक्षा है?", "hi", mutableListOf(), schedule = true))
        assertTrue("### Back pain" in companion.preloadedNotes("My lower back is stiff. Which class tomorrow?", "en", mutableListOf(), schedule = true))
        // Matches on words of a section's text only, not its topic: no notes, and no "Read the studio notes".
        for (message in listOf("How many classes did I join in the last 30 days?", "Do I usually feel better after class than before?",
            "What did I tell you about my knee?")) assertEquals(message, "", companion.preloadedNotes(message, "en", mutableListOf()))
    }

    @Test fun theNotesSectionReadsAsOnTheServer() {
        assertTrue(companion.preloadedNotes("Yoga for back pain?", "en", mutableListOf()).startsWith(
            "\n\nThe studio's notes on what the student asks about. Answer from them:\n### Back pain\n- Gentle movement often helps every"))
    }

    @Test fun aMessageAboutClassesGetsTheScheduleWithUnambiguousDays() {
        val t = tools()
        val system = companion.system("Asha", "When is my next class?", "en", t)
        assertTrue(system, "Today is Thursday 19 November. Their next class is today, Thursday 19 November, at 8:00 AM India time. " +
            "This student's coming classes, in their batch. Answer from them:\n" +
            "- today, Thursday 19 November: Intermediate at 8:00 AM India time\n" +
            "- tomorrow, Friday 20 November: Intermediate at 8:00 AM India time\n" +
            "- Saturday 21 November: Intermediate at 8:00 AM India time\n" +
            "- Monday 23 November: Intermediate at 8:00 AM India time" in system)
        assertFalse("Wednesday 25 November" in system) // the next five classes only
        assertFalse("### About the studio and classes" in system)
        assertEquals(listOf("get_upcoming_classes"), t.used)
        assertTrue(system.startsWith("You are the practice companion in the Lotus Yoga app, talking with one student, Asha."))
        assertTrue(system.contains("tell\n   Teacher One before class") && system.contains("7. Reply only in English."))
    }

    @Test fun otherMessagesGetNoSchedule() {
        val t = tools()
        val system = companion.system("Asha", "How was my practice this week?", "hi", t)
        assertFalse("Today is" in system)
        assertTrue(system.endsWith("7. Reply only in Hindi (हिन्दी, Devanagari script). Write every word in Devanagari, the names of asanas, " +
            "batches and the teacher too. Add no English words, and no English in brackets after a word."))
        assertEquals(emptyList<String>(), t.used)
    }

    /** Without the schedule, a class word names a notes topic again. */
    @Test fun noScheduleWhenTheServerCannotBeReached() {
        val t = tools(Server(week, reachable = false))
        val system = companion.system("Asha", "Which class tomorrow?", "en", t)
        assertFalse("Today is" in system)
        assertTrue("### Getting ready for an online class" in system)
        assertEquals(listOf("search_studio_notes"), t.used)
    }

    @Test fun toolsReturnTheServersSummaryAndTheNotesInTheStudentsLanguage() {
        val server = Server(week)
        val t = tools(server, "mr")
        val week = t.getMyPractice(7)
        assertEquals(3, week["classes_joined"])
        // Moods and reactions in words alone, the moods named as the classes'.
        assertEquals(listOf("okay", "good", null), listOf(week["average_class_mood_before"], week["average_class_mood_after"], week["average_mood_after"]))
        assertEquals(mapOf("times" to 1, "average_mood_before" to "okay", "average_mood_after" to "good"), (week["by_class"] as Map<*, *>)["Intermediate"])
        assertEquals(mapOf("date" to "Monday 16 November", "class" to "Intermediate", "mood_before" to "okay", "mood_after" to "good"),
            (week["classes"] as List<*>).single()) // the weekday written out
        assertEquals(listOf("Tuesday 17 November"), (week["solo"] as List<*>).map { (it as Map<*, *>)["date"] })
        assertEquals(listOf("between with effort and steady"), (week["items_on_own"] as List<*>).map { (it as Map<*, *>)["average_reaction"] })
        assertEquals(listOf("with effort", "steady"), (week["items_in_class"] as List<*>).map { (it as Map<*, *>)["average_reaction"] })
        assertFalse("no number on a scale to quote", Regex("\\d\\.\\d").containsMatchIn(week.toString()))
        assertEquals(7 to "mr", server.practiceAsked)
        t.getMyPractice(400)
        assertEquals(90 to "mr", server.practiceAsked) // at most 90 days
        @Suppress("UNCHECKED_CAST")
        val notes = t.searchStudioNotes("back pain")["notes"] as List<Map<String, String>>
        assertEquals("Back pain", notes.first()["title"])
        assertTrue("पाठीवर" in notes.first().getValue("text")) // the Marathi notes for Marathi
        assertEquals(mapOf("saved" to true), t.saveMyNote("left knee hurts in Vajrasana"))
        assertEquals(mapOf("notes" to listOf(mapOf("note" to "left knee hurts in Vajrasana", "saved" to "2026-11-18"))), t.getMyNotes())
        assertEquals(listOf("get_my_practice", "get_my_practice", "search_studio_notes", "save_my_note", "get_my_notes"), t.used)
    }

    @Test fun aToolSaysSoWhenTheServerCannotBeReached() {
        val t = tools(Server(week, reachable = false))
        assertTrue(t.getMyPractice(7).containsKey("error"))
        assertTrue(t.getUpcomingClasses().containsKey("error"))
    }

    @Test fun theToolsKeepTheirNamesAndOrder() {
        val names = tools().toolSets().map { set -> set.javaClass.declaredMethods.single { it.name.matches(Regex("(get|search|save|asana)_.*")) }.name }
        assertEquals(listOf("get_my_practice", "asana_progress", "get_upcoming_classes", "search_studio_notes", "save_my_note", "get_my_notes"), names)
    }

    @Test fun theWordsTheAppTeachesForSaving() {
        assertEquals("मेरे घुटने में दर्द है", noteToSave("याद रखना कि मेरे घुटने में दर्द है", emptyList()))
        assertEquals("माझा गुडघा दुखतो", noteToSave("कृपया लक्षात ठेवा की माझा गुडघा दुखतो", emptyList()))
        assertEquals("My left knee hurts in Vajrasana.", noteToSave("Please remember that my left knee hurts in Vajrasana.", emptyList()))
        assertNull(noteToSave("Do you remember that my knee hurts?", emptyList())) // asking, not telling
        assertNull(noteToSave("What did I tell you about my knee?", emptyList()))
        assertNull(noteToSave("Remember that my knee hurts", listOf("save_my_note"))) // Gemma saved it: not twice
    }

    @Test fun aNameIsFoundHoweverItIsWritten() {
        for (asked in listOf("Vajrasana", "vajrasan", "vajra", "Vajrāsana", "वज्रासन", "वज्र आसन", "thunderbolt pose", "Thunderbolt", "VAJRASANA POSE")) {
            assertEquals(asked, "vajrasana", resolveItem(asked, LIBRARY))
        }
        assertEquals("shashankasana", resolveItem("child's pose", LIBRARY))
        assertEquals("setu_bandhasana", resolveItem("setu bandha", LIBRARY))
        assertEquals("matsyasana", resolveItem("matsyasana", LIBRARY)) // not the half spinal twist, whose name contains it
        assertEquals("matsyasana", resolveItem("matsy", LIBRARY)) // its name without "asana"
        assertEquals(null, resolveItem("s", LIBRARY)) // the start of several names: not one item
        assertEquals(null, resolveItem("lotus", LIBRARY))
        assertEquals("Shashankasana", closestItems("shash", LIBRARY).first())
    }

    @Test fun asanaProgressGivesTheSumsWithWeekdaysAndTheTeachersWord() {
        val t = tools()
        val p = t.asanaProgress("वज्रासन")
        assertEquals("Vajrasana (वज्रासन, Thunderbolt pose)", p["asana"])
        assertEquals(listOf(9, 5), listOf(p["times_in_class"], p["times_on_own"]))
        assertEquals("Friday 30 October", p["first"])
        assertEquals(mapOf("first 3 times" to "with effort", "last 3 times" to "between steady and at ease"), p["how_it_felt"])
        assertEquals(listOf("not yet", "between with effort and steady", "at ease"), listOf(1, 2.5, 4.0).map(::reactionWords))
        assertEquals(listOf("very low", "between low and okay", "great"), listOf(1, 2.4, 5).map(::moodWords))
        assertEquals(mapOf("date" to "Monday 16 November", "text" to "Much steadier this week."), p["teacher_said"])
        assertEquals(mapOf("times" to 6, "last" to "Tuesday 10 November"), p["strain_or_pain"])
        assertEquals(listOf("asana_progress"), t.used)
        assertTrue(t.asanaProgress("lotus")["error"].toString().startsWith("Nothing called \"lotus\" is in the studio's list."))
        assertEquals(mapOf("error" to "The studio server could not be reached just now, so this is not available."),
            tools(Server(week, reachable = false)).asanaProgress("vajrasana"))
    }

    @Test fun aMessageAboutOnesOwnAsanaGetsItsProgressUpFront() {
        for ((message, lang) in listOf("How has my Vajrasana been?" to "en", "मेरा वज्रासन कैसा चल रहा है?" to "hi", "माझे वज्रासन कसे चालले आहे?" to "mr")) {
            val t = tools(lang = lang)
            val system = companion.system("Asha", message, lang, t)
            val name = if (lang == "en") "Vajrasana (वज्रासन, Thunderbolt pose)" else "वज्रासन" // Hindi and Marathi: no English to copy
            assertTrue(message, "How $name has gone for this student (asana_progress)" in system)
            assertTrue("- teacher_said: {date=Monday 16 November, text=Much steadier this week.}" in system)
            assertEquals(listOf("asana_progress"), t.used)
        }
        val general = tools()
        assertFalse("not about their own practice", "(asana_progress). Answer from it" in companion.system("Asha", "Is meditation good for sleep?", "en", general))
        assertFalse("asana_progress" in general.used)
        val keep = tools()
        companion.system("Asha", "Remember that my left knee hurts in Vajrasana", "en", keep)
        assertFalse("a note to keep, not a question", "asana_progress" in keep.used)
    }

    /** A batch is a time of day and a tag is a level: the system message says each as what it is, and neither for a
     *  student who has none. */
    @Test fun theSystemMessageNamesTheStudentsBatchAndTheLevelTheTeacherNoted() {
        val placed = companion.system("Asha", "Hello", "en", tools(), "Batch 2", "Intermediate")
        assertTrue("Asha's batch is \"Batch 2\", and only its classes are theirs." in placed)
        assertTrue("say a move is Teacher One's to decide: they can ask Teacher One." in placed)
        assertTrue("Teacher One has noted Asha's level as \"Intermediate\"." in placed)
        assertTrue("whatever their batch, and it is Teacher One's to change: for another level, they can ask Teacher One." in placed)
        val untagged = companion.system("Asha", "Hello", "en", tools(), "Batch 2")
        assertTrue("Asha's batch is \"Batch 2\"" in untagged)
        assertFalse("has noted" in untagged)
        val waiting = companion.system("Neha", "Hello", "en", tools())
        assertFalse("Neha's batch is" in waiting)
        assertFalse("has noted" in waiting)
    }

    /** A class-only item never reaches Gemma as practice on one's own: the two lists stay apart, as the server sends them. */
    @Test fun itemsPractisedInClassAreNeverGivenAsPractiseAlone() {
        val week = tools().getMyPractice(7)
        val alone = (week["items_on_own"] as List<*>).map { (it as Map<*, *>)["asana"] } +
            (week["solo"] as List<*>).flatMap { (it as Map<*, *>)["items"] as List<*> }
        assertFalse("Setu Bandhasana" in alone)
        assertTrue("Setu Bandhasana" in (week["items_in_class"] as List<*>).map { (it as Map<*, *>)["asana"] })
        assertFalse("one list for both", "top_items" in week)
    }

    @Test fun hindiAndMarathiRepliesAreAllDevanagari() {
        for (lang in listOf("hi", "mr")) assertTrue(lang, "Add no English words" in companion.system("Asha", "Hello", lang, tools(lang = lang)))
        assertFalse("Add no English words" in companion.system("Asha", "Hello", "en", tools()))
        val en = companion.system("Asha", "Hello", "en", tools())
        assertTrue("If something hurts in practice, say to stop and to tell Teacher One." in en)
        assertTrue("You cannot reach Teacher One or anyone else" in en)
    }

    @Test fun englishGlossesLeaveHindiAndMarathiReplies() {
        assertEquals("या आठवड्यात नितंब अर्ध्या पातळीवर खाली करा.", withoutGlosses("या आठवड्यात नितंब (hips) अर्ध्या पातळीवर खाली करा."))
        assertEquals("सेतुबन्धासन कसे चालले आहे", withoutGlosses("सेतुबन्धासन (Bridge pose) कसे चालले आहे"))
        assertEquals("८:०० वाजता (भारतीय वेळ)", withoutGlosses("८:०० वाजता (भारतीय वेळ)")) // Devanagari in brackets stays
    }

    /** The server for a student in California: moments in UTC beside the dates in India, as it gives them. */
    private class Abroad : StudentData {
        override fun practice(days: Int, lang: String): Map<String, Any?> = linkedMapOf("period_days" to days, "classes_joined" to 1,
            "classes" to listOf(linkedMapOf("date" to "2026-11-23", "at" to "2026-11-23T01:30:00Z", "class" to "Intermediate", "mood_before" to 3,
                "mood_after" to 4)),
            "solo" to listOf(linkedMapOf("date" to "2026-11-23", "at" to "2026-11-23T03:00:00Z", "minutes" to 20, "items" to listOf("Vajrasana"))))
        override fun upcoming(lang: String): List<UpcomingClass> = emptyList()
        override fun saveNote(text: String) {}
        override fun notes() = listOf(KeptNote("Knee is better", Instant.parse("2026-11-23T03:00:00Z")))
        override fun library() = LIBRARY
        override fun itemProgress(key: String): Map<String, Any?> = if (key != "setu_bandhasana") VAJRASANA else linkedMapOf(
            "item" to key, "in_class" to 2, "solo" to 0, "first" to "2026-11-21", "last" to "2026-11-23", "reaction_trend" to null, "holds" to null,
            "strain_or_pain" to linkedMapOf("times" to 1, "last" to "2026-11-23"),
            "teacher_said" to linkedMapOf("date" to "2026-11-23", "text" to "Go gently."),
            "your_notes" to listOf(linkedMapOf("date" to "2026-11-23", "text" to "Knee pinched")),
            "entries" to listOf( // newest first
                linkedMapOf("date" to "2026-11-23", "at" to "2026-11-23T01:30:00Z", "kind" to "class", "reaction" to 2, "pain" to 1, "note" to "Knee pinched"),
                linkedMapOf("date" to "2026-11-21", "at" to "2026-11-21T01:30:00Z", "kind" to "class", "reaction" to 3, "pain" to 0, "note" to null)),
            "feedback" to listOf(linkedMapOf("date" to "2026-11-23", "at" to "2026-11-23T04:00:00Z", "text" to "Go gently.")),
        )
    }

    /** A student in California, 13 and a half hours behind India: each day from its own moment on their calendar, and a
     *  date the server gives only as India's named as India's. */
    @Test fun theToolsGiveDaysOnTheStudentsOwnCalendar() {
        val california = ZoneId.of("America/Los_Angeles")
        val mondayMorning = Instant.parse("2026-11-23T17:00:00Z") // 9:00 AM on Monday there, 10:30 PM in India
        val t = Tools(Abroad(), NOTES, "en", california) { mondayMorning }
        val week = t.getMyPractice(7)
        // A class at 7:00 AM on Monday in India was on Sunday evening in California.
        assertEquals(mapOf("date" to "Sunday 22 November", "class" to "Intermediate", "mood_before" to "okay", "mood_after" to "good"),
            (week["classes"] as List<*>).single())
        assertEquals(listOf("Sunday 22 November"), (week["solo"] as List<*>).map { (it as Map<*, *>)["date"] })
        assertFalse("no moment in UTC left to misread", "2026-11-23T" in week.toString())
        val bridge = t.asanaProgress("bridge")
        assertEquals(listOf("Friday 20 November", "Sunday 22 November"), listOf(bridge["first"], bridge["last"]))
        assertEquals(mapOf("times" to 1, "last" to "Sunday 22 November"), bridge["strain_or_pain"])
        assertEquals(mapOf("date" to "Sunday 22 November", "text" to "Go gently."), bridge["teacher_said"])
        assertEquals(listOf(mapOf("date" to "Sunday 22 November", "text" to "Knee pinched")), bridge["your_notes"])
        val onlyIndiaDates = t.asanaProgress("vajrasana")
        assertEquals("Friday 30 October (India's date)", onlyIndiaDates["first"])
        assertEquals(mapOf("date" to "Monday 16 November (India's date)", "text" to "Much steadier this week."), onlyIndiaDates["teacher_said"])
        assertEquals(listOf(mapOf("note" to "Knee is better", "saved" to "2026-11-22")), t.getMyNotes()["notes"])
    }

    /** A student in New York: a Monday 7:00 class in India is on their Sunday evening, "today", at their own time too. */
    @Test fun theScheduleIsOnTheStudentsOwnCalendar() {
        val newYork = ZoneId.of("America/New_York")
        val monday7India = Instant.parse("2026-11-23T01:30:00Z")
        val sundayEvening = Instant.parse("2026-11-23T01:00:00Z") // 8:00 PM on Sunday in New York, 6:30 AM on Monday in India
        val abroad = Tools(Server(listOf(UpcomingClass(monday7India, "Beginner", "Gentle"))), NOTES, "en", newYork) { sundayEvening }
        val schedule = abroad.getUpcomingClasses()
        assertEquals("Sunday 22 November", schedule["today_is"])
        assertEquals("today, Sunday 22 November, at 8:30 PM your time (7:00 AM India time)", schedule["next_class"])
        assertEquals(0L, com.sattchittanand.yoga.ui.daysFromToday(monday7India, sundayEvening, newYork))
        assertEquals(1L, com.sattchittanand.yoga.ui.daysFromToday(monday7India, Instant.parse("2026-11-22T02:00:00Z"), newYork)) // Saturday evening
        assertEquals(0L, com.sattchittanand.yoga.ui.daysFromToday(monday7India, sundayEvening, ZoneId.of("Asia/Kolkata")))
    }
}

