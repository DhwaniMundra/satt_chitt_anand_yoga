package com.sattchittanand.yoga

import com.sattchittanand.yoga.companion.Care
import com.sattchittanand.yoga.companion.Caution
import com.sattchittanand.yoga.companion.Quote
import com.sattchittanand.yoga.companion.Step
import com.sattchittanand.yoga.companion.Strain
import java.io.File
import java.time.Instant
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The student's chat and health notes, on this phone only: one small JSON file per account in the app's private
 * storage (not in device backups: allowBackup is off). The server never sees them; a note reaches the teacher only
 * when the student shares it ([Note.sharedId] is then the server's id for it).
 */
class LocalStore(dir: File, userId: Int) {
    private val file = File(dir, "companion/$userId.json")
    private var chat = mutableListOf<ChatLine>()
    private var notes = mutableListOf<Note>()
    private var nextId = 1

    init {
        if (file.isFile) {
            try {
                val o = JSONObject(file.readText())
                o.getJSONArray("chat").map { chat += fromJson(it) }
                o.getJSONArray("notes").map { n ->
                    notes += Note(n.getInt("id"), n.getString("text"), Instant.parse(n.getString("saved_at")),
                        if (n.isNull("shared_id")) null else n.getInt("shared_id"))
                }
                nextId = o.optInt("next_id", (notes.maxOfOrNull { it.id } ?: 0) + 1)
            } catch (e: JSONException) { // a damaged file: start again rather than crash at every launch
                file.renameTo(File(file.path + ".damaged"))
            }
        }
    }

    @Synchronized fun chat(): List<ChatLine> = chat.toList()
    @Synchronized fun notes(): List<Note> = notes.toList()

    @Synchronized fun add(line: ChatLine) { chat += line; save() }
    @Synchronized fun clearChat() { chat.clear(); save() }

    @Synchronized fun addNote(text: String) {
        notes += Note(nextId++, text.trim().limitedTo(Limits.HEALTH_NOTE), Instant.now())
        save()
    }

    @Synchronized fun forget(id: Int) { notes.removeAll { it.id == id }; save() }

    @Synchronized fun markShared(id: Int, sharedId: Int) {
        notes = notes.map { if (it.id == id) it.copy(sharedId = sharedId) else it }.toMutableList()
        save()
    }

    private fun save() {
        val o = JSONObject()
            .put("chat", JSONArray(chat.map(::toJson)))
            .put("notes", JSONArray(notes.map { JSONObject().put("id", it.id).put("text", it.text).put("saved_at", it.savedAt.toString()).put("shared_id", it.sharedId ?: JSONObject.NULL) }))
            .put("next_id", nextId)
        file.parentFile?.mkdirs()
        val temp = File(file.path + ".tmp")
        temp.writeText(o.toString())
        temp.renameTo(file) // whole or not at all
    }

    private fun toJson(line: ChatLine) = JSONObject().put("text", line.text).put("student", line.fromStudent)
        .put("tools", JSONArray(line.tools)).put("urgent", line.urgent)
        .put("quotes", JSONArray(line.quotes.map { JSONObject().put("item", it.item).put("at", it.at.toString()).put("text", it.text).put("student", it.fromStudent) }))
        .put("strains", JSONArray(line.strains.map { JSONObject().put("asana", it.asana).put("times", it.times) }))
        .put("steps", JSONArray(line.steps.map { JSONObject().put("item", it.item).put("at", it.at.toString()).put("reaction", it.reaction) }))
        .put("pains", JSONObject(line.pains)).put("care", line.care?.name ?: JSONObject.NULL)
        .put("cautions", JSONArray(line.cautions.map { JSONObject().put("pose", it.pose).put("text", it.text) }))

    private fun fromJson(o: JSONObject) = ChatLine(o.getString("text"), o.getBoolean("student"), o.getJSONArray("tools").strings(), o.optBoolean("urgent"),
        // A chat may have been kept without them.
        o.optJSONArray("quotes")?.map { Quote(it.getString("item"), Instant.parse(it.getString("at")), it.getString("text"), it.getBoolean("student")) }.orEmpty(),
        o.optJSONArray("strains")?.map { Strain(it.getString("asana"), it.getInt("times")) }.orEmpty(),
        o.optJSONArray("steps")?.map { Step(it.getString("item"), Instant.parse(it.getString("at")), it.getInt("reaction")) }.orEmpty(),
        o.optJSONObject("pains")?.let { pains -> pains.keys().asSequence().associateWith(pains::getInt) }.orEmpty(),
        Care.entries.firstOrNull { it.name == o.optString("care") },
        o.optJSONArray("cautions")?.map { Caution(it.getString("pose"), it.getString("text")) }.orEmpty())
}
