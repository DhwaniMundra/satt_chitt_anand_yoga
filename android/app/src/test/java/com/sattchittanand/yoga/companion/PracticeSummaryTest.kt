package com.sattchittanand.yoga.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** What Gemma reads of the student's practice when the server's summary also names the items with strain, class by
 *  class, for the calendar: the same as without them. */
class PracticeSummaryTest {
    private fun summary(strain: Boolean): Map<String, Any?> {
        fun with(m: Map<String, Any?>, items: List<String>) = if (strain) m + ("strain" to items) else m
        return linkedMapOf("period_days" to 7, "classes_joined" to 1, "average_mood_before" to 3, "average_mood_after" to 4,
            "by_class" to linkedMapOf("Batch 1" to linkedMapOf("times" to 1, "average_mood_before" to 3, "average_mood_after" to 4)),
            "classes" to listOf(with(linkedMapOf("date" to "2026-12-08", "at" to "2026-12-08T01:30:00Z", "class" to "Batch 1", "curriculum" to "beginner",
                "mood_before" to 3, "mood_after" to 4), listOf("Vajrasana"))),
            "solo" to listOf(with(linkedMapOf("id" to 1, "date" to "2026-12-08", "at" to "2026-12-08T13:30:00Z", "minutes" to 20, "items" to listOf("Tadasana")),
                emptyList())),
            "items_in_class" to listOf(linkedMapOf("asana" to "Vajrasana", "times" to 1, "average_reaction" to 2, "pain_times" to 1)),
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

    @Test fun theItemsWithStrainOnEachDayStayOutOfWhatGemmaReads() {
        fun read(strain: Boolean) = Tools(Server(summary(strain)), StudioNotes("", ""), "en", "Teacher One").getMyPractice(7).toString()
        assertEquals(read(strain = false), read(strain = true))
        assertFalse("strain=" in read(strain = true))
    }
}
