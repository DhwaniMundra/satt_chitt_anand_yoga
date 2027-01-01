package com.sattchittanand.yoga

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Replies that come late, or in another order than they were asked for. */
class RepliesTest {
    private val now = CoroutineScope(Dispatchers.Unconfined)

    /** Asks about [key]; completing what it gives is the reply coming. */
    private fun Answer<String, String>.ask(key: String) = CompletableDeferred<String>().also { reply -> now.launch { read(key) { reply.await() } } }

    @Test fun oneStudentsReplyNeverShowsAsAnothers() {
        val items = Answer<String, String>()
        val asha = items.ask("asha")
        val meera = items.ask("meera")
        assertNull(items.of("meera"))
        asha.complete("Asha's knee")
        assertNull("Asha's has come, on Meera's page", items.of("meera"))
        assertNull(items.of("asha"))
        meera.complete("Meera's back")
        assertEquals("Meera's back", items.of("meera"))
        assertNull(items.of("asha"))
    }

    @Test fun norWhenItComesLast() {
        val items = Answer<String, String>()
        val asha = items.ask("asha")
        items.ask("meera").complete("Meera's back")
        asha.complete("Asha's knee")
        assertEquals("Meera's back", items.of("meera"))
    }

    @Test fun askedAgainItStaysUntilTheNewerReply() {
        val items = Answer<String, String>()
        items.ask("asha").complete("one")
        val second = items.ask("asha")
        assertEquals("one", items.of("asha"))
        val third = items.ask("asha")
        third.complete("three")
        second.complete("two")
        assertEquals("an older reply does not come back", "three", items.of("asha"))
    }

    @Test fun whatIsReadAfterAWriteDoesNotTakeThePlaceOfWhatWasOpenedMeanwhile() = runBlocking {
        val history = Answer<String, String>()
        history.ask("vajrasana").complete("as it was")
        history.ask("trikonasana").complete("trikonasana")
        history.readAgain("vajrasana") { error("not asked for") }
        assertEquals("trikonasana", history.of("trikonasana"))
        history.readAgain("trikonasana") { "with the feedback" }
        assertEquals("with the feedback", history.of("trikonasana"))
    }

    @Test fun aReplyThatFailsLeavesTheOthersTheirTurn() {
        val order = InOrder()
        var shown = ""
        val first = CompletableDeferred<String>()
        now.launch { order.read({ first.await() }) { shown = it } }
        now.launch { runCatching { order.read({ throw ApiError("network") }) { shown = "never" } } }
        first.complete("first")
        assertEquals("first", shown)
    }
}
