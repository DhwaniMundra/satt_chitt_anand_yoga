package com.sattchittanand.yoga

import org.json.JSONObject
import java.time.Instant

/** Which class's card is open on the teacher's day, one at a time. The day is read again behind what he does, and that
 *  never undoes it: the card he [opened] stays open while its class is in the list. The soonest class's is open only
 *  while he has opened none, or once the class he opened is gone. When he has closed the open card none is, until a
 *  class sooner than the soonest of then ([closedAt], its start) appears. */
data class OpenCard(val opened: Int? = null, val closedAt: Instant? = null) {
    /** The class whose card is open, of [day]'s, the soonest first; null for none. */
    fun of(day: List<ClassSession>): Int? {
        if (day.any { it.id == opened }) return opened
        return day.firstOrNull()?.takeIf { closedAt == null || it.startsAt < closedAt }?.id
    }

    /** After a tap on the card of class [id]: opened, or closed if it was the open one. */
    fun tapped(id: Int, day: List<ClassSession>) = if (of(day) == id) OpenCard(closedAt = day.first().startsAt) else OpenCard(opened = id)

    /** As the phone keeps it while the screen is away. */
    fun saved(): String = JSONObject().put("opened", opened ?: JSONObject.NULL).put("closed_at", closedAt?.toString() ?: JSONObject.NULL).toString()

    companion object {
        /** A choice [saved] wrote. */
        fun restore(text: String) = JSONObject(text).let { OpenCard(it.intOrNull("opened"), it.str("closed_at")?.let(Instant::parse)) }
    }
}

/** What someone picked among [offered], which outlasts the screen being read again; until they pick, or once what they
 *  picked is not offered any more, what is [suggested]. */
fun <T> pickedOr(picked: T?, offered: List<T>, suggested: T?): T? = picked?.takeIf { it in offered } ?: suggested
