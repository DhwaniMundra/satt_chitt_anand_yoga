package com.sattchittanand.yoga

import android.content.Context
import android.util.Log
import com.sattchittanand.yoga.companion.GemmaOnPhone
import com.sattchittanand.yoga.companion.HISTORY_TURNS
import com.sattchittanand.yoga.companion.KeptNote
import com.sattchittanand.yoga.companion.LookedUp
import com.sattchittanand.yoga.companion.PracticeCompanion
import com.sattchittanand.yoga.companion.ItemName
import com.sattchittanand.yoga.companion.StudentData
import com.sattchittanand.yoga.companion.StudioNotes
import com.sattchittanand.yoga.companion.Tools
import com.sattchittanand.yoga.companion.URGENT_REPLY
import com.sattchittanand.yoga.companion.UpcomingClass
import com.sattchittanand.yoga.companion.asksOnlyHowItWent
import com.sattchittanand.yoga.companion.inHerVoice
import com.sattchittanand.yoga.companion.isUrgent
import com.sattchittanand.yoga.companion.noteToSave
import com.sattchittanand.yoga.companion.withTheirName
import com.sattchittanand.yoga.companion.withoutDegree
import com.sattchittanand.yoga.companion.withoutGlosses
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * The practice companion, answering on this phone with Gemma 4 E2B. The words of a message never leave the phone; the
 * tools ask the server only for what is the student's own or the studio's: the practice summary (/me/practice), the
 * coming classes (/home), the library of items (/curricula) and one item's history (/me/asanas/{key}).
 */
class PhoneCompanion(context: Context, private val api: Api, studio: JSONObject) {
    val gemma = GemmaOnPhone.get(context)
    private val companion: PracticeCompanion

    init {
        fun asset(name: String) = context.assets.open("studio/$name").bufferedReader().use { it.readText() }
        companion = PracticeCompanion(
            StudioNotes(asset("yoga_health.md"), asset("yoga_health.mr.md"), asset("yoga_health.hi.md")),
            studio.getJSONObject("name").getString("en"),
            studio.getJSONObject("teacher").getJSONObject("short").let { names -> names.keys().asSequence().associateWith(names::getString) },
        )
    }

    /** The reply to [message] ([PracticeCompanion.reply]). */
    suspend fun answer(user: User, store: LocalStore, message: String, lang: String, history: List<ChatLine>, batch: String?, level: String?): ChatLine =
        companion.reply(user, Data(api, store), message, lang, history, batch, level) { system, earlier, answered, tools ->
            gemma.reply(system, earlier, message, answered, tools.toolSets(), banForeign = lang == "mr")
        }
}

/** The reply to [message] of the student whose [data] this is; [history] holds the earlier messages, oldest first, [batch]
 *  names the student's batch and [level] the tag the teacher has given them, if any. Emergency signs get the fixed reply
 *  first, with no model. Never throws: if Gemma ([ask]) fails, the reply says so, with what was looked up by then, and the
 *  care to take, under it. */
suspend fun PracticeCompanion.reply(
    user: User, data: StudentData, message: String, lang: String, history: List<ChatLine>, batch: String?, level: String?,
    ask: suspend (system: String, earlier: List<Pair<Boolean, String>>, answered: LookedUp?, tools: Tools) -> String,
): ChatLine {
    if (isUrgent(message)) return ChatLine(URGENT_REPLY.getValue(lang), fromStudent = false, urgent = true)
    val tools = tools(data, lang)
    fun line(text: String): ChatLine {
        val care = care(message, tools)
        val reply = ChatLine(text, fromStudent = false, tools = tools.used.distinct(), strains = tools.strains, care = care,
            cautions = if (care == null) emptyList() else cautions(message, lang))
        // Beside what to skip, how a pose has gone ("Much steadier this week") would read as leave to do it, unless just that is asked.
        return if (care != null && !asksOnlyHowItWent(message)) reply.copy(text = tools.withoutPointer(text))
            else reply.copy(quotes = tools.quotes.toList(), steps = tools.steps.toList(), pains = tools.pains.toMap())
    }
    return try {
        val firstName = user.name.trim().split(Regex("\\s+")).first()
        val (answered, system) = withContext(Dispatchers.IO) {
            answeredCall(message, lang, tools) to system(firstName, message, lang, tools, batch, level)
        }
        val reply = ask(system, history.takeLast(HISTORY_TURNS).map { it.fromStudent to it.text }, answered, tools)
        val clean = withTheirName(inHerVoice(if (lang == "en") reply else withoutGlosses(reply), lang), firstName)
        val text = if (tools.strainSeen) withoutDegree(clean, tools.notesRead + message) else clean
        check(text.isNotBlank()) { "empty reply" }
        noteToSave(message, tools.used)?.let { data.saveNote(it); tools.used += "save_my_note" }
        line(text)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("SCA-Companion", "Gemma could not answer", e)
        line(NO_ANSWER.getValue(lang))
    }
}

private val NO_ANSWER = mapOf(
    "en" to "I could not answer just now. Please try again.",
    "hi" to "मैं अभी जवाब नहीं दे पाई। कृपया फिर से कोशिश करें।",
    "mr" to "मला आत्ता उत्तर देता आले नाही. कृपया पुन्हा प्रयत्न करा.",
)

/** What the tools read: the server for the student's practice and the classes, this phone for the notes. */
private class Data(private val api: Api, private val store: LocalStore) : StudentData {
    override fun practice(days: Int, lang: String): Map<String, Any?> = api.getNow("/me/practice?days=$days&lang=$lang").toMap()

    override fun upcoming(lang: String): List<UpcomingClass> =
        Home.from(api.getNow("/home?lang=$lang")).sessions.map { UpcomingClass(it.startsAt, it.batch.name, it.batch.about) }

    override fun saveNote(text: String) = store.addNote(text)

    override fun notes(): List<KeptNote> = store.notes().map { KeptNote(it.text, it.savedAt) }

    private var read: List<ItemName>? = null // the library, read once per question

    override fun library(): List<ItemName> = read ?: Curricula.from(api.getNow("/curricula?lang=en")).library.values
        .map { ItemName(it.key, it.sanskrit, it.name, it.english, it.aliases) }.also { read = it }

    override fun itemProgress(key: String): Map<String, Any?> = api.getNow("/me/asanas/$key").toMap()
}

/** The server's JSON as maps and lists, in the server's key order, as the tool hands it to Gemma. */
private fun JSONObject.toMap(): Map<String, Any?> = keys().asSequence().associateWithTo(LinkedHashMap()) { plain(get(it)) }

private fun plain(value: Any?): Any? = when (value) {
    JSONObject.NULL -> null
    is JSONObject -> value.toMap()
    is JSONArray -> (0 until value.length()).map { plain(value.get(it)) }
    else -> value
}
