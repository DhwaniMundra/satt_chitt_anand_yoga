package com.sattchittanand.yoga

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.floor

/*
 * A class's own sequence: the teacher starts from a set format (a curriculum) and changes it for one class, also while
 * the class runs. Here, what the student sees of it and what becomes of the answers already given; and the teacher's
 * changes to a list.
 */

/** The sequence a class follows, for the student or the teacher whose [s] it is: the class's own list, when the teacher
 *  changed the format for this class; else the format itself. */
fun Curricula.planOf(s: ClassSession): Curriculum? {
    val format = find(s.curriculum)
    return s.sequence?.let { Curriculum("class:${s.id}", format?.name.orEmpty(), format?.about.orEmpty(), it) } ?: format
}

// ---------- the student's answers, when the class changes ----------

/** "How did it go?" of one class: its [poses] in order, each once, as the form shows them, and what the student has
 *  [said] of each so far. Answers go by pose, so they stay with it wherever it moves. A pose answered that the class no
 *  longer has is kept ([gone]) and still sent, its strain above all. [before]: what had been said already when the form
 *  was filled, which it then changes; null when nothing had. */
data class ClassAnswers(val poses: List<String>, val said: Map<String, ItemFeedback> = emptyMap(), val before: Said? = null) {
    /** The poses with an answer that are no longer in the class: shown last. One whose answer the student clears stays
     *  in view until the class changes again, and is not sent. */
    val gone: List<String> get() = said.keys.filter { it !in poses }

    /** What to send: every pose something was said of, still in the class or not. */
    val toSend: List<ItemFeedback> get() = said.values.filter { it.said }

    fun of(pose: String) = said[pose] ?: ItemFeedback(pose, null, false, "")

    fun changed(answer: ItemFeedback) = copy(said = said + (answer.item to answer))

    /** Whether the class's list is no longer the one the form shows. */
    fun differsFrom(now: List<String>) = poses != now.distinct()

    /** The form with the class's list as it is [now]: a pose still there, or back again, with its answer; a new one
     *  blank; one taken out only if it was answered. */
    fun following(now: List<String>) = copy(poses = now.distinct(), said = said.filter { (pose, answer) -> answer.said || pose in now })

    /** The form once the day, read again, has [now] as what was said, from the student's other phone say. What was
     *  changed here stays, whether a reaction, a strain or a note; the rest becomes what was said. */
    fun over(now: Said): ClassAnswers {
        val was = before?.items.orEmpty().associateBy { it.item }
        val theirs = now.items.associateBy { it.item }
        val both = (said.keys + theirs.keys).associateWith { pose ->
            fun Map<String, ItemFeedback>.answer() = this[pose] ?: ItemFeedback(pose, null, false, "")
            val (here, then, there) = Triple(said.answer(), was.answer(), theirs.answer())
            ItemFeedback(
                pose,
                if (here.reaction != then.reaction) here.reaction else there.reaction,
                if (here.pain != then.pain) here.pain else there.pain,
                if (here.note != then.note) here.note else there.note,
            )
        }
        return copy(said = both, before = now)
    }

    /** The poses' part of what goes to the server, or null when there is nothing to send. Changing what was said replaces
     *  it, even with nothing, so an item cleared is cleared there too; `seen` says which answers this form had shown, so
     *  one it never showed is kept. [waiting]: the body of an earlier send still on the phone, whose place this takes,
     *  with what that form had shown. */
    fun body(waiting: JSONObject? = null): JSONObject? {
        if (toSend.isEmpty() && before == null) return null
        val seen = before?.items.orEmpty().map { it.item } + waiting?.optJSONArray("seen")?.map { it.text("item") }.orEmpty()
        return JSONObject().put("entries", JSONArray(toSend.map { it.json() })).put("seen", JSONArray(seen.distinct().map { JSONObject().put("item", it) }))
    }

    /** The form as the phone keeps it while the student fills it in. */
    fun saved(): String = JSONObject().put("poses", JSONArray(poses)).put("said", JSONArray(said.values.map { it.json() }))
        .put("before", before?.json() ?: JSONObject.NULL).toString()

    companion object {
        /** The form as it opens: the class's list, with what was said [before], if anything. */
        fun open(poses: List<String>, before: Said?) = ClassAnswers(poses.distinct(), before?.items.orEmpty().associateBy { it.item }, before)

        /** The form [saved] wrote. */
        fun restore(text: String): ClassAnswers = JSONObject(text).let { o ->
            ClassAnswers(o.getJSONArray("poses").strings(), o.getJSONArray("said").map(ItemFeedback::from).associateBy { it.item },
                o.optJSONObject("before")?.let(Said::from))
        }
    }
}

/** How many poses the class has [now] that it did not have when the student answered: [seen], those the form showed
 *  then; null when this phone does not know. */
fun posesAdded(now: List<String>, seen: List<String>?): Int = if (seen == null) 0 else now.distinct().count { it !in seen }

// ---------- the teacher's list ----------

/** A pose for a class's list, as the studio usually has it: how much, and its words, from the format the class starts
 *  from ([format], a key), else the first that has it; for one no format has, five breaths of an asana and three minutes
 *  of anything else. */
fun Curricula.usual(pose: String, format: String?): PlanItem =
    (listOfNotNull(find(format)) + curricula).firstNotNullOfOrNull { c -> c.items.firstOrNull { it.item == pose } }
        ?: if (library[pose]?.type == "asana") PlanItem(pose, 5, "breaths", "") else PlanItem(pose, 3, "minutes", "")

/** The amount as a number, as written: "5", "2.5"; null when the pose has none. */
val PlanItem.amount: String? get() = doseLabel ?: dose?.toString()

/** A step more of a pose or, with [more] false, less: one breath, minute or round, ten seconds or strokes, from a whole
 *  step to the next, never less than one step. A pose with no amount begins with one step. */
fun PlanItem.stepped(more: Boolean): PlanItem {
    val step = if (unit == "seconds" || unit == "strokes") 10 else 1
    val steps = (amount?.toDoubleOrNull() ?: 0.0) / step
    val next = (if (more) floor(steps) + 1 else ceil(steps) - 1).coerceIn(1.0, 999.0)
    return copy(dose = (next * step).toInt(), doseLabel = null, unit = unit.ifBlank { "breaths" })
}

/** This list with the pose at [from] moved to [to]. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().also { it.add(to, it.removeAt(from)) }

/** This list with [pose] at [at], what was there after it. */
fun <T> List<T>.with(pose: T, at: Int): List<T> = toMutableList().also { it.add(at, pose) }

/** The list as the phone keeps it while the teacher changes it. */
fun List<PlanItem>.saved(): String = JSONArray(map {
    JSONObject().put("item", it.item).put("dose", it.dose ?: JSONObject.NULL).put("unit", it.unit).put("cue", it.cue).put("dose_label", it.doseLabel ?: JSONObject.NULL)
}).toString()

/** The list [saved] wrote. */
fun restoredList(text: String): List<PlanItem> = JSONArray(text).map(PlanItem::from)

/** A class's list as the server takes it, with the format it came from. */
fun List<PlanItem>.toSend(format: String): JSONObject = JSONObject().put("curriculum", format)
    .put("items", JSONArray(map { JSONObject().put("item", it.item).put("dose", it.amount ?: JSONObject.NULL).put("unit", it.unit) }))
