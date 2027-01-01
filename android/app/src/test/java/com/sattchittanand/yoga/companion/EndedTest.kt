package com.sattchittanand.yoga.companion

import android.app.DownloadManager
import org.junit.Assert.assertEquals
import org.junit.Test

/** What follows when Android says that the companion's download has ended. */
class EndedTest {
    @Test fun oneThatCameWholeIsHere() = assertEquals(Ended.HERE, Ended.of(DownloadManager.STATUS_SUCCESSFUL, whole = true))

    @Test fun oneThatFailedOrSentSomethingElseGoesOnFromTheNextAddress() {
        assertEquals(Ended.NEXT, Ended.of(DownloadManager.STATUS_FAILED, whole = false))
        assertEquals(Ended.NEXT, Ended.of(DownloadManager.STATUS_SUCCESSFUL, whole = false))
    }

    @Test fun oneCancelledFromItsNotificationStaysCancelled() {
        assertEquals("off Android's list", Ended.CANCELLED, Ended.of(null, whole = false))
        listOf(DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED, DownloadManager.STATUS_PENDING).forEach {
            assertEquals("still being taken off it", Ended.CANCELLED, Ended.of(it, whole = false))
        }
    }
}
