package com.sattchittanand.yoga.clips

import com.sattchittanand.yoga.ApiError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * Carries a clip's file to Google Drive and back, straight between the phone and Google. A connection that breaks is
 * taken up again from where it stopped; [TRIES] breaks in a row with nothing more carried end it with "network", and
 * calling again later still goes on from there.
 */
class Transfer(private val pause: suspend (Long) -> Unit = { delay(it) }) {

    /**
     * Sends [file] to [address], a resumable upload the studio's server opened at Google. The address alone permits the
     * upload, so no login goes with it. Each try first asks Google how much it has (an empty PUT, answered 308 with a
     * Range) and sends the rest. Fails with "clip_expired" when Google no longer knows the upload, which then has to be
     * opened anew. [progress] hears the bytes sent of the whole.
     */
    suspend fun upload(file: File, address: String, progress: (Long) -> Unit) = withContext(Dispatchers.IO) {
        val size = file.length()
        var arrived = 0L
        resuming({ arrived }) {
            arrived = put(address, "bytes */$size", 0) { } ?: return@resuming
            progress(arrived)
            put(address, "bytes $arrived-${size - 1}/$size", size - arrived) { out ->
                RandomAccessFile(file, "r").use { from ->
                    from.seek(arrived)
                    copy({ from.read(it) }, out) { progress(arrived + it) }
                }
            }?.let { throw IOException("only $it of $size bytes arrived") }
        }
        progress(size)
    }

    /** One PUT; how many bytes Google has of an upload that is not whole yet, null once it is. */
    private suspend fun put(address: String, range: String, length: Long, write: suspend (OutputStream) -> Unit): Long? {
        val conn = open(address)
        try {
            conn.requestMethod = "PUT"
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(length)
            conn.setRequestProperty("Content-Range", range)
            conn.outputStream.use { write(it) }
            return when (val code = conn.responseCode) {
                HttpURLConnection.HTTP_OK, HttpURLConnection.HTTP_CREATED -> null
                RESUME_INCOMPLETE -> conn.getHeaderField("Range")?.substringAfterLast('-')?.toLongOrNull()?.plus(1) ?: 0L
                in 400..499 -> throw ApiError("clip_expired")
                else -> throw IOException("HTTP $code")
            }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Fetches [address] into [to], [size] bytes in all, through a file beside it that holds what has come so far, so
     * [to] is there only once it is whole. Fails with "clip_gone" when the link is closed, and with "drive_failed" when
     * what comes is not the clip: another file, or a web page, in which Drive says for one that a file was downloaded too
     * often that day.
     */
    suspend fun download(address: String, to: File, size: Long, progress: (Long) -> Unit) = withContext(Dispatchers.IO) {
        val part = File(to.path + ".part")
        resuming({ part.length() }) {
            if (part.length() < size) fetch(address, part, progress)
            if (part.length() < size) throw IOException("the connection ended early")
            if (part.length() > size) notTheClip(part)
        }
        if (!part.renameTo(to)) throw ApiError("generic")
    }

    private suspend fun fetch(address: String, part: File, progress: (Long) -> Unit) {
        val conn = open(address)
        try {
            val have = part.length()
            if (have > 0) conn.setRequestProperty("Range", "bytes=$have-")
            val code = conn.responseCode
            val whole = code == HttpURLConnection.HTTP_OK
            when {
                code == HttpURLConnection.HTTP_NOT_FOUND || code == HttpURLConnection.HTTP_FORBIDDEN -> throw ApiError("clip_gone")
                code == PAST_THE_END -> notTheClip(part)
                !whole && code != HttpURLConnection.HTTP_PARTIAL -> throw IOException("HTTP $code")
                conn.contentType.orEmpty().startsWith("text/html") -> throw ApiError("drive_failed")
            }
            FileOutputStream(part, !whole).use { out ->
                val before = if (whole) 0 else have
                conn.inputStream.use { from -> copy(from::read, out) { progress(before + it) } }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun notTheClip(part: File): Nothing {
        part.delete()
        throw ApiError("drive_failed")
    }

    private suspend fun copy(read: (ByteArray) -> Int, out: OutputStream, progress: (Long) -> Unit) {
        val buffer = ByteArray(BUFFER)
        var done = 0L
        while (true) {
            coroutineContext.ensureActive()
            val n = read(buffer)
            if (n < 0) return
            out.write(buffer, 0, n)
            done += n
            progress(done)
        }
    }

    /** Runs [attempt] until it ends without a broken connection; one that got further than the last starts the count of
     *  tries again. [reached] tells how far the transfer is. */
    private suspend fun resuming(reached: () -> Long, attempt: suspend () -> Unit) {
        var failed = 0
        while (true) {
            val before = reached()
            try {
                return attempt()
            } catch (e: IOException) {
                if (reached() > before) failed = 0
                if (++failed >= TRIES) throw ApiError("network")
                pause(FIRST_WAIT_MS shl (failed - 1))
            }
        }
    }

    private fun open(address: String) = (URL(address).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 10_000
        readTimeout = 30_000
    }

    companion object {
        const val TRIES = 4
        private const val FIRST_WAIT_MS = 1_000L // then 2 s and 4 s
        private const val RESUME_INCOMPLETE = 308
        private const val PAST_THE_END = 416
        private const val BUFFER = 64 * 1024
    }
}
