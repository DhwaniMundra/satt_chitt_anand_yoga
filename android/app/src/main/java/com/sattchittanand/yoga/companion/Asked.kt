package com.sattchittanand.yoga.companion

/*
 * What a student's message names and asks, in English, Hindi and Marathi, in Devanagari or in Latin letters: an illness, a
 * pose, how their own practice has gone. All of it is matched on [normalise]d text. Where it is not clear, the message
 * counts as one about health: notes and a card too many do no harm, and a caution left out may.
 */

private const val START = "(?<![\\p{L}\\p{M}\\p{N}])"
private const val END = "(?![\\p{L}\\p{M}\\p{N}])"

/** Any of these, from the start of a word. */
private fun words(vararg starts: String) = Regex("$START(?:${starts.joinToString("|")})")

/** An illness the notes have a section on ([section], its title): the words that name it by themselves, those of a part of the
 *  body, which name it only where something is wrong with it, and the poses the section itself says who should skip. */
private class Illness(val section: String, val itself: Regex, val part: Regex? = null, val poses: Regex? = null)

private val ILLNESSES = listOf(
    Illness("Back pain",
        words("back ?(?:pain|ache)", "sciatica", "(?:slip|slipped|herniated|bulging) ?dis[ck]", "dis[ck]s?$END", "(?:kamar|peeth|pith) ?(?:me |mein )?dard", "kambardukh", "paa?thdukh",
            "सायटिका", "साइटिका", "सियाटिका", "स्लिप ?डिस्क", "(?:कमर|पीठ) ?(?:में )?दर्द", "कंबरदुख", "पाठदुख"),
        words("back$END", "spin(?:e|al)$END", "kamar", "kambar", "peeth", "paa?th(?:it)?$END", "कमर", "पीठ", "रीढ", "मणक", "कंबर", "पाठ"),
        words("knees? to (?:the )?chest", "pa[vw]a?na?mukt", "पवनमुक्त")),
    Illness("Knees and joints",
        words("arthrit", "sandhivat", "gathiya", "गठिया", "संधिवात", "गुडघेदुख", "सांधेदुख", "gudghedukh", "sandhedukh"),
        words("knee", "joint", "ghutn", "gudgh", "sandhe", "jodo", "घुटन", "गुडघ", "जोडों", "सांध")),
    Illness("Neck, shoulders and desk work",
        words("spondyl", "cervical", "maa?ndukh", "मानदुख", "सर्वाइकल", "स्पॉन्डि", "स्पॉंडि", "स्पोंडि"),
        words("neck", "shoulder", "desk", "laptop", "posture", "gardan", "kandh", "khand[aey]", "maan$END", "manet?$END", "गर्दन", "कंध", "खांद", "मान(?:े\\p{L}*)?$END", "लैपटॉप", "लॅपटॉप"),
        words("head ?stand", "shoulder ?stand", "s[h]?irs[h]?asan", "sarvangasan", "halasan", "plough", "plow", "शीर्षासन", "सर्वांगासन", "हलासन")),
    Illness("High blood pressure and the heart",
        words("blood ?pressure", "(?:high|low) pressure", "bp$END", "b\\.? p$END", "hypertens", "heart (?:disease|problem|patient|attack|condition|surgery|trouble|failure)", "cardiac", "stroke", "bypass", "stent",
            "pacemaker", "raktachap", "raktadab", "hriday", "रक्तचाप", "रक्तदाब", "बी ?पी$END", "ब्लड ?प्रेशर", "हाइपरटेंशन", "हृदय ?(?:रोग|विकार)", "दिल की बीमारी", "लकव", "पक्षाघात", "स्ट्रोक"),
        words("heart", "dil$END", "हृदय", "दिल$END", "हार्ट")),
    Illness("Pregnancy", words("pregnan", "prenatal", "trimester", "expecting", "garbh", "garod", "गर्भ", "गरोदर", "प्रेग")),
    Illness("Periods", words("periods$END", "(?:my|her|on|on a|during a) period$END", "period (?:pain|cramp)", "menstrua", "masik", "mahavari", "paa?li(?:t|chya)?$END", "मासिक", "माहवारी", "पीरियड", "पाळी")),
    Illness("Diabetes", words("diabet", "(?:blood|high) sugar", "sugar (?:patient|problem|ki )", "insulin", "metformin", "madhumeh", "मधुमेह", "डायबिट", "डायबेट", "शुगर")),
)

/** What is wrong with a student, of whatever part of the body. The level "Pain management" is not. */
private val SICK = words(
    "(?:head|stomach|tummy|belly|tooth|ear)aches?", "pain(?!t| management)", "ach(?:e|es|ed|ing|y)$END", "hurt", "sore", "stiff", "swell", "swollen", "sprain", "strain", "injur", "fractur", "broken", "torn", "tear$END",
    "cramp", "numb$END", "numbness", "tingl", "dizz", "giddy", "faint", "nause", "vomit", "fever", "infect", "hernia", "ulcer", "glaucoma", "cataract", "vertigo", "migraine", "epilep", "seizure", "asthma",
    "bronchit", "thyroid", "piles", "ha?emorrhoid", "varicose", "osteopo", "scolio", "cancer", "tumou?r", "surger", "operat", "prolapse", "reflux", "colitis", "appendi", "an(?:a)?emi", "paralys", "nosebleed",
    "sinus", "(?:am|is|was|been|feel|feeling|fell) ill$END", "illness", "sick", "disease", "disorder", "unwell", "weakness", "pcos$END", "obes",
    "dard", "dukh(?!i$END)", "akad", "jakad", "sujan", "chot$END", "moch$END", "chakkar", "bukhar", "taap$END", "mirgi", "dama$END", "sirdard", "motiya", "kachbindu", "ba[vw]asir", "mulvyadh", "b[ie]e?mar", "aajar",
    "ved[a]?na", "akhad", "shastrakriya",
    "दर्द(?! प्रबंधन)", "दुख(?!ी$END)", "अकड", "जकड", "ऐंठन", "सूज", "सुज", "चोट", "मोच", "फ्रैक्चर", "फ्रॅक्चर", "टूट", "सुन्न", "झनझन", "चक्कर", "बुखार", "संक्रमण", "इन्फेक्शन", "हर्निया", "अल्सर", "मोतिया",
    "मोतीबिंदू", "ग्लूकोमा", "ग्लॉकोमा", "माइग्रेन", "मायग्रेन", "सिरदर्द", "मिर्गी", "दम[ाे]$END", "अस्थमा", "थायरॉ?इड", "थाइरॉइड", "थायरॉईड", "बवासीर", "कैंसर", "ट्यूमर", "सर्जरी", "ऑपरेशन", "बीमार", "रोग", "मरीज", "कमजोर",
    "खिंचाव", "वैरिकोज", "वेदना(?! व्यवस्थापन)", "आखड", "दुखापत", "मुरगळ", "लचक", "बधिर", "मुंग्या", "भोवळ", "मळमळ", "ताप$END", "संसर्ग", "काचबिंदू", "फिट्स", "अपस्मार", "मूळव्याध", "कर्करोग", "कॅन्सर", "शस्त्रक्रिय",
    "आजार", "विकार", "अशक्त", "व्हेरिकोज",
)
/** "मनगटदुखी", "डोकेदुखी": what hurts, and that it does, in one word. */
private val HURTS_IN_ONE = Regex("(?<=[\\p{L}\\p{M}])दुख[ीत]")
/** What says so only of a part of the body: an app gives trouble too. */
private val TROUBLED = words("bad$END", "weak$END", "problem", "trouble", "issue", "condition", "replace", "takleef", "taklif", "pareshani", "tras$END", "kharab", "तकलीफ", "परेशानी", "समस्या", "खराब", "त्रास")
private val BODY = words(
    "wrist", "ankle", "hips?$END", "knee", "back$END", "neck", "shoulder", "elbow", "legs?$END", "foot$END", "feet$END", "toes?$END", "hands?$END", "fingers?$END", "arms?$END", "head", "eyes?$END", "ears?$END", "nose$END",
    "chest", "belly", "stomach", "abdom", "spin(?:e|al)$END", "joint", "muscle", "heart", "lungs?$END", "kidney", "liver", "calf$END", "calves", "thigh", "hamstring", "groin", "throat",
    "ghutn", "kamar", "peeth", "gardan", "kandh", "kala+i", "takhn", "kulh", "pairo?n?$END", "pet$END", "haa?th", "aankh", "gudgh", "kambar", "paa?th$END", "khand[aey]", "maan$END", "managat", "ghot[ae]", "pot$END", "pot[ai]",
    "कलाई", "टखन", "कूल्ह", "घुटन", "पीठ", "कमर", "गर्दन", "कंध", "कोहनी", "पैर", "पांव", "हाथ", "बांह", "आंख", "कान$END", "कानों", "नाक", "छाती", "सीन", "पेट", "रीढ", "जोड", "दिल$END", "हृदय", "फेफड", "गल[ाे]$END", "सिर$END", "जांघ",
    "मनगट", "घोट", "नितंब", "गुडघ", "पाठ", "कंबर", "मान(?:े\\p{L}*)?$END", "खांद", "कोपर", "पाय", "हात", "डोळ", "डोक", "पोट", "मणक", "सांध", "फुप्फुस", "घस[ाे]$END", "घशा", "मांडी",
)

/** Whether [message] says that something is wrong with the student, whether or not the notes have a section on it. */
fun namesIllness(message: String): Boolean = normalise(message).let { text ->
    SICK in text || HURTS_IN_ONE in text || TROUBLED in text && BODY in text || ILLNESSES.any { it.itself in text }
}

/** Whether it names a part of the body, well or not. */
fun namesBody(message: String): Boolean = BODY in normalise(message)

/** The titles of the sections on the illnesses [message] names, and, where something is wrong or it is about a pose
 *  ([ofPose]: "is the cobra good for the back?"), on the parts of the body; where it names none of them but a pose one of
 *  them is about, that one's. */
fun illnessesIn(message: String, ofPose: Boolean = false): List<String> {
    val text = normalise(message)
    val parts = ofPose || namesIllness(message)
    return ILLNESSES.filter { it.itself in text || parts && it.part != null && it.part in text }
        .ifEmpty { ILLNESSES.filter { it.poses != null && it.poses in text } }.map { it.section }
}

/** Whether a section the search found by its keywords, which hold words like "during" and "class" too, is one that
 *  [message] names: of those on illnesses, only by a word of the illness itself. */
fun names(message: String, section: Section): Boolean {
    val illness = ILLNESSES.firstOrNull { it.section == section.title } ?: return true
    val text = normalise(message)
    return listOfNotNull(illness.itself, illness.part, illness.poses).any { it in text }
}

/** A pose by its Sanskrit name, or an English one that is no everyday word, whether or not the notes have a line on it:
 *  "Dhanurasana", "vajrasan", "पद्मासनात", "the lotus". */
private val ASANA = Regex("\\p{L}{3}asan(?!t)|(?<!श)ासन|$START(?:lotus|plough|plow|camel|locust|crocodile|warrior|triangle|thunderbolt)$END")

fun namesAsana(message: String): Boolean = ASANA in normalise(message)

/** What asks how the practice of a pose has gone. */
private val GONE = words(
    "how(?:s| is| was| are| were| has| have| did| am) (?:\\w+ ){0,6}?(?:go|going|gone|went|been|doing|coming along|progress\\w*|feel|felt|feeling)$END", "how(?:s| is| was| are| were) (?:my|our)$END", "how my (?:\\w+ ){1,5}?(?:is|has|was)$END",
    "(?:get|gets|getting|got|gotten|become|becomes|becoming|became|feels?|feeling|felt|been|gone|went) (?:\\w+ ){0,3}?(?:easier|harder|better|worse|steadier|stronger)$END",
    "(?:easier|harder|better|worse|steadier) (?:\\w+ ){0,3}?(?:now|lately|than (?:before|at first|last|earlier|it was|when)|these days|this week|this month|since)$END",
    "progress", "improv(?:ed|ing|ement)", "how many times", "how often (?:have|did|do) i", "compar", "feedback",
    "(?:ramit|ramit ji|teacher|sir) (?:\\w+ )?(?:said|say|says|wrote|write|written|told|noted)$END", "what (?:did|has|have) (?:\\w+ ){1,3}?(?:say|said|write|written|tell|told|note|noted)$END",
    "चल रह", "कैस[ािीे] (?:\\S+ )?(?:रह|लग|था$END|थी$END|थे$END|है$END|हैं$END|हो रह|चल|जा रह|गय)", "(?:आसान|मुश्किल|कठिन|बेहतर|अच्छ[ािीे]|स्थिर) (?:हो|लग|हु)", "पहले से", "प्रगति", "सुधार (?:हुआ|हो रह|है$END|आया)",
    "कितनी (?:बार|दफ)", "कितने बार", "तुलना", "(?:शिक्षक|रमित|सर|टीचर)(?: जी)? ने$END", "फीडबैक",
    "चालल", "चालू (?:आहे|होत)", "कस[ािीें]ं? (?:\\S+ )?(?:वाट|गेल|झाल|होत|चाल|जम|आहे)", "(?:सोप[ािीें]|अवघड|कठीण) (?:वाट|झाल|होत|जात|जा)", "(?:आधी|पूर्वी|सुरुवाती)पेक्षा", "प्रगती", "सुधारणा", "किती ?(?:वेळा|वेळेस|दा)",
    "(?:शिक्षकांनी|जींनी|सरांनी)", "काय (?:म्हण|म्हट|लिहिल|सांगितल)", "फीडबॅक", "अभिप्राय",
    "kais[aie] (?:\\w+ )?(?:chal|rah|lag|tha|thi|hai$END|ja rah|ho rah|gaya)", "chal rah", "(?:aa?sa+n|mushkil|behtar|acch?[aie]) (?:ho|lag|hu)", "pa[eh]h?le se", "pragati", "sudhar (?:hua|ho|hai)", "kitn[ie] ba+r$END",
    "(?:ramit ji|ji|sir|teacher|shikshak) ne$END", "kas[aei]y?a? (?:\\w+ )?(?:chal|[vw]at|zal|jhal|gel|hot|aa?he|jam)", "chal+[aeiy]+ aa?he", "(?:sop[aei]|avghad) (?:[vw]at|zal|jhal|hot)", "kiti ?[vw]el[ha]",
    "(?:shikshakanni|jinni)", "kay (?:mhan|mhat|lihil|sangit)",
)
/** What asks when or where it has hurt: the student's own record, and no illness. */
private val RECORD = words(
    "(?:did|have) i (?:\\w+ )?(?:have|had|feel|felt|get|got|mark|marked)$END", "(?:which|what) (?:poses?|asanas?|classes) (?:did|have|has|hurt|gave)$END", "when did", "how (?:many|often)",
    "किन आसनों", "किस आसन", "कितनी (?:बार|दफ)", "कब$END", "(?:kin|kis) aasan", "(?:kin|kis) asan", "kitni ba+r", "कोणत्या आसन", "किती ?(?:वेळा|दा)", "कधी$END", "konty?a aa?san", "kiti ?[vw]el[ha]",
)

/** Whether [message] asks for the student's own record of what hurt ("in which poses did I have pain?"). */
fun asksWhatHurt(message: String): Boolean = normalise(message).let { RECORD in it && HOW_TO !in it }

/** What asks how, or whether, to do it. */
private val HOW_TO = words(
    "how (?:do|does|to|can|could|should|must|would|long should)$END(?! i (?:feel|rate))", "(?:can|could|may|shall|must) (?:i|we)$END", "should", "is it (?:\\w+ )?(?:ok|okay|fine|good|alright|right|bad|harmful)$END",
    "(?:un)?safe", "allowed", "(?:ok|okay|fine) (?:to|for)$END", "risk", "harm", "danger", "steps$END", "teach me", "explain", "instruction", "technique", "correct", "proper", "right way", "wrong", "avoid", "skip", "careful",
    "tips?$END", "benefit", "if i$END", "make (?:it|my|the)$END", "with a$END",
    "कैसे(?! (?:\\S+ )?(?:चल|रह|लग|हो रह|जा रह|है$END|हैं$END))", "सक[तूें]", "चाहि", "करूं", "करें", "करना$END", "सुरक्षित", "सही तरीक", "गलत", "बच(?:ना|ूं|ें)", "नुकसान", "फायद", "लाभ", "अगर", "यदि", "सिखा",
    "कस[ािीें]ं? (?:कर|घ्या)", "करू$END", "करा(?:व|य)", "करता ये", "शक[तेू]", "चालेल", "योग्य", "चूक", "टाळ", "जर$END", "काळजी", "शिकव",
    "kaise (?:kar|ka?run|banau)", "kar(?:na)? (?:sak|chahi)", "sak(?:t[aie]|at)", "chahiye", "karna$END", "karu+n?$END", "karoo?n$END", "karein?$END", "surakshit", "galat", "agar$END", "kas[aei] kar", "shak(?:at|t[aeo]|en|el)", "chalel",
    "kara[vy]",
)

/** Whether [message] plainly asks how the student's own practice of a pose has gone, and nothing of how, or whether, to do it
 *  or of their body. */
fun asksOnlyHowItWent(message: String): Boolean = normalise(message).let { text -> GONE in text && HOW_TO !in text && !namesIllness(message) && BODY !in text }

private operator fun Regex.contains(text: String) = containsMatchIn(text)
