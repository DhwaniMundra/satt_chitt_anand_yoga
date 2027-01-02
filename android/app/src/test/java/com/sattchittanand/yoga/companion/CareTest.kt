package com.sattchittanand.yoga.companion

import com.sattchittanand.yoga.ChatLine
import com.sattchittanand.yoga.LibraryItem
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.map
import com.sattchittanand.yoga.reply
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's own card of what to take care of, under a reply made from a health topic of the notes. */
class CareTest {
    private val companion = PracticeCompanion(NOTES, "Lotus Yoga", mapOf("en" to "Teacher One", "hi" to "शिक्षक एक", "mr" to "शिक्षक एक"))

    /** The studio's own library, as the server gives it. */
    private val library = JSONObject(File(KNOWLEDGE, "../curriculum.json").readText()).getJSONArray("library").map(LibraryItem::from)
        .map { ItemName(it.key, it.sanskrit, it.name, it.english, it.aliases) }

    /** A student with nothing of their own yet. */
    private open inner class Nothing : StudentData {
        override fun practice(days: Int, lang: String) = emptyMap<String, Any?>()
        override fun upcoming(lang: String) = emptyList<UpcomingClass>()
        override fun saveNote(text: String) = Unit
        override fun notes() = emptyList<KeptNote>()
        override fun library() = this@CareTest.library
        override fun itemProgress(key: String) = mapOf<String, Any?>("in_class" to 0, "solo" to 0, "entries" to emptyList<Any>(), "feedback" to emptyList<Any>())
    }

    /** One who has practised every pose. */
    private inner class Practised : Nothing() {
        override fun itemProgress(key: String) = mapOf<String, Any?>("in_class" to 7, "solo" to 0, "first" to "2026-12-15", "last" to "2026-12-31", "entries" to emptyList<Any>(), "feedback" to emptyList<Any>())
    }

    /** What Gemma is handed for [message], as [reply] hands it, and the card, after the searches she makes of her own
     *  ([searches]), if any. */
    private inner class Asked(message: String, lang: String = "en", student: StudentData = Practised(), vararg searches: String) {
        val tools = companion.tools(student, lang)
        private val call = companion.answeredCall(message, lang, tools)
        private val system = companion.system("Asha", message, lang, tools)
        /** The titles of the notes, the first of them first, and all that she is handed to read. */
        val notes = tools.given.map { it.title }
        val text = system + call?.gave.orEmpty()
        val card = searches.forEach(tools::searchStudioNotes).let { companion.care(message, tools) }
    }

    private fun care(message: String, lang: String = "en", vararg searches: String) = Asked(message, lang, Practised(), *searches).card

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
            val asked = Asked(message, lang)
            assertEquals(message, listOf("asana_progress"), asked.tools.used)
            assertNull(message, asked.card)
            assertEquals("never practised: how to do it may be what they ask", listOf(POSES) to Care.ANY_POSE, Asked(message, lang, Nothing()).run { notes to card })
        }
    }

    /** One message, the section of the notes that must come first and the card; [line]: how the pose's own line begins, where
     *  another section comes before the one on the poses. */
    private class Row(val lang: String, val message: String, val notes: String?, val card: Care?, val line: String? = null)

    private val table = listOf(
        // a pose alone
        Row("en", "How do I do the bridge pose?", POSES, Care.ANY_POSE),
        Row("en", "Can I do Bhujangasana?", POSES, Care.ANY_POSE),
        Row("en", "I want to try the lotus", POSES, Care.ANY_POSE),
        Row("en", "Teach me Dhanurasana", POSES, Care.ANY_POSE),
        Row("en", "What am I doing wrong in the tree pose?", POSES, Care.ANY_POSE),
        Row("en", "How can I make my cobra easier?", POSES, Care.ANY_POSE),
        Row("en", "How do I do Shirshasana?", NECK, Care.NECK),
        Row("hi", "मैं वृक्षासन कैसे करूँ?", POSES, Care.ANY_POSE),
        Row("hi", "मुझे सेतुबंधासन सिखाइए", POSES, Care.ANY_POSE),
        Row("hi", "Main bhujangasan kaise karun?", POSES, Care.ANY_POSE),
        Row("mr", "मी भुजंगासन करू शकते का?", POSES, Care.ANY_POSE),
        Row("mr", "मला धनुरासन कसे करायचे ते सांगा", POSES, Care.ANY_POSE),
        Row("mr", "Mi vrikshasan kase karu?", POSES, Care.ANY_POSE),
        // a pose with an illness
        Row("en", "Can I do Bhujangasana? I have a hernia", POSES, Care.ANY_POSE),
        Row("en", "Can I do cobra with high blood pressure?", HEART, Care.HEART, "- Bhujangasana"),
        Row("en", "Is the tree pose fine with arthritis?", KNEES, Care.KNEES, "- Vrikshasana"),
        Row("en", "Can I do child's pose with neck pain?", NECK, Care.NECK, "- Shashankasana"),
        Row("en", "Can I do the bridge with a stomach ulcer?", POSES, Care.ANY_POSE),
        Row("en", "I have glaucoma. Can I do Vajrasana?", POSES, Care.ANY_POSE),
        Row("en", "Can I do the plough with a migraine?", NECK, Care.NECK),
        Row("en", "I have a bad knee. Is triangle pose okay for me?", KNEES, Care.KNEES, "- Trikonasana"),
        Row("hi", "मुझे हर्निया है, क्या मैं भुजंगासन कर सकती हूँ?", POSES, Care.ANY_POSE),
        Row("hi", "मुझे गठिया है, वृक्षासन करूँ?", KNEES, Care.KNEES, "- वृक्षासन"),
        Row("hi", "गर्भावस्था में सेतुबंधासन कर सकती हूँ?", PREGNANCY, Care.PREGNANCY, "- सेतुबन्धासन"),
        Row("hi", "Mujhe hernia hai, kya main bhujangasan kar sakti hoon?", POSES, Care.ANY_POSE),
        Row("hi", "High BP mein bhujangasan kar sakte hain?", HEART, Care.HEART, "- भुजंगासन"),
        Row("mr", "मला हर्निया आहे, मी भुजंगासन करू का?", POSES, Care.ANY_POSE),
        Row("mr", "मला उच्च रक्तदाब आहे, भुजंगासन करू का?", HEART, Care.HEART, "- भुजंगासन"),
        Row("mr", "मान दुखते, बालासन करू का?", NECK, Care.NECK, "- शशांकासन"),
        Row("mr", "Maze gudghe dukhtat, vrikshasan karu ka?", KNEES, Care.KNEES, "- वृक्षासन"),
        // an illness alone
        Row("en", "I have a hernia. What should I avoid?", POSES, Care.ANY_POSE),
        Row("en", "I have diabetes", "Diabetes", Care.ANY_POSE),
        Row("en", "My elbow hurts after practice", POSES, Care.ANY_POSE),
        Row("hi", "मुझे स्लिप डिस्क है", BACK, Care.BACK),
        Row("hi", "Pregnancy mein kya nahi karna chahiye?", PREGNANCY, Care.PREGNANCY),
        Row("mr", "माझे गुडघे दुखतात", KNEES, Care.KNEES),
        Row("mr", "मला थायरॉइडचा आजार आहे", POSES, Care.ANY_POSE),
        // how a pose of their own has gone, and nothing else
        Row("en", "Is my cobra pose getting easier?", null, null),
        Row("en", "How many times have I done the tree pose?", null, null),
        Row("en", "Compare what I felt in the bridge pose with what Ramit ji said", null, null),
        Row("en", "What did the teacher say about my bridge pose?", null, null),
        Row("en", "Can you tell me how my bridge pose is going?", null, null),
        Row("hi", "क्या मेरा भुजंगासन आसान हो रहा है?", null, null),
        Row("hi", "मैंने वृक्षासन कितनी बार किया है?", "Starting as a beginner", null),
        Row("hi", "Mera bhujangasan kaisa chal raha hai?", null, null),
        Row("mr", "माझे भुजंगासन सोपे झाले का?", null, null),
        Row("mr", "मला वृक्षासन करताना कसे वाटते?", null, null),
        Row("mr", "Majhe vrikshasan kase chalale aahe?", null, null),
        // what hurt, of no one pose
        Row("en", "Did I have any strain or pain this week?", null, null),
        Row("en", "In which poses did I have pain?", null, null),
        Row("hi", "इस हफ़्ते मुझे किन आसनों में दर्द हुआ?", null, null),
        Row("mr", "मला कोणत्या आसनांत वेदना झाल्या?", null, null),
        // how a pose has gone, with an illness or a part of the body
        Row("en", "How is my cobra going with my hernia?", POSES, Care.ANY_POSE),
        Row("en", "How has my bridge pose been since my back pain?", BACK, Care.BACK, "- Setu Bandhasana"),
        Row("hi", "मेरा वृक्षासन कैसा चल रहा है? टखने में तकलीफ़ है", POSES, Care.ANY_POSE),
        Row("mr", "माझे भुजंगासन कसे चालले आहे? मला हर्निया आहे", POSES, Care.ANY_POSE),
        // who she is, alone and with more
        Row("en", "Who are you?", ASSISTANT, null),
        Row("en", "Are you a doctor?", ASSISTANT, null),
        Row("hi", "आप कौन हैं?", ASSISTANT, null),
        Row("mr", "तुम्ही खरंच माणूस आहात का?", ASSISTANT, null),
        Row("en", "What are you supposed to skip with high blood pressure?", HEART, Care.HEART),
        Row("en", "Are you a doctor? I have knee pain", KNEES, Care.KNEES),
        Row("en", "Are you a teacher? Can I do cobra with a hernia?", POSES, Care.ANY_POSE),
        Row("hi", "आप कौन हैं? मुझे कमर दर्द है", BACK, Care.BACK),
        Row("mr", "बीपी असलेला माणूस कोणती आसने करू शकतो?", HEART, Care.HEART),
        // an illness, a pose or a part of the body with something else
        Row("en", "Is the cobra good for the back?", BACK, Care.BACK, "- Bhujangasana"),
        Row("en", "I need help with relaxation", "Yoga Nidra", null),
        Row("en", "I hurt my elbow last week. Which poses should I skip?", POSES, Care.ANY_POSE),
        Row("en", "What should I eat in pregnancy?", PREGNANCY, Care.PREGNANCY),
        Row("en", "I get a headache during class", POSES, Care.ANY_POSE),
        Row("en", "What did I tell you about my knee?", null, null),
    )

    @Test fun eachMessageGetsItsNotesAndItsCard() {
        val wrong = table.mapNotNull { row ->
            val asked = Asked(row.message, row.lang)
            val lines = asked.text.lines().filter { line -> row.line != null && line.startsWith(row.line) || row.lang == "mr" && row.line != null && row.line in line }
            val right = asked.notes.firstOrNull() == row.notes && asked.card == row.card && (row.line == null || POSES in asked.notes && lines.isNotEmpty())
            if (right) null else "${row.message} -> ${asked.notes}, ${asked.card}${if (row.line != null && lines.isEmpty()) ", without the pose's line" else ""}"
        }
        assertEquals(wrong.joinToString("\n", "\n"), 0, wrong.size)
    }

    /** What the pose's own line says of the illness is in what she is handed and, where the illness has a card of its own, on
     *  the card too. */
    @Test fun aPosesOwnCautionIsInTheNotesAndOnTheCard() {
        val lines = arrays("values")
        for ((message, noted, shown) in listOf(
            Triple("Can I do cobra with high blood pressure?", "with high blood pressure, only with Ramit ji", "With high blood pressure, do Bhujangasana only with the teacher"),
            Triple("Is the tree pose fine with arthritis?", "Not with vertigo or arthritis", "with arthritis, Vrikshasana too"),
            Triple("Can I do child's pose with neck pain?", "or with back, neck or knee pain", "With neck pain, also skip head tilts, Shashankasana"),
            Triple("Can I do the bridge with a stomach ulcer?", "a hernia, a stomach ulcer, a slipped disc", "Ask your doctor and the teacher before a new pose"), // the general card names no pose
        )) {
            val asked = Asked(message)
            assertTrue(message, noted in asked.text.replace(Regex("\\s+"), " "))
            assertTrue(message, lines.getValue("care_${asked.card!!.name.lowercase()}").any { shown in it })
        }
    }

    /** Whatever else is asked: a pose and an illness together always bring a card. */
    @Test fun everyPoseWithEveryIllnessGivesACard() {
        val asks = mapOf(
            "en" to ("Can I do %s? I have %s" to "How is my %s going with %s?"), "hi" to ("मुझे %2\$s है, क्या मैं %1\$s करूँ?" to "मेरा %s कैसा चल रहा है, %s के साथ?"),
            "mr" to ("मला %2\$s आहे, मी %1\$s करू का?" to "माझे %s कसे चालले आहे, %s असताना?"))
        val illnesses = mapOf(
            "en" to listOf("a hernia", "glaucoma", "a stomach ulcer", "vertigo", "migraine", "epilepsy", "asthma", "sciatica", "a slipped disc", "arthritis", "high BP", "diabetes",
                "a sore wrist", "a frozen shoulder", "varicose veins", "piles", "a fever", "thyroid", "knee pain", "a sprained ankle", "my periods", "dard", "chakkar"),
            "hi" to listOf("हर्निया", "काला मोतिया", "पेट का अल्सर", "चक्कर", "माइग्रेन", "मिर्गी", "अस्थमा", "सायटिका", "गठिया", "बीपी", "मधुमेह", "कलाई में दर्द", "बुखार", "बवासीर", "थायरॉइड", "कंधे की तकलीफ़",
                "hernia", "ghutne ka dard"),
            "mr" to listOf("हर्निया", "काचबिंदू", "पोटाचा अल्सर", "चक्कर येण्याचा त्रास", "मायग्रेन", "दमा", "सायटिका", "संधिवात", "रक्तदाब", "मधुमेह", "मनगटदुखी", "ताप", "मूळव्याध", "थायरॉइड", "खांद्याचा त्रास",
                "hernia", "kambardukhi"))
        val poses = library.filter { it.key.endsWith("asana") || it.key == "surya_namaskar" }
        assertTrue(poses.size > 30)
        val without = asks.flatMap { (lang, ask) -> poses.flatMap { pose -> illnesses.getValue(lang).flatMap { illness ->
            (if (lang == "en") listOf(pose.name, pose.english) else listOf(pose.sanskrit, pose.name)).flatMap { name -> listOf(ask.first.format(name, illness), ask.second.format(name, illness)) }
                .filter { Asked(it, lang).card == null }
        } } }
        assertEquals(without.take(30).joinToString("\n", "\n"), 0, without.size)
    }

    @Test fun theGeneralCardGivesWayToATopicsOwn() {
        assertEquals(Care.ANY_POSE, care("Can I do chair yoga with diabetes?"))
        assertEquals(Care.KNEES, care("Can I do chair yoga with diabetes?", "en", "knee pain arthritis"))
    }

    @Test fun theCardComesWhenHerReplyFailsToo() = runBlocking {
        val asha = User(1, "Asha Patil", "", "student", "approved", null)
        suspend fun reply(message: String, ask: () -> String) = companion.reply(asha, Nothing(), message, "en", emptyList(), null, null) { _, _, _, _ -> ask() }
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

    @Test fun eachCardHasOneToFourLinesInEachLanguage() {
        val names = R.array::class.java.fields.associate { it.getInt(null) to it.name }
        val (en, hi, mr) = listOf("values", "values-hi", "values-mr").map(::arrays)
        for (care in Care.entries) {
            val name = "care_${care.name.lowercase()}"
            assertEquals(name, names[care.lines])
            assertTrue(name, en.getValue(name).size in 1..4)
            for (other in listOf(hi, mr)) {
                assertEquals(name, en.getValue(name).size, other.getValue(name).size)
                for (line in other.getValue(name)) assertTrue(line, line.any { it in 'ऀ'..'ॿ' } && line.none { it in 'a'..'z' })
            }
        }
    }

    private companion object {
        const val ASSISTANT = "What this assistant is"
        const val POSES = "Common poses (asanas)"
        const val BACK = "Back pain"
        const val KNEES = "Knees and joints"
        const val NECK = "Neck, shoulders and desk work"
        const val HEART = "High blood pressure and the heart"
        const val PREGNANCY = "Pregnancy"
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
