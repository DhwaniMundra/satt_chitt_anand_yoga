package com.sattchittanand.yoga.clips

import com.sattchittanand.yoga.ApiError
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import kotlin.random.Random

/** A clip's way to Google and back over a connection that breaks: nothing is sent or fetched twice that arrived. */
class TransferTest {
    private val video = Random(1).nextBytes(900_000)
    private val dir = File(System.getProperty("java.io.tmpdir"), "sca-transfer-${System.nanoTime()}").apply { mkdirs() }
    private val waits = mutableListOf<Long>()
    private val transfer = Transfer { waits += it }

    /** What Google does: keeps what arrived of an upload, and serves a file by Range. */
    private var arrived = ByteArrayOutputStream()
    private val ranges = mutableListOf<String?>()
    private val breaks = mutableListOf<Int>() // the next transfers break after so many bytes
    private var answer: Int? = null // a status to answer everything with
    private var type = "application/octet-stream"
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { it.use { call -> if (call.requestMethod == "PUT") take(call) else give(call) } }
        start()
    }
    private val address = "http://127.0.0.1:${server.address.port}/file"

    private fun take(call: HttpExchange) {
        val range = call.requestHeaders.getFirst("Content-Range").also { ranges += it }
        answer?.let { return call.sendResponseHeaders(it, -1) }
        if (!range.startsWith("bytes */")) {
            assertEquals(arrived.size(), range.removePrefix("bytes ").substringBefore('-').toInt())
            val stop = breaks.removeFirstOrNull()
            arrived.write(if (stop == null) call.requestBody.readBytes() else call.requestBody.readNBytes(stop))
            if (stop != null) return // closed without an answer
        }
        if (arrived.size() == video.size) return call.sendResponseHeaders(200, -1)
        if (arrived.size() > 0) call.responseHeaders.add("Range", "bytes=0-${arrived.size() - 1}")
        call.sendResponseHeaders(308, -1)
    }

    private fun give(call: HttpExchange) {
        val range = call.requestHeaders.getFirst("Range").also { ranges += it }
        call.responseHeaders.add("Content-Type", type)
        answer?.let { return call.sendResponseHeaders(it, -1) }
        val from = range?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
        if (from >= video.size) return call.sendResponseHeaders(416, -1)
        call.sendResponseHeaders(if (range == null) 200 else 206, (video.size - from).toLong())
        val stop = breaks.removeFirstOrNull() ?: (video.size - from)
        call.responseBody.write(video, from, stop)
        call.responseBody.flush()
    }

    private fun file(name: String) = File(dir, name)
    private fun videoFile() = file("video.mp4").apply { writeBytes(video) }

    private fun failing(block: suspend () -> Unit): String = try {
        runBlocking { block() }
        "no error"
    } catch (e: ApiError) {
        e.code
    }

    @After fun end() {
        server.stop(0)
        dir.deleteRecursively()
    }

    @Test fun anUploadGoesInOnePieceAndSaysHowFarItIs() {
        val told = mutableListOf<Long>()
        runBlocking { transfer.upload(videoFile(), address) { told += it } }
        assertArrayEquals(video, arrived.toByteArray())
        assertEquals(listOf("bytes */900000", "bytes 0-899999/900000"), ranges)
        assertEquals(told.sorted(), told)
        assertEquals(900_000L, told.last())
    }

    @Test fun aBrokenUploadGoesOnFromWhatGoogleHas() {
        breaks += listOf(300_000, 200_000)
        runBlocking { transfer.upload(videoFile(), address) { } }
        assertArrayEquals(video, arrived.toByteArray())
        assertEquals(listOf("bytes 0-899999/900000", "bytes 300000-899999/900000", "bytes 500000-899999/900000"), ranges.filter { "*" !in it!! })
    }

    @Test fun breaksThatStillGetFurtherNeverEndIt() {
        breaks += List(8) { 100_000 }
        runBlocking { transfer.upload(videoFile(), address) { } }
        assertArrayEquals(video, arrived.toByteArray())
    }

    @Test fun anUploadThatGetsNoFurtherIsGivenUpAndCanGoOnLater() {
        breaks += listOf(400_000, 0, 0, 0, 0)
        assertEquals("network", failing { transfer.upload(videoFile(), address) { } })
        assertEquals(400_000, arrived.size())
        breaks.clear()
        runBlocking { transfer.upload(videoFile(), address) { } }
        assertArrayEquals(video, arrived.toByteArray())
    }

    @Test fun anUploadGoogleHasForgottenIsOpenedAnew() {
        answer = 404
        assertEquals("clip_expired", failing { transfer.upload(videoFile(), address) { } })
        assertEquals("asked once", 1, ranges.size)
    }

    @Test fun googleFailingIsTriedAgainFourTimes() {
        answer = 503
        assertEquals("network", failing { transfer.upload(videoFile(), address) { } })
        assertEquals(listOf(1_000L, 2_000L, 4_000L), waits)
    }

    @Test fun aDownloadGoesOnFromWhatCame() {
        breaks += listOf(250_000, 250_000)
        runBlocking { transfer.download(address, file("kept.mp4"), 900_000) { } }
        assertArrayEquals(video, file("kept.mp4").readBytes())
        assertEquals(listOf(null, "bytes=250000-", "bytes=500000-"), ranges)
        assertFalse(file("kept.mp4.part").exists())
    }

    @Test fun aClosedLinkLeavesNothingBehind() {
        answer = 404
        assertEquals("clip_gone", failing { transfer.download(address, file("kept.mp4"), 900_000) { } })
        assertFalse(file("kept.mp4").exists())
    }

    @Test fun aWebPageOrAnotherFileIsNotTakenForTheClip() {
        type = "text/html; charset=utf-8"
        assertEquals("drive_failed", failing { transfer.download(address, file("kept.mp4"), 900_000) { } })
        type = "application/octet-stream"
        assertEquals("drive_failed", failing { transfer.download(address, file("longer.mp4"), 1_000) { } })
        assertEquals("drive_failed", failing { transfer.download(address, file("shorter.mp4"), 1_000_000) { } })
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }
}
