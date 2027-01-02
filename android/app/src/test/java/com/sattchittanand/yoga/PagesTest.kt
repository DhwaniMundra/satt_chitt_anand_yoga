package com.sattchittanand.yoga

import androidx.compose.runtime.saveable.SaverScope
import com.sattchittanand.yoga.ui.Pages
import com.sattchittanand.yoga.ui.What
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The pages the teacher opens one over another. */
class PagesTest {
    private fun restored(pages: Pages) = Pages.Saver.restore(with(Pages.Saver) { SaverScope { true }.save(pages)!! })!!

    @Test fun backClosesTheLastPageOpened() {
        val pages = Pages()
        pages.open(What.CLASS, 3)
        pages.open(What.STUDENT, 8)
        assertEquals(8, pages.top!!.id)
        pages.back()
        assertEquals(What.CLASS to 3, pages.top!!.let { it.what to it.id })
        pages.back()
        assertNull(pages.top)
        pages.back() // on the tab itself
        assertNull(pages.top)
    }

    /** What was typed in a page goes with it, so one opened again is a new page. */
    @Test fun aPageOpenedAgainIsAnother() {
        val pages = Pages()
        pages.open(What.NEW_POSE)
        val first = pages.top!!.n
        pages.back()
        pages.open(What.NEW_POSE)
        assertNotEquals(first, pages.top!!.n)
        val closed = mutableListOf<Int>()
        pages.closed { closed += it }
        pages.closed { closed += it }
        assertEquals("each page closed is told of once", listOf(first), closed)
    }

    @Test fun thePagesComeBackAfterARotation() {
        val pages = Pages()
        pages.open(What.BATCH, key = "batch_2")
        pages.open(What.SEQUENCE, 5, "pain_management")
        val back = restored(pages)
        assertEquals(pages.all, back.all)
        back.back()
        back.open(What.STUDENT, 1)
        assertEquals("numbers go on", 2, back.all.map { it.n }.distinct().size)
        assertEquals(emptyList<Any>(), restored(Pages()).all)
    }
}
