package com.sattchittanand.yoga.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.Clip
import com.sattchittanand.yoga.clips.ClipMaker
import com.sattchittanand.yoga.clips.ClipsViewModel
import com.sattchittanand.yoga.clips.PickedVideo
import com.sattchittanand.yoga.clips.Upload
import com.sattchittanand.yoga.clips.UploadStep
import kotlin.math.roundToInt

/** An item's clip to play, with a tap to keep it on the phone for when there is no internet. */
@Composable
fun ClipToWatch(vm: ClipsViewModel, clip: Clip, title: String, poster: @Composable () -> Unit) {
    val kept = vm.kept[clip.id]
    Column {
        // The source changes once the copy is whole, not while it comes, so a download does not stop the video twice.
        ClipPlayer(remember(clip, kept == 1f) { vm.files.source(clip) }, stringResource(R.string.clip_of, title), poster = poster)
        when {
            kept == null -> TextButton(onClick = { vm.keep(clip) }) {
                Icon(Icons.Rounded.Download, null)
                Text(" " + stringResource(R.string.clip_keep))
            }
            kept < 1f -> Busy(stringResource(R.string.clip_downloading, (kept * 100).roundToInt()), kept)
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DownloadDone, null, Modifier.size(20.dp), tint = Palette.moss)
                Text(stringResource(R.string.clip_kept), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { vm.remove(clip) }) { Text(stringResource(R.string.remove)) }
            }
        }
    }
}

/** For the teacher: an item's video from the phone's photo picker, its 20 seconds chosen, prepared and uploaded, and
 *  the one already there ([clip]) replaced or deleted. */
@Composable
fun ClipToGive(vm: ClipsViewModel, item: String, clip: Clip?) {
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let(vm::pick) }
    val picked = vm.picked
    val upload = vm.upload
    when {
        upload != null -> if (upload.item == item) Sending(vm, upload)
        picked != null -> ChooseStart(vm, item, picked)
        else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.VideoOnly)) }) {
                Icon(Icons.Rounded.VideoLibrary, null)
                Text(" " + stringResource(if (clip == null) R.string.clip_choose else R.string.clip_replace))
            }
            if (clip != null) DeleteClip { vm.delete(clip) }
        }
    }
}

@Composable
private fun ChooseStart(vm: ClipsViewModel, item: String, video: PickedVideo) {
    val spare = (video.lengthMs - ClipMaker.MAX_MS).coerceAtLeast(0)
    var start by remember(video) { mutableFloatStateOf(0f) }
    var settled by remember(video) { mutableFloatStateOf(0f) } // the preview follows when the finger lets go
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ClipPlayer(video.uri, stringResource(R.string.clip_preview), startMs = settled.toLong(), atOnce = true) { }
        if (spare > 0) {
            val label = stringResource(R.string.clip_starts, stopwatch((start / 1000).toInt()))
            Text(stringResource(R.string.clip_limit), style = MaterialTheme.typography.bodyMedium)
            Text(label, style = MaterialTheme.typography.labelLarge)
            Slider(start, { start = it }, Modifier.semantics { contentDescription = label }, valueRange = 0f..spare.toFloat(),
                onValueChangeFinished = { settled = start })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.send(item, start.toLong()) }) { Text(stringResource(R.string.clip_upload)) }
            TextButton(onClick = vm::unpick) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun Sending(vm: ClipsViewModel, upload: Upload) {
    val percent = (upload.fraction * 100).roundToInt()
    val error = upload.error
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (error == null) {
            when (upload.step) {
                UploadStep.MAKING -> Busy(stringResource(R.string.clip_making, percent), upload.fraction)
                // All handed to the phone's network, the last of it may still be on its way.
                UploadStep.SENDING -> if (percent < 100) Busy(stringResource(R.string.clip_sending, percent), upload.fraction) else AlmostDone()
                UploadStep.FINISHING -> AlmostDone()
            }
        } else {
            Text(errorText(error), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Palette.danger)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (error != null) Button(onClick = vm::retry) { Text(stringResource(R.string.try_again)) }
            OutlinedButton(onClick = vm::cancelUpload) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun AlmostDone() = Busy(stringResource(R.string.clip_finishing), null)

@Composable
private fun Busy(text: String, fraction: Float?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        if (fraction == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LinearProgressIndicator({ fraction }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DeleteClip(delete: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { asking = true }) { Text(stringResource(R.string.clip_delete)) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.clip_delete_title)) },
            text = { Text(stringResource(R.string.clip_delete_body)) },
            confirmButton = { TextButton(onClick = { asking = false; delete() }) { Text(stringResource(R.string.clip_delete)) } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
