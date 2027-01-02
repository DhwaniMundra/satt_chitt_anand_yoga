package com.sattchittanand.yoga.clips

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import kotlinx.coroutines.flow.MutableSharedFlow
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** The teacher's video for an item of the library, as the server lists it: [url] is its public download at Google. */
data class Clip(val id: Int, val item: String, val url: String, val bytes: Long) {
    companion object {
        fun list(reply: JSONObject): List<Clip> = reply.getJSONArray("clips").let { all ->
            (0 until all.length()).map { all.getJSONObject(it) }.map { Clip(it.getInt("id"), it.getString("item"), it.getString("url"), it.getLong("bytes")) }
        }
    }
}

/** The clips a student chose to keep, in [dir], and the last list the server gave, so a kept clip plays without internet. */
class KeptClips(private val dir: File) {
    private val listFile = File(dir, "clips.json")

    fun file(clip: Clip) = File(dir, "${clip.id}.mp4")

    /** The clips as the server last listed them. */
    fun lastList(): List<Clip> = try {
        Clip.list(JSONObject(listFile.readText()))
    } catch (e: IOException) {
        emptyList()
    } catch (e: JSONException) {
        emptyList()
    }

    /** Keeps the server's list, and drops every copy of a clip that is no longer on it: one the teacher replaced or removed.
     *  On a phone with no room left the list is not kept, and is read from the server again at the next start. */
    fun update(reply: JSONObject): List<Clip> {
        val clips = Clip.list(reply)
        dir.mkdirs()
        try {
            listFile.writeText(reply.toString())
        } catch (e: IOException) {
            listFile.delete() // whatever part of it was written
        }
        val names = clips.flatMap { listOf(file(it).name, file(it).name + ".part") } + listFile.name
        dir.listFiles().orEmpty().filter { it.name !in names }.forEach { it.delete() }
        return clips
    }

    fun clear() = dir.listFiles().orEmpty().forEach { it.delete() }
}

/**
 * The clips on this phone, in the app's own storage, which no gallery or other app reads and which goes with the app:
 * those kept ([KeptClips]), and a cache of what was streamed, so a clip that repeats is fetched once. One per process, as
 * the cache must be.
 */
@OptIn(UnstableApi::class)
class ClipFiles private constructor(private val context: Context) {
    private val kept = KeptClips(File(context.filesDir, "clips").apply { mkdirs() })
    private val transfer = Transfer()
    private val cache by lazy {
        SimpleCache(File(context.cacheDir, "clips"), LeastRecentlyUsedCacheEvictor(CACHE_BYTES), StandaloneDatabaseProvider(context))
    }

    /** Told each time the clips go from the phone, with the sign-in they came by. */
    val cleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun isKept(clip: Clip) = kept.file(clip).isFile

    /** Where to play a clip from: the phone when it is kept there, else Google. */
    fun source(clip: Clip): Uri = if (isKept(clip)) Uri.fromFile(kept.file(clip)) else Uri.parse(clip.url)

    suspend fun keep(clip: Clip, progress: (Float) -> Unit) = transfer.download(clip.url, kept.file(clip), clip.bytes) { progress(it.toFloat() / clip.bytes) }

    fun remove(clip: Clip) {
        kept.file(clip).delete()
    }

    fun lastList(): List<Clip> = kept.lastList()

    /** Keeps the server's list, and no copy of a clip that is no longer on it, in the cache neither. */
    fun update(reply: JSONObject): List<Clip> = kept.update(reply).also { clips -> uncache { url -> clips.none { it.url == url } } }

    /** Signed out: nothing of the clips stays on the phone. */
    fun clear() {
        cleared.tryEmit(Unit)
        kept.clear()
        uncache { true }
    }

    private fun uncache(gone: (String) -> Boolean) = cache.keys.filter(gone).forEach(cache::removeResource)

    /** Google, but not a web page in the clip's place, which Drive sends for one when a file was downloaded too often that
     *  day, and which the cache would keep. */
    private val google = DefaultHttpDataSource.Factory().setContentTypePredicate { it?.startsWith("text/") != true }

    /** What the player reads through: a file as it is, an address by way of the cache. */
    val dataSource: DataSource.Factory = DefaultDataSource.Factory(
        context, DataSource.Factory { CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(google).createDataSource() },
    )

    companion object {
        private const val CACHE_BYTES = 60L * 1024 * 1024

        @Volatile private var instance: ClipFiles? = null
        fun get(context: Context): ClipFiles =
            instance ?: synchronized(this) { instance ?: ClipFiles(context.applicationContext).also { instance = it } }
    }
}
