package com.sattchittanand.yoga

import org.json.JSONObject
import java.time.Instant

/*
 * The classes that are over and that the student may still check in to, and say how they went: for a week after each. The
 * faces ("How do you feel now?") are asked for twelve hours only, as a mood remembered days later is not the mood after
 * class.
 */

/** How long after a class it can be checked in to, and how it went said or changed, as the server allows. */
const val SAY_S = 7 * 24 * 3600L

/** How long after a class the faces are asked, as the server allows. */
const val FACES_S = 12 * 3600L

/** A class that is over, or nearly, with what the student has [said] of it, if anything; until [closesAt] they can say it or
 *  change it, and the faces are still asked while [faces]. */
data class RecentClass(val session: ClassSession, val said: Said?, val faces: Boolean, val closesAt: Instant) {
    val id get() = session.id

    /** Whether the form still asks how the student feels at [now]. */
    fun asksFaces(now: Instant) = faces && now < session.endsAt.plusSeconds(FACES_S)

    /** This class with what the phone has sent of it, or is sending, laid over what the server gave: [writes], the outbox's, but
     *  for those the server gave too. To say how a class went is to have been there. */
    fun with(writes: List<PendingWrite>): RecentClass {
        val mine = writes.filter { it.key == id.toString() && it.refused == null && !it.known }.associate { it.kind to JSONObject(it.body) }
        val mood = mine[PendingWrite.AFTER_MOOD]?.intOrNull("mood")
        val items = mine[PendingWrite.AFTER_ITEMS]?.getJSONArray("entries")?.map(ItemFeedback::from)
        val here = if (mood == null && items == null) said else Said(mood ?: said?.mood, items ?: said?.items.orEmpty())
        val came = here != null || mine[PendingWrite.CAME]?.getBoolean("came") ?: session.checkedIn
        return copy(session = session.copy(checkedIn = came), said = here)
    }

    companion object {
        /** One of `recent` in GET /home. */
        fun from(o: JSONObject): RecentClass {
            val session = ClassSession.from(o)
            return RecentClass(session, o.optJSONObject("said")?.let(Said::from), o.optBoolean("mood_open"),
                o.str("closes_at")?.let(Instant::parse) ?: session.endsAt.plusSeconds(SAY_S))
        }
    }
}

/** The class the Today tab's one card is about: the newest, and no other, until the student has said how it went (and then
 *  while the faces are asked, so that the card can say it is kept), unless put [aside]. */
fun Home.toAsk(now: Instant, aside: Set<Int>): RecentClass? =
    recent.firstOrNull()?.takeIf { it.id !in aside && (it.said == null || it.asksFaces(now)) }

/** How many classes, but the one [asked] about, the student could still say something of: not those put [aside] as ones they
 *  were not in. */
fun Home.toTell(asked: RecentClass?, aside: Set<Int>): Int =
    recent.count { it.id != asked?.id && it.said == null && (it.session.checkedIn || it.id !in aside) }
