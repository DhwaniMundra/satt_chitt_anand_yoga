package com.sattchittanand.yoga

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/*
 * The teacher's batches, students and library: what the screens work out, and the writes, each a call of [AppViewModel]'s
 * with its own "Saving…" and its error where every other call's is.
 */

// ---------- a class ----------

/** This close to its start, or while it is under way, a class still matters to who would lose it with its batch. */
private const val NEAR_S = 2 * 3600L

/** The class of batch [key] under way at [now] or beginning within two hours, if there is one. */
fun TeacherHome.classNear(key: String, now: Instant): ClassSession? =
    classes.firstOrNull { it.batch.key == key && it.endsAt > now && it.startsAt <= now.plusSeconds(NEAR_S) }

/** Who a class is for, among the [students]: the active ones of its batch and whoever has checked in to it, those first. */
fun ClassSession.members(students: List<Student>): List<Student> =
    students.filter { it.user.id in joinedIds || it.active && it.user.batch == batch.key }.sortedByDescending { it.user.id in joinedIds }

/** A sequence followed in a class, and by how many of its students. [tag]: it is the one of their own tag; false for
 *  students with no tag. */
data class Followed(val plan: Curriculum, val tag: Boolean, val students: Int)

/** What the class's [members] follow while each goes by their own tag: a line for each tag among them, and one for those
 *  with none, who follow the class's own [ClassSession.curriculum]. */
fun Curricula.followed(s: ClassSession, members: List<Student>): List<Followed> {
    val byTag = members.groupingBy { find(it.user.tag)?.key }.eachCount()
    return curricula.mapNotNull { plan -> byTag[plan.key]?.let { Followed(plan, true, it) } } +
        listOfNotNull(byTag[null]?.let { n -> find(s.curriculum)?.let { Followed(it, false, n) } })
}

/** The first [count] items that stand for a sequence in pictures: its poses, before the breath and meditation. */
fun Curricula.faces(plan: Curriculum, count: Int): List<String> =
    plan.items.map { it.item }.distinct().sortedBy { library[it]?.type != "asana" }.take(count)

// ---------- the students ----------

/** In a batch, and not deactivated. */
val Student.active get() = user.status == "approved" && user.batch != null
val Student.deactivated get() = user.status == "rejected"

/** Whether a search finds the student: a word of their name starting as typed, or a part of their number, typed with or
 *  without its spaces, its +91 or a 0 before it. */
fun User.matches(query: String): Boolean {
    val digits = latinDigits(query).filter { it in '0'..'9' }
    return if (query.any(Char::isLetter) || digits.isEmpty()) startsAWord(query, listOf(name))
    else phone.contains(digits) || digits.length > 1 && digits.startsWith("0") && phone.contains(digits.drop(1))
}

/** What someone picked among [offered], which outlasts the screen being read again; until they pick, or once what they
 *  picked is not offered any more, what is [suggested]. */
fun <T> pickedOr(picked: T?, offered: List<T>, suggested: T?): T? = picked?.takeIf { it in offered } ?: suggested

// ---------- a batch ----------

/** A batch as its form holds it: [days] as the server names them, [time] its start in India ("07:00"; null until one is
 *  chosen). */
data class BatchForm(val name: String = "", val days: List<String> = emptyList(), val time: String? = null, val minutes: Int = 60, val link: String = "") {
    val complete get() = name.isNotBlank() && days.isNotEmpty() && time != null

    /** With [day] taken or let go, the days in the week's order. */
    fun toggled(day: String) = copy(days = WEEKDAYS.keys.filter { (it in days) != (it == day) })

    /** What to send: everything for a new batch, what differs from [before] for one that is there. */
    fun changes(before: BatchForm?): JSONObject = JSONObject().apply {
        if (name.trim() != before?.name) put("name", name.trim())
        if (days != before?.days) put("days", JSONArray(days))
        if (time != before?.time) put("time", time)
        if (minutes != before?.minutes) put("duration_min", minutes)
        if (link.trim() != before?.link) put("meet_link", link.trim())
    }

    /** The form as the phone keeps it while it is filled. */
    fun saved(): String = JSONObject().put("name", name).put("days", JSONArray(days)).put("time", time ?: JSONObject.NULL).put("minutes", minutes)
        .put("link", link).toString()

    companion object {
        fun of(batch: BatchLink) = BatchForm(batch.info.name, WEEKDAYS.keys.filter { it in batch.info.days }, batch.info.start?.toString(),
            batch.info.minutes ?: 60, batch.meetLink.orEmpty().removePrefix("https://"))

        /** The form [saved] wrote. */
        fun restore(text: String) = JSONObject(text).let {
            BatchForm(it.getString("name"), it.getJSONArray("days").strings(), it.str("time"), it.getInt("minutes"), it.getString("link"))
        }
    }
}

/** Where each of [students] (ids) goes as their batch is deleted: all to [all], or each to their own in [each]; null while
 *  one has nowhere to go. */
fun moves(students: List<Int>, all: String?, each: Map<Int, String>): Map<Int, String>? =
    students.mapNotNull { id -> (all ?: each[id])?.let { id to it } }.toMap().takeIf { it.size == students.size }

/** Makes a batch ([key] null) or changes one. [done] runs once it is saved and the day read again. */
fun AppViewModel.saveBatch(key: String?, changes: JSONObject, saved: String, done: () -> Unit) = launchCall(saving = "batch") {
    if (key == null) once("batch", changes.toString()) { api.post("/teacher/batches", changes, it) } else api.put("/teacher/batches/$key", changes)
    readTeacherHome()
    done()
    notice = saved
}

/** Deletes a batch, its students placed as [moves] says, all in one step. */
fun AppViewModel.deleteBatch(key: String, moves: Map<Int, String>, deleted: String, done: () -> Unit) = launchCall(saving = "batch-delete") {
    val body = JSONObject().put("moves", JSONArray(moves.map { (student, to) -> JSONObject().put("student_id", student).put("to", to) }))
    once("batch-delete:$key", body.toString()) { api.post("/teacher/batches/$key/delete", body, it) }
    readTeacherHome()
    done()
    notice = deleted
    readStudents()
}

// ---------- the library ----------

/** The three lists the teacher keeps of an item, by the server's name for each. */
val LibraryItem.lists: Map<String, List<String>> get() = mapOf("body_parts" to bodyParts, "benefits" to benefits, "cautions" to cautions)

/** Whether the item has words that students do not see yet. */
val LibraryEntry.draft get() = !confirmed && item.lists.values.any { it.isNotEmpty() }

/** A list as it is typed, an entry a line, and back: lines with nothing on them left out. */
fun entries(text: String): List<String> = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

/** Whether the server takes the list: so many entries, each so long. */
fun entriesFit(text: String) = entries(text).let { all -> all.size <= Limits.ENTRIES && all.all { it.codePointLength() <= Limits.ENTRY } }

fun AppViewModel.loadLibrary() = launchCall {
    libraryReads.read({ worded("/teacher/library") }) { read -> library = read.getJSONArray("items").map(LibraryEntry::from) }
}

/** Adds an item ([key] null) or changes one. [done] hears the item's key once it is saved. */
fun AppViewModel.saveItem(key: String?, changes: JSONObject, saved: String, done: (String) -> Unit) = launchCall(saving = "item") {
    val path = "/teacher/library"
    val lang = "?lang=${prefs.lang}"
    show(if (key == null) once("item", changes.toString()) { api.post(path + lang, changes, it) } else api.put("$path/$key$lang", changes), done)
    notice = saved
}

/** The teacher has read an item's draft: students see it from now. */
fun AppViewModel.confirmItem(key: String, confirmed: String) = launchCall(saving = "confirm") {
    show(once("confirm:$key", "") { api.post("/teacher/library/$key/confirm?lang=${prefs.lang}", requestId = it) }) { }
    notice = confirmed
}

private fun AppViewModel.show(reply: JSONObject, done: (String) -> Unit) {
    val entry = LibraryEntry.from(reply.getJSONObject("item"))
    val others = library.orEmpty()
    library = if (others.any { it.item.key == entry.item.key }) others.map { if (it.item.key == entry.item.key) entry else it } else others + entry
    done(entry.item.key)
    readCurriculaAgain()
}

fun AppViewModel.deleteItem(key: String, deleted: String, done: () -> Unit) = launchCall(saving = "item-delete") {
    once("item-delete:$key", "") { api.post("/teacher/library/$key/delete", requestId = it) }
    library = library?.filter { it.item.key != key }
    done()
    notice = deleted
    readCurriculaAgain()
}

// ---------- the students in class each day ----------

/** A day of the chart: how many came, or null for one still to come. */
data class ChartDay(val date: LocalDate, val joined: Int?)

/** The chart's two weeks, last week's and this one's, each from Monday, out of the 14 [days] up to today. A weekday on
 *  which nobody came in either week is left out of both. Empty when nobody came at all. */
fun chartWeeks(days: List<DayJoined>): List<List<ChartDay>> {
    val today = days.lastOrNull()?.date ?: return emptyList()
    val came = days.associate { it.date to it.joined }
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weeks = listOf(monday.minusWeeks(1), monday).map { first -> (0L..6L).map(first::plusDays).map { ChartDay(it, if (it > today) null else came[it] ?: 0) } }
    val kept = (0..6).filter { day -> weeks.any { (it[day].joined ?: 0) > 0 } }
    return if (kept.isEmpty()) emptyList() else weeks.map { week -> kept.map(week::get) }
}

/** The chart's lines for a highest day of [most]: four at most, at round numbers, the last at it or above. */
fun chartLines(most: Int): List<Int> {
    val apart = generateSequence(1) { it * 10 }.flatMap { sequenceOf(it, 2 * it, 5 * it) }.first { most <= 4 * it }
    return (1..(most + apart - 1) / apart).map { it * apart }
}
