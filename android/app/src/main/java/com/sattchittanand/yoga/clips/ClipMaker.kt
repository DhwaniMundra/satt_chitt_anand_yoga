package com.sattchittanand.yoga.clips

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.sattchittanand.yoga.ApiError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A video on the phone: how long it is, and its shorter side in pixels. */
data class PickedVideo(val uri: Uri, val lengthMs: Long, val shortSide: Int)

/** Makes a clip of a video the teacher picked: [MAX_MS] at most, 720p, H.264 and AAC in an MP4 that plays as it
 *  arrives, which every phone the app runs on can show. A phone's own 20 seconds, 50 to 100 MB, come out at 6 to 8. */
@OptIn(UnstableApi::class)
class ClipMaker(private val context: Context) {

    /** Fails with "clip_unreadable" for a file that is no video. */
    suspend fun look(uri: Uri): PickedVideo = withContext(Dispatchers.IO) {
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(context, uri)
            val number = { key: Int -> reader.extractMetadata(key)!!.toLong() }
            PickedVideo(uri, number(MediaMetadataRetriever.METADATA_KEY_DURATION),
                minOf(number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH), number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)).toInt())
        } catch (e: RuntimeException) { // what the retriever throws for a file it cannot read, or one with no video in it
            throw ApiError("clip_unreadable")
        } finally {
            reader.release()
        }
    }

    /** Writes the clip that begins at [startMs] of [video] to [to]. [progress] hears how much is done, 0 to 1. */
    suspend fun make(video: PickedVideo, startMs: Long, to: File, progress: (Float) -> Unit): Unit = withContext(Dispatchers.Main) {
        val done = CompletableDeferred<Unit>()
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(VIDEO_BITS_PER_S).build()).build())
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    done.complete(Unit)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    done.completeExceptionally(ApiError("clip_unreadable").initCause(exportException))
                }
            })
            .build()
        val cut = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(minOf(startMs + MAX_MS, video.lengthMs)).build()
        val item = EditedMediaItem.Builder(MediaItem.Builder().setUri(video.uri).setClippingConfiguration(cut).build())
            .setEffects(Effects(emptyList(), if (video.shortSide > SHORT_SIDE) listOf(Presentation.createForShortSide(SHORT_SIDE)) else emptyList()))
            .build()
        // HDR, which many phones film in, looks washed out on a phone that cannot show it.
        val composition = Composition.Builder(EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item)))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build()
        transformer.start(composition, to.path)
        try {
            coroutineScope {
                val watch = launch {
                    val holder = ProgressHolder()
                    while (true) {
                        if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) progress(holder.progress / 100f)
                        delay(200)
                    }
                }
                done.await()
                watch.cancel()
            }
        } catch (e: Throwable) {
            transformer.cancel()
            to.delete()
            throw e
        }
    }

    companion object {
        const val MAX_MS = 20_000L
        private const val SHORT_SIDE = 720
        private const val VIDEO_BITS_PER_S = 2_500_000
    }
}
