package com.sattchittanand.yoga.clips

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sattchittanand.yoga.Api
import com.sattchittanand.yoga.ApiError
import com.sattchittanand.yoga.HttpExchange
import com.sattchittanand.yoga.InOrder
import com.sattchittanand.yoga.Prefs
import com.sattchittanand.yoga.newRequestId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

enum class UploadStep { MAKING, SENDING, FINISHING }

/** The teacher's new clip for [item] on its way: where it stands, how large the file is once it is made ([bytes]), and why
 *  it stopped, if it did. */
data class Upload(val item: String, val step: UploadStep, val fraction: Float = 0f, val bytes: Long = 0, val error: String? = null) {
    /** Whether it can still be cancelled: not while the server is putting the clip in its place. */
    val canCancel get() = step != UploadStep.FINISHING || error != null
}

/** The video the teacher picked for [item] and has not sent yet. */
data class Picked(val item: String, val video: PickedVideo)

/** The clips for the screens: what there is to play, the copies kept on this phone, and the teacher's uploads. */
class ClipsViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val api = Api({ prefs.token }, HttpExchange { prefs.server })
    private val maker = ClipMaker(app)
    private val transfer = Transfer()
    val files = ClipFiles.get(app)

    /** By item of the library. */
    var clips by mutableStateOf(files.lastList().associateBy { it.item }); private set
    /** The copies on this phone by clip: 1 when whole, else how much of it has come. */
    val kept = mutableStateMapOf<Int, Float>()
    var error by mutableStateOf<String?>(null); private set
    var picked by mutableStateOf<Picked?>(null); private set
    var upload by mutableStateOf<Upload?>(null); private set
    /** The teacher is deleting a video. */
    var deleting by mutableStateOf(false); private set

    private val downloads = mutableMapOf<Int, Job>()
    private var sending: Job? = null
    private var draft: Draft? = null
    private val reads = InOrder()
    private val picks = InOrder()
    /** What is under way for this sign-in, cancelled when signing out. */
    private val work = CoroutineScope(viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext[Job]))

    /** What an upload has behind it, so that trying again goes on from there. */
    private class Draft(val item: String, val video: PickedVideo, val startMs: Long) {
        var made: File? = null
        var opened: Pair<Int, String>? = null // the clip's id, and the address the file goes to
    }

    init {
        listKept()
        viewModelScope.launch { files.cleared.collect { forget() } }
    }

    fun refresh() = attempt { readClips() }

    private suspend fun readClips() = reads.read({ api.get("/clips") }, ::show)

    /** Signed out: the clips, the video picked and the one on its way go from the screens too. */
    private fun forget() {
        work.coroutineContext.cancelChildren()
        discard()
        picked = null
        clips = emptyMap()
        kept.clear()
        error = null
    }

    private fun show(reply: JSONObject) {
        clips = files.update(reply).associateBy { it.item }
        listKept()
    }

    private fun listKept() {
        kept.keys.retainAll { it in downloads }
        clips.values.filter(files::isKept).forEach { kept[it.id] = 1f }
    }

    // ---------- a student's copy on the phone ----------

    fun keep(clip: Clip) {
        if (clip.id in downloads) return
        kept[clip.id] = 0f
        downloads[clip.id] = attempt {
            try {
                files.keep(clip) { kept[clip.id] = it.coerceAtMost(0.99f) }
            } finally {
                downloads.remove(clip.id)
                if (files.isKept(clip)) kept[clip.id] = 1f else kept.remove(clip.id)
            }
        }
    }

    fun remove(clip: Clip) {
        files.remove(clip)
        kept.remove(clip.id)
    }

    // ---------- the teacher's video ----------

    fun pick(item: String, uri: Uri) = attempt { picks.read({ Picked(item, maker.look(uri)) }) { picked = it } }

    fun unpick() {
        picked = null
    }

    fun send(startMs: Long) {
        val (item, video) = picked ?: return
        draft = Draft(item, video, startMs)
        picked = null
        retry()
    }

    /** Goes on with the upload from the step that failed. */
    fun retry() {
        val now = draft ?: return
        if (sending?.isActive == true) return
        sending = work.launch {
            val problem = problemOf {
                carry(now)
                discard()
            } ?: return@launch
            if (problem == "clip_expired") now.opened = null
            upload = upload?.copy(error = problem)
        }
    }

    fun cancelUpload() {
        val last = upload?.step == UploadStep.FINISHING
        sending?.cancel()
        discard()
        if (last) refresh() // that step may have gone through, its answer alone being lost
    }

    private fun discard() {
        draft?.made?.delete()
        draft = null
        upload = null
    }

    private suspend fun carry(draft: Draft) {
        fun at(step: UploadStep, fraction: Float = 0f) { // a cancelled upload's last reports, still on their way, say nothing
            if (draft === this.draft) upload = Upload(draft.item, step, fraction, draft.made?.length() ?: 0)
        }
        val file = draft.made ?: File(getApplication<Application>().cacheDir, "clip_to_send.mp4").also { to ->
            at(UploadStep.MAKING)
            maker.make(draft.video, draft.startMs, to) { at(UploadStep.MAKING, it) }
            draft.made = to
        }
        at(UploadStep.SENDING)
        val (id, address) = draft.opened ?: api.post("/teacher/clips", JSONObject().put("item", draft.item).put("bytes", file.length()), newRequestId())
            .let { it.getInt("id") to it.getString("upload_url") }.also { draft.opened = it }
        transfer.upload(file, address) { at(UploadStep.SENDING, it.toFloat() / file.length()) }
        at(UploadStep.FINISHING)
        api.post("/teacher/clips/$id/finish", requestId = newRequestId())
        readClips()
    }

    fun delete(clip: Clip) = attempt {
        deleting = true
        try {
            api.delete("/teacher/clips/${clip.id}")
            readClips()
        } finally {
            deleting = false
        }
    }

    private fun attempt(what: suspend () -> Unit): Job = work.launch {
        error = null
        problemOf(what)?.let { error = it }
    }

    /** Why [what] failed, as a code to word; null when it did not. */
    private suspend fun problemOf(what: suspend () -> Unit): String? = try {
        what()
        null
    } catch (e: ApiError) {
        e.code
    } catch (e: IOException) { // no room left on the phone, say
        "generic"
    } catch (e: JSONException) { // a reply missing a field the app expects
        "generic"
    }
}
