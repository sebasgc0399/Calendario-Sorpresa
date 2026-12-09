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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.ExportException
import androidx.media3.ui.PlayerView
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.theme.Ink
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.Paper
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Duration
import kotlin.math.abs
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

/**
 * A surprise's or a proof's file, read from Storage: the photo, or a player
 * for video and audio. An audio plays on the cassette (board Abrir-Audio),
 * with [title] on its label and, on a [special] day, the label's ★; a video
 * plays in the film frame (board Abrir-Video).
 */
@Composable
internal fun RemoteMedia(media: SurpriseMedia, description: String, title: String = "", special: Boolean = false) {
    key(media.path) {
        when {
            media.contentType.startsWith("image/") -> RemotePhoto(media.path, description)
            media.contentType.startsWith("video/") -> RemoteStream(media.path, isVideo = true, description, title, special)
            else -> RemoteStream(media.path, isVideo = false, description, title, special)
        }
    }
}

/** The print's counter, «Foto 2 de 6», for [page] counted from 0; none for a single photo. */
internal fun photoCounter(page: Int, count: Int): String? = if (count > 1) "Foto ${page + 1} de $count" else null

/** The print's «desliza →» while another photo follows to the right. */
internal fun swipeHint(page: Int, count: Int): String? = if (page < count - 1) "desliza →" else null

/** The print's tilt: the one on top leans left, the next one waits leaning right (board Abrir-Fotos). */
private const val TOP_TILT = -1.5f
private const val NEXT_TILT = 3f
private const val GONE_TILT = -4f

/** The next print is a little smaller than the one on top (260 against 280 on the board). */
private const val NEXT_SCALE = 0.93f

private fun between(from: Float, to: Float, fraction: Float) = from + (to - from) * fraction

/**
 * The photos of a photo surprise as prints (board Abrir-Fotos): the one on
 * screen tilted in its white frame with «Foto N de M» and «desliza →», the
 * next one peeking at the right, and the page dots. Swipe to see the next.
 * [note], when given, shows beside [actions] under the album, as the board
 * sets the surprise's text beside «Guardar»; otherwise [actions] shows alone,
 * for the photo on screen.
 */
@Composable
internal fun PhotoAlbum(
    paths: List<String>,
    description: String,
    note: String = "",
    actions: @Composable (path: String) -> Unit = {},
) {
    if (paths.isEmpty()) return
    val pager = rememberPagerState(pageCount = { paths.size })
    val many = paths.size > 1
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pager,
            // Room on the right for the next print to peek; one print sits in the middle.
            contentPadding = if (many) PaddingValues(start = 16.dp, end = 56.dp, top = 8.dp, bottom = 12.dp) else PaddingValues(horizontal = 36.dp, vertical = 8.dp),
            key = { page -> paths[page] },
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            PhotoPrint(
                path = paths[page],
                description = "$description, ${page + 1} de ${paths.size}",
                counter = photoCounter(page, paths.size),
                hint = swipeHint(page, paths.size),
                modifier = Modifier.graphicsLayer {
                    // Read while drawing, so following the finger does not recompose the page.
                    val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                    val leaving = abs(offset)
                    rotationZ = if (offset <= 0f) between(TOP_TILT, NEXT_TILT, leaving) else between(TOP_TILT, GONE_TILT, leaving)
                    val scale = between(1f, NEXT_SCALE, leaving)
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
        if (many) PageDots(count = paths.size, current = pager.currentPage)
        val current = paths.getOrNull(pager.currentPage)
        if (note.isNotBlank()) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
                    // The first line sits level with the middle of the 44 dp button.
                    modifier = Modifier.weight(1f).padding(top = 11.dp),
                )
                current?.let { actions(it) }
            }
        } else {
            current?.let { actions(it) }
        }
    }
}

/** One print: the photo on the slot's tone inside a white frame, with its counter and hint in the wide bottom margin. */
@Composable
private fun PhotoPrint(path: String, description: String, counter: String?, hint: String?, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    // A white print, as on the board; on a dark palette its muted text needs the dark notebook's tone.
    val paper = if (palette.isDark) palette.almanac.notebook else Color.White
    Column(
        modifier
            .fillMaxWidth()
            .aspectRatio(280f / 322f)
            .shadow(10.dp, RectangleShape, ambientColor = palette.almanac.shadow, spotColor = palette.almanac.shadow)
            .background(paper)
            .padding(start = 12.dp, end = 12.dp, top = 12.dp),
    ) {
        // Every print has the same slot, so the page does not jump while photos load.
        Box(
            Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            RemotePhoto(path = path, description = description, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        // The image already says «N de M» to TalkBack.
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(start = 2.dp, end = 2.dp, bottom = 12.dp)
                .clearAndSetSemantics {},
            verticalAlignment = Alignment.Bottom,
        ) {
            val caption = MaterialTheme.typography.bodySmall.copy(lineHeight = 13.sp)
            counter?.let { Text(it, style = caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.weight(1f))
            hint?.let { Text(it, style = caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** The page dots under the prints: the current one a primary pill. */
@Composable
private fun PageDots(count: Int, current: Int) {
    val dot = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val active = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        repeat(count) { page ->
            if (page == current) {
                Box(Modifier.size(width = 18.dp, height = 6.dp).background(active, RoundedCornerShape(3.dp)))
            } else {
                Box(Modifier.size(6.dp).background(dot, CircleShape))
            }
        }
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
private fun RemoteStream(path: String, isVideo: Boolean, description: String, title: String, special: Boolean) {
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
        current != null -> StreamPlayer(current, isVideo, description, title, special)
        isVideo -> MediaStatusLine(
            if (failed) StatusMark.Problem else StatusMark.Working,
            if (failed) "No se pudo cargar el vídeo." else "Cargando el vídeo…",
        )
        else -> CassettePlaceholder(if (failed) "No se pudo cargar el audio." else "Cargando el audio…", failed)
    }
}

/**
 * One ExoPlayer per file, created once and released when it leaves the
 * screen, under the board's controls: the cassette for audio, the film frame
 * for video.
 */
@OptIn(UnstableApi::class)
@Composable
private fun StreamPlayer(url: Uri, isVideo: Boolean, description: String, title: String, special: Boolean) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
        }
    }
    val playback = remember(player) { Playback(player) }
    var aspectRatio by remember(url) { mutableFloatStateOf(16f / 9f) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            // Playing, paused, ended, an error, the length known: the controls show each.
            override fun onEvents(player: Player, events: Player.Events) {
                playback.refresh()
            }
        }
        player.addListener(listener)
        playback.refresh()
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    // While it plays, the position is read every frame: the reels and the slider follow the tape.
    LaunchedEffect(playback.isPlaying) {
        while (playback.isPlaying) {
            withFrameNanos { }
            playback.refreshPosition()
        }
    }
    if (isVideo) {
        FilmPlayer(player, playback, aspectRatio, description)
    } else {
        CassettePlayer(playback, title, special)
    }
}

/** The film frame's chip: the length until it plays, «1:24», then «0:12 / 1:24». */
internal fun videoChip(positionMs: Long, durationMs: Long, started: Boolean): String? = when {
    !started -> if (durationMs > 0) playerTime(durationMs) else null
    durationMs > 0 -> "${playerTime(positionMs)} / ${playerTime(durationMs)}"
    else -> playerTime(positionMs)
}

/** How long the film frame's controls stay after a tap while the video plays. */
private const val CONTROLS_SHOWN_MS = 3_000L

/** The picture's ground before the first frame (board Abrir-Video). */
private val FilmPoster = Brush.verticalGradient(0f to Color(0xFF6B4A3A), 0.7f to Color(0xFF3A2629))

/**
 * The video's player (board Abrir-Video): the picture in a dark film frame
 * with sprocket holes on both sides, the round play button in the middle and
 * the length in a chip. While it plays the controls hide; a tap on the picture
 * brings them back, with the slider, for a few seconds.
 */
@OptIn(UnstableApi::class)
@Composable
private fun FilmPlayer(player: Player, playback: Playback, aspectRatio: Float, description: String) {
    val palette = LocalPalette.current
    val tones = remember(palette) { cassetteTones(palette) }
    var controlsShown by remember(playback) { mutableStateOf(false) }
    var dragging by remember(playback) { mutableStateOf<Float?>(null) }
    val showsControls = playback.showsPlay || controlsShown || dragging != null
    LaunchedEffect(controlsShown, playback.isPlaying, dragging) {
        if (controlsShown && playback.isPlaying && dragging == null) {
            delay(CONTROLS_SHOWN_MS)
            controlsShown = false
        }
    }
    val shownPosition = dragging?.let { (it * playback.durationMs).toLong() } ?: playback.positionMs
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .shadow(12.dp, RectangleShape, ambientColor = tones.shadow, spotColor = tones.shadow)
                .background(tones.body)
                .drawBehind { drawSprockets(tones.label) }
                .padding(horizontal = 26.dp, vertical = 10.dp),
        ) {
            Box(
                // A portrait video keeps a box no taller than 3:4; the player fits it inside.
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio.coerceIn(0.75f, 2.4f))
                    .background(FilmPoster),
            ) {
                AndroidView(
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        }
                    },
                    update = { it.player = player },
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClickLabel = if (showsControls) "Ocultar los controles" else "Mostrar los controles",
                        ) { controlsShown = !controlsShown }
                        .semantics { contentDescription = description },
                )
                if (showsControls) {
                    PlayPauseButton(
                        showsPlay = playback.showsPlay,
                        playLabel = "Reproducir el vídeo",
                        pauseLabel = "Pausar el vídeo",
                        size = 68.dp,
                        iconSize = 26.dp,
                        onClick = {
                            controlsShown = false
                            playback.playOrPause()
                        },
                        modifier = Modifier.align(Alignment.Center),
                    )
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (playback.started && playback.durationMs > 0) {
                            PlayerSeekBar(
                                fraction = dragging ?: playbackFraction(playback.positionMs, playback.durationMs),
                                enabled = true,
                                label = "Posición del vídeo",
                                stateText = playerPositionText(shownPosition, playback.durationMs),
                                inactive = Paper.copy(alpha = 0.35f),
                                onDrag = { dragging = it },
                                onDragEnd = {
                                    dragging?.let(playback::seekTo)
                                    dragging = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        videoChip(shownPosition, playback.durationMs, playback.started)?.let { chip ->
                            // Over the picture, the board's fixed ink and paper, whatever the palette.
                            Text(
                                chip,
                                style = playerClockStyle(),
                                color = Paper,
                                modifier = Modifier
                                    .background(Ink.copy(alpha = 0.75f), RoundedCornerShape(3.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .clearAndSetSemantics {},
                            )
                        }
                    }
                }
            }
        }
        if (playback.failed) {
            MediaStatusLine(
                StatusMark.Problem,
                "No se pudo cargar el vídeo.",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** The film's sprocket holes: 8 dp squares every 20 dp, 9 dp in from each side. */
private fun DrawScope.drawSprockets(color: Color) {
    val hole = Size(8.dp.toPx(), 8.dp.toPx())
    val pitch = 20.dp.toPx()
    val bottom = size.height - 10.dp.toPx()
    for (x in listOf(9.dp.toPx(), size.width - 9.dp.toPx() - hole.width)) {
        var y = 10.dp.toPx()
        while (y + hole.height <= bottom) {
            drawRect(color, Offset(x, y), hole)
            y += pitch
        }
    }
}

/** What a media line shows beside its text (boards Abrir-Video, Abrir-Fotos): working, done or a problem. */
internal enum class StatusMark { Working, Done, Problem }

/**
 * A media status line as the boards draw it: a spinner while loading or
 * saving, the pencil check once done, the circled «!» on a problem.
 */
@Composable
internal fun MediaStatusLine(mark: StatusMark, text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val markModifier = Modifier.size(22.dp).clearAndSetSemantics {}
        when (mark) {
            StatusMark.Working -> CircularProgressIndicator(
                modifier = markModifier.padding(1.5.dp),
                color = scheme.onSurfaceVariant,
                strokeWidth = 2.4.dp,
                trackColor = scheme.onSurfaceVariant.copy(alpha = 0.3f),
            )
            StatusMark.Done -> Icon(painterResource(R.drawable.armar_check), contentDescription = null, modifier = markModifier, tint = scheme.primary)
            StatusMark.Problem -> Icon(painterResource(R.drawable.armar_alert), contentDescription = null, modifier = markModifier, tint = scheme.error)
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = when (mark) {
                StatusMark.Working -> scheme.onSurfaceVariant
                StatusMark.Done -> scheme.onSurface
                StatusMark.Problem -> scheme.error
            },
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
