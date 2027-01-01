package com.sattchittanand.yoga.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.photoJpeg
import com.sattchittanand.yoga.readPicture
import com.sattchittanand.yoga.seenThrough
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** A student's photo in a circle, or a placeholder until there is one. [description] is for where no name stands beside it.
 *  [grey]: without its colours, for a student deactivated. */
@Composable
fun ProfilePhoto(photo: ImageBitmap?, size: Dp, modifier: Modifier = Modifier, description: String? = null, grey: Boolean = false) {
    Box(modifier.size(size).clip(CircleShape).background(Palette.mossLight), contentAlignment = Alignment.Center) {
        if (photo != null) Image(photo, description, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            colorFilter = if (grey) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null)
        else Icon(Icons.Filled.Person, description, Modifier.size(size * 0.62f), tint = Palette.moss)
    }
}

/** The signed-in student's own photo, with a camera to choose one, change it or remove it. */
@Composable
fun OwnPhoto(vm: AppViewModel, user: User, size: Dp) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> picked = uri }
    val pick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
    val photo = vm.photos.of(user)
    Box(contentAlignment = Alignment.Center) {
        ProfilePhoto(photo, size, description = stringResource(if (photo == null) R.string.photo_none else R.string.photo_yours))
        if (vm.saving("photo")) CircularProgressIndicator(Modifier.size(size), color = Palette.saffron)
        if (user.canHavePhoto) {
            IconButton(onClick = { if (user.photoAt == null) pick() else choosing = true }, Modifier.align(Alignment.BottomEnd).offset(10.dp, 10.dp).size(48.dp)) {
                Box(Modifier.size(38.dp).background(Palette.cream, CircleShape).padding(3.dp).background(Palette.rust, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PhotoCamera, stringResource(if (photo == null) R.string.photo_add else R.string.photo_change), Modifier.size(19.dp), tint = Color.White)
                }
            }
        }
    }
    if (choosing) {
        Sheet(stringResource(R.string.photo_yours), { choosing = false }) {
            ListCard(
                { ListRow(Icons.Filled.PhotoLibrary, stringResource(R.string.photo_choose)) { choosing = false; pick() } },
                { ListRow(Icons.Filled.Delete, stringResource(R.string.photo_remove), color = Palette.danger) { choosing = false; vm.setPhoto(null) } },
            )
        }
    }
    picked?.let { uri -> CropPhoto(vm, uri) { picked = null } }
}

/** The picture picked, moved and made larger under a round window until the student likes what shows there: that square is
 *  sent. Left as it opens, it is the middle of the picture. The window stays until the photo is through, so one that fails
 *  can be sent again as it is. */
@Composable
private fun CropPhoto(vm: AppViewModel, uri: Uri, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var unreadable by remember { mutableStateOf(false) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var x by rememberSaveable { mutableFloatStateOf(0f) }
    var y by rememberSaveable { mutableFloatStateOf(0f) }
    LaunchedEffect(uri) {
        vm.error = null
        picture = readPicture(context, uri).also { unreadable = it == null }
    }
    val saving = vm.saving("photo")
    Dialog({ if (!saving) close() }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = Palette.cream) {
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                BackHeader(stringResource(R.string.photo_yours), close)
                val shown = picture
                if (shown == null) {
                    if (unreadable) Text(stringResource(R.string.photo_unreadable), style = MaterialTheme.typography.bodyLarge) else CircularProgressIndicator(color = Palette.moss)
                    return@Column
                }
                fun move(byX: Float, byY: Float) { // no further than the picture goes
                    val part = seenThrough(shown.width, shown.height, zoom, x + byX, y + byY)
                    x = (shown.width / 2f - part.left - part.side / 2) / part.side
                    y = (shown.height / 2f - part.top - part.side / 2) / part.side
                }
                fun enlarge(to: Float) {
                    val before = zoom
                    zoom = to.coerceIn(1f, MOST_ZOOM)
                    x *= zoom / before
                    y *= zoom / before
                    move(0f, 0f)
                }
                val image = remember(shown) { shown.asImageBitmap() }
                val words = stringResource(R.string.photo_move)
                Canvas(
                    Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f).clipToBounds()
                        .semantics { contentDescription = words }
                        .pointerInput(shown) {
                            detectTransformGestures { _, pan, by, _ ->
                                if (by != 1f) enlarge(zoom * by)
                                move(pan.x / size.width, pan.y / size.height)
                            }
                        },
                ) {
                    val part = seenThrough(shown.width, shown.height, zoom, x, y)
                    val scale = size.width / part.side
                    drawImage(image, dstOffset = IntOffset((-part.left * scale).roundToInt(), (-part.top * scale).roundToInt()),
                        dstSize = IntSize((shown.width * scale).roundToInt(), (shown.height * scale).roundToInt()))
                    val round = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(size.toRect())
                        addOval(size.toRect())
                    }
                    drawPath(round, Palette.cream.copy(alpha = 0.75f))
                }
                Text(words, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                val larger = stringResource(R.string.photo_zoom)
                Slider(zoom, { enlarge(it) }, Modifier.semantics { contentDescription = larger }, valueRange = 1f..MOST_ZOOM)
                val problem = if (unreadable) stringResource(R.string.photo_unreadable) else vm.error?.let { errorText(it) }
                if (problem != null) Text(problem, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Palette.danger)
                WideButton(stringResource(R.string.photo_use), {
                    scope.launch {
                        val jpeg = photoJpeg(shown, seenThrough(shown.width, shown.height, zoom, x, y))
                        unreadable = jpeg == null
                        if (jpeg != null) vm.setPhoto(jpeg, close)
                    }
                }, saving = saving)
            }
        }
    }
}

private const val MOST_ZOOM = 4f
