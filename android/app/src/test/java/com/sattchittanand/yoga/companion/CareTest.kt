package com.sattchittanand.yoga.companion

import com.sattchittanand.yoga.ChatLine
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.reply
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's own card of what to take care of, under a reply made from a health topic of the notes. */
class CareTest {
    private val companion = PracticeCompanion(NOTES, "Lotus Yoga", mapOf("en" to "Teacher One", "hi" to "शिक्षक एक", "mr" to "शिक्षक एक"))

    /** A student with nothing of their own yet. */
    private object Nothing : StudentData {
        override fun practice(days: Int, lang: String) = emptyMap<String, Any?>()
        override fun upcoming(lang: String) = emptyList<UpcomingClass>()
        override fun saveNote(text: String) = Unit
        override fun notes() = emptyList<KeptNote>()
        override fun library() = emptyList<ItemName>()
        override fun itemProgress(key: String) = emptyMap<String, Any?>()
    }

    /** One who practises the bridge. */
    private object Setu : StudentData by Nothing {
        override fun library() = listOf(ItemName("setu_bandhasana", "सेतुबन्धासन", "Setu Bandhasana", "Bridge pose", emptyList()))
        override fun itemProgress(key: String) = mapOf("in_class" to 7, "solo" to 0, "first" to "2026-12-15", "last" to "2026-12-31", "entries" to emptyList<Any>(), "feedback" to emptyList<Any>())
    }

    /** The card for [message], after the searches Gemma makes of her own ([searches]), if any. */
    private fun care(message: String, lang: String = "en", vararg searches: String): Care? {
        val tools = companion.tools(Nothing, lang)
        companion.system("Asha", message, lang, tools)
        searches.forEach(tools::searchStudioNotes)
        return companion.care(message, tools)
    }

    @Test fun eachTopicGivesItsCardInEachLanguage() {
        val asked = mapOf(
            Care.BACK to listOf("My back is stiff. What can I do?", "कमर दर्द के लिए योग?", "मला पाठदुखी आहे"),
            Care.KNEES to listOf("Which poses are good for knee pain?", "घुटने का दर्द है, क्या करूँ?", "गुडघेदुखीसाठी काय करू?"),
            Care.NECK to listOf("My neck is stiff from the laptop", "गर्दन दर्द में क्या करूँ?", "मानदुखीसाठी काय करू?"),
            Care.HEART to listOf("Is yoga safe with high BP?", "उच्च रक्तचाप में योग?", "उच्च रक्तदाबात योग चालेल का?"),
            Care.PREGNANCY to listOf("I am pregnant, can I join?", "गर्भावस्था में योग?", "गरोदरपणात योग करू शकते का?"),
            Care.PERIODS to listOf("Can I practise during my periods?", "मासिक धर्म में योग?", "मासिक पाळीत योग करू का?"),
            Care.SURYA_NAMASKAR to listOf("How many rounds of Surya Namaskar?", "सूर्य नमस्कार कैसे करें?", "सूर्य नमस्कार कसे करू?"),
            Care.PRANAYAMA to listOf("How do I do Anulom Vilom?", "अनुलोम विलोम कैसे करें?", "भ्रामरी कशी करू?"),
            Care.ANY_POSE to listOf("How do I do the bridge pose?", "मधुमेह में योग?", "ज्येष्ठांसाठी खुर्ची योग?"),
        )
        assertEquals(Care.entries.toSet(), asked.keys)
        asked.forEach { (care, messages) -> messages.zip(listOf("en", "hi", "mr")).forEach { (message, lang) -> assertEquals(message, care, care(message, lang)) } }
    }

    @Test fun anOrdinaryQuestionGivesNone() {
        for (message in listOf("Hello", "Which class tomorrow?", "What time is the class?", "How was my practice this week?", "What does sat chit ananda mean?",
            "What should I eat before class?", "How do I add my classes to my calendar?", "कल कौन सी कक्षा है?", "वर्गापूर्वी काय खावे?")) {
            assertNull(message, care(message))
            assertNull(message, care(message, "en", message))
        }
    }

    @Test fun notesGemmaLooksUpHerselfGiveItToo() = assertEquals(Care.BACK, care("Something for after sitting all day?", "en", "lower back pain"))

    @Test fun ofSeveralTopicsTheCardIsForTheOneTheQuestionIsMostAbout() {
        val searches = arrayOf("knee pain arthritis", "pregnancy")
        assertEquals(Care.PREGNANCY, care("I am pregnant", "en", *searches))
        assertEquals("with no word of either, the first found", Care.KNEES, care("Is that fine for me?", "en", *searches))
    }

    /** The notes on the poses match best, but the illness's say which poses to skip. */
    @Test fun aPoseAskedAboutWithAnIllnessGivesTheIllnesssNotesAndCard() {
        assertEquals(Care.HEART, care("Is bridge pose fine with high blood pressure?"))
        assertEquals(Care.BACK, care("My back is sore. Should I do child's pose?"))
        assertEquals(Care.KNEES, care("Child's pose with knee pain?"))
        assertEquals(Care.ANY_POSE, care("How do I do the tree pose?"))
    }

    /** As students put it: "safe" and "good" stand in many sections, and say nothing of the topic. */
    @Test fun askedWhetherItIsSafeTheIllnessIsFound() {
        for ((message, care) in listOf(
            "Is yoga safe with high blood pressure?" to Care.HEART, "Is it safe with heart disease?" to Care.HEART, "I had a heart attack, can I join?" to Care.HEART,
            "Is yoga safe in pregnancy?" to Care.PREGNANCY, "Is yoga good for the back?" to Care.BACK, "Which class is good for knee pain?" to Care.KNEES,
            "Is Kapalabhati safe?" to Care.PRANAYAMA, "Is headstand safe?" to Care.NECK,
        )) assertEquals(message, care, care(message))
    }

    /** How a pose of one's own goes is no question of how to do it: no notes on the poses, and no card. */
    @Test fun aPoseOfOnesOwnPracticeGivesNone() {
        for ((message, lang) in listOf("How is my Setu Bandhasana going?" to "en", "मेरा सेतुबन्धासन कैसा चल रहा है?" to "hi", "माझे सेतुबन्धासन कसे चालले आहे?" to "mr")) {
            val tools = companion.tools(Setu, lang)
            companion.answeredCall(message, lang, tools)
            companion.system("Asha", message, lang, tools)
            assertEquals(message, listOf("asana_progress"), tools.used)
            assertNull(message, companion.care(message, tools))
        }
    }

    @Test fun theGeneralCardGivesWayToATopicsOwn() {
        assertEquals(Care.ANY_POSE, care("Can I do chair yoga with diabetes?"))
        assertEquals(Care.KNEES, care("Can I do chair yoga with diabetes?", "en", "knee pain arthritis"))
    }

    @Test fun theCardComesWhenHerReplyFailsToo() = runBlocking {
        val asha = User(1, "Asha Patil", "", "student", "approved", null)
        suspend fun reply(message: String, ask: () -> String) = companion.reply(asha, Nothing, message, "en", emptyList(), null, null) { _, _, _, _ -> ask() }
        val message = "My back is stiff. What can I do?"
        assertEquals(ChatLine("Try cat-cow.", fromStudent = false, tools = listOf("search_studio_notes"), care = Care.BACK), reply(message) { "Try cat-cow." })
        for (failed in listOf(reply(message) { error("out of memory") }, reply(message) { " " })) {
            assertTrue(failed.text, failed.text.startsWith("I could not answer"))
            assertEquals(Care.BACK, failed.care)
        }
        val urgent = reply("My back is stiff and I have chest pain") { error("not asked") }
        assertEquals("the urgent reply comes alone", ChatLine(URGENT_REPLY.getValue("en"), fromStudent = false, urgent = true), urgent)
    }

    /** A title changed in the notes would lose its card without a word. */
    @Test fun eachTopicIsASectionOfTheNotes() {
        for (title in Care.entries.flatMap { it.sections.toList() }) {
            assertTrue(title, NOTES.retriever.sections.any { it.title == title })
            assertTrue("$title in Marathi", title in NOTES.translations.getValue("mr"))
        }
    }

    @Test fun eachCardHasOneToThreeLinesInEachLanguage() {
        val names = R.array::class.java.fields.associate { it.getInt(null) to it.name }
        val (en, hi, mr) = listOf("values", "values-hi", "values-mr").map(::arrays)
        for (care in Care.entries) {
            val name = "care_${care.name.lowercase()}"
            assertEquals(name, names[care.lines])
            assertTrue(name, en.getValue(name).size in 1..3)
            for (other in listOf(hi, mr)) {
                assertEquals(name, en.getValue(name).size, other.getValue(name).size)
                for (line in other.getValue(name)) assertTrue(line, line.any { it in 'ऀ'..'ॿ' } && line.none { it in 'a'..'z' })
            }
        }
    }

    /** The lists of words in one language's strings.xml (tests run in android/app). */
    private fun arrays(folder: String): Map<String, List<String>> {
        val found = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml")).getElementsByTagName("string-array")
        return (0 until found.length).map { found.item(it) as Element }.associate { array ->
            val items = array.getElementsByTagName("item")
            array.getAttribute("name") to (0 until items.length).map { items.item(it).textContent }
        }
    }
}
