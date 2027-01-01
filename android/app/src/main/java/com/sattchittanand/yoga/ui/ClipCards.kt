package com.sattchittanand.yoga.ui

import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sattchittanand.yoga.PoseArt
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.Clip
import com.sattchittanand.yoga.clips.ClipMaker
import com.sattchittanand.yoga.clips.ClipsViewModel
import com.sattchittanand.yoga.clips.PickedVideo
import com.sattchittanand.yoga.clips.Upload
import com.sattchittanand.yoga.clips.UploadStep
import kotlin.math.roundToInt

/** An item in movement: the teacher's own video when there is one, which plays at a tap and can be kept on the phone for
 *  when there is no internet; else the animation the app carries, for the [sequence] it is practised in, which plays at
 *  once; else its still. With animations turned off on the phone, nothing moves before a tap. */
@Composable
fun ClipCard(item: String, title: String, sequence: String? = null, vm: ClipsViewModel = viewModel()) {
    val context = LocalContext.current
    val moves = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    val picture = remember(item, sequence) { PoseArt.still(context, item, sequence) }
    val still = @Composable { Image(painterResource(picture), null, Modifier.fillMaxHeight().padding(16.dp)) }
    val clip = vm.clips[item]
    val animation = remember(item, sequence) { PoseArt.animation(context, item, sequence) }
    if (clip != null) {
        val whole = vm.kept[clip.id] == 1f
        // The source changes once the copy is whole, not while it comes, so a download does not stop the video twice.
        ClipPlayer(remember(clip, whole) { vm.files.source(clip) }, stringResource(R.string.clip_of, title), atOnce = whole && moves,
            label = { ClipLabel(Icons.Filled.Videocam, LocalTeacher.current) }, action = { KeepClip(vm, clip) }, poster = still)
    } else if (animation != null) {
        ClipPlayer(animation, stringResource(R.string.animation_of, title), atOnce = moves, hasSound = false,
            label = { ClipLabel(Icons.Filled.SlowMotionVideo, stringResource(R.string.animation)) }, poster = still)
    } else {
        Box(Modifier.fillMaxWidth().height(CLIP_HEIGHT).clip(MaterialTheme.shapes.medium).background(CLIP_GROUND), contentAlignment = Alignment.Center) { still() }
    }
}

/** Whose the moving picture is, in its corner. */
@Composable
private fun ClipLabel(icon: ImageVector, words: String) {
    Row(Modifier.background(OVER_CLIP, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = Color.White)
        Text(words, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

/** Keeping the teacher's video on this phone: Download; how much has come; then a tick, which offers to remove it. */
@Composable
private fun KeepClip(vm: ClipsViewModel, clip: Clip) {
    val kept = vm.kept[clip.id]
    var asking by remember { mutableStateOf(false) }
    when {
        kept == null -> ClipButton(Icons.Filled.FileDownload, stringResource(R.string.clip_keep)) { vm.keep(clip) }
        kept < 1f -> {
            val words = stringResource(R.string.clip_downloading, (kept * 100).roundToInt())
            Box(Modifier.size(48.dp).semantics { contentDescription = words }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp).background(OVER_CLIP, CircleShape))
                CircularProgressIndicator({ kept }, Modifier.size(28.dp), color = Color.White, trackColor = Color.White.copy(alpha = 0.3f), strokeWidth = 3.dp)
            }
        }
        else -> Box {
            ClipButton(Icons.Filled.DownloadDone, stringResource(R.string.clip_kept)) { asking = true }
            DropdownMenu(asking, { asking = false }) {
                DropdownMenuItem({ Text(stringResource(R.string.clip_remove)) }, { asking = false; vm.remove(clip) })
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
