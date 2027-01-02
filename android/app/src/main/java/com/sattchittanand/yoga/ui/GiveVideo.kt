package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.LibraryItem
import com.sattchittanand.yoga.PoseArt
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.ClipMaker
import com.sattchittanand.yoga.clips.ClipsViewModel
import com.sattchittanand.yoga.clips.PickedVideo
import com.sattchittanand.yoga.clips.Upload
import com.sattchittanand.yoga.clips.UploadStep
import kotlin.math.roundToInt

/** Under an item's clip: the teacher's own video from the phone's photo picker, in place of the animation or of an earlier
 *  one, which can be kept on this phone or deleted; or, while one is on its way, how far it has come. */
@Composable
fun GiveVideo(vm: AppViewModel, clips: ClipsViewModel, item: LibraryItem, openUpload: () -> Unit) {
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { clips.pick(item.key, it) } }
    val clip = clips.clips[item.key]
    val upload = clips.upload
    val animated = PoseArt.animation(LocalContext.current, item.key, null) != null
    var asking by rememberSaveable { mutableStateOf(false) }
    if (upload != null) {
        if (upload.item == item.key) {
            SectionCard(tint = Palette.mossLight) {
                Progress(upload)
                WideTextButton(stringResource(R.string.see_upload), openUpload)
            }
        } else Hint(Icons.Filled.Videocam, stringResource(R.string.other_upload, vm.curricula?.library?.get(upload.item)?.short(vm.prefs.lang) ?: upload.item))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.VideoOnly)) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Videocam, null)
                Text(stringResource(if (clip != null) R.string.another_video else if (animated) R.string.replace_with_video else R.string.add_video), Modifier.weight(1f, fill = false))
            }
        }
        if (clip != null) {
            KeepClip(clips, clip) { icon, words, tap ->
                Surface(tap, Modifier.size(52.dp), shape = CircleShape, color = Palette.cream, border = BorderStroke(1.5.dp, Palette.edge)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, words, tint = Palette.moss) }
                }
            }
        }
    }
    if (clip != null) WideTextButton(stringResource(R.string.delete_video), { asking = true }, saving = clips.deleting, icon = Icons.Filled.Delete, color = Palette.danger)
    if (asking && clip != null) {
        Ask(stringResource(R.string.clip_delete_title), stringResource(R.string.clip_delete_body), stringResource(R.string.delete), { asking = false }, danger = true) { clips.delete(clip) }
    }
}

/** The teacher's video for an item: its 20 seconds chosen, then prepared and uploaded. Leaving the page does not stop an
 *  upload. */
@Composable
fun VideoPage(vm: AppViewModel, clips: ClipsViewModel, item: LibraryItem, name: String, back: () -> Unit) {
    BackHandler(onBack = back)
    val picked = clips.picked?.video
    val upload = clips.upload
    var start by remember(picked) { mutableFloatStateOf(0f) }
    OpenedPage(stringResource(R.string.your_video), back, foot = {
        if (picked != null) {
            WideButton(stringResource(R.string.clip_upload), { clips.send(start.toLong()) })
            WideTextButton(stringResource(R.string.cancel), clips::unpick)
        } else if (upload != null) {
            if (upload.error != null) WideButton(stringResource(R.string.try_again), clips::retry)
            if (upload.canCancel) LesserButton(stringResource(R.string.cancel_upload), onClick = clips::cancelUpload)
        }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PosePicture(item.key, Modifier.size(56.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                val before = if (item.key in clips.clips) R.string.replaces_video else if (PoseArt.animation(LocalContext.current, item.key, null) != null) R.string.replaces_animation else null
                before?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
            }
        }
        if (picked != null) ChooseStart(picked, start) { start = it }
        if (upload != null) SectionCard(tint = Palette.mossLight) { Progress(upload) }
        Hint(Icons.Filled.Link, stringResource(R.string.plays_in_app))
    }
}

/** The video picked, as it will play, and how long that is; for one longer than a clip may be, where it starts. */
@Composable
private fun ChooseStart(video: PickedVideo, start: Float, onStart: (Float) -> Unit) {
    val spare = (video.lengthMs - ClipMaker.MAX_MS).coerceAtLeast(0)
    var settled by remember(video) { mutableFloatStateOf(0f) } // the preview follows when the finger lets go
    ClipPlayer(video.uri, stringResource(R.string.clip_preview), startMs = settled.toLong(), atOnce = true) { }
    val seconds = (minOf(video.lengthMs, ClipMaker.MAX_MS) / 1000f).roundToInt()
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        PartTitle(pluralStringResource(R.plurals.seconds_long, seconds, seconds))
        Text(stringResource(R.string.at_most, (ClipMaker.MAX_MS / 1000).toInt()), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
    }
    if (spare > 0) {
        val label = stringResource(R.string.clip_starts, stopwatch((start / 1000).toInt()))
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(start, onStart, Modifier.semantics { contentDescription = label }, valueRange = 0f..spare.toFloat(), onValueChangeFinished = { settled = start })
    }
}

/** How far the video has come: being prepared, then on its way; or why it stopped. */
@Composable
private fun ColumnScope.Progress(upload: Upload) {
    val error = upload.error
    if (error != null) {
        Text(errorText(error), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge, color = Palette.danger)
        return
    }
    // All handed to the phone's network, the last of it may still be on its way.
    val sending = upload.step == UploadStep.SENDING && upload.fraction < 1f
    val finishing = upload.step == UploadStep.FINISHING || upload.step == UploadStep.SENDING && !sending
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        PartTitle(stringResource(if (finishing) R.string.clip_finishing else if (sending) R.string.uploading else R.string.preparing))
        val locale = locale()
        fun mb(bytes: Float) = "%.1f".format(locale, bytes / 1_000_000)
        val far = if (sending) stringResource(R.string.mb_of, mb(upload.bytes * upload.fraction), mb(upload.bytes.toFloat())) else stringResource(R.string.percent, (upload.fraction * 100).roundToInt())
        if (!finishing) Text(far, style = MaterialTheme.typography.bodyMedium)
    }
    val bar = Modifier.fillMaxWidth().height(8.dp)
    val rest = Palette.moss.copy(alpha = 0.2f)
    if (finishing) LinearProgressIndicator(bar, trackColor = rest) else LinearProgressIndicator({ upload.fraction }, bar, trackColor = rest, drawStopIndicator = { })
    if (upload.step != UploadStep.MAKING) Text(stringResource(R.string.to_drive), style = MaterialTheme.typography.bodyMedium)
}
