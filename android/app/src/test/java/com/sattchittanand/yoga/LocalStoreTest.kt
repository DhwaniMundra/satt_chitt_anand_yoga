package com.sattchittanand.yoga

import com.sattchittanand.yoga.companion.TeacherQuote
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Instant

/** The chat kept on the phone, as the next start reads it. */
class LocalStoreTest {
    private val dir: File = Files.createTempDirectory("store").toFile()

    @Test fun theTeachersWordsStayWithTheReplyTheyWereShownUnder() {
        val quote = TeacherQuote("ujjayi", Instant.parse("2026-12-21T04:00:00.123Z"), "साँस पर ज़ोर मत दो,\n\"आवाज़\" धीमी रखो।")
        val reply = ChatLine("It has been steady.", fromStudent = false, tools = listOf("asana_progress"), quotes = listOf(quote))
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
        assertEquals(emptyList<TeacherQuote>(), chat.last().quotes)
    }
}
