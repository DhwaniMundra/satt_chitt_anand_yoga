package com.sattchittanand.yoga

import com.sattchittanand.yoga.companion.Care
import com.sattchittanand.yoga.companion.Caution
import com.sattchittanand.yoga.companion.Quote
import com.sattchittanand.yoga.companion.Step
import com.sattchittanand.yoga.companion.Strain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Instant

/** The chat kept on the phone, as the next start reads it. */
class LocalStoreTest {
    private val dir: File = Files.createTempDirectory("store").toFile()

    @Test fun whatWasWrittenStaysWithTheReplyItWasShownUnder() {
        val exchange = listOf(Quote("ujjayi", Instant.parse("2026-12-19T01:30:00Z"), "Throat tight", fromStudent = true),
            Quote("ujjayi", Instant.parse("2026-12-21T04:00:00.123Z"), "साँस पर ज़ोर मत दो,\n\"आवाज़\" धीमी रखो।", fromStudent = false))
        val reply = ChatLine("It has been steady.", fromStudent = false, tools = listOf("asana_progress", "get_my_practice"), quotes = exchange,
            strains = listOf(Strain("सेतुबन्धासन", 5), Strain("Ujjayi", 1)), steps = listOf(Step("ujjayi", Instant.parse("2026-12-19T01:30:00Z"), 2)),
            pains = mapOf("ujjayi" to 3), care = Care.PRANAYAMA,
            cautions = listOf(Caution("वृक्षासन", "चक्कर की बीमारी हो तो न करें।")))
        LocalStore(dir, 2).apply {
            add(ChatLine("How is my Ujjayi?", fromStudent = true))
            add(reply)
        }
        assertEquals(listOf(ChatLine("How is my Ujjayi?", fromStudent = true), reply), LocalStore(dir, 2).chat())
    }

    @Test fun aChatKeptWithoutThemStillOpens() {
        File(dir, "companion").mkdirs()
        File(dir, "companion/2.json").writeText("""{"chat": [{"text": "How is my Ujjayi?", "student": true, "tools": [], "urgent": false},
            {"text": "Steady.", "student": false, "tools": ["asana_progress"], "urgent": false}], "notes": [], "next_id": 1}""")
        val chat = LocalStore(dir, 2).chat()
        assertEquals(listOf("How is my Ujjayi?", "Steady."), chat.map { it.text })
        assertEquals(emptyList<Quote>(), chat.last().quotes)
        assertEquals(emptyList<Strain>(), chat.last().strains)
        assertEquals(emptyList<Step>(), chat.last().steps)
        assertEquals(emptyMap<String, Int>(), chat.last().pains)
        assertNull(chat.last().care)
        assertEquals(emptyList<Caution>(), chat.last().cautions)
    }
}
