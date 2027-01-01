package com.sattchittanand.yoga.ui

import android.net.Uri
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.ClipFiles
import com.sattchittanand.yoga.clips.ClipMaker
import kotlinx.coroutines.delay

/**
 * A short clip that repeats until it is paused, silent until its sound is turned on. Nothing is loaded before the first
 * tap, unless [atOnce]: until then, and until the video's first picture is there, [poster] is shown. A tap anywhere on it
 * plays and pauses. It stops, and lets go of the phone's video decoder, when the app is left. [title] names it for
 * TalkBack; [startMs] is where a longer video (the teacher's, before it is cut) begins; [hasSound] is false for one with
 * none. [label] stands in its first corner and [action] in the other.
 */
@OptIn(UnstableApi::class)
@Composable
fun ClipPlayer(source: Uri, title: String, modifier: Modifier = Modifier, startMs: Long = 0, atOnce: Boolean = false, hasSound: Boolean = true,
    label: @Composable () -> Unit = {}, action: @Composable () -> Unit = {}, poster: @Composable () -> Unit) {
    val context = LocalContext.current
    var player by remember(source, startMs) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(source, startMs) { mutableStateOf(false) }
    var loading by remember(source, startMs) { mutableStateOf(false) }
    var failed by remember(source, startMs) { mutableStateOf(false) }
    var shown by remember(source, startMs) { mutableStateOf(false) } // the first picture is on the screen
    var shape by remember(source, startMs) { mutableFloatStateOf(1f) }
    var sound by rememberSaveable { mutableStateOf(false) }

    fun stop() {
        player?.release()
        player = null
        playing = false
        loading = false
        shown = false
    }

    fun start() {
        failed = false
        loading = true
        player = ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(ClipFiles.get(context).dataSource)).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                }

                override fun onPlaybackStateChanged(state: Int) {
                    loading = state == Player.STATE_BUFFERING
                }

                override fun onRenderedFirstFrame() {
                    shown = true
                }

                override fun onVideoSizeChanged(size: VideoSize) {
                    if (size.height > 0) shape = size.width * size.pixelWidthHeightRatio / size.height
                }

                override fun onPlayerError(error: PlaybackException) {
                    stop()
                    failed = true
                }
            })
            val part = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(startMs + ClipMaker.MAX_MS).build()
            setMediaItem(MediaItem.Builder().setUri(source).setClippingConfiguration(part).build())
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            play()
        }
    }

    LaunchedEffect(player, sound) {
        // With its sound off, the clip leaves the student's own music playing.
        player?.apply {
            volume = if (sound) 1f else 0f
            setAudioAttributes(AudioAttributes.DEFAULT, sound)
        }
    }
    LifecycleStartEffect(source, startMs) {
        if (atOnce) start()
        onStopOrDispose { stop() }
    }

    val state = stringResource(if (playing) R.string.clip_playing else R.string.clip_paused)
    Box(modifier.clipFrame()) {
        Box(
            Modifier.matchParentSize()
                .clickable(onClickLabel = stringResource(if (playing) R.string.clip_pause else R.string.clip_play), role = Role.Button) {
                    player?.let { if (it.isPlaying) it.pause() else it.play() } ?: start()
                }
                .semantics { contentDescription = title; stateDescription = state },
            contentAlignment = Alignment.Center,
        ) {
            player?.let { current ->
                AndroidView({ TextureView(it).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO } }, Modifier.aspectRatio(shape),
                    update = { current.setVideoTextureView(it) })
            }
            if (!shown && !(loading && atOnce)) poster()
            if (loading) CircularProgressIndicator(color = Palette.moss)
            if (!playing && !loading) {
                Box(Modifier.size(56.dp).background(OVER_CLIP, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(32.dp), tint = Color.White)
                }
            }
        }
        Box(Modifier.align(Alignment.TopStart).padding(10.dp)) { label() }
        Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { action() }
        if (hasSound && shown) {
            ClipButton(if (sound) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                stringResource(if (sound) R.string.clip_sound_off else R.string.clip_sound_on), Modifier.align(Alignment.BottomEnd).padding(4.dp)) { sound = !sound }
        }
        if (shown) Position(player, Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 6.dp))
        if (failed) {
            Text(stringResource(R.string.clip_failed),
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Palette.paper.copy(alpha = 0.9f)).padding(10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

/** How far the clip has come: a thin line along its foot. */
@Composable
private fun Position(player: ExoPlayer?, modifier: Modifier) {
    var at by remember(player) { mutableFloatStateOf(0f) }
    LaunchedEffect(player) {
        while (player != null) {
            at = if (player.duration > 0) (player.currentPosition.toFloat() / player.duration).coerceIn(0f, 1f) else 0f
            delay(100)
        }
    }
    Box(modifier.fillMaxWidth().height(4.dp).background(Palette.ink.copy(alpha = 0.25f), CircleShape).drawBehind {
        drawRoundRect(Palette.moss, size = size.copy(width = size.width * at), cornerRadius = CornerRadius(size.height / 2))
    })
}

/** A round button over a clip's corner. */
@Composable
fun ClipButton(icon: ImageVector, words: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick, modifier.size(48.dp)) {
        Box(Modifier.size(40.dp).background(OVER_CLIP, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, words, Modifier.size(22.dp), tint = Color.White)
        }
    }
}

/** Where a clip or a still shows: the width of the screen, on the colour the animations are drawn on, so that one fills it
 *  to the edges. */
@Composable
fun Modifier.clipFrame() = fillMaxWidth().height(220.dp).clip(MaterialTheme.shapes.medium).background(Color(0xFFF7F0E8))
    .border(1.dp, Palette.line, MaterialTheme.shapes.medium)

/** Behind what is written or tapped over a clip. */
val OVER_CLIP = Color(0xD12B2A26)
