package com.calendariosorpresas.app.surprises

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.ExportException
import androidx.media3.ui.PlayerView
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Duration
import kotlin.math.max

/** Where a pick-and-upload stands, for the line under the buttons. */
internal sealed interface MediaWork {
    data object Idle : MediaWork

    /** [progress] is the video's compression, from 0 to 1; null while it is unknown. */
    data class Preparing(val progress: Float?) : MediaWork
    data class Uploading(val progress: Float) : MediaWork
    data object Done : MediaWork
    data class Failed(val message: String) : MediaWork

    val isBusy: Boolean get() = this is Preparing || this is Uploading
}

/**
 * Prepares a picked file and uploads it, reporting each step to [report].
 * Every failure ends in [MediaWork.Failed] with a message for the user;
 * [storageDenied] is the one for a Storage rules denial, which means something
 * different for the builder's file and the recipient's proof. The captures,
 * recordings and prepared files are removed at the end, whatever happened:
 * after a failure the user picks the file again.
 */
internal suspend fun prepareAndUpload(
    context: Context,
    storageDenied: String,
    report: (MediaWork) -> Unit,
    prepare: suspend (onProgress: (Float) -> Unit) -> PreparedMedia,
    upload: suspend (file: PreparedMedia, onProgress: (Float) -> Unit) -> Unit,
) {
    report(MediaWork.Preparing(null))
    try {
        val file = prepare { report(MediaWork.Preparing(it)) }
        report(MediaWork.Uploading(0f))
        upload(file) { report(MediaWork.Uploading(it)) }
        report(MediaWork.Done)
    } catch (e: CancellationException) {
        throw e
    } catch (e: MediaRejected) {
        report(MediaWork.Failed(e.message ?: "Ese archivo no sirve. Prueba con otro."))
    } catch (e: Exception) {
        Log.w("MediaWork", "Could not prepare or upload a file", e)
        report(MediaWork.Failed(failureMessage(e, storageDenied)))
    } finally {
        clearMediaScratch(context)
    }
}

private fun failureMessage(e: Exception, storageDenied: String): String = when {
    e is ExportException -> "No se pudo preparar el vídeo. Prueba con otro."
    // Only the builder's surprise writes Firestore here, and the rules refuse it once seen.
    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        "Ya no se puede cambiar: ya vio la sorpresa."
    e is StorageException && e.errorCode == StorageException.ERROR_NOT_AUTHORIZED -> storageDenied
    else -> "No se pudo subir el archivo. Revisa tu conexión e inténtalo de nuevo."
}

/** The line that says how a pick-and-upload is going. */
@Composable
internal fun MediaWorkStatus(work: MediaWork, doneText: String) {
    val announce = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (work) {
        MediaWork.Idle -> Unit
        is MediaWork.Preparing -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val progress = work.progress
            if (progress == null) {
                Text("Preparando el archivo…", modifier = announce)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                Text("Comprimiendo el vídeo: ${(progress * 100).toInt()} %", modifier = announce)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            Text("No cierres esta ventana hasta que termine.", style = MaterialTheme.typography.bodySmall)
        }
        is MediaWork.Uploading -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Subiendo: ${(work.progress * 100).toInt()} %", modifier = announce)
            LinearProgressIndicator(progress = { work.progress }, modifier = Modifier.fillMaxWidth())
            Text("No cierres esta ventana hasta que termine.", style = MaterialTheme.typography.bodySmall)
        }
        MediaWork.Done -> Text(doneText, modifier = announce)
        is MediaWork.Failed -> Text(work.message, color = MaterialTheme.colorScheme.error, modifier = announce)
    }
}

/** The camera app's video capture, told to stop at [max]. */
private class CaptureVideoUpTo(private val max: Duration) : ActivityResultContracts.CaptureVideo() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input).putExtra(MediaStore.EXTRA_DURATION_LIMIT, max.seconds.toInt())
}

/**
 * The buttons that get files: the system photo picker, the camera app, the
 * in-app audio recorder or a file picker, depending on [kinds]. [videoMax]
 * stops the camera app's recording. With [maxPhotos] over 1 and only photos
 * wanted, the gallery picks up to that many at once; [onPicked] always gets at
 * least one file.
 */
@Composable
internal fun MediaSources(
    kinds: Set<MediaKind>,
    enabled: Boolean,
    videoMax: Duration,
    maxPhotos: Int = 1,
    onPicked: (List<Uri>) -> Unit,
) {
    val context = LocalContext.current
    var pendingCapture by rememberSaveable { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    val onCaptured: (Boolean) -> Unit = { saved ->
        val uri = pendingCapture?.let(Uri::parse)
        pendingCapture = null
        if (uri != null) {
            // A cancelled capture leaves an empty file behind.
            if (saved) onPicked(listOf(uri)) else discardCapture(context, uri)
        }
    }
    val pickVisual = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { onPicked(listOf(it)) } }
    // The contract refuses a maximum under 2; with room for one photo the single picker runs instead.
    val pickPhotos = rememberLauncherForActivityResult(remember(maxPhotos) { PickMultipleVisualMedia(maxPhotos.coerceAtLeast(2)) }) { uris ->
        if (uris.isNotEmpty()) onPicked(uris.take(maxPhotos))
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture(), onCaptured)
    val captureVideo = rememberLauncherForActivityResult(remember(videoMax) { CaptureVideoUpTo(videoMax) }, onCaptured)
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { onPicked(listOf(it)) } }

    fun capture(extension: String, launcher: ActivityResultLauncher<Uri>) {
        val uri = newCaptureUri(context, extension)
        pendingCapture = uri.toString()
        problem = null
        try {
            launcher.launch(uri)
        } catch (e: ActivityNotFoundException) {
            pendingCapture = null
            discardCapture(context, uri)
            problem = "No hay una app de cámara en este teléfono."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val wantsPhoto = MediaKind.PHOTO in kinds
        val wantsVideo = MediaKind.VIDEO in kinds
        if (wantsPhoto || wantsVideo) {
            val visualType = when {
                wantsPhoto && wantsVideo -> PickVisualMedia.ImageAndVideo
                wantsPhoto -> PickVisualMedia.ImageOnly
                else -> PickVisualMedia.VideoOnly
            }
            val manyPhotos = wantsPhoto && !wantsVideo && maxPhotos > 1
            OutlinedButton(
                enabled = enabled,
                onClick = {
                    val request = PickVisualMediaRequest(visualType)
                    if (manyPhotos) pickPhotos.launch(request) else pickVisual.launch(request)
                },
            ) {
                Text(if (manyPhotos) "Elegir fotos de la galería" else "Elegir de la galería")
            }
        }
        if (wantsPhoto) {
            OutlinedButton(enabled = enabled, onClick = { capture("jpg", takePicture) }) { Text("Tomar una foto") }
        }
        if (wantsVideo) {
            OutlinedButton(enabled = enabled, onClick = { capture("mp4", captureVideo) }) { Text("Grabar un vídeo") }
        }
        if (MediaKind.AUDIO in kinds) {
            AudioRecorderPanel(enabled = enabled, onRecorded = { onPicked(listOf(it)) })
            OutlinedButton(enabled = enabled, onClick = { pickAudio.launch("audio/*") }) {
                Text("Elegir un archivo de audio")
            }
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

/**
 * Records an audio in the app, up to [MediaLimits.AUDIO_MAX]; the recorder
 * stops by itself there. A recording shorter than the minimum is refused when
 * it is prepared, with the length it had.
 */
@Composable
private fun AudioRecorderPanel(enabled: Boolean, onRecorded: (Uri) -> Unit) {
    val context = LocalContext.current
    val recorder = remember { AudioRecorder(context) }
    var startedAt by remember { mutableStateOf<Long?>(null) }
    var elapsed by remember { mutableStateOf(Duration.ZERO) }
    var problem by remember { mutableStateOf<String?>(null) }
    DisposableEffect(recorder) { onDispose { recorder.discard() } }
    LaunchedEffect(startedAt) {
        val start = startedAt ?: return@LaunchedEffect
        while (true) {
            elapsed = Duration.ofMillis(SystemClock.elapsedRealtime() - start)
            delay(500)
        }
    }

    fun finish() {
        val file = recorder.stop()
        startedAt = null
        if (file != null) onRecorded(Uri.fromFile(file)) else problem = "No se grabó nada. Inténtalo de nuevo."
    }

    fun begin() {
        problem = null
        try {
            recorder.start(MediaLimits.AUDIO_MAX) { finish() }
            elapsed = Duration.ZERO
            startedAt = SystemClock.elapsedRealtime()
        } catch (e: Exception) {
            Log.w("AudioRecorderPanel", "Could not start recording", e)
            problem = "No se pudo empezar a grabar."
        }
    }

    val askMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else problem = "Para grabar, la app necesita usar el micrófono."
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (startedAt == null) {
            OutlinedButton(
                enabled = enabled,
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) begin() else askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                },
            ) { Text("Grabar audio") }
        } else {
            Text(
                "Grabando: ${clockLabel(elapsed)} de ${clockLabel(MediaLimits.AUDIO_MAX)}",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (elapsed < MediaLimits.AUDIO_MIN) {
                Text(
                    "Debe durar al menos ${MediaLimits.AUDIO_MIN.minutesLabel()}.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            OutlinedButton(onClick = { finish() }) { Text("Detener") }
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

/** A surprise's or a proof's file, read from Storage: the photo, or a player for video and audio. */
@Composable
internal fun RemoteMedia(media: SurpriseMedia, description: String) {
    key(media.path) {
        when {
            media.contentType.startsWith("image/") -> RemotePhoto(media.path, description)
            media.contentType.startsWith("video/") -> RemoteStream(media.path, isVideo = true)
            else -> RemoteStream(media.path, isVideo = false)
        }
    }
}

/**
 * The photos of a photo surprise, one page each: swipe to see the next.
 * [actions] shows under the album, for the photo on screen.
 */
@Composable
internal fun PhotoAlbum(paths: List<String>, description: String, actions: @Composable (path: String) -> Unit = {}) {
    if (paths.isEmpty()) return
    val pager = rememberPagerState(pageCount = { paths.size })
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalPager(
            state = pager,
            pageSpacing = 8.dp,
            key = { page -> paths[page] },
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            // Every page has the same square box, so the dialog does not jump while photos load.
            Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                RemotePhoto(
                    path = paths[page],
                    description = "$description, ${page + 1} de ${paths.size}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        if (paths.size > 1) {
            Text(
                "${pager.currentPage + 1} de ${paths.size}: desliza para ver las demás.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        paths.getOrNull(pager.currentPage)?.let { actions(it) }
    }
}

@Composable
private fun RemotePhoto(
    path: String,
    description: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    contentScale: ContentScale = ContentScale.FillWidth,
) {
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(path) {
        try {
            val bytes = downloadPhoto(path)
            photo = withContext(Dispatchers.Default) { decodeForDisplay(bytes) }?.asImageBitmap()
            failed = photo == null
        } catch (e: StorageException) {
            Log.w("RemotePhoto", "Could not download $path", e)
            failed = true
        }
    }
    val current = photo
    when {
        current != null -> Image(
            bitmap = current,
            contentDescription = description,
            contentScale = contentScale,
            modifier = modifier,
        )
        failed -> Text("No se pudo cargar la foto.")
        else -> Text("Cargando la foto…")
    }
}

/** Decodes a photo no larger than the screen needs. */
private fun decodeForDisplay(bytes: ByteArray, maxSide: Int = 1440): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

@Composable
private fun RemoteStream(path: String, isVideo: Boolean) {
    var url by remember { mutableStateOf<Uri?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(path) {
        try {
            url = streamUrl(path)
        } catch (e: StorageException) {
            Log.w("RemoteStream", "Could not get a URL for $path", e)
            failed = true
        }
    }
    val current = url
    when {
        current != null -> StreamPlayer(current, isVideo)
        failed -> Text(if (isVideo) "No se pudo cargar el vídeo." else "No se pudo cargar el audio.")
        else -> Text(if (isVideo) "Cargando el vídeo…" else "Cargando el audio…")
    }
}

/** ExoPlayer with its standard controls. For audio the controls stay on screen. */
@OptIn(UnstableApi::class)
@Composable
private fun StreamPlayer(url: Uri, isVideo: Boolean) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
        }
    }
    var aspectRatio by remember(url) { mutableFloatStateOf(16f / 9f) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                if (!isVideo) {
                    controllerShowTimeoutMs = 0
                    controllerHideOnTouch = false
                }
            }
        },
        update = { it.player = player },
        modifier = if (isVideo) {
            // A portrait video keeps a box no taller than 3:4; the player fits it inside.
            Modifier.fillMaxWidth().aspectRatio(aspectRatio.coerceIn(0.75f, 2.4f))
        } else {
            Modifier.fillMaxWidth().height(120.dp)
        },
    )
}
