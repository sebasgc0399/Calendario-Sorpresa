package com.calendariosorpresas.app.surprises

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.InputStream
import java.time.Duration
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/** The kinds of file a surprise or a challenge proof can hold. */
enum class MediaKind { PHOTO, VIDEO, AUDIO }

/** A file ready to upload: [uri] is a local file or the picked content itself. */
class PreparedMedia(val uri: Uri, val contentType: String, val extension: String)

/** A picked file the app will not upload. [message] is shown to the user as is. */
class MediaRejected(message: String) : Exception(message)

private const val PHOTO_LONG_SIDE = 2048
private const val PHOTO_QUALITY = 85
private const val VIDEO_SHORT_SIDE = 720

// About 120 MB for ten minutes of 720p, well under the 200 MB the rules accept.
private const val VIDEO_BITRATE = 1_500_000

private const val CAPTURES = "captures"
private const val PREPARED = "prepared"
private const val RECORDINGS = "recordings"

/** A new, empty file in one of the app's scratch folders under the cache. */
private fun scratchFile(context: Context, folder: String, extension: String): File =
    File(File(context.cacheDir, folder).apply { mkdirs() }, "${UUID.randomUUID()}.$extension")

/** A file the camera app can write into, shared through the FileProvider (res/xml/file_paths.xml). */
internal fun newCaptureUri(context: Context, extension: String): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", scratchFile(context, CAPTURES, extension))

/** Removes the file behind a capture URI from [newCaptureUri], when the camera app saved nothing. */
internal fun discardCapture(context: Context, uri: Uri) {
    uri.lastPathSegment?.let { File(File(context.cacheDir, CAPTURES), it).delete() }
}

/** A new file for the in-app audio recorder. */
internal fun newRecordingFile(context: Context): File = scratchFile(context, RECORDINGS, "m4a")

/** Removes the captures, recordings and prepared files once an upload has ended, well or not. */
internal fun clearMediaScratch(context: Context) {
    listOf(CAPTURES, PREPARED, RECORDINGS).forEach { File(context.cacheDir, it).deleteRecursively() }
}

/** The MIME type of a picked or recorded file, or null when nothing says. */
internal fun contentTypeOf(context: Context, uri: Uri): String? =
    if (uri.scheme == "file") {
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(uri.lastPathSegment?.substringAfterLast('.', ""))
    } else {
        context.contentResolver.getType(uri)
    }

/**
 * Turns a picked or captured file into what a surprise uploads: a JPEG photo,
 * an H.264 video at 720p, or the audio as it is. Checks the lengths in
 * [MediaLimits]. [onProgress] reports the video's compression, from 0 to 1.
 *
 * Throws [MediaRejected] when the file does not fit, and [ExportException] or
 * an I/O error when it cannot be read.
 */
suspend fun prepareSurpriseMedia(
    context: Context,
    kind: MediaKind,
    source: Uri,
    onProgress: (Float) -> Unit,
): PreparedMedia = when (kind) {
    MediaKind.PHOTO -> preparePhoto(context, source)
    MediaKind.VIDEO -> prepareVideo(context, source, MediaLimits.VIDEO_MIN, MediaLimits.VIDEO_MAX, onProgress)
    MediaKind.AUDIO -> prepareAudio(context, source)
}

/**
 * Turns the recipient's picked or captured proof of a challenge into a JPEG
 * photo or a compressed video of at most [MediaLimits.PROOF_VIDEO_MAX].
 * Throws like [prepareSurpriseMedia].
 */
suspend fun prepareProof(context: Context, source: Uri, onProgress: (Float) -> Unit): PreparedMedia {
    val type = withContext(Dispatchers.IO) { contentTypeOf(context, source) }.orEmpty()
    return when {
        type.startsWith("image/") -> preparePhoto(context, source)
        type.startsWith("video/") -> prepareVideo(context, source, Duration.ZERO, MediaLimits.PROOF_VIDEO_MAX, onProgress)
        else -> throw MediaRejected("La prueba debe ser una foto o un vídeo.")
    }
}

/** A photo, at most [PHOTO_LONG_SIDE] pixels on its long side, turned upright, as JPEG. */
private suspend fun preparePhoto(context: Context, source: Uri): PreparedMedia = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw MediaRejected("No se pudo abrir esa foto. Prueba con otra.")
    }
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PHOTO_LONG_SIDE) sample *= 2
    val decoded = resolver.openInputStream(source)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: throw MediaRejected("No se pudo abrir esa foto. Prueba con otra.")
    val rotation = resolver.openInputStream(source)?.use { exifRotation(it) } ?: 0
    val upright = scaleAndRotate(decoded, rotation)

    val file = scratchFile(context, PREPARED, "jpg")
    file.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, PHOTO_QUALITY, it) }
    if (file.length() > MediaLimits.PHOTO_MAX_BYTES) throw MediaRejected("La foto pesa demasiado. Prueba con otra.")
    PreparedMedia(Uri.fromFile(file), "image/jpeg", "jpg")
}

private fun exifRotation(stream: InputStream): Int =
    when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

private fun scaleAndRotate(bitmap: Bitmap, rotation: Int): Bitmap {
    val scale = min(1f, PHOTO_LONG_SIDE.toFloat() / max(bitmap.width, bitmap.height))
    if (scale == 1f && rotation == 0) return bitmap
    val matrix = Matrix().apply {
        postScale(scale, scale)
        postRotate(rotation.toFloat())
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

/**
 * A video of [min] to [max], compressed to H.264 at a 720-pixel short side.
 * Shared with the challenge proof, which has no minimum.
 */
private suspend fun prepareVideo(
    context: Context,
    source: Uri,
    min: Duration,
    max: Duration,
    onProgress: (Float) -> Unit,
): PreparedMedia {
    val shortSide = withContext(Dispatchers.IO) {
        requireLength(context, source, min, max, "El vídeo")
        videoShortSide(context, source)
    }
    val file = scratchFile(context, PREPARED, "mp4")
    compressVideo(context.applicationContext, source, file, shortSide, onProgress)
    if (file.length() > MediaLimits.VIDEO_MAX_BYTES) {
        throw MediaRejected("El vídeo pesa demasiado incluso comprimido. Prueba con uno más corto.")
    }
    return PreparedMedia(Uri.fromFile(file), "video/mp4", "mp4")
}

/** An audio of [MediaLimits.AUDIO_MIN] to [MediaLimits.AUDIO_MAX], uploaded as it is. */
private suspend fun prepareAudio(context: Context, source: Uri): PreparedMedia = withContext(Dispatchers.IO) {
    val type = contentTypeOf(context, source)
    if (type == null || !type.startsWith("audio/")) throw MediaRejected("Ese archivo no es un audio.")
    requireLength(context, source, MediaLimits.AUDIO_MIN, MediaLimits.AUDIO_MAX, "El audio")
    val size = context.contentResolver.openAssetFileDescriptor(source, "r")?.use { it.length } ?: -1L
    if (size > MediaLimits.AUDIO_MAX_BYTES) {
        throw MediaRejected("El audio pesa más de ${MediaLimits.AUDIO_MAX_BYTES / (1024 * 1024)} MB.")
    }
    val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: "audio"
    PreparedMedia(source, type, extension)
}

/** Throws [MediaRejected] unless the file lasts from [min] to [max]. [noun] names it ("El vídeo"). */
private fun requireLength(context: Context, source: Uri, min: Duration, max: Duration, noun: String) {
    val length = mediaDuration(context, source)
        ?: throw MediaRejected("No se pudo saber cuánto dura ${noun.lowercase()}. Prueba con otro archivo.")
    if (length >= min && length <= max) return
    val allowed = if (min.isZero) {
        "como máximo ${max.minutesLabel()}"
    } else {
        "de ${min.toMinutes()} a ${max.minutesLabel()}"
    }
    throw MediaRejected("$noun debe durar $allowed, y este dura ${clockLabel(length)}.")
}

/** "4:07" */
internal fun clockLabel(length: Duration): String = "%d:%02d".format(length.toMinutes(), length.toSecondsPart())

/** How long a video or audio file lasts, or null when the file does not say. */
private fun mediaDuration(context: Context, source: Uri): Duration? =
    withRetriever(context, source) {
        it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let(Duration::ofMillis)
    }

private fun videoShortSide(context: Context, source: Uri): Int? =
    withRetriever(context, source) {
        val width = it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val height = it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        if (width != null && height != null) min(width, height) else null
    }

private fun <T> withRetriever(context: Context, source: Uri, read: (MediaMetadataRetriever) -> T?): T? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, source)
        read(retriever)
    } catch (e: RuntimeException) {
        null
    } finally {
        retriever.release()
    }
}

/**
 * Re-encodes [source] into [output] with Media3 Transformer. Transformer must
 * be driven from one thread with a Looper, so it runs on the main thread;
 * cancelling the coroutine cancels the export.
 */
@OptIn(UnstableApi::class)
private suspend fun compressVideo(
    context: Context,
    source: Uri,
    output: File,
    shortSide: Int?,
    onProgress: (Float) -> Unit,
) = withContext(Dispatchers.Main) {
    // Scale down only: a video already at 720p or less keeps its size.
    val effects = if (shortSide != null && shortSide > VIDEO_SHORT_SIDE) {
        Effects(emptyList(), listOf(Presentation.createForShortSide(VIDEO_SHORT_SIDE)))
    } else {
        Effects.EMPTY
    }
    val item = EditedMediaItem.Builder(MediaItem.fromUri(source)).setEffects(effects).build()
    val done = CompletableDeferred<Unit>()
    val transformer = Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .setAudioMimeType(MimeTypes.AUDIO_AAC)
        .setEncoderFactory(
            DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(VIDEO_BITRATE).build())
                .build(),
        )
        .addListener(
            object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    done.complete(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    done.completeExceptionally(exportException)
                }
            },
        )
        .build()
    transformer.start(item, output.path)
    try {
        val progress = ProgressHolder()
        while (!done.isCompleted) {
            if (transformer.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) {
                onProgress(progress.progress / 100f)
            }
            withTimeoutOrNull(500) { done.await() }
        }
        done.await()
    } catch (e: CancellationException) {
        transformer.cancel()
        throw e
    }
}
