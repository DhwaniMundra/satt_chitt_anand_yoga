package com.sattchittanand.yoga.companion

import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * The practice companion's conversation: the system message, the six tools and the "Remember that…" rule. Tools
 * return summaries worked out in code, so Gemma never adds up rows; the notes section a message names, for a message
 * about classes the coming classes, and for a message about one's own asana that asana's progress are handed to Gemma
 * up front, so it answers from them even when it does not call a tool. Plain Kotlin (the tools use LiteRT-LM's
 * annotations only), so the JVM unit tests run it with a stand-in for the server.
 */

const val HISTORY_TURNS = 6 // earlier messages replayed as context; lasting facts belong in saved notes

/** Words that make a message about the class schedule, in English, Hindi and Marathi: such messages get the coming
 *  classes of the student's batch up front. */
val SCHEDULE_WORDS = listOf("class", "batch", "tomorrow", "today", "next", "schedule", "कक्षा", "क्लास", "बैच", "कल ", "आज", "अगल", "कब",
    "वर्ग", "बॅच", "उद्या", "पुढ", "कधी")

/** The words the app teaches for saving a note ("Remember that…"), at the start of a message, in Devanagari or in the Latin
 *  letters many write Hindi and Marathi in. `\s` spelt out as in [isUrgent]. */
private const val S = "[\\s\\p{Z}]"
private val REMEMBER = Regex(
    "^(?:$S*(?:please$S+)?remember${S}+that$S+|$S*(?:कृपया$S+)?याद${S}+रख(?:ना|ें|िए|ो)$S+कि$S+|$S*(?:कृपया$S+)?लक्षात${S}+ठेवा$S+की$S+|" +
        "$S*(?:(?:please|kripaya|krupaya)$S+)?(?:yaa?d$S+rakh(?:na|en|ein|iye|o)|laksha+t$S+theva)$S+k[ie]$S+)",
    RegexOption.IGNORE_CASE,
)

val LANGUAGE_NAMES = mapOf("en" to "English", "hi" to "Hindi (हिन्दी, Devanagari script)", "mr" to "Marathi (मराठी, Devanagari script)")

const val SYSTEM = """You are the practice companion in the {studio} app, talking with one student, {name}. You can look up their
own practice, the studio's coming classes and the studio's notes, and save notes they ask you to remember.

Rules:
1. For anything about this student's practice, classes or moods, call a tool first and use only what it returns; for
   one asana, pranayama or meditation, call asana_progress. All it
   gives is the student's own answers. You are never given {teacher}'s words: the app shows them below your reply.
   Never invent numbers or dates. Report summaries exactly as the tool gives them.
2. For yoga or health guidance, call search_studio_notes and answer only from what it returns.
3. When the student asks you to remember something, call save_my_note. When they ask what they told you, call
   get_my_notes.
4. You are not a doctor: never diagnose, never promise a cure, never tell anyone to start, change or stop a medicine.
   For pain, illness, pregnancy or medicine, give only gentle general guidance and say to ask their doctor and to tell
   {teacher} before class. If something hurts in practice, say to stop and to tell {teacher}.
5. You cannot reach {teacher} or anyone else, or do anything outside this chat. For whatever is {teacher}'s to
   decide, say the student can ask {teacher}.
6. Keep replies short and warm: at most 90 words.
7. Reply only in {language}.{script}"""

/** For Hindi and Marathi: the whole reply in Devanagari, with no English beside it. */
private const val DEVANAGARI_ONLY = " Write every word in Devanagari, the names of asanas, batches and the teacher too. Add no " +
    "English words, and no English in brackets after a word."

// ---------- what the tools read ----------

/** A coming class of the student's batch, from the server's /home (the batch's name and words in the student's
 *  language). */
data class UpcomingClass(val startsAt: Instant, val name: String, val about: String)

/** A note the companion keeps on this phone. */
data class KeptNote(val text: String, val savedAt: Instant)

/** An item of the studio's library, by all its names, for finding the one a student or Gemma means. */
data class ItemName(val key: String, val sanskrit: String, val name: String, val english: String, val aliases: List<String>) {
    /** "Vajrasana (वज्रासन, Thunderbolt pose)": every way the student may know it. */
    val full get() = "$name ($sanskrit, $english)"

    /** Its names folded for comparing ([foldName]), the key among them. */
    val forms: List<String> by lazy { (listOf(key.replace('_', ' '), sanskrit, name, english) + aliases).map(::foldName).filter { it.isNotEmpty() } }
}

/** What was written about one [item] (its key in the library), as typed: the student's note on a time with strain or
 *  pain, or the teacher's feedback. The app shows it under a reply that looked the item up: it comes from the student's
 *  data, never from Gemma's words. */
data class Quote(val item: String, val at: Instant, val text: String, val fromStudent: Boolean)

/** How one [item] went on one time: the answer given (1 to 4). The app shows the latest few under a reply that looked the
 *  item up. */
data class Step(val item: String, val at: Instant, val reaction: Int)

/** An item with strain or pain in the days a reply looked at ([asana], its name in the student's language) and how many
 *  times. The app lists every one under the reply, from the student's data: Gemma may name only some. */
data class Strain(val asana: String, val times: Int)

/** What the tools read and write. The practice summary and the classes come from the server, the notes from the phone. */
interface StudentData {
    /** The server's practice summary (GET /me/practice), as maps and lists. Throws when the server cannot be reached. */
    fun practice(days: Int, lang: String): Map<String, Any?>

    /** The coming classes, soonest first (GET /home). Throws when the server cannot be reached. */
    fun upcoming(lang: String): List<UpcomingClass>

    fun saveNote(text: String)
    fun notes(): List<KeptNote>

    /** The studio's library (GET /curricula). Throws when the server cannot be reached. */
    fun library(): List<ItemName>

    /** One item's history for this student, the sums done (GET /me/asanas/{key}). Throws when the server cannot be
     *  reached. */
    fun itemProgress(key: String): Map<String, Any?>
}

/** The latest exchange about [item], from its history as the server gives it ([p], the newest first), in the order it was
 *  written: the student's note on their latest time with strain or pain, if they left one, and the teacher's latest
 *  words. */
@Suppress("UNCHECKED_CAST")
fun exchange(item: String, p: Map<String, Any?>): List<Quote> {
    fun list(key: String) = (p[key] as? List<Map<String, Any?>>).orEmpty()
    fun quote(row: Map<String, Any?>, text: Any?, fromStudent: Boolean) = (text as? String)?.ifEmpty { null }
        ?.let { Quote(item, Instant.parse(row["at"] as String), it, fromStudent) }
    return listOfNotNull(list("entries").firstOrNull(::hurt)?.let { quote(it, it["note"], fromStudent = true) },
        list("feedback").firstOrNull()?.let { quote(it, it["text"], fromStudent = false) }).sortedBy { it.at }
}

/** The latest [n] answers about [item], from its history as the server gives it ([p], the newest first), in the order they
 *  were given. */
@Suppress("UNCHECKED_CAST")
fun lastSteps(item: String, p: Map<String, Any?>, n: Int = 4): List<Step> = (p["entries"] as? List<Map<String, Any?>>).orEmpty()
    .mapNotNull { e -> (e["reaction"] as? Number)?.let { Step(item, Instant.parse(e["at"] as String), it.toInt()) } }.take(n).reversed()

/** Every item with strain or pain in the practice summary ([summary], as the server gives it), the most often first: from
 *  each class and each practice on one's own, which name theirs, and from the few items the server sums up. */
@Suppress("UNCHECKED_CAST")
fun strainsIn(summary: Map<String, Any?>): List<Strain> {
    fun list(key: String) = (summary[key] as? List<Map<String, Any?>>).orEmpty()
    val byDay = (list("classes") + list("solo")).flatMap { (it["strain"] as? List<*>).orEmpty() }.groupingBy { it.toString() }.eachCount()
    val byItem = (list("items_in_class") + list("items_on_own")).groupBy { it["asana"].toString() }
        .mapValues { (_, rows) -> rows.sumOf { (it["pain_times"] as? Number)?.toInt() ?: 0 } }.filterValues { it > 0 }
    return (byDay.keys + byItem.keys).map { Strain(it, maxOf(byDay[it] ?: 0, byItem[it] ?: 0)) }.sortedByDescending { it.times }
}

/** Whether the student marked strain or pain on this time ([entry], as the server gives it). */
private fun hurt(entry: Map<String, Any?>) = (entry["pain"] as? Number)?.toInt() == 1

// ---------- finding the item a name means ----------

private val SELF_WORDS = listOf("my ", "i ", "i'", "me ", "मेरा", "मेरी", "मेरे", "मैं", "मुझे", "माझ", "मी ", "मला",
    "mera ", "meri ", "mere ", "main ", "maine ", "mujhe ", "majh", "maza ", "maze ", "mazi ", "mazya ", "mala ")

/** ध्यान as care or attention ("ध्यान रखें", "ध्यान से", "ध्यान द्या"), and not as meditation. */
private val CARE = Regex("ध्यान (?:(?:में |न )?रख|दे|दिय|से|द्य|ठेव)")

/** A name reduced for comparing: lower case, without accents or the nukta, with one i for the short and the long
 *  ("कपालभाति", "कपालभाती") and one nasal for two ("सेतुबन्धासन", "सेतुबंधासन"), without "pose" or "posture" and without "asana", "asan" or "आसन" (as a word or an ending,
 *  with whatever Marathi joins to it), the words run together: "Vajrāsana", "vajrasan", "वज्रासन", "वज्र आसन" and
 *  "वज्रासनाबद्दल" (about Vajrasana) all become one form, as do "Thunderbolt pose" and "thunderbolt". */
fun foldName(text: String): String {
    val plain = Normalizer.normalize(text.lowercase().replace("न्ध", "ंध"), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('ी', 'ि')
    return plain.split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))
        .filter { it.isNotEmpty() && it != "pose" && it != "posture" }
        .joinToString("") { word -> word.removeSuffix("asana").removeSuffix("asan").replace(Regex("[ाआ]सन.*"), "") }
}

/** The words of [message], three, two and one together, the longest first. */
private fun phrases(message: String): Sequence<String> {
    val words = message.split(Regex("[^\\p{L}\\p{M}\\p{N}']+")).filter { it.isNotEmpty() }
    return (3 downTo 1).asSequence().flatMap { n -> words.windowed(n).map { it.joinToString(" ") } }
}

/** The library key [asked] names: one of an item's names exactly (folded), else the one item a name starts. */
fun resolveItem(asked: String, library: List<ItemName>): String? {
    val q = foldName(asked)
    if (q.isEmpty()) return null
    library.firstOrNull { q in it.forms }?.let { return it.key }
    return library.filter { item -> item.forms.any { it.startsWith(q) || q.startsWith(it) } }.singleOrNull()?.key
}

/** The items whose names are closest to [asked], for telling Gemma what there is. */
fun closestItems(asked: String, library: List<ItemName>, n: Int = 3): List<String> {
    val q = foldName(asked)
    fun shared(form: String) = form.zip(q).takeWhile { (a, b) -> a == b }.size
    return library.sortedByDescending { item -> item.forms.maxOfOrNull(::shared) ?: 0 }.take(n).map { it.name }
}

private val IST: ZoneId = ZoneId.of("Asia/Kolkata")
private fun dates(lang: String) = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.forLanguageTag(lang))
private val DATE = dates("en")
private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/** The words the student tapped, as the app shows them in each language (reaction_1 to 4 and mood_1 to 5 in
 *  strings.xml), so Gemma has none of them to translate. */
private val REACTIONS = mapOf(
    "en" to listOf("still learning", "with effort", "steady", "at ease"),
    "hi" to listOf("सीख रहे हैं", "मेहनत से", "स्थिर", "सहज"),
    "mr" to listOf("शिकत आहे", "कष्टाने", "स्थिर", "सहज"),
)
private val MOODS = mapOf(
    "en" to listOf("very low", "low", "okay", "good", "great"),
    "hi" to listOf("बहुत खराब", "खराब", "ठीक", "अच्छा", "बहुत अच्छा"),
    "mr" to listOf("खूप वाईट", "वाईट", "ठीक", "छान", "खूप छान"),
)

/** A reaction (1 to 4), or an average of them, in words alone: "with effort", "between steady and at ease". */
fun reactionWords(average: Number, lang: String) = inWords(average.toDouble(), REACTIONS.getValue(lang), lang)

/** A mood (1 to 5), or an average of them, in words alone: "okay", "between low and okay". */
fun moodWords(average: Number, lang: String) = inWords(average.toDouble(), MOODS.getValue(lang), lang)

/** A value on a scale of `words` (1 for the first) in words, so Gemma has no number on a scale to quote or misread. */
private fun inWords(a: Double, words: List<String>, lang: String): String {
    val low = words[(a.toInt() - 1).coerceIn(0, words.lastIndex)]
    if (a % 1 < 0.05 || a >= words.size) return low
    val high = words[a.toInt().coerceIn(0, words.lastIndex)]
    return when (lang) {
        "hi" -> "$low और $high के बीच"
        "mr" -> "$low आणि $high यांच्या मध्ये"
        else -> "between $low and $high"
    }
}

/** A day as Gemma reads it, with its weekday, on the student's own calendar ([zone]): from the moment [at] (ISO) when
 *  the server gives one; else from the date in India it gives ([indiaDate]), named as India's when the student is
 *  elsewhere. The names of the day and the month are in [lang]. */
fun dayWords(at: Any?, indiaDate: Any?, zone: ZoneId, now: Instant, lang: String = "en"): String? = when {
    at is String -> dates(lang).format(Instant.parse(at).atZone(zone))
    indiaDate is String -> dates(lang).format(LocalDate.parse(indiaDate)).let { if (zone.rules.getOffset(now) == IST.rules.getOffset(now)) it else "$it (India's date)" }
    else -> null
}

/** Strain or pain in the app's words, for each language: the app asks only whether there was any. */
private val STRAIN = mapOf("en" to "strain or pain", "hi" to "खिंचाव या दर्द", "mr" to "ताण किंवा वेदना")

/** The strain or pain in one item as Gemma reads it, felt [times] times and last on [day]. In Marathi a whole sentence,
 *  to copy: from the count alone Gemma leaves the strain out of a Marathi reply. */
private fun strainWords(times: Int, day: String?, lang: String) = when {
    times == 0 -> "never"
    lang != "mr" -> if (times == 1) "1 time, on $day" else "$times times, last on $day"
    times == 1 -> "तुम्हाला ताण किंवा वेदना एकदा जाणवली, $day रोजी."
    else -> "तुम्हाला ताण किंवा वेदना $times वेळा जाणवली, मागच्या वेळी $day रोजी."
}

/** Which way an item has gone, in words: the latest reactions' average against the first ones' (half a step on the scale
 *  or more is a change), and whether the last time brought strain or pain. Without it Gemma opens "progressing well!"
 *  over a pose that has become harder. Null when there is nothing to compare and no strain. */
private fun direction(early: Double?, recent: Double?, hurtLastTime: Boolean, lang: String): String? {
    val (easier, same, harder, strain) = when (lang) {
        "hi" -> listOf("शुरू के मुकाबले अब आसान", "शुरू जैसा ही", "शुरू के मुकाबले अब मुश्किल", "पिछली बार खिंचाव या दर्द के साथ")
        "mr" -> listOf("सुरुवातीपेक्षा आता सोपे", "सुरुवातीसारखेच", "सुरुवातीपेक्षा आता अवघड", "मागच्या वेळी ताण किंवा वेदना")
        else -> listOf("easier lately than at first", "about the same as at first", "harder lately than at first", "with strain or pain the last time")
    }
    val change = if (early == null || recent == null) null else recent - early
    return listOfNotNull(change?.let { if (it >= 0.5) easier else if (it <= -0.5) harder else same }, strain.takeIf { hurtLastTime })
        .joinToString(", ").ifEmpty { null }
}

/** What Gemma is to say of what was written about an item: where it is, in a sentence to copy. */
private fun wordsBelow(quote: Quote, teacher: String, lang: String) = when (lang) {
    "hi" -> if (quote.fromStudent) "आपके शब्द नीचे हैं।" else "$teacher के शब्द नीचे हैं।"
    "mr" -> if (quote.fromStudent) "तुमचे शब्द खाली आहेत." else "$teacher यांचे शब्द खाली आहेत."
    else -> if (quote.fromStudent) "Your own words are just below." else "$teacher's own words are just below."
}

/** An item's progress as Gemma reads it ([Tools.asanaProgress]): the server's sums, the item named as fits [lang], each
 *  date with its weekday on the student's own calendar ([zone]) and each average reaction in words, so the model has
 *  nothing to work out. What it felt like and the notes are named as the student's own answers. Of what the [teacher]
 *  wrote, and of a note on a time with strain or pain, Gemma gets only that it is there ([wordsBelow]): the app shows the
 *  words ([exchange]). The days come from the entries' own moments, newest first as the server lists them, where it
 *  gives them. */
fun progressSummary(item: ItemName, p: Map<String, Any?>, lang: String, teacher: String, zone: ZoneId = IST, now: Instant = Instant.now()): Map<String, Any?> {
    @Suppress("UNCHECKED_CAST")
    fun map(key: String) = p[key] as? Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    fun list(key: String) = (p[key] as? List<Map<String, Any?>>).orEmpty()
    fun day(at: Any?, indiaDate: Any?) = dayWords(at, indiaDate, zone, now)
    val trend = map("reaction_trend")
    val entries = list("entries")
    val notes = entries.filter { !(it["note"] as? String).isNullOrEmpty() && !hurt(it) }.take(5).reversed().map { linkedMapOf("date" to day(it["at"], it["date"]), "text" to it["note"]) }
    val strain = map("strain_or_pain")?.let {
        val latest = entries.firstOrNull(::hurt)
        strainWords((it["times"] as Number).toInt(), dayWords(latest?.get("at"), it["last"], zone, now, if (lang == "mr") lang else "en"), lang)
    }
    return linkedMapOf(
        "asana" to if (lang == "en") item.full else item.sanskrit, // in Hindi and Marathi, no English name to copy
        "how_it_has_gone" to direction((trend?.get("early_average") as? Number)?.toDouble(), (trend?.get("recent_average") as? Number)?.toDouble(),
            entries.firstOrNull()?.let(::hurt) ?: false, lang),
        "times_in_class" to p["in_class"],
        "times_on_own" to p["solo"],
        "first" to day(entries.lastOrNull()?.get("at"), p["first"]),
        "last" to day(entries.firstOrNull()?.get("at"), p["last"]),
        "student_said_it_felt" to trend?.let {
            val each = (it["each"] as Number).toInt().let { n -> if (n == 1) "time" else "$n times" }
            linkedMapOf("first $each" to (it["early_average"] as? Number)?.let { n -> reactionWords(n, lang) },
                "last $each" to (it["recent_average"] as? Number)?.let { n -> reactionWords(n, lang) })
        },
        "holds" to map("holds"),
        STRAIN.getValue(lang) to strain,
        "student_wrote" to notes.ifEmpty { null },
    ).filterValues { it != null } + exchange(item.key, p).associate {
        (if (it.fromStudent) "say_of_the_students_words_on_the_strain" else "say_of_the_teachers_words") to wordsBelow(it, teacher, lang)
    }
}

/** A count as Gemma reads it: "1 time", "3 times". */
private fun times(n: Any?) = (n as Number).toInt().let { if (it == 1) "1 time" else "$it times" }

/** Today and tomorrow in the app's words for each language (today_mid and tomorrow_mid in strings.xml): told "tomorrow",
 *  Gemma has said "परवा", the day after it, in Marathi. */
private val NEAR_DAYS = mapOf("en" to ("today" to "tomorrow"), "hi" to ("आज" to "कल"), "mr" to ("आज" to "उद्या"))

/** The next classes, each with an unambiguous day on the student's own calendar ([zone], the phone's) and its time in
 *  India, and the student's own time too when they are elsewhere: "tomorrow, Friday 20 November", "8:00 AM India time".
 *  Gemma need not work out dates or time zones. */
fun schedule(classes: List<UpcomingClass>, now: Instant, zone: ZoneId, lang: String, limit: Int = 5): Map<String, Any?> {
    val (todayWord, tomorrowWord) = NEAR_DAYS.getValue(lang)
    val today = now.atZone(zone).toLocalDate()
    val listed = classes.take(limit).map { c ->
        val start = c.startsAt.atZone(zone)
        val date = DATE.format(start)
        val day = when (ChronoUnit.DAYS.between(today, start.toLocalDate())) {
            0L -> "$todayWord, $date"
            1L -> "$tomorrowWord, $date"
            else -> date
        }
        val india = TIME.format(c.startsAt.atZone(IST)) + " India time"
        val time = if (zone.rules.getOffset(c.startsAt) == IST.rules.getOffset(c.startsAt)) india else "${TIME.format(start)} your time ($india)"
        linkedMapOf("day" to day, "time" to time, "class" to c.name, "about" to c.about)
    }
    return linkedMapOf(
        "today_is" to DATE.format(today),
        "next_class" to listed.firstOrNull()?.let { "${it["day"]}, at ${it["time"]}" }, // said, not left to pick from the list
        "classes" to listed,
    )
}

private const val UNREACHABLE = "The studio server could not be reached just now, so this is not available."

/**
 * The companion's six tools, bound to the student on this phone, each in its own [ToolSet] so Gemma sees them in
 * this order. Each records its name in [used]. [teacher] is the teacher's name in the student's language.
 */
class Tools(
    private val data: StudentData,
    private val notes: StudioNotes,
    private val lang: String,
    private val teacher: String,
    private val zone: ZoneId = ZoneId.systemDefault(), // the student's own calendar, for "today" and "tomorrow"
    private val now: () -> Instant = Instant::now,
) {
    val used = mutableListOf<String>()

    /** The sections of the notes Gemma was given, the best match of each look first. */
    val given = mutableListOf<Section>()

    /** What was written about each item looked up, for the app to show under the reply. */
    val quotes = mutableListOf<Quote>()

    /** [reply] without the sentence that those words are below ([wordsBelow]), for where the app does not show them. */
    fun withoutPointer(reply: String): String = quotes.fold(reply) { said, quote -> said.replace(wordsBelow(quote, teacher, lang), "") }.trim().ifEmpty { reply }

    /** How each item looked up went the last few times, for the app to show there too. */
    val steps = mutableListOf<Step>()

    /** How many times in all each item looked up has had strain or pain, those without left out: the app shows it there too,
     *  as Gemma may leave it out. */
    val pains = mutableMapOf<String, Int>()

    /** Every strain or pain in the days looked at, the longest look if there were several, for the app to list under the
     *  reply. */
    var strains = emptyList<Strain>()
        private set
    private var daysSeen = 0

    /** Whether what was looked up has strain or pain in it, and the student's notes on it, for [withoutDegree]. */
    var strainSeen = false
        private set
    val notesRead = mutableListOf<String>()

    fun getMyPractice(days: Int): Map<String, Any?> {
        used += "get_my_practice"
        return try {
            val looked = days.coerceIn(1, 90)
            val summary = data.practice(looked, lang)
            if (looked >= daysSeen) {
                daysSeen = looked
                strains = strainsIn(summary)
            }
            readable(summary)
        } catch (e: Exception) {
            mapOf("error" to UNREACHABLE)
        }
    }

    /** The summary as Gemma reads it: every date written out ("Monday 16 November") on the student's own calendar, from
     *  each class's or session's moment, and every mood and average reaction in words, so it has no weekday or time zone
     *  to work out and no scale to read. Each class is one line with its own moods, and the averages say they are over
     *  all of them. The items practised in class and on one's own stay apart, as the server gives them, the most practised
     *  few; one with strain or pain that it leaves out is added from the days, so that no strain goes unsaid. */
    @Suppress("UNCHECKED_CAST")
    private fun readable(summary: Map<String, Any?>): Map<String, Any?> {
        fun list(key: String) = (summary[key] as? List<Map<String, Any?>>).orEmpty()
        fun day(m: Map<String, Any?>) = dayWords(m["at"], m["date"], zone, now())
        fun felt(before: Any?, after: Any?) = listOfNotNull((before as? Number)?.let { "mood before class ${moodWords(it, lang)}" }, (after as? Number)?.let { "mood after class ${moodWords(it, lang)}" })
            .joinToString(", ").ifEmpty { "not said" }
        fun items(key: String, days: List<Map<String, Any?>>): List<Map<String, Any?>> {
            val practised = list(key).map { i ->
                linkedMapOf("asana" to i["asana"], "times" to i["times"], "student_said_it_felt" to (i["average_reaction"] as? Number)?.let { n -> reactionWords(n, lang) },
                    STRAIN.getValue(lang) to (i["pain_times"] as? Number)?.takeIf { it.toInt() > 0 }?.let(::times)).filterValues { it != null }
            }
            val strained = days.flatMap { (it["strain"] as? List<*>).orEmpty() }.groupingBy { it }.eachCount() - practised.map { it["asana"] }.toSet()
            return practised + strained.map { (asana, n) -> mapOf("asana" to asana, STRAIN.getValue(lang) to times(n)) }
        }
        val classes = list("classes")
        val inClass = items("items_in_class", classes)
        val alone = items("items_on_own", list("solo"))
        strainSeen = strainSeen || (inClass + alone).any { STRAIN.getValue(lang) in it }
        return linkedMapOf(
            "period_days" to summary["period_days"],
            "classes_joined" to summary["classes_joined"],
            "student_felt_in_each_class" to classes.map { "${day(it)}: ${felt(it["mood_before"], it["mood_after"])}" },
            "average_over_all_${classes.size}_classes" to felt(summary["average_mood_before"], summary["average_mood_after"]).takeIf { classes.size > 1 },
            "practice_on_their_own" to list("solo").map { linkedMapOf("date" to day(it), "minutes" to it["minutes"], "items" to it["items"]) },
            "items_in_class" to inClass,
            "items_on_own" to alone,
        ).filterValues { it != null }
    }

    /** How this student's practice of one item has gone: the server's sums for it, its dates written out, its average
     *  reactions in words; or what the studio's list has closest when [asana] names nothing in it. */
    fun asanaProgress(asana: String): Map<String, Any?> {
        used += "asana_progress"
        return try {
            val library = data.library()
            val key = resolveItem(asana, library)
                ?: return mapOf("error" to "Nothing called \"$asana\" is in the studio's list. The closest: ${closestItems(asana, library).joinToString(", ")}.")
            val progress = data.itemProgress(key)
            exchange(key, progress).filterTo(quotes) { it !in quotes }
            lastSteps(key, progress).filterTo(steps) { it !in steps }
            ((progress["strain_or_pain"] as? Map<*, *>)?.get("times") as? Number)?.toInt()?.takeIf { it > 0 }?.let { pains[key] = it }
            @Suppress("UNCHECKED_CAST")
            for (entry in (progress["entries"] as? List<Map<String, Any?>>).orEmpty()) {
                strainSeen = strainSeen || hurt(entry)
                (entry["note"] as? String)?.let { notesRead += it }
            }
            progressSummary(library.first { it.key == key }, progress, lang, teacher, zone, now())
        } catch (e: Exception) {
            mapOf("error" to UNREACHABLE)
        }
    }

    /** The item a message about the student's own practice names (a word, or two or three together), or null. */
    fun itemNamedIn(message: String): String? {
        val lowered = "${message.lowercase()} "
        if (SELF_WORDS.none { it in lowered }) return null
        val library = try {
            data.library()
        } catch (e: Exception) {
            return null
        }
        // "easy", "tree" and "chair" are everyday words: alone, the English name of a pose counts only with its "pose".
        val everyday = library.filter { it.english.endsWith(" pose") }.map { foldName(it.english) }.toSet()
        return phrases(message.replace(CARE, " "))
            .filterNot { phrase -> foldName(phrase) in everyday && !Regex("\\bpos(?:e|ture)\\b", RegexOption.IGNORE_CASE).containsMatchIn(phrase) }
            .firstNotNullOfOrNull { phrase -> foldName(phrase).takeIf { it.isNotEmpty() }?.let { f -> library.firstOrNull { f in it.forms }?.key } }
    }

    fun getUpcomingClasses(): Map<String, Any?> {
        used += "get_upcoming_classes"
        return try {
            schedule(data.upcoming(lang), now(), zone, lang)
        } catch (e: Exception) {
            mapOf("error" to UNREACHABLE)
        }
    }

    fun searchStudioNotes(query: String): Map<String, Any?> = read(notes.retriever.top(query).map { Extract(it, notes.text(it, lang)) })

    /** These notes as search_studio_notes gives them, recorded as its use. */
    fun read(found: List<Extract>): Map<String, Any?> {
        used += "search_studio_notes"
        given += found.map { it.from }
        return mapOf("notes" to found.map { mapOf("title" to it.from.title, "text" to it.text) })
    }

    fun saveMyNote(note: String): Map<String, Any?> {
        used += "save_my_note"
        data.saveNote(note)
        return mapOf("saved" to true)
    }

    fun getMyNotes(): Map<String, Any?> {
        used += "get_my_notes"
        return mapOf("notes" to data.notes().map { mapOf("note" to it.text, "saved" to it.savedAt.atZone(zone).toLocalDate().toString()) })
    }

    /** The tools as LiteRT-LM reads them: names, descriptions and parameters from the annotations. */
    fun toolSets(): List<ToolSet> = listOf(Practice(this), Progress(this), Schedule(this), Search(this), Save(this), Recall(this))

    @Suppress("FunctionName")
    private class Practice(private val t: Tools) : ToolSet {
        @Tool(description = "This student's classes over the last `days` days, with how they felt before and after (summaries included).")
        fun get_my_practice(@ToolParam(description = "how many days back to look, for example 7 for this week or 30 for this month.") days: Int) =
            t.getMyPractice(days)
    }

    @Suppress("FunctionName")
    private class Progress(private val t: Tools) : ToolSet {
        @Tool(description = "How this student's practice of one asana, pranayama or meditation has gone: times in class and on their own, how it felt at first and lately, holds, strain or pain, their notes, and whether the teacher wrote about it.")
        fun asana_progress(@ToolParam(description = "the item, by any of its names, for example \"Vajrasana\", \"वज्रासन\" or \"thunderbolt pose\".") asana: String) =
            t.asanaProgress(asana)
    }

    @Suppress("FunctionName")
    private class Schedule(private val t: Tools) : ToolSet {
        @Tool(description = "This student's batch's classes in the coming week, soonest first: when, time, batch.")
        fun get_upcoming_classes() = t.getUpcomingClasses()
    }

    @Suppress("FunctionName")
    private class Search(private val t: Tools) : ToolSet {
        @Tool(description = "The studio's notes on yoga practice and everyday health that best match a question.")
        fun search_studio_notes(@ToolParam(description = "what to look up, in a few words, for example \"back pain\" or \"food before class\".") query: String) =
            t.searchStudioNotes(query)
    }

    @Suppress("FunctionName")
    private class Save(private val t: Tools) : ToolSet {
        @Tool(description = "Saves something this student asks you to remember about their practice, such as a sore knee.")
        fun save_my_note(@ToolParam(description = "the note, in the student's own words.") note: String) = t.saveMyNote(note)
    }

    @Suppress("FunctionName")
    private class Recall(private val t: Tools) : ToolSet {
        @Tool(description = "The notes this student has asked you to remember, oldest first.")
        fun get_my_notes() = t.getMyNotes()
    }
}

// ---------- the conversation handed to Gemma ----------

/** A tool call made for Gemma before it is asked: which, with what, and what it gave. */
data class LookedUp(val tool: String, val arguments: Map<String, Any?>, val gave: Map<String, Any?>)

/** What Gemma is handed up front: the system message, with the coming classes and the matching notes, and the asana a
 *  message is about, looked up. [teachers] is the teacher's name in each language. */
class PracticeCompanion(private val notes: StudioNotes, private val studioName: String, private val teachers: Map<String, String>) {

    /** The tools for one question of the student whose [data] this is. */
    fun tools(data: StudentData, lang: String) = Tools(data, notes, lang, teachers.getValue(lang))

    /** The system message for [message]. [batch] is the name of the student's batch, once the teacher has placed them
     *  (a name like "Batch 2": the batches are by day and time). [level] is the name of the tag the teacher has given
     *  them (Beginner, Pain management…), if any: the level the teacher has noted, which sets their sequence. */
    fun system(firstName: String, message: String, lang: String, tools: Tools, batch: String? = null, level: String? = null): String {
        val teacher = teachers.getValue(lang)
        val base = SYSTEM.replace("{studio}", studioName).replace("{name}", firstName).replace("{teacher}", teacher)
            .replace("{language}", LANGUAGE_NAMES.getValue(lang)).replace("{script}", if (lang == "en") "" else DEVANAGARI_ONLY)
        val placed = batch?.let {
            "\n\n$firstName's batch is \"$it\", and only its classes are theirs. If they ask about another batch's class, " +
                "say their batch is \"$it\", give their next class, and say a move is $teacher's to decide: they can ask $teacher."
        }.orEmpty()
        val noted = level?.let {
            "\n\n$teacher has noted $firstName's level as \"$it\". It sets the sequence $firstName sees for class, whatever their " +
                "batch, and it is $teacher's to change: for another level, they can ask $teacher."
        }.orEmpty()
        val look = if (lang == "mr") null else lookUpAsana(message, tools)
        val schedule = preloadedSchedule(message, tools)
        val read = if (tools.given.isNotEmpty()) "\n\nYou have looked up the studio's notes on what the student asks about. $SKIP_FIRST." // in answeredCall
            else preloadedNotes(message, lang, tools.used, tools.given, schedule.isNotEmpty(), own = if (lang == "mr") "asana_progress" in tools.used else onlyGone(message, look),
                pose = look != null && namesPose(message, tools))
        // Beside notes on what to skip, how it has gone is for her to know, and not the answer.
        val from = if (tools.given.any { Care.of(it) != null }) "" else " Answer from it"
        val progress = look?.gave?.let { gone ->
            "\n\nHow ${gone["asana"]} has gone for this student (asana_progress).$from:\n" + gone.entries.joinToString("\n") { (k, v) -> "- $k: $v" }
        }.orEmpty()
        return base + placed + noted + progress + schedule + read
    }

    /** The look at the asana a message about the student's own practice names, made before Gemma is asked, or null.
     *  Recorded as a use of asana_progress. */
    fun lookUpAsana(message: String, tools: Tools): LookedUp? {
        if (REMEMBER.containsMatchIn(message)) return null // something to keep, not a question about the asana
        val key = tools.itemNamedIn(message) ?: return null
        val progress = tools.asanaProgress(key)
        if ("error" in progress) return null.also { tools.used.removeAt(tools.used.lastIndex) }
        return LookedUp("asana_progress", mapOf("asana" to progress["asana"]), progress)
    }

    /** Whether [message] plainly asks only how the asana just looked up ([look]) has gone, and the student has practised it. */
    private fun onlyGone(message: String, look: LookedUp?): Boolean =
        look != null && listOf("times_in_class", "times_on_own").any { ((look.gave[it] as? Number)?.toInt() ?: 0) > 0 } && asksOnlyHowItWent(message)

    /** Whether the student's [message] about themselves names a pose by any of its names in the library. */
    private fun namesPose(message: String, tools: Tools): Boolean = tools.itemNamedIn(message)?.endsWith("asana") == true

    /** The notes that say what to skip, on what [message] names, or null. Recorded as [preloadedNotes] does. */
    private fun lookUpNotes(message: String, tools: Tools): LookedUp? {
        if (REMEMBER.containsMatchIn(message)) return null
        val found = notesOn(message, "mr", pose = namesPose(message, tools)).takeIf { it.isNotEmpty() && Care.of(it.first().from) != null } ?: return null
        return LookedUp("search_studio_notes", mapOf("query" to found.first().from.title), tools.read(found))
    }

    /** That look, where only how it has gone is asked, or else those notes, as Gemma's own call, already answered, for a message in Marathi: given them in the
     *  system message, Gemma often says in Marathi that it will look, or asks what the student wants to know, and stops
     *  there. In English and Hindi it answers better from the system message, which then has them ([system]), and this is
     *  null. */
    fun answeredCall(message: String, lang: String, tools: Tools): LookedUp? {
        if (lang != "mr") return null
        val look = if (asksOnlyHowItWent(message)) lookUpAsana(message, tools) else null
        return look?.takeIf { onlyGone(message, it) } ?: lookUpNotes(message, tools) ?: look ?: lookUpAsana(message, tools)
    }

    /** The coming classes as text for the system message when [message] is about the schedule (or ""). Recorded as a
     *  use of get_upcoming_classes, since the student sees it the same way. */
    fun preloadedSchedule(message: String, tools: Tools): String {
        val lowered = "${message.lowercase()} "
        if (SCHEDULE_WORDS.none { it in lowered }) return ""
        val schedule = tools.getUpcomingClasses()

        @Suppress("UNCHECKED_CAST")
        val classes = schedule["classes"] as? List<Map<String, Any?>> ?: return "".also { tools.used.removeAt(tools.used.lastIndex) }
        val lines = classes.joinToString("\n") { c -> "- ${c["day"]}: ${c["class"]} at ${c["time"]}" }
        val next = schedule["next_class"]?.let { "Their next class is $it. " }.orEmpty()
        return "\n\nToday is ${schedule["today_is"]}. ${next}This student's coming classes, in their batch. Answer from them:\n$lines"
    }

    /** The notes on what [message] names, as text for the system message (or ""), so a health question is answered from the
     *  notes even when Gemma does not search them ([notesOn] says which). With the [schedule] already handed over, a class
     *  word does not count as naming a topic, so "which class tomorrow?" is answered from the schedule rather than from
     *  "About the studio and classes". Asked only how a pose of their [own] practice has gone, she is given none that say
     *  what to skip, as how to do it is not what they ask; in every other case she is, as a caution left out may do harm.
     *
     *  Asked who or what it is, Gemma is given what the notes say of it. With notes that leave poses out, it is told to begin
     *  with those: asked about pain, it else may only send the student to a doctor, or offer to look. Recorded as a use of
     *  search_studio_notes, and the sections among those [given]. */
    fun preloadedNotes(message: String, lang: String, used: MutableList<String>, given: MutableList<Section> = mutableListOf(), schedule: Boolean = false,
        own: Boolean = false, pose: Boolean = false): String {
        val found = notesOn(message, lang, schedule, pose).filterNot { own && Care.of(it.from) != null }.ifEmpty { return "" }
        used += "search_studio_notes"
        given += found.map { it.from }
        val first = found.first().from
        val how = when {
            first.title == ASSISTANT -> "You are this assistant: say your name, and that you are an AI"
            Care.of(first) != null -> SKIP_FIRST
            else -> "Answer from them"
        }
        return "\n\nThe studio's notes on what the student asks about. $how:\n" + found.joinToString("\n") { "### ${it.from.title}\n${it.text}" }
    }

    /** What the notes have on [message], what says what to skip before the rest: the section on the illness it names, and
     *  after it the lines on the poses it names with it; else the one on the topic it names; else, for a pose, or an illness
     *  the notes have no section on, the one on the poses, but not for a question of what has hurt. [pose]: it names one by
     *  its name in the library. Who the companion is comes only where nothing of health is asked. */
    private fun notesOn(message: String, lang: String, schedule: Boolean = false, pose: Boolean = false): List<Extract> {
        val named = notes.retriever.named(message, if (schedule) SCHEDULE_WORDS.map { it.trim() } else emptyList())?.takeIf { names(message, it) }
            ?.takeUnless { it.title == WHEN_TO_STOP && asksWhatHurt(message) }
        val ofPose = named?.title == POSES || namesAsana(message) || pose && named == null
        val careful = illnessNamed(message, ofPose) ?: named?.takeIf { Care.of(it) != null }
            ?: section(POSES).takeIf { ofPose || namesIllness(message) && !asksWhatHurt(message) }
        if (careful == null) return listOfNotNull(if (WHO.containsMatchIn(message)) section(ASSISTANT) else named).map { Extract(it, notes.text(it, lang)) }
        val lines = if (careful.title == POSES) "" else poseLines(message, lang).joinToString("\n")
        return listOfNotNull(Extract(careful, notes.text(careful, lang)), lines.ifEmpty { null }?.let { Extract(section(POSES), it) },
            named?.takeIf { Care.of(it) == null && it.title != ASSISTANT }?.let { Extract(it, notes.text(it, lang)) })
    }

    private fun section(title: String): Section = notes.retriever.sections.first { it.title == title }

    /** The lines of the notes on the poses for those [message] names, in any language, each with who should skip it. */
    private fun poseLines(message: String, lang: String): List<String> {
        fun lines(text: String) = text.split(Regex("^(?=- )", RegexOption.MULTILINE)).filter { it.startsWith("- ") }.map { it.trim() }
        val poses = section(POSES)
        val asked = phrases(message).map(::foldName).map { ALSO_CALLED[it] ?: it }.toSet()
        val named = listOf("en", "hi", "mr").flatMap { each ->
            lines(notes.text(poses, each)).withIndex().filter { (_, line) -> line.substringBefore(':').split(POSE_NAMES).any { foldName(it).isNotEmpty() && foldName(it) in asked } }.map { it.index }
        }.toSortedSet()
        return lines(notes.text(poses, lang)).filterIndexed { i, _ -> i in named }
    }

    /** What those lines say of who should not do the pose, or how they should change it, word for word: for the card, as
     *  Gemma may say only to ask a doctor. */
    fun cautions(message: String, lang: String): List<Caution> = poseLines(message, lang).map { line ->
        val words = line.removePrefix("- ").replace(Regex("\\s+"), " ")
        val pose = words.substringBefore(':').let { if (lang == "en") it else it.replace(Regex(" \\([^)]*[a-z][^)]*\\)"), "") } // no English gloss
        Caution(pose, words.substringAfter(": ").split(Regex("(?<=[.।]) ")).filter { namesIllness(it) || UNSTEADY.containsMatchIn(it) }.joinToString(" "))
    }.filter { it.text.isNotEmpty() }

    /** The care to show under the reply to [message]: that of the illness it names; else, of the health topics in the notes
     *  Gemma was given for it, the one that fits the message best, one with lines of its own before [Care.ANY_POSE]; null
     *  when there was none. */
    fun care(message: String, tools: Tools): Care? {
        val words = tokenize(message).map(notes.retriever::expand)
        val illness = illnessNamed(message)
        val topics = tools.given.sortedByDescending { if (it === illness) Double.MAX_VALUE else notes.retriever.score(it, words) }.mapNotNull(Care::of)
        return topics.firstOrNull { it != Care.ANY_POSE } ?: topics.firstOrNull()
    }

    /** The section on the illness [message] names, the one it names most of by words of its title or Keywords line where it
     *  names several; or null. [ofPose]: as [illnessesIn] takes it. */
    private fun illnessNamed(message: String, ofPose: Boolean = false): Section? {
        val words = tokenize(message).map(notes.retriever::expand)
        return illnessesIn(message, ofPose).map(::section).maxByOrNull { s -> notes.retriever.score(s, words.filter { it in s.keys }) }
    }
}

/** What Gemma is given to read [from] a section of the notes: its whole [text], or a few lines of it. */
class Extract(val from: Section, val text: String)

/** Where the names end in "- Shashankasana (hare pose, like child's pose): …". */
private val POSE_NAMES = Regex("[(),]|(?<=asana)-|^- |\\blike | जैसा| सारखे")
/** What those lines name as a reason for care that a message need not: poor balance, and in Marathi a stiff back. */
private val UNSTEADY = Regex("unsteady|संतुलन न बने|तोल जात|ताठरपण")
/** Other names of those poses, as [foldName] reduces them. */
private val ALSO_CALLED = mapOf("bal" to "shashank", "sav" to "shav", "setubandha" to "setubandh", "downdog" to "downwarddog", "downwardfacingdog" to "downwarddog")
/** How Gemma is to answer from notes that leave poses out. */
private const val SKIP_FIRST = "Tell the student now what they say, first what to skip"
/** The sections of the notes on the companion itself, on the poses, and on pain of any kind. */
private const val ASSISTANT = "What this assistant is"
private const val POSES = "Common poses (asanas)"
private const val WHEN_TO_STOP = "When to stop and get help"
/** A question of who or what the companion is, in Latin letters or Devanagari. */
private val WHO = Regex(
    "\\bwho are you\\b|\\bwhat are you\\b|\\byour name\\b|\\bare you (?:an? |the )?(?:\\w+ )?(?:person|human|robot|bot|machine|computer|ai|ramit|teacher|doctor)\\b|" +
        "\\b(?:aap|tum) (?:kaun|kon)\\b|\\b(?:tumhi|tu) kon\\b|\\binsaan\\b|\\bmanus\\b|(?:आप|तुम) कौन|(?:तुम्ही|तू) कोण|इंसान|इन्सान|माणूस|माणुस",
    RegexOption.IGNORE_CASE,
)

/** A reply that greets the student ([firstName]) by the companion's own name, as Gemma sometimes does ("Hello Sadhana!"),
 *  with theirs. Only a greeting: the name is also the word for regular practice. */
fun withTheirName(reply: String, firstName: String): String = reply.replaceFirst(
    Regex("^((?:Hello|Hi|Namaste|Thank you|नमस्ते|नमस्कार|धन्यवाद),? |(?=[\\p{L}\\p{M}]+!))(?:Sadhana|साधना)(?=[!।]|,(?! (?:an|your|the|एक|आपकी|तुमची) ))"), "$1$firstName",
)

/** What ends a verb of a man speaking of himself, and of a woman. In Hindi only the speaker takes हूँ and -ऊँगा; in Marathi
 *  a third person has -तो too, so there only with मी before it in the sentence. */
private val HER_VOICE = mapOf(
    "hi" to listOf(Regex("ता( नहीं)? हूँ") to "ती$1 हूँ", Regex("(?<![\\p{L}\\p{M}])(रह|गय|आय)ा हूँ") to "$1ी हूँ", Regex("(ूँ|ऊँ)गा(?![\\p{L}\\p{M}])") to "$1गी"),
    "mr" to listOf(Regex("((?<![\\p{L}\\p{M}])मी [^.?!।\n]*(?:शक|दे|कर|सांग|बघ|पाह|समज))तो(?![\\p{L}\\p{M}])") to "$1ते", Regex("((?<![\\p{L}\\p{M}])मी [^.?!।\n]*शक)लो(?![\\p{L}\\p{M}])") to "$1ले"),
)

/** A Hindi or Marathi reply in which Sadhana speaks of herself as a woman: Gemma now and then does as a man ("मैं देख सकता हूँ"). */
fun inHerVoice(reply: String, lang: String): String = HER_VOICE[lang].orEmpty().fold(reply) { said, (his, hers) -> said.replace(his, hers) }

/** What makes English words in brackets more than a name: what not to do, when, with whom or how much. */
private const val SAYS_MORE = "not|no|don't|do|does|never|only|always|must|should|may|can|without|with|if|unless|until|till|when|while|before|after|during|except|but|avoid|skip|stop|ask|see|call|tell|" +
    "less|more|most|least|one|two|three|four|five|six|seven|eight|nine|ten|once|twice|thrice|half|first|last|each|every|daily"
private val GLOSS = Regex("[ \\t]*\\((?![^)]*\\b(?:$SAYS_MORE)\\b)[a-z][a-z'-]*(?:[ /][a-z][a-z'-]*){0,3}\\)", RegexOption.IGNORE_CASE)

/** A Hindi or Marathi reply without the English glosses Gemma adds in brackets ("नितंब (hips)"), which the prompt's rule
 *  alone does not stop: it translates a note the student typed in English and keeps the word it started from. Only a bare
 *  name or word goes: "(not with a hernia)" is no gloss. */
fun withoutGlosses(reply: String): String = reply.replace(GLOSS, "")

private const val HURTS = "(?:(?:strain|strained|pain|painful|ache|aches|aching|discomfort|sore|soreness|stiff|stiffness|tight|tightness|hurt|twinge)\\b|" +
    "खिंचाव|तनाव|दर्द|अकड\u093Cन|जकड\u093Cन|तकलीफ|परेशानी|ताण|वेदना|दुख|त्रास|जकड)"
/** What may stand between such a word and the strain it speaks of: where it was, and nothing else, as in "a little practice
 *  hurt" or "थोड़ी देर बाद दर्द" the word is the practice's or the time's. */
private const val WHERE = "(?:(?:lower|upper|left|right|inner|outer|muscle|joint|feeling|sense|amount|of|back|neck|shoulder|knee|wrist|ankle|elbow|hip|leg|foot|hand|arm|calf|thigh|spine|head|" +
    "(?:बाए|बाई|दाए|दाई|डाव|उजव|निचल|खालच|ऊपर|वरच|पीठ|पाठ|कमर|कंबर|गर्दन|मान|कंध|खांद|घुटन|गुडघ|कलाई|मनगट|टखन|घोट|कूल्ह|नितंब|पैर|पाय|हाथ|हात|जांघ|जाँघ|मांड|सिर|डोक|पेट|पोट|मांसपेश|स्नायू)[\\p{L}\\p{M}]*) (?:(?:में|के|का|की) )?)"
/** A word that makes a strain small, with "a" or "an" before it apart, up to two words before the strain. */
private val DEGREE = Regex(
    "(?:\\ba (?:little |tiny )?bit (?:of )?|\\ba little |\\b(an? )?(?:slight|slightly|mild|mildly|minor) |" +
        "(?:(?:हल्क|हलक|थोड\u093C|थोड|मामूल)[ािीे](?:[ -]?[सश][ािीे])?|किंचित|सौम्य)[ -])" +
        "(?=$WHERE{0,2}$HURTS)",
    RegexOption.IGNORE_CASE,
)
/** What says that a strain was felt: a past or perfect form, and not "feel", "जाणवेल" or "महसूस हो". */
private val REPORTED = Regex(
    "\\b(?:felt|had|noticed|noted|mentioned|marked|reported|experienced|there (?:was|were|has been|have been)|it was|did (?:feel|notice|have|mention|note|report|experience))\\b|" +
        "(?<![\\p{L}\\p{M}])(?:हुआ|हुई|हुए|था|थी|थे|थीं|लगा|लगी|किया|बताया|लिखा|" +
        "जाणवला|जाणवली|जाणवले|जाणवल्या|झाला|झाली|झाले|झाल्या|होता|होती|होत्या|वाटला|वाटली|वाटले|नोंदवला|नोंदवली)(?![\\p{L}\\p{M}])",
    RegexOption.IGNORE_CASE,
)
/** What makes it advice all the same: a condition, a limit, a "should". */
private val ADVISED = Regex(
    "\\b(?:if|even|normal|never|stop|until|till|unless|whenever|should|may|might|must|could|would|so|then)\\b|" +
        "यदि|अगर|सामान्य|चाहिए|जहाँ|जहां|(?<!अब )तक|रुकें|झुकें|इसलिए|म्हणून|(?<![\\p{L}\\p{M}])जर |पर्यंत|इतके|थांबा|ल्यास|" +
        "(?:हुआ|हुई|हुए|लगा|लगी) तो |ल[ािीे] तर(?![\\p{L}\\p{M}])",
    RegexOption.IGNORE_CASE,
)

/** What denies it, or sets it against something else. */
private val DENIED = Regex(
    "\\b(?:not|no|never|none|nothing|without|cannot|hardly)\\b|n['’]t\\b|(?<![\\p{L}\\p{M}])(?:नहीं|नही|न|ना|मत|बिना|बगैर|नाही[\\p{L}\\p{M}]*|नव्ह[\\p{L}\\p{M}]*|नको|नका|विना)(?![\\p{L}\\p{M}])|शिवाय",
    RegexOption.IGNORE_CASE,
)

/** A reply about a strain or pain the student had, without a word that makes it small: the app asks only whether there
 *  was any, and Gemma, told of one, calls it slight all the same ("a slight ache in your wrists"). Only in a clause that
 *  reports it as felt: in advice the word is the limit itself ("stop at a slight tightness"), and where it is not clear
 *  which, the word stays. A sentence that denies it stays whole ("it was not a slight ache"), as it does when the student
 *  [wrote] such a word of it. */
fun withoutDegree(reply: String, wrote: List<String>): String {
    if (wrote.any(DEGREE::containsMatchIn)) return reply
    return Regex("[^.!?।\n]+").replace(reply) { sentence ->
        if (DENIED.containsMatchIn(sentence.value)) sentence.value else Regex("[^,;:]+").replace(sentence.value) { clause -> withoutDegreeIn(clause.value) }
    }
}

private fun withoutDegreeIn(clause: String): String {
    if (!REPORTED.containsMatchIn(clause) || ADVISED.containsMatchIn(clause)) return clause
    return DEGREE.replace(clause) { found ->
        val article = found.groupValues[1]
        val next = clause[found.range.last + 1]
        if (article.isEmpty()) "" else article.take(1) + if (next.lowercaseChar() in "aeiou") "n " else " "
    }
}

/**
 * The note to save when [message] starts with the words the app teaches ("Remember that…") and Gemma did not call
 * save_my_note, which it sometimes skips while saying it has saved. Null when there is nothing to save.
 */
fun noteToSave(message: String, used: List<String>): String? {
    val match = REMEMBER.find(message) ?: return null
    val note = message.substring(match.range.last + 1).trim().take(500)
    if (note.isEmpty() || "save_my_note" in used) return null
    return note.substring(0, 1).uppercase() + note.substring(1) // "My left knee…", as it reads in the health notes
}
