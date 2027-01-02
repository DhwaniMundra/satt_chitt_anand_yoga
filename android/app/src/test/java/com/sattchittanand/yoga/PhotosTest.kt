package com.sattchittanand.yoga

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant

/** The photos kept on the phone, and the square cut out of a new one. */
class PhotosTest {
    @get:Rule val folder = TemporaryFolder()
    private val monday = Instant.parse("2027-01-04T05:00:00Z")
    private val tuesday = Instant.parse("2027-01-05T05:00:00Z")

    @Test fun aPhotoIsKeptByWhoseAndWhen() {
        val files = PhotoFiles(folder.root)
        files.keep(3, monday, byteArrayOf(1, 2))
        files.keep(33, monday, byteArrayOf(9))
        assertArrayEquals(byteArrayOf(1, 2), files.read(3, monday))
        assertNull("changed since", files.read(3, tuesday))
        files.keep(3, tuesday, byteArrayOf(3))
        assertNull("the earlier one goes", files.read(3, monday))
        files.remove(3)
        assertNull(files.read(3, tuesday))
        assertArrayEquals("another student's stays", byteArrayOf(9), files.read(33, monday))
        files.clear()
        assertEquals(0, folder.root.list()!!.size)
    }

    @Test fun aPhotoAStudentRemovesOrChangesGoesFromThisPhoneToo() {
        val files = PhotoFiles(folder.root)
        fun student(id: Int, photoAt: Instant?) = User(id, "", "", "student", "approved", "batch_1", photoAt = photoAt)
        (1..4).forEach { files.keep(it, monday, byteArrayOf(it.toByte())) }
        files.keepOnly(listOf(student(1, monday), student(2, null), student(3, tuesday))) // the fourth is no longer there
        assertEquals(listOf("1_${monday.toEpochMilli()}.jpg"), folder.root.list()!!.toList())
        PhotoFiles(java.io.File(folder.root, "none yet")).keepOnly(emptyList())
    }

    @Test fun thePhotoOpensOnTheMiddleOfThePicture() {
        assertEquals(Square(200f, 0f, 400f), seenThrough(800, 400, 1f, 0f, 0f))
        assertEquals(Square(0f, 200f, 400f), seenThrough(400, 800, 1f, 0f, 0f))
    }

    @Test fun largerShowsASmallerPart() = assertEquals(Square(300f, 100f, 200f), seenThrough(800, 400, 2f, 0f, 0f))

    @Test fun movingThePictureRightShowsMoreOfItsLeft() = assertEquals(Square(100f, 0f, 400f), seenThrough(800, 400, 1f, 0.25f, 0f))

    @Test fun theSquareNeverLeavesThePicture() {
        assertEquals(Square(0f, 0f, 400f), seenThrough(800, 400, 1f, 9f, 9f))
        assertEquals(Square(600f, 200f, 200f), seenThrough(800, 400, 2f, -9f, -9f))
    }

    @Test fun theBestQualityThatFitsIsSent() {
        val sizes = mapOf(90 to PHOTO_BYTES + 1, 80 to PHOTO_BYTES, 70 to 10)
        assertEquals(PHOTO_BYTES, smallEnough(listOf(90, 80, 70)) { ByteArray(sizes.getValue(it)) }?.size)
        assertNull(smallEnough(listOf(90)) { ByteArray(sizes.getValue(it)) })
    }

    @Test fun aFullPhotoFillsTheCellAndNoMore() = assertEquals(48_000, (PHOTO_BYTES + 2) / 3 * 4) // in base64
}
