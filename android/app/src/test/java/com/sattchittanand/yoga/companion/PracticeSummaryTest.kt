package com.sattchittanand.yoga.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every strain or pain in the days looked at reaches Gemma, also in an item that is not among the most practised few the
 *  server lists. */
class PracticeSummaryTest {
    private fun summary(strain: Boolean): Map<String, Any?> {
        fun with(m: Map<String, Any?>, items: List<String>) = if (strain) m + ("strain" to items) else m
        return linkedMapOf("period_days" to 7, "classes_joined" to 1, "average_mood_before" to 3, "average_mood_after" to 4,
            "by_class" to linkedMapOf("Batch 1" to linkedMapOf("times" to 1, "average_mood_before" to 3, "average_mood_after" to 4)),
            "classes" to listOf(with(linkedMapOf("date" to "2026-12-08", "at" to "2026-12-08T01:30:00Z", "class" to "Batch 1", "curriculum" to "beginner",
                "mood_before" to 3, "mood_after" to 4), listOf("Vajrasana", "Setu Bandhasana"))),
            "solo" to listOf(with(linkedMapOf("id" to 1, "date" to "2026-12-08", "at" to "2026-12-08T13:30:00Z", "minutes" to 20, "items" to listOf("Vajrasana")),
                listOf("Vajrasana"))),
            "items_in_class" to listOf(linkedMapOf("asana" to "Vajrasana", "times" to 1, "average_reaction" to 2, "pain_times" to if (strain) 1 else 0)),
            "items_on_own" to emptyList<Any>())
    }

    private class Server(val summary: Map<String, Any?>) : StudentData {
        override fun practice(days: Int, lang: String) = summary
        override fun upcoming(lang: String) = emptyList<UpcomingClass>()
        override fun saveNote(text: String) = Unit
        override fun notes() = emptyList<KeptNote>()
        override fun library() = emptyList<ItemName>()
        override fun itemProgress(key: String) = emptyMap<String, Any?>()
    }

    @Test fun everyStrainInTheDaysIsCounted() {
        fun tools(strain: Boolean) = Tools(Server(summary(strain)), StudioNotes("", "", ""), "en", "Teacher One")
        val some = tools(strain = true)
        val week = some.getMyPractice(7)
        fun strains(key: String) = (week[key] as List<*>).associate { (it as Map<*, *>)["asana"] to it["strain or pain"] }
        assertEquals(mapOf("Vajrasana" to "1 time", "Setu Bandhasana" to "1 time"), strains("items_in_class"))
        assertEquals("on one's own, apart from class", mapOf("Vajrasana" to "1 time"), strains("items_on_own"))
        assertTrue(some.strainSeen)
        assertEquals("in class and on one's own together", listOf(Strain("Vajrasana", 2), Strain("Setu Bandhasana", 1)), some.strains)
        val none = tools(strain = false)
        assertFalse("strain or pain" in none.getMyPractice(7).toString())
        assertFalse(none.strainSeen)
        assertEquals(emptyList<Strain>(), none.strains)
    }

    /** The app's own list is whole whatever Gemma says: three strained poses, one of them not among the server's few. */
    @Test fun everyStrainedItemIsListedTheMostOftenFirst() {
        val days = mapOf("classes" to listOf(mapOf("strain" to listOf("Trikonasana", "Setu Bandhasana")), mapOf("strain" to listOf("Setu Bandhasana")),
            mapOf("strain" to emptyList<String>())), "solo" to listOf(mapOf("strain" to listOf("Vajrasana"))),
            "items_in_class" to listOf(mapOf("asana" to "Trikonasana", "pain_times" to 1), mapOf("asana" to "Tadasana", "pain_times" to 0)),
            "items_on_own" to listOf(mapOf("asana" to "Vajrasana", "pain_times" to 1)))
        val all = listOf(Strain("Setu Bandhasana", 2), Strain("Trikonasana", 1), Strain("Vajrasana", 1))
        assertEquals(all, strainsIn(days))
        assertEquals("a server that names no days", listOf(Strain("Vajrasana", 3)),
            strainsIn(mapOf("items_in_class" to listOf(mapOf("asana" to "Vajrasana", "pain_times" to 2)), "items_on_own" to listOf(mapOf("asana" to "Vajrasana", "pain_times" to 1)))))
        // Looked at a week and then a month, in either order: the month's.
        val server = object : StudentData by Server(days) {
            override fun practice(days: Int, lang: String) = if (days < 30) emptyMap() else mapOf("classes" to listOf(mapOf("strain" to listOf("Vajrasana"))))
        }
        for (looks in listOf(listOf(7, 30), listOf(30, 7))) {
            val tools = Tools(server, StudioNotes("", "", ""), "en", "Teacher One")
            looks.forEach(tools::getMyPractice)
            assertEquals(listOf(Strain("Vajrasana", 1)), tools.strains)
        }
    }
}
