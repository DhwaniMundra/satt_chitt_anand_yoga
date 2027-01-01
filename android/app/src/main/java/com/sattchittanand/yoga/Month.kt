package com.sattchittanand.yoga

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** How many days back the app reads a student's practice: as many as the server gives (GET /me/practice). */
const val PRACTICE_DAYS = 90L

/** What a student did on one day of their own calendar: the classes they came to and the practice on their own, each
 *  in the order of the day. */
data class PracticeDay(val classes: List<JoinedClass> = emptyList(), val alone: List<SoloSession> = emptyList()) {
    /** Whether strain or pain was felt in anything done that day. */
    val strain: Boolean get() = classes.any { it.strain.isNotEmpty() } || alone.any { it.strain.isNotEmpty() }
}

/** The days a student practised, by date on their own calendar ([zone]): a class at 7:00 AM in India is on the evening
 *  before in California. Only what was done is here, so nothing made from it can say what was missed. */
fun practiceDays(classes: List<JoinedClass>, alone: List<SoloSession>, zone: ZoneId): Map<LocalDate, PracticeDay> {
    val came = classes.sortedBy { it.at }.groupBy { it.at.atZone(zone).toLocalDate() }
    val own = alone.sortedBy { it.at }.groupBy { it.at.atZone(zone).toLocalDate() }
    return (came.keys + own.keys).associateWith { PracticeDay(came[it].orEmpty(), own[it].orEmpty()) }
}

/** One [month] of [practiceDays]: its days with something done, and its weeks to draw. */
class PracticeMonth(val month: YearMonth, practised: Map<LocalDate, PracticeDay>) {
    val days: Map<LocalDate, PracticeDay> = practised.filterKeys { YearMonth.from(it) == month }

    /** The month's weeks, each Monday to Sunday; null where the day is another month's. */
    val weeks: List<List<LocalDate?>> =
        generateSequence(month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
            .takeWhile { it <= month.atEndOfMonth() }
            .map { monday -> List(7) { monday.plusDays(it.toLong()).takeIf { day -> YearMonth.from(day) == month } } }
            .toList()
}

/** The months there are to look at: back from the current one, on the student's calendar, as long as the
 *  [PRACTICE_DAYS] read hold the whole month, from its first midnight. */
fun monthsToShow(now: Instant, zone: ZoneId): ClosedRange<YearMonth> {
    val from = now.minus(PRACTICE_DAYS, ChronoUnit.DAYS)
    val current = YearMonth.from(now.atZone(zone))
    val oldest = generateSequence(current) { it.minusMonths(1) }.takeWhile { it.atDay(1).atStartOfDay(zone).toInstant() >= from }.last()
    return oldest..current
}

/** These classes with those that are over ([Home.recent]) as the student has told of them there: what was said on this phone,
 *  and a class checked in to afterwards, show before the server has them. [title] names an item. Newest first. */
fun List<JoinedClass>.asSaid(day: Home?, title: (String) -> String): List<JoinedClass> {
    val told = day?.recent.orEmpty().mapNotNull { r ->
        val s = r.session
        val known = firstOrNull { it.at == s.startsAt }
        if (r.said == null && (known != null || !s.checkedIn)) return@mapNotNull null
        JoinedClass(s.startsAt, s.batch.name, s.curriculum, known?.moodBefore, r.said?.mood, r.said?.items.orEmpty().filter { it.pain }.map { title(it.item) },
            s.sequence.orEmpty().map { it.item })
    }
    return (filter { c -> told.none { it.at == c.at } } + told).sortedByDescending { it.at }
}
