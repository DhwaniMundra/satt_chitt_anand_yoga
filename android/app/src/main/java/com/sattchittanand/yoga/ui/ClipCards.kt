package com.sattchittanand.yoga.ui

import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sattchittanand.yoga.PoseArt
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.Clip
import com.sattchittanand.yoga.clips.ClipsViewModel
import kotlin.math.roundToInt

/** An item in movement: the teacher's own video when there is one, which plays at a tap and can be kept on the phone for
 *  when there is no internet; else the animation the app carries, for the [sequence] it is practised in, which plays at
 *  once; else its still. With animations turned off on the phone, nothing moves before a tap. [keep]: the button to keep the
 *  video stands on it. */
@Composable
fun ClipCard(item: String, title: String, sequence: String? = null, keep: Boolean = true, vm: ClipsViewModel = viewModel()) {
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
            label = { ClipLabel(Icons.Filled.Videocam, LocalTeacher.current) }, action = { if (keep) KeepClip(vm, clip) { icon, words, tap -> ClipButton(icon, words, onClick = tap) } }, poster = still)
    } else if (animation != null) {
        ClipPlayer(animation, stringResource(R.string.animation_of, title), atOnce = moves, hasSound = false,
            label = { ClipLabel(Icons.Filled.SlowMotionVideo, stringResource(R.string.animation)) }, poster = still)
    } else {
        Box(Modifier.clipFrame(), contentAlignment = Alignment.Center) { still() }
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

/** Keeping the teacher's video on this phone, on a [button] drawn where it stands: Download; how much has come; then a tick,
 *  which offers to remove it. */
@Composable
fun KeepClip(vm: ClipsViewModel, clip: Clip, button: @Composable (ImageVector, String, () -> Unit) -> Unit) {
    val kept = vm.kept[clip.id]
    var asking by remember { mutableStateOf(false) }
    when {
        kept == null -> button(Icons.Filled.FileDownload, stringResource(R.string.clip_keep)) { vm.keep(clip) }
        kept < 1f -> {
            val words = stringResource(R.string.clip_downloading, (kept * 100).roundToInt())
            Box(Modifier.size(48.dp).semantics { contentDescription = words }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp).background(OVER_CLIP, CircleShape))
                CircularProgressIndicator({ kept }, Modifier.size(28.dp), color = Color.White, trackColor = Color.White.copy(alpha = 0.3f), strokeWidth = 3.dp)
            }
        }
        else -> Box {
            button(Icons.Filled.DownloadDone, stringResource(R.string.clip_kept)) { asking = true }
            DropdownMenu(asking, { asking = false }) {
                DropdownMenuItem({ Text(stringResource(R.string.clip_remove)) }, { asking = false; vm.remove(clip) })
            }
        }
    }
}
