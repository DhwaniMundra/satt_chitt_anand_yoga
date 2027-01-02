package com.sattchittanand.yoga.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The studio's notes in content/knowledge (tests run in android/app), the files Gradle copies into the app's assets. */
val KNOWLEDGE = File("../../content/knowledge")
val NOTES = listOf("yoga_health.md", "yoga_health.mr.md", "yoga_health.hi.md").map { File(KNOWLEDGE, it).readText() }.let { (en, mr, hi) -> StudioNotes(en, mr, hi) }

/** The search over the notes, and the emergency check. */
class NotesTest {
    @Test fun devanagariWordsStayWhole() {
        assertEquals(listOf("कमर", "दर्द", "पाठदुखी"), tokenize("कमर दर्द, पाठदुखी!"))
        assertEquals(listOf("कमर", "दर्द"), tokenize("मुझे कमर में दर्द है")) // function words dropped
    }

    @Test fun everySectionHasKeywordsAndNoKeywordsLeakIntoText() {
        val sections = NOTES.retriever.sections
        assertTrue(sections.size >= 20)
        for (s in sections) assertTrue(s.title, s.text.isNotEmpty() && "Keywords:" !in s.text)
    }

    @Test fun questionsFindTheRightSection() = check(
        "I have lower back pain, what can I do?" to "Back pain",
        "कमर दर्द के लिए योग?" to "Back pain",
        "मला पाठदुखी आहे" to "Back pain",
        "Is kapalbhati safe with high BP?" to "High blood pressure and the heart",
        "I am pregnant, can I join?" to "Pregnancy",
        "गरोदरपणात योग करू शकते का?" to "Pregnancy",
        "What time is the class?" to "About the studio and classes",
        "What does sat chit ananda mean?" to "Sat Chit Ananda",
        "नींद नहीं आती" to "Stress, anxiety and sleep",
    )

    /** The calendar and the reminders have a section of their own, and so has signing up; the batches and the
     *  tags are the studio's. */
    @Test fun questionsAboutTheCalendarRemindersSignUpBatchesAndTagsFindTheirSection() = check(
        "How do I add my classes to my calendar?" to "Calendar and reminders",
        "Can the app remind me before class?" to "Calendar and reminders",
        "How do I get a reminder?" to "Calendar and reminders",
        "Will daylight saving change my class?" to "Calendar and reminders",
        "I live abroad. When is class for me?" to "Calendar and reminders",
        "कैलेंडर में कक्षा कैसे जोड़ूँ?" to "Calendar and reminders",
        "रिमाइंडर कैसे चालू करूँ?" to "Calendar and reminders",
        "सूचनाएँ कैसे चालू करूँ?" to "Calendar and reminders",
        "कॅलेंडरमध्ये वर्ग कसा जोडू?" to "Calendar and reminders",
        "आठवण कशी सुरू करू?" to "Calendar and reminders",
        "What do I need to sign up?" to "Signing up and what is optional",
        "Is my age compulsory?" to "Signing up and what is optional",
        "साइन अप कसे करायचे?" to "Signing up and what is optional",
        "I forgot my password" to "Using the app",
        "Which batch am I in?" to "About the studio and classes",
        "Who decides my level?" to "About the studio and classes",
        "मेरा टैग क्या है?" to "About the studio and classes",
        "माझा टॅग कोणता?" to "About the studio and classes",
    )

    /** The new sections come up front only when a message names their topic: a note to keep ("याद रखें कि…" is how
     *  Hindi saves one), a word like "necessary" or a question about the student's own weight brings none. */
    @Test fun theNewSectionsAreNamedOnlyByTheirOwnWords() {
        val named = { question: String -> NOTES.retriever.named(question)?.title }
        assertEquals("Calendar and reminders", named("Will it show in my Google calendar?"))
        assertEquals("Signing up and what is optional", named("Which answers are optional?"))
        for (question in listOf("याद रखें कि मुझे सुबह अच्छा लगता है", "क्या रोज़ योग करना ज़रूरी है?", "Can I add another class?",
            "Do I have to give my weight?", "What did you note about me?")) assertEquals(question, null, named(question))
    }

    /** The notes name no class time: a batch's days and time are the Sheet's, and the app shows them on the student's
     *  own clock. Nor how many batches there are, as the teacher adds and deletes them, nor any by level: the batches are
     *  times of the week. */
    @Test fun theNotesGiveNoClassTimesAndNoBatchesByLevel() {
        for (notes in listOf("yoga_health.md", "yoga_health.mr.md", "yoga_health.hi.md").map { File(KNOWLEDGE, it).readText() }) {
            assertFalse(Regex("\\b\\d{1,2}([:.]\\d{2})? ?(AM|PM|am|pm)\\b").containsMatchIn(notes))
            assertFalse(Regex("\\b(0?7|10|19):[03]0\\b").containsMatchIn(notes))
            assertFalse(Regex("(two|three|four|five|\\d) batches|batches by level|(दोन|तीन|चार|\\d) बॅच|(दो|तीन|चार|\\d) बैच").containsMatchIn(notes))
        }
        val about = NOTES.retriever.sections.first { it.title == "About the studio and classes" }
        assertTrue("in batches by day and time" in about.text)
        assertTrue("Only the teacher gives it, and can change it at any time" in about.text)
        val calendar = NOTES.retriever.sections.first { it.title == "Calendar and reminders" }
        for (said in listOf("Add to my calendar", "Remind me before class", "30 minutes before")) assertTrue(said, said in calendar.text)
        val signUp = NOTES.retriever.sections.first { it.title == "Signing up and what is optional" }
        for (said in listOf("is optional", "the batch you would like")) assertTrue(said, said in signUp.text)
        val marathi = NOTES.translations.getValue("mr")
        assertTrue("दिवस आणि वेळेनुसार बॅचमध्ये" in marathi.getValue("About the studio and classes"))
        assertTrue("माझ्या कॅलेंडरमध्ये जोडा" in marathi.getValue("Calendar and reminders"))
        assertTrue("ऐच्छिक" in marathi.getValue("Signing up and what is optional"))
    }

    @Test fun suggestedQuestionsFindTheirSection() = check(*SUGGESTIONS.toTypedArray())

    /** The Ask screen's suggestion about a sore knee is answered from the notes and must be among the questions tested above
     *  (the others ask about the student's own practice and classes). */
    @Test fun noteSuggestionsInTheAppAreTested() {
        val res = File("src/main/res")
        val shown = listOf("values", "values-hi", "values-mr").flatMap { folder ->
            File(res, "$folder/strings.xml").readLines().filter { "name=\"sugg_knee_ask\"" in it }
                .map { it.substringAfter(">").substringBefore("<").replace("\\'", "'") }
        }.toSet()
        assertEquals(3, shown.size)
        assertTrue(shown.toString(), SUGGESTIONS.map { it.first }.containsAll(shown))
    }

    @Test fun marathiNotesHaveEverySection() {
        assertEquals(NOTES.retriever.sections.map { it.title }.toSet(), NOTES.translations.getValue("mr").keys)
    }

    /** In Hindi, those that say who should skip what, as many lines as the English has. */
    @Test fun hindiNotesHaveEveryHealthSection() {
        val hindi = NOTES.translations.getValue("hi")
        val sections = NOTES.retriever.sections.associateBy { it.title }
        val sayWhatToSkip = Care.entries.flatMap { it.sections.toList() } + listOf("Yoga Nidra", "Stress, anxiety and sleep", "Flexibility, strength and stamina")
        assertTrue(hindi.keys.toString(), hindi.keys.containsAll(sayWhatToSkip))
        for ((title, text) in hindi) {
            assertEquals(title, sections.getValue(title).text.lines().count { it.startsWith("- ") }, text.lines().count { it.startsWith("- ") })
            assertFalse(title, text.any { it in 'a'..'z' })
        }
    }

    @Test fun inflectedWordsFindTheirStem() {
        assertEquals("गरोदरपणा", NOTES.retriever.expand("गरोदरपणात"))
    }

    @Test fun unknownQuestionsMatchNothing() {
        assertEquals(emptyList<Section>(), NOTES.retriever.top("qwerty zxcv"))
    }

    @Test fun urgentSignsHoweverTheyAreWritten() {
        for (q in listOf(
            "I have chest pain during class", "मुझे सीने में दर्द है", "मला छातीत दुखत आहे", "I feel suicidal",
            "I can’t breathe after pranayama", "i cant breath", "my chest hurts badly", "I feel faint", "मुझे साँस नहीं आ रही",
            "सीने मे दर्द हो रहा है", "मला छातीत कळ येते", "मुझे ख़ुद को नुकसान पहुँचाने का मन करता है", "I have chest pain after surya namaskar",
        )) assertTrue(q, isUrgent(q))
    }

    @Test fun ordinaryBreathingQuestionsAreNotUrgent() {
        for (q in listOf("How do I breathe in cat-cow?", "Chest opening poses for posture?", "सांस कैसे लें?", "श्वास कसा घ्यावा?"))
            assertFalse(q, isUrgent(q))
    }

    private fun check(vararg cases: Pair<String, String>) {
        for ((question, section) in cases) assertEquals(question, section, NOTES.retriever.top(question).first().title)
    }

    companion object {
        /** The suggested questions on the Ask screen, exactly as in strings.xml, in all three languages. */
        val SUGGESTIONS = listOf(
            "I'm a beginner. How do I start?" to "Starting as a beginner",
            "मैं नया हूँ। शुरुआत कैसे करूँ?" to "Starting as a beginner",
            "मी नवशिका आहे. सुरुवात कशी करू?" to "Starting as a beginner",
            "Yoga for back pain?" to "Back pain",
            "कमर दर्द के लिए योग?" to "Back pain",
            "पाठदुखीसाठी योग?" to "Back pain",
            "Yoga for knee pain?" to "Knees and joints",
            "घुटने के दर्द के लिए योग?" to "Knees and joints",
            "गुडघेदुखीसाठी योग?" to "Knees and joints",
            "What should I eat before class?" to "Food and water around practice",
            "कक्षा से पहले क्या खाएँ?" to "Food and water around practice",
            "वर्गापूर्वी काय खावे?" to "Food and water around practice",
            "What does Satt Chitt Anand mean?" to "Sat Chit Ananda",
            "सत्·चित्·आनन्द का अर्थ क्या है?" to "Sat Chit Ananda",
            "सत्·चित्·आनन्द म्हणजे काय?" to "Sat Chit Ananda",
        )
    }
}
