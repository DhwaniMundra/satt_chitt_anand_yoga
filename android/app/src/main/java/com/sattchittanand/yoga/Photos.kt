package com.sattchittanand.yoga

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.Instant

/*
 * The students' photos. A photo is a small square JPEG in the studio's Sheet; only its student and the teacher are given
 * it. The phone keeps each one it has read, under whose it is and when it was set (a user's `photo_at`), so a photo is
 * asked for once, and again only when it has changed.
 */

/** The photos kept on this phone, in [dir]: one a student. */
class PhotoFiles(private val dir: File) {
    private fun file(userId: Int, at: Instant) = File(dir, "${userId}_${at.toEpochMilli()}.jpg")

    fun read(userId: Int, at: Instant): ByteArray? = try {
        file(userId, at).takeIf { it.isFile }?.readBytes()
    } catch (e: IOException) {
        null
    }

    /** Keeps [jpeg] in place of the student's earlier photo. On a phone with no room left it is not kept, and is asked
     *  for again. */
    fun keep(userId: Int, at: Instant, jpeg: ByteArray) {
        remove(userId)
        dir.mkdirs()
        try {
            file(userId, at).writeBytes(jpeg)
        } catch (e: IOException) {
            remove(userId)
        }
    }

    /** Keeps of the photos only those [users] have now: one a student has removed, or changed, goes from here too. */
    fun keepOnly(users: List<User>) {
        val theirs = users.mapNotNull { user -> user.photoAt?.let { file(user.id, it).name } }.toSet()
        dir.listFiles().orEmpty().filter { it.name !in theirs }.forEach { it.delete() }
    }

    fun remove(userId: Int) = dir.listFiles().orEmpty().filter { it.name.startsWith("${userId}_") }.forEach { it.delete() }

    fun clear() = dir.listFiles().orEmpty().forEach { it.delete() }
}

/** The photos for the screens: those on this phone at once, the others as they are read. */
class Photos(private val api: Api, dir: File) {
    private val files = PhotoFiles(dir)
    private val shown = mutableStateMapOf<Int, Pair<Instant, ImageBitmap>>()

    /** The student's photo, once it is on this phone; null without one. */
    fun of(user: User): ImageBitmap? = shown[user.id]?.takeIf { (at, _) -> at == user.photoAt }?.second

    /** Reads the photos of [users], everyone this phone may have one of, that are not shown yet: from this phone, else from
     *  the server, the student's own ([own]) or, for the teacher, [AT_ONCE] at a time. */
    suspend fun read(users: List<User>, own: Boolean) {
        withContext(Dispatchers.IO) { files.keepOnly(users) }
        val missing = users.filter { it.photoAt != null && of(it) == null }.filterNot { user ->
            val at = user.photoAt!!
            withContext(Dispatchers.IO) { files.read(user.id, at) }?.let { show(user.id, at, it) } == true
        }
        if (own) {
            missing.forEach { user -> keep(user.id, api.get("/me/photo")) }
        } else {
            missing.chunked(AT_ONCE).forEach { some ->
                api.get("/teacher/photos?ids=${some.joinToString(",") { "${it.id}" }}").getJSONArray("photos").map { it }
                    .forEach { keep(it.getInt("user_id"), it) }
            }
        }
    }

    /** Sets the signed-in student's own photo, or removes it with null. Gives when it was set. */
    suspend fun setOwn(userId: Int, jpeg: ByteArray?): Instant? {
        val body = JSONObject().put("jpeg", jpeg?.let { Base64.encodeToString(it, Base64.NO_WRAP) } ?: JSONObject.NULL)
        val at = api.put("/me/photo", body).str("photo_at")?.let(Instant::parse)
        if (jpeg == null || at == null) {
            shown.remove(userId)
            withContext(Dispatchers.IO) { files.remove(userId) }
        } else {
            withContext(Dispatchers.IO) { files.keep(userId, at, jpeg) }
            show(userId, at, jpeg)
        }
        return at
    }

    /** Forgets every photo, on the phone too: they belong to the account that read them. */
    fun clear() {
        shown.clear()
        files.clear()
    }

    private suspend fun keep(userId: Int, reply: JSONObject) {
        val at = reply.str("photo_at")?.let(Instant::parse) ?: return
        val jpeg = reply.str("jpeg")?.let { Base64.decode(it, Base64.DEFAULT) } ?: return
        withContext(Dispatchers.IO) { files.keep(userId, at, jpeg) }
        show(userId, at, jpeg)
    }

    private suspend fun show(userId: Int, at: Instant, jpeg: ByteArray): Boolean {
        val picture = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) } ?: return false
        shown[userId] = at to picture.asImageBitmap()
        return true
    }

    private companion object {
        const val AT_ONCE = 10
    }
}

// ---------- a new photo ----------

/** A photo's side, in pixels. */
const val PHOTO_SIDE = 256

/** The largest JPEG sent, in bytes: 48,000 characters in base64, which a cell of the Sheet holds. */
const val PHOTO_BYTES = 36_000

/** The part of a picture chosen for a photo: a square from ([left], [top]), [side] long, in the picture's pixels. */
data class Square(val left: Float, val top: Float, val side: Float)

/** The square of a [width] by [height] picture seen through a square window. At a [zoom] of 1 the picture's shorter side
 *  fills the window; ([x], [y]) is how far the picture's middle has been moved from the window's, in parts of the
 *  window. The square never leaves the picture. */
fun seenThrough(width: Int, height: Int, zoom: Float, x: Float, y: Float): Square {
    val side = minOf(width, height) / zoom.coerceAtLeast(1f)
    fun from(length: Int, moved: Float) = (length / 2f - moved * side - side / 2).coerceIn(0f, length - side)
    return Square(from(width, x), from(height, y), side)
}

/** The first of [qualities] whose JPEG is small enough to send; null when none is. */
fun smallEnough(qualities: List<Int>, jpeg: (Int) -> ByteArray): ByteArray? = qualities.asSequence().map(jpeg).firstOrNull { it.size <= PHOTO_BYTES }

/** The picture at [uri], upright, its longer side about [LOOK_SIDE] pixels; null when the phone cannot read it. */
suspend fun readPicture(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    fun sample(width: Int, height: Int) = (maxOf(width, height) / LOOK_SIDE).coerceAtLeast(1)
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // it is drawn from, to cut the square out
                decoder.setTargetSampleSize(sample(info.size.width, info.size.height))
            }
        } else {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            options.inSampleSize = sample(options.outWidth, options.outHeight)
            options.inJustDecodeBounds = false
            val turned = when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let {
                Bitmap.createBitmap(it, 0, 0, it.width, it.height, Matrix().apply { postRotate(turned) }, true)
            }
        }
    } catch (e: IOException) {
        null
    } catch (e: SecurityException) { // the picker's leave to read it has ended
        null
    }
}

/** [part] of a picture as the JPEG that is sent: [PHOTO_SIDE] pixels square, on white where the picture is see-through. */
suspend fun photoJpeg(picture: Bitmap, part: Square): ByteArray? = withContext(Dispatchers.Default) {
    val photo = Bitmap.createBitmap(PHOTO_SIDE, PHOTO_SIDE, Bitmap.Config.ARGB_8888)
    val scale = PHOTO_SIDE / part.side
    Canvas(photo).apply {
        drawColor(Color.WHITE)
        drawBitmap(picture, null, RectF(-part.left * scale, -part.top * scale, (picture.width - part.left) * scale, (picture.height - part.top) * scale),
            Paint(Paint.FILTER_BITMAP_FLAG))
    }
    smallEnough(listOf(90, 80, 70, 55, 40)) { quality -> ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray() }
}

private const val LOOK_SIDE = 1024
