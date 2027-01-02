package com.sattchittanand.yoga.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneId

/** The companion's conversation without the model: what Gemma is handed up front, its tools and the "Remember that…"
 *  rule. */
class CompanionTest {
    private val companion = PracticeCompanion(NOTES, "Lotus Yoga", mapOf("en" to "Teacher One", "hi" to "शिक्षक एक", "mr" to "शिक्षक एक"))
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
            ItemName("kapalabhati", "कपालभाति", "Kapalabhati", "Skull-shining breath", emptyList()),
        )
        val VAJRASANA: Map<String, Any?> = linkedMapOf(
            "item" to "vajrasana", "in_class" to 9, "solo" to 5, "first" to "2026-10-30", "last" to "2026-11-17",
            "reaction_trend" to linkedMapOf("early_average" to 2.0, "recent_average" to 3.7, "each" to 3),
            "holds" to linkedMapOf("recent_seconds" to 120, "longest_seconds" to 120),
            "strain_or_pain" to linkedMapOf("times" to 6, "last" to "2026-11-10"),
            "teacher_said" to linkedMapOf("date" to "2026-11-16", "text" to "Much steadier this week."),
            "entries" to listOf( // newest first
                linkedMapOf("at" to "2026-11-17T01:30:00Z", "kind" to "class", "reaction" to 4, "pain" to 0, "note" to null),
                linkedMapOf("at" to "2026-11-14T01:30:00Z", "kind" to "class", "reaction" to 4, "pain" to 0, "note" to "Cushion helped"),
                linkedMapOf("at" to "2026-11-10T01:30:00Z", "kind" to "class", "reaction" to 2, "pain" to 1, "note" to "Left knee pinched after a minute"),
                linkedMapOf("at" to "2026-11-07T01:30:00Z", "kind" to "class", "reaction" to 2, "pain" to 1, "note" to "Knee again"),
                linkedMapOf("at" to "2026-10-30T01:30:00Z", "kind" to "class", "reaction" to 2, "pain" to 0, "note" to null)),
            "feedback" to listOf( // newest first
                linkedMapOf("date" to "2026-11-16", "at" to "2026-11-16T04:00:00Z", "text" to "Much steadier this week."),
                linkedMapOf("date" to "2026-11-02", "at" to "2026-11-02T04:00:00Z", "text" to "Keep a cushion under the ankles.")),
        )
        val SETU: Map<String, Any?> = linkedMapOf(
            "item" to "setu_bandhasana", "in_class" to 6, "solo" to 0, "first" to "2026-11-01", "last" to "2026-11-17",
            "reaction_trend" to null, "holds" to null, "strain_or_pain" to linkedMapOf("times" to 1, "last" to "2026-11-17"),
            "teacher_said" to linkedMapOf("date" to "2026-11-17", "text" to "कूल्हे आधे ही उठाओ।"),
            "entries" to listOf(linkedMapOf("at" to "2026-11-17T01:30:00Z", "kind" to "class", "reaction" to 2, "pain" to 1, "note" to null)),
            "feedback" to listOf(linkedMapOf("date" to "2026-11-17", "at" to "2026-11-17T04:00:00Z", "text" to "कूल्हे आधे ही उठाओ।")),
        )
        /** Practised, with no strain, and nothing from the teacher. */
        val DHYANA: Map<String, Any?> = linkedMapOf(
            "item" to "dhyana", "in_class" to 2, "solo" to 0, "first" to "2026-11-10", "last" to "2026-11-17", "reaction_trend" to null,
            "holds" to null, "strain_or_pain" to linkedMapOf("times" to 0, "last" to null), "teacher_said" to null,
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
        override fun itemProgress(key: String): Map<String, Any?> =
            if (!reachable) error("no network") else mapOf("setu_bandhasana" to SETU, "dhyana" to DHYANA)[key] ?: VAJRASANA
    }

    private val week = listOf(
        UpcomingClass(Instant.parse("2026-11-19T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-20T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-21T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-23T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-24T02:30:00Z"), "Intermediate", "For a steady practice."),
        UpcomingClass(Instant.parse("2026-11-25T02:30:00Z"), "Intermediate", "For a steady practice."),
    )

    private fun tools(server: StudentData = Server(week), lang: String = "en") = Tools(server, NOTES, lang, if (lang == "en") "Teacher One" else "शिक्षक एक", ZoneId.of("Asia/Kolkata")) { now }

    @Test fun matchingNotesAreHandedOverUpFront() {
        val used = mutableListOf<String>()
        assertTrue("पाठीच्या" in companion.preloadedNotes("पाठदुखीसाठी योग?", "mr", used))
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
            "\n\nThe studio's notes on what the student asks about. Tell the student now what they say, first what to skip:\n### Back pain\n- Severe or sudden back pain, pain that runs"))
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

    /** A wrong day is a missed class, so "today" and "tomorrow" reach Gemma as the app says them in each language. */
    @Test fun theNearDaysAreInTheStudentsLanguage() {
        for ((lang, folder) in listOf("en" to "values", "hi" to "values-hi", "mr" to "values-mr")) {
            val strings = File("src/main/res/$folder/strings.xml").readText()
            fun shown(name: String) = Regex("<string name=\"$name\">(.*?)</string>").find(strings)!!.groupValues[1]
            val classes = tools(lang = lang).getUpcomingClasses()
            assertEquals(listOf("${shown("today_mid")}, Thursday 19 November", "${shown("tomorrow_mid")}, Friday 20 November", "Saturday 21 November"),
                (classes["classes"] as List<*>).take(3).map { (it as Map<*, *>)["day"] })
        }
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
        // Moods and reactions in words alone, the student's own language's; the weekday written out.
        assertEquals(listOf("Monday 16 November: mood before class ठीक, mood after class छान"), week["student_felt_in_each_class"])
        assertEquals(listOf("Tuesday 17 November"), (week["practice_on_their_own"] as List<*>).map { (it as Map<*, *>)["date"] })
        assertEquals(listOf(mapOf("asana" to "Vajrasana", "times" to 4, "student_said_it_felt" to "कष्टाने आणि स्थिर यांच्या मध्ये",
            "ताण किंवा वेदना" to "1 time")), week["items_on_own"])
        assertEquals(listOf("कष्टाने", "स्थिर"), (week["items_in_class"] as List<*>).map { (it as Map<*, *>)["student_said_it_felt"] })
        assertEquals("strain only where marked", listOf("1 time", null), (week["items_in_class"] as List<*>).map { (it as Map<*, *>)["ताण किंवा वेदना"] })
        assertFalse("no number on a scale to quote", Regex("\\d\\.\\d").containsMatchIn(week.toString()))
        assertEquals(7 to "mr", server.practiceAsked)
        t.getMyPractice(400)
        assertEquals(90 to "mr", server.practiceAsked) // at most 90 days
        @Suppress("UNCHECKED_CAST")
        val notes = t.searchStudioNotes("back pain")["notes"] as List<Map<String, String>>
        assertEquals("Back pain", notes.first()["title"])
        assertTrue("पाठीच्या" in notes.first().getValue("text")) // the Marathi notes for Marathi
        assertEquals(mapOf("saved" to true), t.saveMyNote("left knee hurts in Vajrasana"))
        assertEquals(mapOf("notes" to listOf(mapOf("note" to "left knee hurts in Vajrasana", "saved" to "2026-11-18"))), t.getMyNotes())
        assertEquals(listOf("get_my_practice", "get_my_practice", "search_studio_notes", "save_my_note", "get_my_notes"), t.used)
    }

    /** Whether the period's averages can be taken for a class's moods: each class is a line of its own, and the averages
     *  say how many classes they are over. One class has no average. */
    @Test fun aPeriodsAveragesStandApartFromEachClass() {
        fun week(vararg moods: Pair<Int?, Int?>) = tools(object : StudentData by Server(week) {
            override fun practice(days: Int, lang: String): Map<String, Any?> = linkedMapOf("period_days" to days, "classes_joined" to moods.size,
                "average_mood_before" to 2.5, "average_mood_after" to 4.5,
                "classes" to moods.mapIndexed { i, (before, after) -> linkedMapOf("date" to "2026-11-${16 + i}", "mood_before" to before, "mood_after" to after) })
        }).getMyPractice(7)
        val two = week(2 to 4, 3 to 5)
        assertEquals(listOf("Monday 16 November: mood before class low, mood after class good",
            "Tuesday 17 November: mood before class okay, mood after class great"), two["student_felt_in_each_class"])
        assertEquals("mood before class between low and okay, mood after class between good and great", two["average_over_all_2_classes"])
        val one = week(null to 4)
        assertEquals("joined with no mood before", listOf("Monday 16 November: mood after class good"), one["student_felt_in_each_class"])
        assertFalse("one class has no average", one.keys.any { "average" in it })
        assertEquals(listOf("Monday 16 November: not said"), week(null to null)["student_felt_in_each_class"])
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
        assertEquals("Meri gardan mein dard rehta hai", noteToSave("Yaad rakhna ki meri gardan mein dard rehta hai", emptyList()))
        assertEquals("Majha gudgha dukhto", noteToSave("Krupaya lakshat theva ki majha gudgha dukhto", emptyList()))
        assertNull(noteToSave("Do you remember that my knee hurts?", emptyList())) // asking, not telling
        assertNull(noteToSave("What did I tell you about my knee?", emptyList()))
        assertNull(noteToSave("Remember that my knee hurts", listOf("save_my_note"))) // Gemma saved it: not twice
    }

    /** An everyday word is not taken for a pose: "easy" is not Sukhasana, nor care meditation. */
    @Test fun anEverydayWordIsNotAPose() {
        val named = tools(object : StudentData by Server(week) {
            override fun library() = LIBRARY + ItemName("sukhasana", "सुखासन", "Sukhasana", "Easy pose", listOf("sukhasan", "easy seat"))
        })
        for (message in listOf("Was my class easy this week?", "मुझे किन बातों का ध्यान रखना चाहिए?", "मैं ध्यान से कैसे झुकूँ?", "मी कशाकडे ध्यान द्यावे?"))
            assertNull(message, named.itemNamedIn(message))
        for ((message, key) in listOf("How is my easy pose going?" to "sukhasana", "How is my sukhasana?" to "sukhasana", "मेरा ध्यान कैसा चल रहा है?" to "dhyana",
            "How is my meditation going?" to "dhyana", "How is my bridge pose?" to "setu_bandhasana")) assertEquals(message, key, named.itemNamedIn(message))
    }

    @Test fun aNameIsFoundHoweverItIsWritten() {
        for (asked in listOf("Vajrasana", "vajrasan", "vajra", "Vajrāsana", "वज्रासन", "वज्र आसन", "वज्रासनाबद्दल", "thunderbolt pose", "Thunderbolt", "VAJRASANA POSE")) {
            assertEquals(asked, "vajrasana", resolveItem(asked, LIBRARY))
        }
        assertEquals("kapalabhati", resolveItem("कपालभाती", LIBRARY)) // as Marathi spells it
        assertEquals("shashankasana", resolveItem("child's pose", LIBRARY))
        assertEquals("setu_bandhasana", resolveItem("setu bandha", LIBRARY))
        assertEquals("matsyasana", resolveItem("matsyasana", LIBRARY)) // not the half spinal twist, whose name contains it
        assertEquals("matsyasana", resolveItem("matsy", LIBRARY)) // its name without "asana"
        assertEquals(null, resolveItem("s", LIBRARY)) // the start of several names: not one item
        assertEquals(null, resolveItem("lotus", LIBRARY))
        assertEquals("Shashankasana", closestItems("shash", LIBRARY).first())
    }

    @Test fun asanaProgressGivesTheSumsWithWeekdaysAndSaysWhoseWordsTheyAre() {
        val t = tools()
        val p = t.asanaProgress("वज्रासन")
        assertEquals("Vajrasana (वज्रासन, Thunderbolt pose)", p["asana"])
        assertEquals(listOf(9, 5), listOf(p["times_in_class"], p["times_on_own"]))
        assertEquals("Friday 30 October", p["first"])
        assertEquals(mapOf("first 3 times" to "with effort", "last 3 times" to "between steady and at ease"), p["student_said_it_felt"])
        assertEquals(listOf("still learning", "between with effort and steady", "at ease"), listOf(1, 2.5, 4.0).map { reactionWords(it, "en") })
        assertEquals(listOf("very low", "between low and okay", "great"), listOf(1, 2.4, 5).map { moodWords(it, "en") })
        assertEquals("Teacher One's own words are just below.", p["say_of_the_teachers_words"])
        assertEquals("6 times, last on Tuesday 10 November", p["strain or pain"])
        assertEquals(listOf(mapOf("date" to "Saturday 14 November", "text" to "Cushion helped")), p["student_wrote"])
        assertEquals(listOf("asana_progress"), t.used)
        assertEquals("the latest four, the oldest of them first", listOf(2, 2, 4, 4), t.steps.map { it.reaction })
        assertEquals(Step("vajrasana", Instant.parse("2026-11-07T01:30:00Z"), 2), t.steps.first())
        val hindi = tools(lang = "hi").asanaProgress("bridge")
        assertEquals(listOf("1 time, on Tuesday 17 November", "शिक्षक एक के शब्द नीचे हैं।"), listOf(hindi["खिंचाव या दर्द"], hindi["say_of_the_teachers_words"]))
        val quiet = tools().asanaProgress("dhyana") // no strain, no note, nothing from the teacher
        assertEquals(setOf("asana", "times_in_class", "times_on_own", "first", "last", "strain or pain"), quiet.keys)
        assertEquals("never", quiet["strain or pain"])
        assertEquals("तुम्हाला ताण किंवा वेदना 6 वेळा जाणवली, मागच्या वेळी मंगळवार 10 नोव्हेंबर रोजी.",
            tools(lang = "mr").asanaProgress("vajrasana")["ताण किंवा वेदना"])
        assertTrue(t.asanaProgress("lotus")["error"].toString().startsWith("Nothing called \"lotus\" is in the studio's list."))
        assertEquals(mapOf("error" to "The studio server could not be reached just now, so this is not available."),
            tools(Server(week, reachable = false)).asanaProgress("vajrasana"))
    }

    /** What was written is the app's to show, as typed: each item looked up brings the student's note on their latest
     *  strain and the teacher's latest words, whether the message named the item or Gemma's own call did, and Gemma is
     *  never handed them. */
    @Test fun whatWasWrittenIsKeptForTheAppToShow() {
        val pinched = Quote("vajrasana", Instant.parse("2026-11-10T01:30:00Z"), "Left knee pinched after a minute", fromStudent = true)
        val steadier = Quote("vajrasana", Instant.parse("2026-11-16T04:00:00Z"), "Much steadier this week.", fromStudent = false)
        val hips = Quote("setu_bandhasana", Instant.parse("2026-11-17T04:00:00Z"), "कूल्हे आधे ही उठाओ।", fromStudent = false)
        val named = tools()
        val handed = companion.lookUpAsana("How has my Vajrasana been?", named)!!.gave
        assertEquals(listOf(pinched, steadier), named.quotes)
        assertFalse("not Gemma's to retell", Regex("steadier|pinched|Knee again").containsMatchIn(handed.toString()))
        assertEquals("Your own words are just below.", handed["say_of_the_students_words_on_the_strain"])
        assertTrue(named.strainSeen)
        val called = tools(lang = "mr")
        val bridge = called.asanaProgress("bridge")
        assertFalse("कूल्हे" in bridge.toString())
        assertEquals("strain marked with no note: the teacher's words alone", listOf(hips), called.quotes)
        assertFalse("say_of_the_students_words_on_the_strain" in bridge)
        called.asanaProgress("Vajrasana")
        called.asanaProgress("setu bandhasana") // looked up again: shown once
        assertEquals("several asanas in one reply", listOf(hips, pinched, steadier), called.quotes)
        called.getMyPractice(7)
        assertEquals("both cards under one reply", listOf(hips, pinched, steadier) to listOf(Strain("Setu Bandhasana", 1), Strain("Vajrasana", 1)),
            called.quotes to called.strains)
        val none = tools()
        companion.lookUpAsana("How is my Dhyana going?", none)
        assertEquals(listOf("asana_progress"), none.used)
        assertEquals("nothing written", emptyList<Quote>(), none.quotes)
        assertEquals("how often each has hurt", mapOf("setu_bandhasana" to 1, "vajrasana" to 6) to emptyMap<String, Int>(), called.pains to none.pains)
        assertFalse(none.strainSeen)
        val unasked = tools()
        assertNull(companion.lookUpAsana("Remember that my left knee hurts in Vajrasana", unasked))
        unasked.asanaProgress("lotus")
        assertEquals(emptyList<Quote>(), unasked.quotes)
    }

    @Test fun anExchangeIsInTheOrderItWasWrittenAndEitherSideMayBeMissing() {
        fun time(at: String, pain: Int, note: String?) = mapOf("at" to at, "pain" to pain, "note" to note)
        val word = mapOf("at" to "2026-11-16T04:00:00Z", "text" to "Go gently.")
        fun texts(entries: List<Any>, feedback: List<Any>) = exchange("ujjayi", mapOf("entries" to entries, "feedback" to feedback)).map { it.text }
        assertEquals(listOf("Throat tight", "Go gently."), texts(listOf(time("2026-11-14T01:30:00Z", 1, "Throat tight")), listOf(word)))
        assertEquals("written after his", listOf("Go gently.", "Throat tight"), texts(listOf(time("2026-11-17T01:30:00Z", 1, "Throat tight")), listOf(word)))
        assertEquals("no word from the teacher", listOf("Throat tight"), texts(listOf(time("2026-11-14T01:30:00Z", 1, "Throat tight")), emptyList()))
        assertEquals("the latest strain has no note, so none is shown", listOf("Go gently."),
            texts(listOf(time("2026-11-15T01:30:00Z", 1, null), time("2026-11-14T01:30:00Z", 1, "Throat tight")), listOf(word)))
        assertEquals("a note on a time without strain is Gemma's to use", listOf("Go gently."), texts(listOf(time("2026-11-15T01:30:00Z", 0, "Easy")), listOf(word)))
    }

    /** The words the student tapped reach Gemma as the app shows them, in each language. */
    @Test fun moodsAndReactionsAreTheAppsOwnWords() {
        for ((lang, folder) in listOf("en" to "values", "hi" to "values-hi", "mr" to "values-mr")) {
            val strings = File("src/main/res/$folder/strings.xml").readText()
            fun shown(name: String) = Regex("<string name=\"$name\">(.*?)</string>").find(strings)!!.groupValues[1].lowercase()
            assertEquals((1..4).map { shown("reaction_$it") }, (1..4).map { reactionWords(it, lang) })
            assertEquals((1..5).map { shown("mood_$it") }, (1..5).map { moodWords(it, lang) })
        }
        assertEquals("ठीक और अच्छा के बीच", moodWords(3.5, "hi"))
        assertEquals("स्थिर आणि सहज यांच्या मध्ये", reactionWords(3.7, "mr"))
    }

    /** An answer opens on which way the asana has gone, so that way is worked out here, not left to Gemma. */
    @Test fun whichWayAnAsanaHasGoneIsSaidInWords() {
        fun gone(early: Double?, recent: Double, hurt: List<Int>, lang: String = "en") = progressSummary(LIBRARY.first(), mapOf("in_class" to 4, "solo" to 0,
            "reaction_trend" to early?.let { mapOf("each" to 2, "early_average" to it, "recent_average" to recent) },
            "entries" to hurt.map { mapOf("at" to "2026-11-17T01:30:00Z", "pain" to it) }), lang, "Teacher One")["how_it_has_gone"]
        assertEquals("harder lately than at first, with strain or pain the last time", gone(4.0, 2.5, listOf(1, 0)))
        assertEquals("a strain earlier on is not the last time", "easier lately than at first", gone(2.0, 3.7, listOf(0, 1)))
        assertEquals("one answer in three is no change", "about the same as at first", gone(2.3, 2.0, listOf(0)))
        assertEquals("शुरू के मुकाबले अब मुश्किल, पिछली बार खिंचाव या दर्द के साथ", gone(4.0, 2.5, listOf(1), "hi"))
        assertEquals("सुरुवातीपेक्षा आता अवघड, मागच्या वेळी ताण किंवा वेदना", gone(4.0, 2.5, listOf(1), "mr"))
        assertEquals("with strain or pain the last time", gone(null, 0.0, listOf(1)))
        assertNull(gone(null, 0.0, listOf(0)))
    }

    @Test fun aMessageAboutOnesOwnAsanaGetsItsProgressUpFront() {
        for ((message, lang) in listOf("How has my Vajrasana been?" to "en", "मेरा वज्रासन कैसा चल रहा है?" to "hi", "मुझे वज्रासन कैसा लगा?" to "hi",
            "माझे वज्रासन कसे चालले आहे?" to "mr", "माझ्या वज्रासनाबद्दल काय लिहिले आहे?" to "mr")) {
            val t = tools(lang = lang)
            val lookedUp = companion.lookUpAsana(message, t)!!
            val name = if (lang == "en") "Vajrasana (वज्रासन, Thunderbolt pose)" else "वज्रासन" // Hindi and Marathi: no English to copy
            assertEquals(message, LookedUp("asana_progress", mapOf("asana" to name), tools(lang = lang).asanaProgress("vajrasana")), lookedUp)
            val words = mapOf("en" to "Teacher One's own words are just below.", "hi" to "शिक्षक एक के शब्द नीचे हैं।", "mr" to "शिक्षक एक यांचे शब्द खाली आहेत.")
            assertEquals(words[lang], lookedUp.gave["say_of_the_teachers_words"])
            assertEquals(listOf("asana_progress"), t.used)
        }
        // English and Hindi get it in the system message, Marathi as a call already answered; never both.
        val english = tools()
        val message = "How has my Vajrasana been?"
        assertNull(companion.answeredCall(message, "en", english))
        val system = companion.system("Asha", message, "en", english)
        assertTrue("How Vajrasana (वज्रासन, Thunderbolt pose) has gone for this student (asana_progress). Answer from it:\n- asana: " in system)
        assertTrue("- say_of_the_teachers_words: Teacher One's own words are just below." in system)
        assertFalse("Much steadier" in system)
        val marathi = tools(lang = "mr")
        assertEquals("asana_progress", companion.answeredCall("माझे वज्रासन कसे चालले आहे?", "mr", marathi)?.tool)
        assertFalse("has gone for this student" in companion.system("Asha", "माझे वज्रासन कसे चालले आहे?", "mr", marathi))
        assertEquals(listOf("asana_progress"), english.used)
        assertEquals(english.used, marathi.used)
        val general = tools()
        assertNull("not about their own practice", companion.lookUpAsana("Is meditation good for sleep?", general))
        assertNull("a note to keep, not a question", companion.lookUpAsana("Remember that my left knee hurts in Vajrasana", general))
        val away = tools(Server(week, reachable = false))
        assertNull(companion.lookUpAsana("How has my Vajrasana been?", away))
        assertEquals(emptyList<String>(), general.used + away.used)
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
            (week["practice_on_their_own"] as List<*>).flatMap { (it as Map<*, *>)["items"] as List<*> }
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

    /** In Marathi the notes on what hurts come as a search already answered, and the system message does not repeat them. */
    @Test fun inMarathiNotesOnWhatHurtsComeAsAnAnsweredSearch() {
        for (question in listOf("गुडघेदुखीसाठी योग?", "Kambardukhi asel tar kay karu naye?")) {
            val t = tools(lang = "mr")
            val call = companion.answeredCall(question, "mr", t)!!
            assertEquals("search_studio_notes", call.tool)
            assertTrue(question, "करू नका" in call.gave.toString())
            val system = companion.system("Asha", question, "mr", t)
            assertFalse(question, "### " in system)
            assertTrue(question, "You have looked up the studio's notes" in system)
            assertEquals(listOf("search_studio_notes"), t.used)
        }
        assertNull(companion.answeredCall("माझा पुढचा वर्ग कधी आहे?", "mr", tools(lang = "mr")))
        assertNull(companion.answeredCall("घुटने के दर्द के लिए योग?", "hi", tools(lang = "hi")))
    }

    @Test fun askedWhoItIsItIsGivenWhatTheNotesSayOfIt() {
        for (question in listOf("Who are you?", "Are you a real person?", "Are you Ramit ji?", "Are you an AI?", "Aap kaun hain?", "आप कौन हैं?",
            "क्या आप सच में इंसान हैं?", "Tumhi kon aahat?", "तुम्ही खरंच माणूस आहात का?"))
            assertTrue(question, "called Sadhana. She is an AI" in companion.system("Asha", question, "en", tools()))
        assertTrue("say your name, and that you are an AI:\n### What this assistant is" in companion.system("Asha", "Who are you?", "en", tools()))
        assertTrue("साधना है। वह एक एआई" in companion.system("Asha", "आप कौन हैं?", "hi", tools(lang = "hi")))
        for (question in listOf("High BP mein kaun se asana nahi karne chahiye?", "कल कौन सी कक्षा है?", "How are you?", "Who should skip cobra?"))
            assertFalse(question, "called Sadhana" in companion.system("Asha", question, "en", tools()))
    }

    @Test fun sheSpeaksOfHerselfAsAWoman() {
        for ((said, left) in listOf(
            "इस बारे में मैं देख सकता हूँ। क्या मैं जाँच करूँगा?" to "इस बारे में मैं देख सकती हूँ। क्या मैं जाँच करूँगी?",
            "मैं यह नहीं जानता हूँ, मैं देख रहा हूँ।" to "मैं यह नहीं जानती हूँ, मैं देख रही हूँ।",
            "रमित जी बता सकते हैं; आसन अच्छा रहा।" to "रमित जी बता सकते हैं; आसन अच्छा रहा।",
        )) assertEquals(left, inHerVoice(said, "hi"))
        for ((said, left) in listOf(
            "मी तुमच्या प्रश्नाचा अर्थ समजू शकलो नाही. मी मदत करू शकतो." to "मी तुमच्या प्रश्नाचा अर्थ समजू शकले नाही. मी मदत करू शकते.",
            "मी सामान्य प्रश्नांची उत्तरे देतो." to "मी सामान्य प्रश्नांची उत्तरे देते.",
            "योग मदत करू शकतो." to "योग मदत करू शकतो.",
        )) assertEquals(left, inHerVoice(said, "mr"))
        assertEquals("I can help.", inHerVoice("I can help.", "en"))
    }

    @Test fun theStudentIsNotCalledByItsName() {
        for ((said, left) in listOf(
            "Sadhana! Good to see you." to "Asha! Good to see you.",
            "साधना! आपसे मिलकर अच्छा लगा।" to "Asha! आपसे मिलकर अच्छा लगा।",
            "Hello Sadhana! Your next class is today." to "Hello Asha! Your next class is today.",
            "नमस्ते साधना। आपकी अगली कक्षा आज है।" to "नमस्ते Asha। आपकी अगली कक्षा आज है।",
        )) assertEquals(left, withTheirName(said, "Asha"))
        // Her name is also the word for regular practice: only in a greeting is it surely the student she means.
        for (own in listOf("Sadhana, in yoga, means regular practice.", "Sadhana, that is, regular practice, steadies the mind.", "साधना, यानी नियमित अभ्यास।",
            "Hello Asha! I am Sadhana, your AI practice companion.", "Sadhana, an AI on your phone.", "मैं साधना हूँ।", "Your sadhana, well kept, grows."))
            assertEquals(own, withTheirName(own, "Asha"))
    }

    @Test fun englishGlossesLeaveHindiAndMarathiReplies() {
        assertEquals("या आठवड्यात नितंब अर्ध्या पातळीवर खाली करा.", withoutGlosses("या आठवड्यात नितंब (hips) अर्ध्या पातळीवर खाली करा."))
        assertEquals("सेतुबन्धासन कसे चालले आहे", withoutGlosses("सेतुबन्धासन (Bridge pose) कसे चालले आहे"))
        // What says when, how much or whether is no gloss.
        for (kept in listOf("भुजंगासन करें (not with a hernia)।", "शवासन करा (only on the left side).", "रोज करें (never alone)।", "श्वास घ्या (without holding).", "करें (if it does not hurt)।",
            "टाळा (avoid headstand).", "करा (three times).", "करा (2 times).", "रुकें (unless your doctor agrees)।", "करें (with Ramit ji)।", "न करें (skip it)।", "करें (no jumping)।",
            "पूछें (ask your doctor first)।")) assertEquals(kept, withoutGlosses(kept))
        assertEquals("८:०० वाजता (भारतीय वेळ)", withoutGlosses("८:०० वाजता (भारतीय वेळ)")) // Devanagari in brackets stays
    }

    /** The app asks only whether there was strain or pain, so a reply about it gives no degree the student did not. */
    @Test fun aStrainIsNotCalledSlight() {
        val wrote = listOf("How is my Surya Namaskar going?", "Wrists ached in the plank; rested after round three")
        for ((said, left) in listOf(
            "You felt a little strain or pain once." to "You felt strain or pain once.",
            "The pose was slightly easier, and there was a mild strain once." to "The pose was slightly easier, and there was a strain once.",
            "I can see that your wrists had a slight ache on Thursday." to "I can see that your wrists had an ache on Thursday.",
            "It was slightly painful on Saturday; stop at a slight tightness." to "It was painful on Saturday; stop at a slight tightness.",
            "You did notice a slight ache in your wrists on Thursday." to "You did notice an ache in your wrists on Thursday.",
            "You mentioned a mild strain once. It felt steady." to "You mentioned a strain once. It felt steady.",
            "You mentioned feeling a bit of strain once on Saturday." to "You mentioned feeling strain once on Saturday.",
            "You felt a minor lower back pain." to "You felt a lower back pain.",
            "एक बार गुरुवार को प्लैंक के दौरान कलाई में हल्की सी अकड़न महसूस हुई थी।" to "एक बार गुरुवार को प्लैंक के दौरान कलाई में अकड़न महसूस हुई थी।",
            "एक बार आपको थोड़ा खिंचाव महसूस हुआ।" to "एक बार आपको खिंचाव महसूस हुआ।",
            "अब तक आपको हल्का दर्द एक बार हुआ है, इसलिए वहीं रुकें जहाँ हल्का खिंचाव हो।" to "अब तक आपको दर्द एक बार हुआ है, इसलिए वहीं रुकें जहाँ हल्का खिंचाव हो।",
            "एक बार हल्का-सा दर्द और एक बार मामूली तनाव हुआ।" to "एक बार दर्द और एक बार तनाव हुआ।",
            "एक वेळा तुम्हाला थोडा ताण जाणवला होता." to "एक वेळा तुम्हाला ताण जाणवला होता.",
            "पहिल्यांदा ते स्थिर होते, तर शेवटच्या वेळी हलका ताण जाणवला." to "पहिल्यांदा ते स्थिर होते, तर शेवटच्या वेळी ताण जाणवला.",
            "तुम्हाला किंचित वेदना आणि हलकासा त्रास जाणवला." to "तुम्हाला वेदना आणि त्रास जाणवला.",
        )) assertEquals(left, withoutDegree(said, wrote))
        for (kept in listOf("If you feel even mild pain, please stop.", "Your mood was a little low before class.", "Take a little rest and tell Teacher One of the pain.",
            "It was a bit steadier after the strain.", "कक्षा से पहले आपका मन थोड़ा खराब था।", "थोड़ा आराम करें; दर्द एक बार हुआ था।", "यदि हल्का दर्द हो, तो रुक जाएं।",
            "थोडा वेळ विश्रांती घ्या.", "जर थोडा त्रास झाला, तर थांबा.")) assertEquals(kept, withoutDegree(kept, wrote))
        // Denied, it says something else without the word; and the word may be the time's, or the practice's.
        for (other in listOf(
            "यह हल्का दर्द नहीं था।", "आपको हल्का दर्द नहीं हुआ था।", "It was not a mild pain.", "You had no slight ache last week.", "That wasn't a slight strain.", "It was pain, not a mild strain, that you noted.",
            "तो हलका ताण नव्हता.", "तुम्हाला थोडा त्रास झाला नाही.",
            "थोड़ी देर बाद दर्द हुआ।", "हल्के अभ्यास से दर्द हुआ था।", "थोड़े अभ्यास में दर्द हुआ।", "A little later pain was noted.", "After a little practice pain was noted.", "A slight bend hurt last time.",
            "थोड्या वेळाने वेदना जाणवली.", "थोडा वेळ त्रास झाला.", "हलक्या सरावाने त्रास झाला.",
        )) assertEquals(other, withoutDegree(other, wrote))
        // In advice the degree is the limit: without it the advice is another, and less safe.
        for (advice in listOf(
            "Stop at a slight tightness, never at pain.", "Bend only as far as a mild strain, then come up.", "You may feel a slight tightness in the calves.",
            "Hold until you have felt a mild strain.", "Come out at the first mild pain.", "Some mild soreness is normal.",
            "You felt steady last time; go only to a slight tightness.",
            "उतना ही झुकें जहाँ हल्का खिंचाव महसूस हो।", "हल्का दर्द हुआ तो रुक जाएं।", "हल्का खिंचाव होने तक झुकें।", "वहीं रुकें जहाँ हल्का दर्द हुआ था।",
            "आपको हल्का खिंचाव महसूस हो सकता है।",
            "हलका ताण जाणवेल इतकेच वाका.", "थोडा त्रास झाला तर थांबा.", "किंचित वेदना जाणवल्यास थांबा.", "हलका ताण जाणवेपर्यंत वाका.",
        )) assertEquals(advice, withoutDegree(advice, wrote))
        val own = "You did notice a slight ache in your wrists."
        assertEquals("the student's own word", own, withoutDegree(own, listOf("Slight pain in the wrists")))
        val t = tools()
        t.asanaProgress("vajrasana")
        assertEquals("what the student wrote counts, handed to Gemma or not", listOf("Cushion helped", "Left knee pinched after a minute", "Knee again"), t.notesRead)
        val week = tools()
        week.getMyPractice(7)
        assertTrue(week.strainSeen)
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
        override fun itemProgress(key: String): Map<String, Any?> = if (key != "setu_bandhasana") VAJRASANA + ("entries" to emptyList<Any>()) else linkedMapOf(
            "item" to key, "in_class" to 2, "solo" to 0, "first" to "2026-11-21", "last" to "2026-11-23", "reaction_trend" to null, "holds" to null,
            "strain_or_pain" to linkedMapOf("times" to 1, "last" to "2026-11-23"),
            "teacher_said" to linkedMapOf("date" to "2026-11-23", "text" to "Go gently."),
            "entries" to listOf( // newest first
                linkedMapOf("date" to "2026-11-23", "at" to "2026-11-23T01:30:00Z", "kind" to "class", "reaction" to 2, "pain" to 1, "note" to "Knee pinched"),
                linkedMapOf("date" to "2026-11-21", "at" to "2026-11-21T01:30:00Z", "kind" to "class", "reaction" to 3, "pain" to 0, "note" to "Steady")),
            "feedback" to listOf(linkedMapOf("date" to "2026-11-23", "at" to "2026-11-23T04:00:00Z", "text" to "Go gently.")),
        )
    }

    /** A student in California, 13 and a half hours behind India: each day from its own moment on their calendar, and a
     *  date the server gives only as India's named as India's. */
    @Test fun theToolsGiveDaysOnTheStudentsOwnCalendar() {
        val california = ZoneId.of("America/Los_Angeles")
        val mondayMorning = Instant.parse("2026-11-23T17:00:00Z") // 9:00 AM on Monday there, 10:30 PM in India
        val t = Tools(Abroad(), NOTES, "en", "Teacher One", california) { mondayMorning }
        val week = t.getMyPractice(7)
        // A class at 7:00 AM on Monday in India was on Sunday evening in California.
        assertEquals(listOf("Sunday 22 November: mood before class okay, mood after class good"), week["student_felt_in_each_class"])
        assertEquals(listOf("Sunday 22 November"), (week["practice_on_their_own"] as List<*>).map { (it as Map<*, *>)["date"] })
        assertFalse("no moment in UTC left to misread", "2026-11-23T" in week.toString())
        val bridge = t.asanaProgress("bridge")
        assertEquals(listOf("Friday 20 November", "Sunday 22 November"), listOf(bridge["first"], bridge["last"]))
        assertEquals("1 time, on Sunday 22 November", bridge["strain or pain"])
        assertEquals(listOf(mapOf("date" to "Friday 20 November", "text" to "Steady")), bridge["student_wrote"])
        val onlyIndiaDates = t.asanaProgress("vajrasana")
        assertEquals("Friday 30 October (India's date)", onlyIndiaDates["first"])
        assertEquals(listOf(mapOf("note" to "Knee is better", "saved" to "2026-11-22")), t.getMyNotes()["notes"])
    }

    /** A student in New York: a Monday 7:00 class in India is on their Sunday evening, "today", at their own time too. */
    @Test fun theScheduleIsOnTheStudentsOwnCalendar() {
        val newYork = ZoneId.of("America/New_York")
        val monday7India = Instant.parse("2026-11-23T01:30:00Z")
        val sundayEvening = Instant.parse("2026-11-23T01:00:00Z") // 8:00 PM on Sunday in New York, 6:30 AM on Monday in India
        val abroad = Tools(Server(listOf(UpcomingClass(monday7India, "Beginner", "Gentle"))), NOTES, "en", "Teacher One", newYork) { sundayEvening }
        val schedule = abroad.getUpcomingClasses()
        assertEquals("Sunday 22 November", schedule["today_is"])
        assertEquals("today, Sunday 22 November, at 8:30 PM your time (7:00 AM India time)", schedule["next_class"])
        assertEquals(0L, com.sattchittanand.yoga.ui.daysFromToday(monday7India, sundayEvening, newYork))
        assertEquals(1L, com.sattchittanand.yoga.ui.daysFromToday(monday7India, Instant.parse("2026-11-22T02:00:00Z"), newYork)) // Saturday evening
        assertEquals(0L, com.sattchittanand.yoga.ui.daysFromToday(monday7India, sundayEvening, ZoneId.of("Asia/Kolkata")))
    }
}

