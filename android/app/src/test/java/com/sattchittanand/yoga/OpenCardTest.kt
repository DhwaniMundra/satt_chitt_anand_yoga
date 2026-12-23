package com.sattchittanand.yoga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** The teacher's cards while the day is read again behind them: what he opened, closed or picked is his to change. */
class OpenCardTest {
    private val batch = BatchInfo("batch_1", "Batch 1", "", "07:00")
    private fun session(id: Int, hour: Int) = ClassSession(id, Instant.parse("2026-12-23T%02d:00:00Z".format(hour)), 60, batch, null, false, false, false, 0, null)

    private val seven = session(1, 7)
    private val ten = session(2, 10)
    private val nineteen = session(3, 19)
    private val day = listOf(seven, ten, nineteen)

    @Test fun theSoonestClassIsOpenUntilHeOpensAnother() {
        assertEquals(1, OpenCard().of(day))
        assertEquals("the 7:00 is over", 2, OpenCard().of(day.drop(1)))
        assertEquals("one sooner has appeared", 4, OpenCard().of(listOf(session(4, 6)) + day))
        assertEquals(3, OpenCard().tapped(3, day).of(day))
        assertNull(OpenCard().of(emptyList()))
    }

    @Test fun theCardHeOpenedStaysOpenWhateverClassIsFirst() {
        val evening = OpenCard().tapped(3, day)
        assertEquals("a sooner class appears", 3, evening.of(listOf(session(4, 6)) + day))
        assertEquals("the first one ends", 3, evening.of(day.drop(1)))
        assertEquals("the soonest, opened by a tap, stays when a sooner one comes", 1, OpenCard().tapped(3, day).tapped(1, day).of(listOf(session(4, 6)) + day))
    }

    @Test fun onceHisClassIsGoneTheSoonestIsOpen() {
        val seventh = OpenCard().tapped(3, day).tapped(1, day)
        assertEquals(2, seventh.of(day.drop(1)))
    }

    @Test fun whatHeClosedStaysClosedUntilASoonerClassAppears() {
        val none = OpenCard().tapped(1, day)
        assertNull(none.of(day))
        assertNull("the soonest ends: nothing opens under his finger", none.of(day.drop(1)))
        assertEquals("one sooner has appeared", 4, none.of(listOf(session(4, 6)) + day))
        assertNull("opened, then closed: all closed", OpenCard().tapped(3, day).tapped(3, day).of(day))
        assertEquals("and opened again", 2, none.tapped(2, day).of(day))
    }

    @Test fun itIsKeptWhileTheScreenIsAway() {
        for (card in listOf(OpenCard(), OpenCard().tapped(3, day), OpenCard().tapped(1, day))) assertEquals(card, OpenCard.restore(card.saved()))
    }

    @Test fun aBatchHePickedForAStudentStaysPicked() {
        val open = listOf("batch_1", "batch_2", "batch_3")
        assertEquals("the one she asked for", "batch_2", pickedOr(null, open, "batch_2"))
        assertEquals("she asks for another meanwhile", "batch_1", pickedOr("batch_1", open, "batch_3"))
        assertEquals("the one he picked has closed", "batch_2", pickedOr("batch_1", open.drop(1), "batch_2"))
        assertNull(pickedOr(null, open, null))
    }
}
