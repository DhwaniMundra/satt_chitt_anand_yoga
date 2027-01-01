package com.sattchittanand.yoga.ui

import android.net.Uri
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
 * tap on play, unless [atOnce]: until then, and until the video's first picture is there, [poster] is shown. It stops,
 * and lets go of the phone's video decoder, when the app is left. [title] names it for TalkBack; [startMs] is where a
 * longer video (the teacher's, before it is cut) begins.
 */
@OptIn(UnstableApi::class)
@Composable
fun ClipPlayer(source: Uri, title: String, modifier: Modifier = Modifier, startMs: Long = 0, atOnce: Boolean = false,
    poster: @Composable () -> Unit) {
    val context = LocalContext.current
    var player by remember(source, startMs) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(source, startMs) { mutableStateOf(false) }
    var loading by remember(source, startMs) { mutableStateOf(false) }
    var failed by remember(source, startMs) { mutableStateOf(false) }
    var shown by remember(source, startMs) { mutableStateOf(false) } // the first picture is on the screen
    var shape by remember(source, startMs) { mutableFloatStateOf(WIDE) }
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
    LaunchedEffect(source, startMs) { if (atOnce) start() }
    DisposableEffect(source, startMs) { onDispose { stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stop() }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val state = stringResource(if (playing) R.string.clip_playing else R.string.clip_paused)
        Box(Modifier.fillMaxWidth().aspectRatio(WIDE).clip(MaterialTheme.shapes.medium).background(Palette.mossLight), Alignment.Center) {
            player?.let { current ->
                AndroidView({ TextureView(it).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO } }, Modifier.aspectRatio(shape, matchHeightConstraintsFirst = shape < WIDE),
                    update = { current.setVideoTextureView(it) })
            }
            if (!shown) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { poster() }
            if (loading) CircularProgressIndicator()
            // For TalkBack, which passes over the video's own view: the finger finds the name on top of it.
            Box(Modifier.matchParentSize().semantics { contentDescription = title; stateDescription = state })
            if (failed) {
                Text(stringResource(R.string.clip_failed), Modifier.align(Alignment.TopCenter).padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onClick = { player?.let { if (it.isPlaying) it.pause() else it.play() } ?: start() }, Modifier.size(48.dp)) {
                if (playing) Icon(Icons.Rounded.Pause, stringResource(R.string.clip_pause))
                else Icon(Icons.Rounded.PlayArrow, stringResource(R.string.clip_play))
            }
            Position(player, Modifier.weight(1f).padding(horizontal = 8.dp))
            IconButton(onClick = { sound = !sound }, Modifier.size(48.dp)) {
                if (sound) Icon(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.clip_sound_off))
                else Icon(Icons.AutoMirrored.Rounded.VolumeOff, stringResource(R.string.clip_sound_on))
            }
        }
    }
}

/** Where the clip is, to look at a moment again: it moves there when the finger lets go. */
@Composable
private fun Position(player: ExoPlayer?, modifier: Modifier) {
    var at by remember(player) { mutableLongStateOf(0) }
    var length by remember(player) { mutableLongStateOf(0) }
    var dragged by remember(player) { mutableStateOf<Float?>(null) }
    LaunchedEffect(player) {
        while (player != null) {
            at = player.currentPosition
            length = player.duration.coerceAtLeast(0)
            delay(100)
        }
    }
    val label = stringResource(R.string.clip_position)
    Slider(
        value = dragged ?: if (length > 0) (at.toFloat() / length).coerceIn(0f, 1f) else 0f,
        onValueChange = { dragged = it },
        onValueChangeFinished = {
            dragged?.let { player?.seekTo((it * length).toLong()) }
            dragged = null
        },
        enabled = length > 0,
        modifier = modifier.semantics { contentDescription = label },
    )
}

private const val WIDE = 16f / 9
