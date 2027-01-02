package com.sattchittanand.yoga

import android.content.Context
import android.content.res.Configuration
import com.sattchittanand.yoga.companion.Care
import com.sattchittanand.yoga.companion.Caution
import com.sattchittanand.yoga.companion.Quote
import com.sattchittanand.yoga.companion.Step
import com.sattchittanand.yoga.companion.Strain
import com.sattchittanand.yoga.ui.IST
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** What the app keeps on the phone: the login token, the chosen language, the practice on one's own in progress, what
 *  waits for the server (the check-ins, and the outbox of what was said after class and the practice on one's own), the
 *  classes in the phone's calendar and the reminders before them and, in a debug build, the server address. */
class Prefs(context: Context) : SignupMemory, OutboxMemory {
    private val store = context.getSharedPreferences("sca", Context.MODE_PRIVATE)

    var token: String?
        get() = store.getString("token", null)
        set(value) = store.edit().putString("token", value).apply()

    /** The backend, fixed at build time. A debug build may be pointed elsewhere on its first screen. */
    var server: String
        get() = store.getString("server", null)?.takeIf { BuildConfig.DEBUG } ?: BuildConfig.SERVER
        set(value) = store.edit().putString("server", value.trim().trimEnd('/')).apply()

    var lang: String
        get() = store.getString("lang", null) ?: "en"
        set(value) = store.edit().putString("lang", value).apply()

    /** The practice on one's own in progress, as [SoloRun.saved] writes it. */
    var solo: String?
        get() = store.getString("solo", null)
        set(value) = store.edit().putString("solo", value).apply()

    /** The check-ins not yet confirmed by the server, as [PendingCheckin.saved] writes them. */
    var checkins: String?
        get() = store.getString("checkins", null)
        set(value) = store.edit().putString("checkins", value).apply()

    /** The signed-in account's role, so that the next start reads its first screen alongside /me. */
    var role: String?
        get() = store.getString("role", null)
        set(value) = store.edit().putString("role", value).apply()

    override var lostSignup: String?
        get() = store.getString("lost_signup", null)
        set(value) = store.edit().putString("lost_signup", value).apply()

    /** The writes waiting for the server, as [PendingWrite.saved] writes them. */
    override var outbox: String?
        get() = store.getString("outbox", null)
        set(value) = store.edit().putString("outbox", value).apply()

    /** The classes this app put in the phone's calendar, as [CalendarRecord.saved] writes it: kept through signing out,
     *  for the same student's next sign-in. */
    var calendarEvent: String?
        get() = store.getString("calendar_event", null)
        set(value) = store.edit().putString("calendar_event", value).apply()

    /** How many minutes before a class the phone reminds of it; 0 for no reminder. */
    var reminderLead: Int
        get() = store.getInt("reminder_lead", Reminders.DEFAULT_LEAD)
        set(value) = store.edit().putInt("reminder_lead", value).apply()

    /** What the reminders are worked out from, as [ReminderFacts.saved] writes it: the signed-in student's classes, as
     *  last read. */
    var reminderFacts: String?
        get() = store.getString("reminder_facts", null)
        set(value) = store.edit().putString("reminder_facts", value).apply()

    /** Whether the phone has been asked once to allow notifications: after that, only when reminders are switched on. */
    var askedNotifications: Boolean
        get() = store.getBoolean("asked_notifications", false)
        set(value) = store.edit().putBoolean("asked_notifications", value).apply()

    /** The classes put aside ("Not this time", "Later"), each as its student's id and its own: the Today tab's card asks about
     *  them no more. Only this phone knows. */
    var classesAside: Set<String>
        get() = store.getStringSet("classes_aside", null).orEmpty()
        set(value) = store.edit().putStringSet("classes_aside", value).apply()

    /** The students (by id) who closed the card on the Today tab that reminds of a photo and details: kept through signing
     *  out, so that it stays closed. */
    var closedDetailsCard: Set<String>
        get() = store.getStringSet("closed_details_card", null).orEmpty()
        set(value) = store.edit().putStringSet("closed_details_card", value).apply()

    companion object {
        /** Read before the activity exists, to pick the language its resources load in. */
        fun lang(context: Context): String =
            context.getSharedPreferences("sca", Context.MODE_PRIVATE).getString("lang", null) ?: "en"
    }
}

/** This context with the app's resources in the language chosen inside it (English, Hindi or Marathi), whatever the
 *  phone's language: for the activity, and for what words things outside it (a reminder, the calendar entry). */
fun Context.inAppLanguage(): Context {
    val config = Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(Prefs.lang(this@inAppLanguage))) }
    return createConfigurationContext(config)
}

// ---------- models, parsed from the server's JSON ----------
// Much of it comes from cells the owner types in the Sheet (the batches, the library, the curricula), any of which
// may be left empty: those are read with [text] and [intOrNull], so one odd row never stops a screen.

fun JSONObject.str(key: String): String? = if (isNull(key)) null else getString(key)
fun JSONObject.dbl(key: String): Double? = if (isNull(key)) null else getDouble(key)

/** Text, "" when null or missing. */
fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)

/** A whole number, or null when it is null, missing or not one. */
fun JSONObject.intOrNull(key: String): Int? = when (val v = opt(key)) {
    is Number -> v.toInt()
    is String -> v.trim().toIntOrNull()
    else -> null
}

fun <T> JSONArray.map(transform: (JSONObject) -> T): List<T> = (0 until length()).map { transform(getJSONObject(it)) }
fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
private fun JSONObject.list(key: String): JSONArray = optJSONArray(key) ?: JSONArray()

/** Lines of text, none when the list is null or missing. */
private fun JSONObject.lines(key: String): List<String> = list(key).let { a -> (0 until a.length()).map { a.optString(it).trim() } }.filter { it.isNotEmpty() }

/** A key or the like, null when it is null, missing or empty. */
private fun JSONObject.key(key: String): String? = str(key)?.trim()?.ifEmpty { null }

/** A moment, null when it is null, missing or not one. */
private fun JSONObject.moment(key: String): Instant? = str(key)?.let { runCatching { Instant.parse(it) }.getOrNull() }

/** A user. A student's [batch] (a key), once the teacher has placed them; until then, the batch they asked for
 *  ([preferredBatch]), if any. [tag]: the level the teacher has noted for them (a key of the curricula),
 *  which sets the sequence they see and rate, and since when. A server that knows no tags gives none, and no batch
 *  asked for. [photoAt]: when their photo was set, null without one; [canHavePhoto]: the server keeps photos.
 *  [statusSince]: since when [status] is what it is, where the server says. */
data class User(val id: Int, val name: String, val phone: String, val role: String, val status: String, val batch: String?,
    val tag: String? = null, val tagSince: Instant? = null, val preferredBatch: String? = null, val photoAt: Instant? = null,
    val canHavePhoto: Boolean = false, val statusSince: Instant? = null) {
    val isTeacher get() = role == "teacher"
    val isApproved get() = status == "approved"

    /** A student the teacher has yet to place in a batch: one who has just signed up, or one approved before the
     *  batches changed, whose classes come once the teacher confirms a batch. */
    val isWaiting get() = !isTeacher && status != "rejected" && batch == null

    companion object {
        fun from(o: JSONObject) = User(o.getInt("id"), o.text("name"), o.text("phone"), o.text("role"), o.text("status"),
            o.key("batch"), o.key("tag"), o.moment("tag_since"), o.key("preferred_batch"),
            o.moment("photo_at"), o.has("photo_at"), o.moment("status_since"))
    }
}

/** India's weekdays as the server names them in a batch's days. */
val WEEKDAYS: Map<String, DayOfWeek> = DayOfWeek.entries.associateBy { it.name.take(3).lowercase() }

/** A batch: its name and words in the chosen language, and when it meets every week, in India: its [days] ("tue",
 *  "thu", "sat"), its start ([time], "07:00") and its classes' length ([minutes]). Any of the three may be missing: a
 *  closed batch has no days, one whose time the owner is retyping no time, one the server does not find none of them. */
data class BatchInfo(val key: String, val name: String, val about: String, val time: String?, val days: List<String> = emptyList(),
    val minutes: Int? = null) {
    /** Its weekdays in India, in the server's order. */
    val weekdays: List<DayOfWeek> get() = days.mapNotNull { WEEKDAYS[it] }

    /** Its start in India as a time of day; null with none, or with one that is no time. */
    val start: LocalTime? get() = time?.let { runCatching { LocalTime.parse(it.trim().padStart(5, '0')) }.getOrNull() }

    companion object {
        fun from(o: JSONObject) = BatchInfo(
            o.text("key"), o.text("name"), o.text("about"), o.key("time"),
            o.list("days").let { a -> (0 until a.length()).map { a.optString(it).trim().lowercase().take(3) } }.filter { it in WEEKDAYS }.distinct(),
            o.intOrNull("duration_min")?.takeIf { it > 0 },
        )
    }
}

data class ClassSession(
    val id: Int,
    val startsAt: Instant,
    val minutes: Int,
    val batch: BatchInfo,
    val meetLink: String?,
    val hasLink: Boolean,
    val checkedIn: Boolean,
    val ownLink: Boolean,
    val joined: Int,
    /** The key of the curriculum the class follows: for a student, their own (by their tag, unless the class has one of
     *  its own). */
    val curriculum: String?,
    /** For the teacher: the class has a time of its own, which the batch's no longer moves. */
    val timeSet: Boolean = false,
    /** For the teacher, from a server that knows tags ([byTag]): the sequence chosen for this class alone; null while
     *  each student follows the sequence of their own tag. */
    val ownCurriculum: String? = null,
    /** For the teacher: the server says whose sequence the class follows ([ownCurriculum]). From one that knows no tags,
     *  every class follows its [curriculum]. */
    val byTag: Boolean = false,
    /** The class's own list of poses, once the teacher has changed the format it came from ([curriculum]) for this class:
     *  everyone's in it, whatever their tag. Null for a class that follows its format. For the teacher, [ownCurriculum]
     *  is still what the class goes back to. */
    val sequence: List<PlanItem>? = null,
    /** The server knows such lists, so the teacher may change this class's. */
    val changeable: Boolean = false,
    /** For the teacher: the students counted in [joined]. */
    val joinedIds: List<Int> = emptyList(),
) {
    val endsAt: Instant get() = startsAt.plusSeconds(minutes * 60L)

    companion object {
        fun from(o: JSONObject) = ClassSession(
            o.getInt("id"), Instant.parse(o.getString("starts_at")), o.intOrNull("duration_min") ?: 55, BatchInfo.from(o.getJSONObject("batch")),
            o.str("meet_link"), o.optBoolean("has_link"), o.optBoolean("checked_in"), o.optBoolean("own_link"), o.optInt("joined"),
            o.str("curriculum")?.ifEmpty { null }, o.optBoolean("time_set"), o.key("own_curriculum"), o.has("own_curriculum"),
            o.optJSONArray("sequence")?.map(PlanItem::from)?.ifEmpty { null }, o.has("sequence"),
            o.list("joined_ids").let { a -> List(a.length()) { a.getInt(it) } },
        )
    }
}

/** Whether a word of one of [names] starts as [query] does, accents and case aside. */
fun startsAWord(query: String, names: List<String>): Boolean {
    fun fold(text: String) = Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    val q = fold(query)
    if (q.isEmpty()) return false
    val atWordStart = Regex("(?<![\\p{L}\\p{M}])" + Regex.escape(q))
    return names.any { atWordStart.containsMatchIn(fold(it)) }
}

/** An asana, pranayama or meditation of the studio's library. What it does for the body ([bodyParts], [benefits]) and when
 *  to take care ([cautions]) are there once the teacher has confirmed them. [hidden]: the teacher has deleted it, and it
 *  is here only to name past practice. */
data class LibraryItem(val key: String, val type: String, val sanskrit: String, val name: String, val english: String, val aliases: List<String>,
    val bodyParts: List<String> = emptyList(), val benefits: List<String> = emptyList(), val cautions: List<String> = emptyList(), val hidden: Boolean = false) {
    /** Its name as the student reads it: "Vajrasana · Thunderbolt pose" in English, "वज्रासन" in Hindi and Marathi. */
    fun title(lang: String) = if (lang == "en") "$name · $english" else short(lang)

    /** Its name alone, for a sentence: "Vajrasana", or "वज्रासन"; for one the teacher added without a name in Devanagari, as
     *  they typed it. */
    fun short(lang: String) = if (lang == "en") name else sanskrit.ifEmpty { name }

    /** Whether a search finds it: one of its names or aliases with a word starting as typed, accents and case aside. */
    fun matches(query: String): Boolean = startsAWord(query, listOf(sanskrit, name, english) + aliases)

    companion object {
        fun from(o: JSONObject) = LibraryItem(o.text("key"), o.text("type"), o.text("sanskrit"), o.text("name"), o.text("english"), o.lines("aliases"),
            o.lines("body_parts"), o.lines("benefits"), o.lines("cautions"), o.optBoolean("hidden"))
    }
}

/** An item of the library as the teacher sees it (GET /teacher/library): with its words as they stand, a draft until
 *  [confirmed], and the keys of the sequences it is in. */
data class LibraryEntry(val item: LibraryItem, val level: Int?, val confirmed: Boolean, val usedIn: List<String>) {
    companion object {
        fun from(o: JSONObject) = LibraryEntry(LibraryItem.from(o), o.intOrNull("level"), o.optBoolean("confirmed"), o.lines("used_in"))
    }
}

/** One item of a curriculum: so many breaths, seconds, minutes, rounds or strokes, and how to do it. [dose] is null
 *  when the reply has no count (none, or 0, for a cell the owner left empty or wrote words in); the unit or the cue
 *  then says it alone. [doseLabel] is a count that is not whole, as written ("2.5"), shown instead of [dose]. */
data class PlanItem(val item: String, val dose: Int?, val unit: String, val cue: String, val doseLabel: String? = null) {
    companion object {
        fun from(o: JSONObject) = PlanItem(o.text("item"), o.intOrNull("dose")?.takeIf { it > 0 }, o.text("unit"), o.text("cue"), o.str("dose_label"))
    }
}

data class Curriculum(val key: String, val name: String, val about: String, val items: List<PlanItem>)

/** The studio's library and curricula, in the chosen language (GET /curricula). */
data class Curricula(val library: Map<String, LibraryItem>, val curricula: List<Curriculum>) {
    fun find(key: String?) = curricula.firstOrNull { it.key == key }

    /** What there is to choose from: the library without what the teacher has deleted. */
    val choices: List<LibraryItem> get() = library.values.filterNot { it.hidden }

    companion object {
        fun from(o: JSONObject) = Curricula(
            o.list("library").map(LibraryItem::from).associateBy { it.key },
            o.list("curricula").map { c ->
                Curriculum(c.text("key"), c.text("name"), c.text("about"), c.list("items").map(PlanItem::from))
            },
        )
    }
}

/** What a student says after class about one item: reaction 1 (still learning) to 4 (at ease), strain or pain, a note. */
data class ItemFeedback(val item: String, val reaction: Int?, val pain: Boolean, val note: String, val heldSeconds: Int = 0) {
    val said get() = reaction != null || pain || note.isNotBlank() || heldSeconds > 0

    fun json(): JSONObject = JSONObject().put("item", item).put("reaction", reaction ?: JSONObject.NULL).put("pain", if (pain) 1 else 0)
        .put("note", note.trim().ifEmpty { null } ?: JSONObject.NULL).apply { if (heldSeconds > 0) put("hold_s", heldSeconds) }

    companion object {
        /** One answer as [json] or the server writes it. */
        fun from(o: JSONObject) = ItemFeedback(o.text("item"), o.intOrNull("reaction"), o.intOrNull("pain") == 1, o.text("note"))
    }
}

/** The first reactions against the latest, as averages on the 1 to 4 scale. */
data class Trend(val early: Double, val recent: Double) {
    companion object {
        fun from(o: JSONObject, key: String) = if (o.isNull(key)) null else o.getJSONObject(key).let { Trend(it.getDouble("early_average"), it.getDouble("recent_average")) }
    }
}

private fun JSONObject.date(key: String): LocalDate? = str(key)?.let(LocalDate::parse)

/** One item of a student's practice list (GET /me/asanas): how often in class and solo, the trend, strain or pain, the
 *  teacher's word. */
data class ItemSummary(val item: String, val inClass: Int, val solo: Int, val trend: Trend?, val painTimes: Int, val teacherSaid: LocalDate?) {
    companion object {
        fun from(o: JSONObject) =
            ItemSummary(o.getString("item"), o.getInt("in_class"), o.getInt("solo"), Trend.from(o, "reaction_trend"), o.getInt("pain_times"), o.date("teacher_said"))
    }
}

/** One item's history for one student (GET /me/asanas/{item}): each time, newest first, the holds timed solo, and the
 *  teacher's feedback. */
data class ItemHistory(val item: String, val inClass: Int, val solo: Int, val trend: Trend?, val holds: Holds?,
    val painTimes: Int, val entries: List<ItemEntry>, val feedback: List<Pair<Instant, String>>) {
    companion object {
        fun from(o: JSONObject) = ItemHistory(
            o.getString("item"), o.getInt("in_class"), o.getInt("solo"), Trend.from(o, "reaction_trend"),
            if (o.isNull("holds")) null else o.getJSONObject("holds").let { Holds(it.getInt("recent_seconds"), it.getInt("longest_seconds")) },
            o.getJSONObject("strain_or_pain").getInt("times"),
            o.getJSONArray("entries").map {
                ItemEntry(Instant.parse(it.getString("at")), it.getString("kind") == "solo", it.intOrNull("hold_s"), it.intOrNull("reaction"), it.getInt("pain") == 1, it.str("note"))
            },
            o.getJSONArray("feedback").map { Instant.parse(it.getString("at")) to it.getString("text") },
        )
    }
}

/** Practice on one's own, kept on the phone until Finish: what was said about each item, the one in front of the
 *  student ([at]), each item's stopwatch time ([heldMs], an hour at most), and since when the stopwatch has been
 *  running. Times are SystemClock.elapsedRealtime() milliseconds. [curriculum] is the sequence repeated, for its doses
 *  and cues. A practice the server refused, opened again to change, keeps the length and the end (epoch ms) it was
 *  first finished with ([firstMinutes], [firstEndedAt]), so it is saved as the practice it was, on its own day. */
data class SoloRun(val startedAt: Long, val curriculum: String?, val said: List<ItemFeedback>, val heldMs: List<Long>, val at: Int = 0,
    val runningSince: Long? = null, val firstMinutes: Int? = null, val firstEndedAt: Long? = null) {
    val current get() = said[at]

    /** The stopwatch stops at 60:00, as long as the server keeps. */
    fun held(now: Long) = (heldMs[at] + (runningSince?.let { now - it } ?: 0)).coerceAtMost(MAX_HOLD_MS)

    fun toggled(now: Long) = if (runningSince == null) copy(runningSince = now) else stopped(now)

    fun stopped(now: Long) = if (runningSince == null) this else copy(heldMs = heldMs.toMutableList().also { it[at] = held(now) }, runningSince = null)

    fun changed(f: ItemFeedback) = copy(said = said.toMutableList().also { it[at] = f })

    fun moved(to: Int, now: Long) = stopped(now).copy(at = to)

    /** What to send at Finish: each item with its stopwatch time, those with something timed or said. */
    fun entries() = said.mapIndexed { i, f -> f.copy(heldSeconds = (heldMs[i] / 1000).toInt()) }.filter { it.said }

    /** The same run with its times moved by [ms]: after the phone restarted, elapsedRealtime counts from the new start. */
    fun shifted(ms: Long) = copy(startedAt = startedAt + ms, runningSince = runningSince?.plus(ms))

    /** The run as the phone keeps it, every note as typed so far. */
    fun saved(): String = JSONObject().put("started_at", startedAt).put("curriculum", curriculum ?: JSONObject.NULL).put("at", at)
        .put("running_since", runningSince ?: JSONObject.NULL).put("held_ms", JSONArray(heldMs))
        .put("first_minutes", firstMinutes ?: JSONObject.NULL).put("first_ended_at", firstEndedAt ?: JSONObject.NULL)
        .put("said", JSONArray(said.map { JSONObject().put("item", it.item).put("reaction", it.reaction ?: JSONObject.NULL).put("pain", it.pain).put("note", it.note) }))
        .toString()

    companion object {
        const val MAX_HOLD_MS = 3_600_000L

        fun start(items: List<String>, curriculum: String?, now: Long) =
            SoloRun(now, curriculum, items.map { ItemFeedback(it, null, false, "") }, items.map { 0L })

        /** A run [saved] wrote, or null if the text is not one. */
        fun restore(text: String): SoloRun? = try {
            val o = JSONObject(text)
            val said = o.getJSONArray("said").map { ItemFeedback(it.getString("item"), it.intOrNull("reaction"), it.optBoolean("pain"), it.text("note")) }
            val held = o.getJSONArray("held_ms").let { a -> List(a.length()) { a.getLong(it) } }
            SoloRun(o.getLong("started_at"), o.str("curriculum"), said, held, o.getInt("at"), if (o.isNull("running_since")) null else o.getLong("running_since"),
                o.intOrNull("first_minutes"), if (o.isNull("first_ended_at")) null else o.getLong("first_ended_at"))
                .takeIf { said.isNotEmpty() && held.size == said.size && it.at in said.indices }
        } catch (e: JSONException) {
            null
        }
    }
}

/** A check-in sent in the background that the server has not confirmed yet: kept on the phone and sent again, with
 *  the same request id, until it lands. */
data class PendingCheckin(val sessionId: Int, val mood: Int, val requestId: String, val token: String) {
    companion object {
        fun saved(list: List<PendingCheckin>): String = JSONArray(list.map {
            JSONObject().put("session", it.sessionId).put("mood", it.mood).put("id", it.requestId).put("token", it.token)
        }).toString()

        /** The check-ins [saved] wrote; none if the text is missing or not theirs. */
        fun restore(text: String?): List<PendingCheckin> = try {
            if (text == null) emptyList() else JSONArray(text).map { PendingCheckin(it.getInt("session"), it.getInt("mood"), it.getString("id"), it.text("token")) }
        } catch (e: JSONException) {
            emptyList()
        }
    }
}

/** The stopwatch's holds, in seconds: the latest and the longest. */
data class Holds(val recent: Int, val longest: Int)

data class ItemEntry(val at: Instant, val solo: Boolean, val heldSeconds: Int?, val reaction: Int?, val pain: Boolean, val note: String?)

/** How a class went, item by item, for the teacher (GET /teacher/sessions/{id}/practice). [curricula]: the keys of
 *  every sequence followed in it, each student their tag's; none from a server that knows no tags, which gives the one
 *  [curriculum]. [ownSequence]: the class has a list of its own, and the items come in its order. [cameLater]: how many of
 *  those who [joined] said so only after the class. */
data class ClassReview(val curriculum: String?, val joined: Int, val answered: Int, val items: List<ItemReview>, val curricula: List<String> = emptyList(),
    val ownSequence: Boolean = false, val cameLater: Int = 0) {
    companion object {
        fun from(o: JSONObject) = ClassReview(
            o.str("curriculum"), o.getInt("joined"), o.getInt("answered"),
            o.getJSONArray("items").map { i ->
                ItemReview(
                    i.getString("item"), (0 until 4).map { i.getJSONArray("reactions").getInt(it) },
                    i.list("pain").map { it.str("name") to it.str("note") },
                    i.list("notes").map { it.str("name") to it.text("text") },
                )
            },
            o.list("curricula").let { a -> (0 until a.length()).map { a.optString(it) } }.filter { it.isNotEmpty() }, o.optBoolean("own_sequence"),
            o.optInt("came_later"),
        )
    }
}

/** One item of a class review: how many said each reaction (still learning … at ease), who felt strain or pain, the notes.
 *  A name the reply leaves out is null; the screen then names a former student. */
data class ItemReview(val item: String, val reactions: List<Int>, val pain: List<Pair<String?, String?>>, val notes: List<Pair<String?, String>>)

/** The studio in the chosen language (GET /studio, and within /home): its words, its teacher, its [name] and the
 *  [batches] a student may ask for, none from a server that does not offer them. */
data class Studio(val tagline: String, val teacherName: String, val teacherTitle: String, val name: String = "",
    val batches: List<BatchInfo> = emptyList()) {
    fun batch(key: String?) = batches.firstOrNull { it.key == key }

    companion object {
        fun from(o: JSONObject): Studio {
            val t = o.optJSONObject("teacher") ?: JSONObject()
            return Studio(o.text("tagline"), t.text("name"), t.text("title"), (o.opt("name") as? String).orEmpty(),
                o.list("batches").map(BatchInfo::from).filter { it.key.isNotEmpty() })
        }
    }
}

/** The studio's own words, in one language, from content/studio.json as the app bundles it. [name] holds the three
 *  parts of the studio's name: (Devanagari, Latin, meaning); [teacher] is how the app names the teacher, and
 *  [teacherKnownFor] his training, in a few words each. */
data class StudioWords(
    val blessing: String,
    val blessingMeaning: String,
    val name: List<Triple<String, String, String>>,
    val teacherHeading: String,
    val teacher: String,
    val teacherKnownFor: List<String>,
) {
    companion object {
        fun from(studio: JSONObject, lang: String): StudioWords {
            fun JSONObject.pick(key: String) = getJSONObject(key).let { it.optString(lang).ifEmpty { it.getString("en") } }
            val w = studio.getJSONObject("words")
            val teacher = studio.getJSONObject("teacher")
            return StudioWords(
                w.getJSONObject("blessing").getString("sa"), w.pick("blessing"),
                w.getJSONObject("name").getJSONArray("parts").map { Triple(it.getString("sa"), it.getString("name"), it.pick("meaning")) },
                w.pick("teacher"), teacher.pick("short"), teacher.getJSONObject("known_for").getJSONArray(lang).strings(),
            )
        }
    }
}

/** [batch]: the student's batch, once placed; [sessions]: its coming classes. [recent]: the classes that are over and can
 *  still be said something of, newest first; [later]: the server takes that for a week, and not for twelve hours only. */
data class Home(val user: User, val batch: BatchInfo?, val studio: Studio, val sessions: List<ClassSession>, val recent: List<RecentClass>,
    val groupLink: String?, val later: Boolean = false) {
    /** This home as it is once the student has checked in to [sessionId], or not: a class coming, or one that is over. */
    fun checkedIn(sessionId: Int, yes: Boolean): Home {
        fun mark(s: ClassSession) = if (s.id == sessionId) s.copy(checkedIn = yes) else s
        return copy(sessions = sessions.map(::mark), recent = recent.map { it.copy(session = mark(it.session)) })
    }

    /** This home as it stands at [now], for one kept on the phone and shown before it is read again: without the
     *  classes that have ended, nor those nothing more can be said of. */
    fun at(now: Instant): Home = copy(sessions = sessions.filter { it.endsAt > now }, recent = recent.filter { now < it.closesAt })

    companion object {
        fun from(o: JSONObject): Home {
            // after_class is the latest class to say how it went, checked in to or not, as its checked_in says, from its last
            // minutes on; a reply with only after_checkin gives a class checked in to. `recent` has those that have ended.
            val later = o.has("recent")
            val any = o.has("after_class")
            val after = o.optJSONObject(if (any) "after_class" else "after_checkin")?.let { a ->
                val session = ClassSession.from(a).let { if (any) it else it.copy(checkedIn = true) }
                RecentClass(session, a.optJSONObject("said")?.let(Said::from), faces = true, session.endsAt.plusSeconds(if (later) SAY_S else FACES_S))
            }
            return Home(
                User.from(o.getJSONObject("user")), o.optJSONObject("batch")?.let(BatchInfo::from),
                Studio.from(o.getJSONObject("studio")), o.list("sessions").map(ClassSession::from),
                (o.list("recent").map(RecentClass::from) + listOfNotNull(after)).distinctBy { it.id }.sortedByDescending { it.session.startsAt },
                o.str("group_link"), later,
            )
        }
    }
}

/** What a student said after a class: the mood, if given, and each item's answer. */
data class Said(val mood: Int?, val items: List<ItemFeedback>) {
    fun json(): JSONObject = JSONObject().put("mood", mood ?: JSONObject.NULL).put("items", JSONArray(items.map { it.json() }))

    companion object {
        fun from(o: JSONObject) = Said(o.intOrNull("mood"), o.list("items").map(ItemFeedback::from))
    }
}

data class Stats(val classesJoined: Int, val streakDays: Int, val moodChange: Double?) {
    companion object {
        fun from(o: JSONObject) = Stats(o.getInt("classes_joined"), o.getInt("streak_days"), o.dbl("mood_change"))
    }
}

/** A class the student joined, from GET /me/practice: when, its name, the moods (1 to 5), the names of the items with
 *  strain or pain (none from a server that does not say), and the keys of the class's own list, if it had one, to repeat
 *  it alone. No mood before when the student said how it went without checking in first. */
data class JoinedClass(val at: Instant, val name: String, val curriculum: String?, val moodBefore: Int?, val moodAfter: Int?,
    val strain: List<String> = emptyList(), val sequence: List<String> = emptyList()) {
    companion object {
        fun from(o: JSONObject) = JoinedClass(Instant.parse(o.getString("at")), o.text("class"), o.str("curriculum"), o.intOrNull("mood_before"),
            o.intOrNull("mood_after"), o.list("strain").strings(), o.list("sequence").strings())
    }
}

/** A session of practice on one's own (GET /me/practice): when it began, how long, its items' names and those with
 *  strain or pain among them; the server's id; and, for one this phone has yet to land, whether a try has failed
 *  ([notSent]). */
data class SoloSession(val at: Instant, val minutes: Int, val items: List<String>, val id: Int? = null, val notSent: Boolean = false,
    val strain: List<String> = emptyList()) {
    companion object {
        fun from(o: JSONObject) = SoloSession(Instant.parse(o.getString("at")), o.getInt("minutes"), o.getJSONArray("items").strings(),
            o.intOrNull("id"), strain = o.list("strain").strings())

        /** One this phone keeps until the server lists it, from what [PendingWrite.shown] holds of it. */
        fun kept(o: JSONObject, notSent: Boolean) = SoloSession(Instant.ofEpochMilli(o.getLong("at")), o.getInt("minutes"),
            o.getJSONArray("items").strings(), notSent = notSent, strain = o.list("strain").strings())
    }
}

/** A practice on one's own the server refused, or gave up on ([reason], its code): kept on the phone to open again. */
data class RefusedPractice(val at: Instant, val minutes: Int, val reason: String, val write: PendingWrite)

/** The class group's link, if the teacher gave one, and the group code (null if the owner cleared it in the Sheet). */
data class TeacherSettings(val groupLink: String?, val groupCode: String?)

/** A batch with its everyday Meet link, for its classes without their own, and how many active students it has ([students];
 *  null from a server that does not say). */
data class BatchLink(val info: BatchInfo, val meetLink: String?, val students: Int? = null)

/** The teacher's day: its classes, every batch's; today's classes already over ([earlier]), to give one a later time;
 *  the batches with their everyday links; the settings. */
data class TeacherHome(val sessions: List<ClassSession>, val batches: List<BatchLink>, val settings: TeacherSettings, val pendingStudents: Int,
    val earlier: List<ClassSession> = emptyList()) {
    fun batch(key: String?) = batches.firstOrNull { it.info.key == key }

    /** Every class of the day, those over too, in order. */
    val classes: List<ClassSession> get() = (earlier + sessions).sortedBy { it.startsAt }

    /** This day as it stands at [now], for one kept on the phone: the classes that have ended are [earlier] ones, those of
     *  another day in India gone. */
    fun at(now: Instant): TeacherHome {
        fun day(at: Instant) = at.atZone(IST).toLocalDate()
        return copy(sessions = sessions.filter { it.endsAt > now }, earlier = classes.filter { it.endsAt <= now && day(it.startsAt) == day(now) })
    }

    companion object {
        fun from(o: JSONObject): TeacherHome {
            val s = o.optJSONObject("settings") ?: JSONObject()
            return TeacherHome(
                o.list("sessions").map(ClassSession::from),
                o.list("batches").map { BatchLink(BatchInfo.from(it), it.str("meet_link"), it.intOrNull("students")) },
                TeacherSettings(s.str("group_link"), s.str("group_code")),
                o.optInt("pending_students"),
                o.list("earlier").map(ClassSession::from),
            )
        }
    }
}

data class Student(val user: User, val joined: Int, val intake: Intake?) {
    companion object {
        fun from(o: JSONObject) = Student(User.from(o), o.optInt("joined"), o.optJSONObject("intake")?.let(Intake::from))
    }
}

/** A student's answers about themselves, for the teacher. Every one is optional, given whenever the student wishes:
 *  null, or empty, is one not given. [suggestedTag]: the tag (a key of the curricula) the answers point to, from the
 *  server, for the teacher to give or not. */
data class Intake(val age: Int?, val heightCm: Int?, val weightKg: Int?, val food: String?, val meals: String?, val pain: List<String>, val painNote: String?,
    val ratings: List<IntakeRating>, val suggestedTag: String? = null) {
    /** What is sent: the answers given and no others (a send replaces the one before it, so one left out is one taken
     *  back), and of the poses those something was said about. */
    fun json(): JSONObject = JSONObject().apply {
        age?.let { put("age", it) }
        heightCm?.let { put("height_cm", it) }
        weightKg?.let { put("weight_kg", it) }
        food?.let { put("food", it) }
        meals?.let { put("meals", it) }
        if (pain.isNotEmpty()) put("pain", pain.joinToString(", "))
        painNote?.let { put("pain_note", it) }
        put("ratings", JSONArray(ratings.filter { it.said }
            .map { JSONObject().put("item", it.item).put("reaction", it.reaction ?: JSONObject.NULL).put("pain", if (it.pain) 1 else 0) }))
    }

    companion object {
        fun from(o: JSONObject) = Intake(
            o.intOrNull("age"), o.intOrNull("height_cm"), o.intOrNull("weight_kg"), o.key("food"), o.key("meals"), o.list("pain").strings(),
            o.key("pain_note"), o.list("ratings").map { IntakeRating(it.text("item"), it.intOrNull("reaction"), it.intOrNull("pain") == 1) },
            o.key("suggested_tag"),
        )
    }
}

/** How one assessment asana went in the intake: 1 (still learning) to 4 (at ease), and strain or pain. */
data class IntakeRating(val item: String, val reaction: Int?, val pain: Boolean) {
    val said get() = reaction != null || pain
}

data class SessionInsight(val id: Int, val startsAt: Instant, val className: String, val joined: Int, val moodBefore: Double?, val moodAfter: Double?)
data class Feedback(val name: String, val text: String)

/** How many students came to class on one day in India. */
data class DayJoined(val date: LocalDate, val joined: Int)

/** An answer with strain or pain: whose, about which item (its key), when, and their note, if any. */
data class StrainReport(val studentId: Int, val name: String, val item: String, val at: Instant, val note: String?)

/** The teacher's Insights (GET /teacher/insights), of the last 14 days. [moodChange]: how much better the students felt after
 *  class, on average of [moodPairs] check-ins before and after one; null without any. [days]: those with no class too;
 *  [strains]: every strain or pain, newest first; both null from a server that does not give them. */
data class Insights(
    val approved: Int,
    val moodChange: Double?,
    val moodPairs: Int,
    val sessions: List<SessionInsight>,
    val feedback: List<Feedback>,
    val days: List<DayJoined>? = null,
    val strains: List<StrainReport>? = null,
) {
    companion object {
        fun from(o: JSONObject) = Insights(
            o.getJSONObject("students").getInt("approved"), o.dbl("mood_change_14d"), o.intOrNull("mood_pairs_14d") ?: 0,
            o.getJSONArray("sessions").map {
                SessionInsight(it.getInt("id"), Instant.parse(it.getString("starts_at")), it.text("class"), it.optInt("joined"), it.dbl("mood_before"), it.dbl("mood_after"))
            },
            o.list("feedback").map { Feedback(it.text("name"), it.text("text")) },
            o.optJSONArray("days")?.map { DayJoined(LocalDate.parse(it.getString("date")), it.optInt("joined")) },
            o.optJSONArray("strains")?.map { StrainReport(it.getInt("student_id"), it.text("name"), it.text("item"), Instant.parse(it.getString("at")), it.key("note")) },
        )
    }
}

/**
 * One message in the chat with the practice companion, kept on this phone ([LocalStore]). A reply's `tools` are the
 * companion's tools it used, by name, each once, its `quotes` what was written about the items it looked up, shown under
 * it as typed, its `steps` how those items went the last few times, its `pains` how many times each has had strain or pain,
 * its `strains` every strain or pain in the days it looked at, its `care` the health topic it was given notes on, and its
 * `cautions` what the notes say of the poses asked about; an urgent reply stays marked after a restart.
 */
data class ChatLine(val text: String, val fromStudent: Boolean, val tools: List<String> = emptyList(), val urgent: Boolean = false,
    val quotes: List<Quote> = emptyList(), val strains: List<Strain> = emptyList(), val steps: List<Step> = emptyList(), val pains: Map<String, Int> = emptyMap(),
    val care: Care? = null, val cautions: List<Caution> = emptyList())

/** One of the student's health notes, kept on this phone; [sharedId] once shared with the teacher. */
data class Note(val id: Int, val text: String, val savedAt: Instant, val sharedId: Int? = null)

/** A note a student shared with the teacher, as the teacher's Students screen shows it (GET /teacher/shared). [studentId]:
 *  whose, where the server says. */
data class SharedNote(val student: String, val text: String, val sharedAt: Instant, val studentId: Int? = null) {
    companion object {
        fun from(o: JSONObject) = SharedNote(o.text("name"), o.text("text"), Instant.parse(o.getString("created_at")), o.intOrNull("student_id"))
    }
}
