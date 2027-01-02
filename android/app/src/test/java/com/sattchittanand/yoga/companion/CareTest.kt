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

    /** One whose every pose has a strain with a note, and the teacher's words. */
    private inner class Followed : Nothing() {
        override fun practice(days: Int, lang: String) = mapOf<String, Any?>("items_on_own" to listOf(mapOf("asana" to "Vajrasana", "times" to 3, "pain_times" to 2)))
        override fun itemProgress(key: String) = mapOf<String, Any?>("in_class" to 7, "solo" to 0, "strain_or_pain" to mapOf("times" to 2, "last" to "2026-12-19"),
            "entries" to listOf(mapOf("at" to "2026-12-19T01:30:00Z", "reaction" to 3, "pain" to 1, "note" to "Left knee")),
            "feedback" to listOf(mapOf("at" to "2026-12-31T04:00:00Z", "text" to "Much steadier this week.")))
    }

    /** The reply to [message] as the chat shows it, Gemma saying [says]. */
    private fun replied(message: String, lang: String, says: (Tools) -> String = { "…" }): ChatLine = runBlocking {
        companion.reply(User(1, "Asha Patil", "", "student", "approved", null), Followed(), message, lang, emptyList(), null, null) { _, _, _, tools -> says(tools) }
    }

    /** Who should not do each pose, or how they should change it, as the notes have it in each language: copied from them by
     *  hand. */
    private val cautions = mapOf(
        "tadasana" to listOf(
            Caution("Tadasana (mountain)", "Stand by a wall if unsteady."),
            Caution("ताडासन", "संतुलन न बने तो दीवार के पास खड़े हों।"),
            Caution("ताडासन", "तोल जात असल्यास भिंतीजवळ उभे राहा.")),
        "vrikshasana" to listOf(
            Caution("Vrikshasana (tree)", "Not with vertigo or arthritis, or in the last months of pregnancy; with high blood pressure, hands at the chest."),
            Caution("वृक्षासन", "चक्कर की बीमारी या गठिया हो तो, और गर्भावस्था के आख़िरी महीनों में न करें; उच्च रक्तचाप हो तो हाथ छाती के सामने रखें।"),
            Caution("वृक्षासन", "चक्कर येण्याचा त्रास किंवा संधिवात असल्यास, आणि गरोदरपणाच्या शेवटच्या महिन्यांत करू नका; उच्च रक्तदाब असल्यास हात छातीसमोर ठेवा.")),
        "trikonasana" to listOf(
            Caution("Trikonasana (triangle)", "Not with back pain, a slipped disc or sciatica."),
            Caution("त्रिकोणासन", "पीठ दर्द, स्लिप डिस्क या सायटिका हो तो न करें।"),
            Caution("त्रिकोणासन", "पाठदुखी, स्लिप डिस्क किंवा सायटिका असल्यास करू नका.")),
        "bhujangasana" to listOf(
            Caution("Bhujangasana (cobra)", "Not when pregnant, or with a back injury, a hernia or a stomach ulcer; with high blood pressure, only with Ramit ji."),
            Caution("भुजंगासन", "गर्भावस्था में, या पीठ में चोट, हर्निया या पेट का अल्सर हो तो न करें; उच्च रक्तचाप हो तो केवल रमित जी के साथ करें।"),
            Caution("भुजंगासन", "गरोदरपणात, किंवा पाठीला दुखापत, हर्निया किंवा पोटाचा अल्सर असल्यास करू नका; उच्च रक्तदाब असल्यास फक्त रमित जींसोबत करा.")),
        "adho_mukha_svanasana" to listOf(
            Caution("Adho Mukha Svanasana (downward dog)", "Not with high blood pressure, heart disease or glaucoma."),
            Caution("अधोमुख श्वानासन", "उच्च रक्तचाप, हृदय रोग या काला मोतिया हो तो न करें।"),
            Caution("अधोमुख श्वानासन", "उच्च रक्तदाब, हृदयविकार किंवा काचबिंदू असल्यास करू नका.")),
        "setu_bandhasana" to listOf(
            Caution("Setu Bandhasana (bridge)", "Not when pregnant, or with high blood pressure, heart disease, a hernia, a stomach ulcer, a slipped disc, sciatica, or a neck or back injury. " +
                "For a stiff back, only in class with Ramit ji."),
            Caution("सेतुबन्धासन", "गर्भावस्था में, या उच्च रक्तचाप, हृदय रोग, हर्निया, पेट का अल्सर, स्लिप डिस्क, सायटिका, या गर्दन या पीठ में चोट हो तो न करें। " +
                "पीठ की अकड़न में केवल कक्षा में रमित जी के साथ करें।"),
            Caution("सेतुबन्धासन", "गरोदरपणात, किंवा उच्च रक्तदाब, हृदयविकार, हर्निया, पोटाचा अल्सर, स्लिप डिस्क, सायटिका, किंवा मान किंवा पाठीला दुखापत असल्यास करू नका. " +
                "पाठीच्या ताठरपणासाठी फक्त वर्गात रमित जींसोबत करा.")),
        "marjaryasana" to listOf(
            Caution("Marjaryasana-Bitilasana (cat-cow)", "Stop if it hurts."),
            Caution("मार्जारासन", "दर्द हो तो रुक जाएँ।"),
            Caution("मार्जारासन", "दुखल्यास थांबा.")),
        "shashankasana" to listOf(
            Caution("Shashankasana (hare pose, like child's pose)", "Not with high blood pressure, heart disease, glaucoma, vertigo, arthritis, a slipped disc or sciatica, or with back, neck or knee pain."),
            Caution("शशांकासन (बालासन जैसा)", "उच्च रक्तचाप, हृदय रोग, काला मोतिया, चक्कर की बीमारी, गठिया, स्लिप डिस्क या सायटिका हो, या पीठ, गर्दन या घुटनों में दर्द हो तो न करें।"),
            Caution("शशांकासन", "उच्च रक्तदाब, हृदयविकार, काचबिंदू, चक्कर येण्याचा त्रास, संधिवात, स्लिप डिस्क किंवा सायटिका असल्यास, किंवा पाठ, मान किंवा गुडघे दुखत असताना करू नका.")),
        "shavasana" to listOf(
            Caution("Shavasana (corpse pose)", "When more than three months pregnant, lie on the left side; with low blood pressure, ask Ramit ji first."),
            Caution("शवासन", "गर्भावस्था के तीन महीने बाद बाईं करवट लेटें; कम रक्तचाप हो तो पहले रमित जी से पूछें।"),
            Caution("शवासन", "गरोदरपणाच्या तिसऱ्या महिन्यानंतर पाठीवर न झोपता डाव्या कुशीवर झोपा. कमी रक्तदाब असल्यास आधी रमित जींना विचारा.")),
        "sukhasana" to listOf(
            Caution("Sukhasana (easy seated pose)", "With knee, hip or back pain, sit on a chair."),
            Caution("सुखासन", "घुटने, कूल्हे या पीठ में दर्द हो तो कुर्सी पर बैठें।"),
            Caution("सुखासन", "गुडघे, नितंब किंवा पाठ दुखत असल्यास खुर्चीवर बसा.")),
    )

    @Test fun theCardBeginsWithWhoShouldNotDoThePoseInTheNotesOwnWords() {
        val lines = NOTES.retriever.sections.single { it.title == POSES }.text.lines().count { it.startsWith("- ") }
        assertEquals("a pose added to the notes, or taken out", lines, cautions.size)
        val names = library.associateBy { it.key } + ("marjaryasana" to ItemName("marjaryasana", "मार्जारासन", "Marjaryasana", "Cat-cow", emptyList()))
        for ((key, said) in cautions) {
            val pose = names.getValue(key)
            assertEquals(said[0], replied("Can I do ${pose.name}? I have a fever", "en").cautions.single())
            assertEquals(said[1], replied("मुझे बुखार है, क्या मैं ${pose.sanskrit} करूँ?", "hi").cautions.single())
            assertEquals(said[2], replied("मला ताप आहे, मी ${pose.sanskrit} करू का?", "mr").cautions.single())
            assertEquals(said[1], replied("Kya main ${pose.name} kar sakti hoon?", "hi").cautions.single())
        }
        for ((message, lang, no) in listOf(
            Triple("I have a stomach ulcer. Can I do Bhujangasana?", "en", "Not when pregnant, or with a back injury, a hernia or a stomach ulcer"),
            Triple("How do I do Vrikshasana with vertigo?", "en", "Not with vertigo or arthritis"),
            Triple("Mujhe glaucoma hai. Kya main Adho Mukha Svanasana kar sakti hoon?", "hi", "काला मोतिया हो तो न करें"),
            Triple("Mala hernia aahe. Mi Setu Bandhasana karu shakte ka?", "mr", "हर्निया, पोटाचा अल्सर, स्लिप डिस्क, सायटिका, किंवा मान किंवा पाठीला दुखापत असल्यास करू नका"),
        )) assertTrue(message, no in replied(message, lang).cautions.single().text)
        assertEquals("both", listOf("Vrikshasana (tree)", "Bhujangasana (cobra)"), replied("Tree pose or cobra with arthritis?", "en").cautions.map { it.pose })
        for (message in listOf("I have arthritis, should I do Vajrasana?", "I have a hernia. What should I avoid?", "How is my bridge pose going?", "Which class tomorrow?"))
            assertEquals(message, emptyList<Caution>(), replied(message, "en").cautions)
    }

    /** "Much steadier this week" under "I have arthritis, should I do Vajrasana?" would read as a yes. */
    @Test fun howAPoseHasGoneShowsOnlyWhereThatIsAsked() {
        fun ChatLine.record() = listOf(steps.size, quotes.size, pains.size)
        for ((message, lang) in listOf("How has my Vajrasana been?" to "en", "What did the teacher say about my bridge pose?" to "en", "मेरा वज्रासन कैसा चल रहा है?" to "hi", "Mera vajrasan kaisa chal raha hai?" to "hi",
            "माझे वज्रासन कसे चालले आहे?" to "mr")) assertEquals(message, listOf(1, 2, 1), replied(message, lang).record())
        assertEquals("looked up by Gemma herself", listOf(1, 2, 1), replied("Is my cobra getting easier?", "en") { it.asanaProgress("cobra"); "…" }.record())
        for ((message, lang) in listOf("I have arthritis, should I do Vajrasana?" to "en", "How do I do the bridge pose?" to "en", "How has my bridge pose been since my back pain?" to "en",
            "Mujhe gathiya hai. Kya main Vajrasana karun?" to "hi", "मैं वृक्षासन कैसे करूँ?" to "hi", "मला संधिवात आहे, मी वज्रासन करू का?" to "mr", "मी भुजंगासन कसे करू?" to "mr")) {
            val reply = replied(message, lang) { it.asanaProgress("vajrasana"); "…" }
            assertEquals(message, listOf(0, 0, 0), reply.record())
            assertTrue(message, reply.care != null)
        }
        // Nor does she then say that it is below.
        for ((lang, below) in listOf("en" to "Teacher One's own words are just below.", "hi" to "शिक्षक एक के शब्द नीचे हैं।", "mr" to "शिक्षक एक यांचे शब्द खाली आहेत."))
            assertEquals("Ask first.", replied("I have arthritis, should I do Vajrasana?", lang) { it.asanaProgress("vajrasana"); "Ask first. $below" }.text)
        assertEquals("It is steady. Teacher One's own words are just below.", replied("How has my Vajrasana been?", "en") { "It is steady. Teacher One's own words are just below." }.text)
        assertEquals("the week's strains stay", 1, replied("My knee hurts. Which poses hurt it this week?", "en") { it.getMyPractice(7); "…" }.strains.size)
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
