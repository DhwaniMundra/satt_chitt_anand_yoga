package com.sattchittanand.yoga.clips

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The clips kept on the phone, and an upload's last step. */
class KeptClipsTest {
    @get:Rule val folder = TemporaryFolder()
    private fun reply(vararg ids: Int) = JSONObject("""{"clips": [${ids.joinToString { """{"id": $it, "item": "pose_$it", "url": "https://drive/$it", "bytes": 9}""" }}]}""")

    @Test fun aClipNoLongerListedGoesAndTheListIsThereWithoutInternet() {
        val clips = KeptClips(folder.root)
        val (one, two) = clips.update(reply(1, 2))
        listOf(one, two).forEach { clips.file(it).writeText("video") }
        clips.update(reply(2))
        assertFalse(clips.file(one).exists())
        assertTrue(clips.file(two).exists())
        assertEquals(listOf(two), KeptClips(folder.root).lastList())
    }

    /** What stands where the list goes cannot be written to, as on a phone with no room left. */
    @Test fun aListThatCannotBeKeptIsShownAllTheSame() {
        File(folder.root, "clips.json/in the way").mkdirs()
        val clips = KeptClips(folder.root)
        assertEquals(listOf(1, 2), clips.update(reply(1, 2)).map { it.id })
        assertEquals(emptyList<Clip>(), clips.lastList())
    }

    @Test fun signedOutNothingStays() {
        val clips = KeptClips(folder.root)
        clips.file(clips.update(reply(1)).single()).writeText("video")
        clips.clear()
        assertEquals(0, folder.root.list()!!.size)
        KeptClips(File(folder.root, "none yet")).clear()
    }

    @Test fun anUploadCannotBeCancelledWhileTheServerPutsItInItsPlace() {
        UploadStep.entries.forEach { assertEquals(it.name, it != UploadStep.FINISHING, Upload("vajrasana", it).canCancel) }
        assertTrue("but once that has failed", Upload("vajrasana", UploadStep.FINISHING, error = "network").canCancel)
    }
}
