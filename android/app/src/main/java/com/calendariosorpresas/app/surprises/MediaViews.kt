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
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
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
import com.calendariosorpresas.app.sound.MediaPlaying
import com.calendariosorpresas.app.ui.AppButtonSize
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.outlinedButtonTextStyle
import com.calendariosorpresas.app.ui.secondaryLook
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
import kotlin.math.ceil
import kotlin.math.max

/** Where a pick-and-upload stands, for the line under the buttons, or that a photo is being taken out. */
internal sealed interface MediaWork {
    data object Idle : MediaWork

    /** [progress] is the video's compression, from 0 to 1; null while it is unknown. */
    data class Preparing(val progress: Float?) : MediaWork
    data class Uploading(val progress: Float) : MediaWork
    data object Done : MediaWork
    data class Failed(val message: String) : MediaWork

    /** A photo going out of the builder's album: busy, so nothing else changes the list meanwhile, and silent. */
    data object Removing : MediaWork

    val isBusy: Boolean get() = this is Preparing || this is Uploading || this == Removing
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
        // Only the builder's album takes a photo out, and no board says anything meanwhile.
        MediaWork.Idle, MediaWork.Removing -> Unit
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
        is MediaWork.Failed -> EditorStatus(work.message, failed = true)
    }
}

/** The camera app's video capture, told to stop at [max]. */
private class CaptureVideoUpTo(private val max: Duration) : ActivityResultContracts.CaptureVideo() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input).putExtra(MediaStore.EXTRA_DURATION_LIMIT, max.seconds.toInt())
}

/** One of the buttons that get a photo or a video. */
internal enum class VisualSource(@DrawableRes val icon: Int) {
    Gallery(R.drawable.media_gallery),
    Photo(R.drawable.media_camera),
    Video(R.drawable.media_video_camera),
}

/** The buttons [kinds] asks for, in the boards' order: the gallery, the camera's photo, then its video. */
internal fun visualSources(kinds: Set<MediaKind>): List<VisualSource> {
    val wantsPhoto = MediaKind.PHOTO in kinds
    val wantsVideo = MediaKind.VIDEO in kinds
    return listOfNotNull(
        VisualSource.Gallery.takeIf { wantsPhoto || wantsVideo },
        VisualSource.Photo.takeIf { wantsPhoto },
        VisualSource.Video.takeIf { wantsVideo },
    )
}

/** Whether the gallery picks several photos at once: only photos wanted, with room for more than one. */
internal fun galleryPicksMany(kinds: Set<MediaKind>, maxPhotos: Int): Boolean =
    MediaKind.PHOTO in kinds && MediaKind.VIDEO !in kinds && maxPhotos > 1

/** A source button's words. */
internal fun visualSourceLabel(source: VisualSource, manyPhotos: Boolean): String = when (source) {
    VisualSource.Gallery -> if (manyPhotos) "Elegir fotos de la galería" else "Elegir de la galería"
    VisualSource.Photo -> "Tomar una foto"
    VisualSource.Video -> "Grabar un vídeo"
}

/** How the photo and video buttons are drawn. */
internal enum class SourceStyle {
    /** The recipient's proof (board Abrir-Reto): tiles side by side, the icon over the label. */
    Tiles,

    /** The builder's photo and video days (board Armar-Fotos): buttons side by side, the icon beside the label. */
    Inline,
}

/** The buttons' arrangement: [columns] side by side, drawn as tiles when [tiles], else with the icon beside the label. */
internal data class SourceLayout(val columns: Int, val tiles: Boolean)

/** The gap between the buttons side by side, on both boards; stacked, they keep the set's 12 dp. */
private const val SOURCE_GAP_DP = 10f

/** A tile's width besides its label: its 1 dp lines and 6 dp padding on each side. */
private val TILE_FIXED_DP = 2 * (AppButtonSize.Line.value + TILE_PADDING_DP)

/** An inline button's width besides its label: lines, the set's padding, the icon and its gap. */
private val INLINE_FIXED_DP =
    2 * (AppButtonSize.Line.value + AppButtonSize.FullPadding.value) + AppButtonSize.Icon.value + AppButtonSize.IconGap.value

private const val TILE_PADDING_DP = 6f

/** The most lines a tile's label may take under its icon (UX). */
private const val TILE_MAX_LINES = 2

/** The width a tile's label gets when [count] tiles share [widthDp] side by side. */
internal fun tileLabelWidthDp(count: Int, widthDp: Float): Float =
    (widthDp - (count - 1) * SOURCE_GAP_DP) / count - TILE_FIXED_DP

/**
 * The parts of a [label] that must stay on one line: an inline button's whole
 * label, a tile's every word (a tile puts its words under its icon, line by
 * line, but never breaks one).
 */
internal fun sourceLabelPieces(style: SourceStyle, label: String): List<String> = when (style) {
    SourceStyle.Tiles -> label.split(' ').filter { it.isNotEmpty() }
    SourceStyle.Inline -> listOf(label)
}

/**
 * How buttons of [style] fit [widthDp], given each button's widest
 * [sourceLabelPieces] as measured at the current font ([labelWidthsDp], one
 * per button): all side by side when every one fits its equal share, else one
 * under the other across the whole width, with the icon beside the label.
 * A button's label never wraps (UX rule 6), so this is measured, never guessed.
 */
internal fun sourceLayout(
    style: SourceStyle,
    labelWidthsDp: List<Float>,
    widthDp: Float,
    tileLineCounts: List<Int> = emptyList(),
): SourceLayout {
    val count = labelWidthsDp.size
    val fixed = when (style) {
        SourceStyle.Tiles -> TILE_FIXED_DP
        SourceStyle.Inline -> INLINE_FIXED_DP
    }
    val share = (widthDp - (count - 1) * SOURCE_GAP_DP) / count
    // A tile's words may wrap under its icon like an app icon's label, but on two lines at most (UX).
    val linesFit = style != SourceStyle.Tiles || tileLineCounts.all { it <= TILE_MAX_LINES }
    val sideBySide = count > 1 && linesFit && labelWidthsDp.all { fixed + it <= share }
    return if (sideBySide) SourceLayout(columns = count, tiles = style == SourceStyle.Tiles) else SourceLayout(columns = 1, tiles = false)
}

/**
 * The buttons that get files: the system photo picker, the camera app, the
 * in-app audio recorder or a file picker, depending on [kinds]. [videoMax]
 * stops the camera app's recording. With [maxPhotos] over 1 and only photos
 * wanted, the gallery picks up to that many at once; [onPicked] always gets at
 * least one file. The photo and video buttons are drawn in [style]: the
 * proof's tiles unless a caller asks for the builder's buttons.
 */
@Composable
internal fun MediaSources(
    kinds: Set<MediaKind>,
    enabled: Boolean,
    videoMax: Duration,
    maxPhotos: Int = 1,
    style: SourceStyle = SourceStyle.Tiles,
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val sources = visualSources(kinds)
        if (sources.isNotEmpty()) {
            val wantsPhoto = MediaKind.PHOTO in kinds
            val wantsVideo = MediaKind.VIDEO in kinds
            val visualType = when {
                wantsPhoto && wantsVideo -> PickVisualMedia.ImageAndVideo
                wantsPhoto -> PickVisualMedia.ImageOnly
                else -> PickVisualMedia.VideoOnly
            }
            val manyPhotos = galleryPicksMany(kinds, maxPhotos)
            SourceButtons(sources, style, enabled, manyPhotos) { source ->
                when (source) {
                    VisualSource.Gallery -> {
                        val request = PickVisualMediaRequest(visualType)
                        if (manyPhotos) pickPhotos.launch(request) else pickVisual.launch(request)
                    }
                    VisualSource.Photo -> capture("jpg", takePicture)
                    VisualSource.Video -> capture("mp4", captureVideo)
                }
            }
        }
        if (MediaKind.AUDIO in kinds) {
            // Only the builder's audio day asks for audio (board Armar-Especial).
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AudioRecorderPanel(enabled = enabled, onRecorded = { onPicked(listOf(it)) })
                SecondaryButton(
                    text = "Elegir un archivo de audio",
                    onClick = { pickAudio.launch("audio/*") },
                    enabled = enabled,
                    icon = R.drawable.armar_audio_file,
                )
            }
        }
        problem?.let { EditorStatus(it, failed = true) }
    }
}

/**
 * The photo and video buttons, side by side or one under the other as
 * [sourceLayout] decides for the width and the font size. Side by side they
 * share the tallest one's height, so a label that wraps does not leave them
 * uneven.
 */
@Composable
private fun SourceButtons(
    sources: List<VisualSource>,
    style: SourceStyle,
    enabled: Boolean,
    manyPhotos: Boolean,
    onClick: (VisualSource) -> Unit,
) {
    // Each label measured at the current font (Android 14's nonlinear scaling included), never estimated.
    val labelStyle = outlinedButtonTextStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labels = sources.map { visualSourceLabel(it, manyPhotos) }
    val labelWidths = remember(labels, style, labelStyle, density) {
        labels.map { label ->
            sourceLabelPieces(style, label).maxOfOrNull { piece ->
                val px = measurer.measure(piece, labelStyle, softWrap = false, maxLines = 1, density = density).size.width
                with(density) { ceil(px.toFloat()).toDp().value }
            } ?: 0f
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // How many lines each tile's label takes at the width a tile would get here.
        val tileLines = if (style == SourceStyle.Tiles && labels.size > 1) {
            val labelPx = with(density) { tileLabelWidthDp(labels.size, maxWidth.value).dp.roundToPx() }.coerceAtLeast(1)
            labels.map { label ->
                measurer.measure(label, labelStyle, constraints = Constraints(maxWidth = labelPx), density = density).lineCount
            }
        } else {
            emptyList()
        }
        val layout = sourceLayout(style, labelWidths, maxWidth.value, tileLines)
        if (layout.columns > 1) {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(SOURCE_GAP_DP.dp),
            ) {
                sources.forEach { source ->
                    SourceButton(
                        source,
                        visualSourceLabel(source, manyPhotos),
                        tile = layout.tiles,
                        enabled = enabled,
                        onClick = { onClick(source) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.StackedButtons)) {
                sources.forEach { source ->
                    SourceButton(
                        source,
                        visualSourceLabel(source, manyPhotos),
                        tile = false,
                        enabled = enabled,
                        onClick = { onClick(source) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * One photo or video button, a Secondary with its icon: a [tile] 84 high with
 * the icon over the label (board Abrir-Reto), drawn with the Secondary's line,
 * shape and words, or the set's full-width Secondary with the icon beside the
 * label (board Armar-Fotos). Either grows when its label wraps at a large
 * font; TalkBack reads the label as a button.
 */
@Composable
private fun SourceButton(
    source: VisualSource,
    label: String,
    tile: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!tile) {
        SecondaryButton(text = label, onClick = onClick, modifier = modifier, enabled = enabled, icon = source.icon)
    } else {
        val look = secondaryLook(MaterialTheme.colorScheme, enabled)
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            border = look.line,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = look.content,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = look.content,
            ),
            contentPadding = PaddingValues(horizontal = TILE_PADDING_DP.dp, vertical = 10.dp),
            modifier = modifier.heightIn(min = 84.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(painterResource(source.icon), contentDescription = null, modifier = Modifier.size(26.dp))
                Text(label, style = outlinedButtonTextStyle(), textAlign = TextAlign.Center)
            }
        }
    }
}

/** The recorder's clock, «Grabando: 3:12 de 15:00». */
internal fun recordingLabel(elapsed: Duration, max: Duration): String = "Grabando: ${clockLabel(elapsed)} de ${clockLabel(max)}"

/** How far [elapsed] is toward [max], from 0 to 1, for the recorder's bar and its minimum's mark. */
internal fun recordingFraction(elapsed: Duration, max: Duration): Float =
    if (max.isZero || max.isNegative) 0f else (elapsed.toMillis().toFloat() / max.toMillis()).coerceIn(0f, 1f)

/** «Debe durar al menos 5 minutos.», until the recording reaches [min]. */
internal fun recordingMinimumHint(elapsed: Duration, min: Duration): String? =
    if (elapsed < min) "Debe durar al menos ${min.minutesLabel()}." else null

private val RecorderShape = RoundedCornerShape(6.dp)

/**
 * Records an audio in the app, up to [MediaLimits.AUDIO_MAX]; the recorder
 * stops by itself there. A recording shorter than the minimum is refused when
 * it is prepared, with the length it had. While it records, the board's
 * panel (Armar-Especial): the red light and the clock, the bar with the
 * minimum's mark, the minimum while it is not reached, and «Detener».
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

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (startedAt == null) {
            SecondaryButton(
                text = "Grabar audio",
                enabled = enabled,
                icon = R.drawable.media_record,
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) begin() else askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                },
            )
        } else {
            RecordingPanel(elapsed, onStop = { finish() })
        }
        problem?.let { EditorStatus(it, failed = true) }
    }
}

/** The board's recording panel (Armar-Especial), on the notebook's paper inside a primary border. */
@Composable
private fun RecordingPanel(elapsed: Duration, onStop: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(palette.almanac.notebook, RecorderShape)
            .border(1.dp, scheme.primary.copy(alpha = 0.35f), RecorderShape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // The red light with its soft halo; drawing only.
            Canvas(Modifier.size(10.dp)) {
                drawCircle(scheme.primary.copy(alpha = 0.15f), radius = 9.dp.toPx())
                drawCircle(scheme.primary)
            }
            Text(
                recordingLabel(elapsed, MediaLimits.AUDIO_MAX),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurface,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        RecordingBar(
            fraction = recordingFraction(elapsed, MediaLimits.AUDIO_MAX),
            minimum = recordingFraction(MediaLimits.AUDIO_MIN, MediaLimits.AUDIO_MAX),
            // The bar sits 12 under the clock; its minimum's mark reaches 4 above and below it.
            modifier = Modifier.padding(top = 8.dp),
        )
        recordingMinimumHint(elapsed, MediaLimits.AUDIO_MIN)?.let { hint ->
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        SecondaryButton(
            text = "Detener",
            onClick = onStop,
            compact = true,
            icon = R.drawable.media_stop,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/**
 * The recording's bar: 6 high, primary as far as it has recorded on a faint
 * track, with an ink mark at the [minimum]. Drawing only: the clock says it.
 */
@Composable
private fun RecordingBar(fraction: Float, minimum: Float, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val track = LocalPalette.current.muted.copy(alpha = 0.2f)
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val bar = 6.dp.toPx()
        val top = (size.height - bar) / 2
        val corner = CornerRadius(bar / 2)
        drawRoundRect(track, Offset(0f, top), Size(size.width, bar), corner)
        if (fraction > 0f) drawRoundRect(primary, Offset(0f, top), Size(size.width * fraction, bar), corner)
        val mark = 2.dp.toPx()
        drawRect(ink, Offset((size.width * minimum - mark / 2).coerceIn(0f, size.width - mark), 0f), Size(mark, size.height))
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
                    style = MaterialTheme.typography.bodyLarge,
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

/** What one slot of the builder's photo grid shows (board Armar-Fotos). */
internal sealed interface ThumbnailSlot {
    /** The album's photo at [index]. */
    data class Photo(val index: Int) : ThumbnailSlot

    /** The photo going up. */
    data object Upload : ThumbnailSlot

    /** A dashed slot where another photo fits; [rank] counts from the first of them. */
    data class Room(val rank: Int) : ThumbnailSlot
}

/** The photo of a batch going up: the [number]th of [total]; [progress] once it uploads, null while it is prepared. */
internal data class PhotoUpload(val number: Int, val total: Int, val progress: Float?)

/** The grid's gap (board Armar-Fotos) and the smallest thumbnail that still shows its photo. */
private const val THUMB_GAP_DP = 10f
private const val THUMB_MIN_DP = 72f

/** A thumbnail's picture is decoded this small: fifteen full-size photos at once would weigh too much. */
private const val THUMB_MAX_SIDE = 480

/** How many thumbnails fit in a row [widthDp] wide: the board's four on a phone, and never fewer than two. */
internal fun thumbnailColumns(widthDp: Float): Int =
    ((widthDp + THUMB_GAP_DP) / (THUMB_MIN_DP + THUMB_GAP_DP)).toInt().coerceAtLeast(2)

/**
 * The grid's slots: the [photos], the one [uploading] in the next slot, then
 * dashed slots to the end of the row (a whole row when the last one is full),
 * and never more than [max] slots in all.
 */
internal fun thumbnailSlots(photos: Int, uploading: Boolean, columns: Int, max: Int): List<ThumbnailSlot> {
    val upload = uploading && photos < max
    val taken = photos + if (upload) 1 else 0
    val rooms = minOf(columns - taken % columns, max - taken).coerceAtLeast(0)
    return List(photos) { ThumbnailSlot.Photo(it) } +
        (if (upload) listOf(ThumbnailSlot.Upload) else emptyList()) +
        List(rooms) { ThumbnailSlot.Room(it) }
}

private val RoomAlphas = floatArrayOf(0.45f, 0.3f, 0.18f)

/** The dashed slots fade away from the last photo: the board's three, then fainter. */
internal fun roomAlpha(rank: Int): Float = RoomAlphas.getOrElse(rank) { 0.1f }

/**
 * Whether the grid is the board's named list for TalkBack: only with [items] in
 * it (the photos, and the upload when it speaks in its slot). With none, the
 * dashed slots are drawing only, and an empty list would be a stop of its own.
 */
internal fun thumbnailListNamed(items: Int): Boolean = items > 0

/** The upload slot's words: «Foto 2 de 3» in a batch, then «Subiendo: 64 %» or that it is being prepared. */
internal fun uploadSlotLines(upload: PhotoUpload): List<String> = listOfNotNull(
    if (upload.total > 1) "Foto ${upload.number} de ${upload.total}" else null,
    // The no-break space keeps «%» beside its number in the narrow slot.
    upload.progress?.let { "Subiendo: ${(it * 100).toInt()} %" } ?: "Preparando el archivo…",
)

/**
 * The upload slot's [lines] as they sit in its cell, [width] by [height]
 * inside its frame and padding, [gap] apart: each line wrapped only at its
 * spaces (the no-break space keeps «64 %» one word), its rows joined by a
 * line break. Null when they don't fit: a word wider than the cell would
 * break, or rows past its height would be cut. [measure] gives a text's size
 * as drawn at the current font size; the last line, how far it is, is drawn
 * lighter than the count before it ([progress]).
 */
internal fun uploadSlotRows(
    lines: List<String>,
    width: Int,
    height: Int,
    gap: Int,
    measure: (text: String, progress: Boolean) -> IntSize,
): List<String>? {
    var used = 0
    val wrapped = lines.mapIndexed { index, line ->
        val progress = index == lines.lastIndex
        val rows = mutableListOf<String>()
        for (word in line.split(' ').filter(String::isNotEmpty)) {
            if (measure(word, progress).width > width) return null
            val longer = rows.lastOrNull()?.let { "$it $word" }
            if (longer != null && measure(longer, progress).width <= width) rows[rows.lastIndex] = longer else rows += word
        }
        val text = rows.joinToString("\n")
        used += measure(text, progress).height + if (index > 0) gap else 0
        text
    }
    return wrapped.takeIf { used <= height }
}

/**
 * What [upload]'s slot says in its cell ([uploadSlotRows]), or null when its
 * words go under the grid. A batch decides once, by the widest words it can
 * show (its last photo's count, «Preparando el archivo…» and «Subiendo: 100 %»),
 * so they don't jump between the cell and the line as the count grows or as
 * each photo goes from being prepared to going up.
 */
internal fun uploadWordsInCell(
    upload: PhotoUpload,
    width: Int,
    height: Int,
    gap: Int,
    measure: (text: String, progress: Boolean) -> IntSize,
): List<String>? {
    val widest = listOf(PhotoUpload(upload.total, upload.total, null), PhotoUpload(upload.total, upload.total, 1f))
    val batchFits = widest.all { uploadSlotRows(uploadSlotLines(it), width, height, gap, measure) != null }
    return if (batchFits) uploadSlotRows(uploadSlotLines(upload), width, height, gap, measure) else null
}

/** A thumbnail's white frame (board Armar-Fotos). */
private val ThumbFrame = 4.dp

/** The upload slot's words: inside its frame, 4 dp from the sides and 6 dp from the top and bottom, lines 4 dp apart. */
private val UploadWordsSide = 4.dp
private val UploadWordsEnd = 6.dp
private val UploadWordsGap = 4.dp

/** The side of a grid cell, in pixels, when [columns] of them and their [gap]s share [width]. */
private fun thumbnailCell(width: Int, columns: Int, gap: Int): Int = ((width - gap * (columns - 1)) / columns).coerceAtLeast(0)

/**
 * The builder's photos as a grid of thumbnails (board Armar-Fotos): each one
 * in a white frame with its round button that takes it out ([onRemove], while
 * [removeEnabled]); the [upload] in the next slot, with its count and
 * progress when they fit there at the current font size ([uploadWordsInCell])
 * and else only its bar, the words then going under the grid; while it goes
 * up, «No cierres esta ventana…» under the grid; dashed slots where more fit,
 * up to [max]. TalkBack names the grid [listName], a list of the photos and
 * the upload, as the board names it; each photo says [description] and which
 * one it is.
 */
@Composable
internal fun PhotoThumbnails(
    paths: List<String>,
    listName: String,
    description: String,
    upload: PhotoUpload?,
    removeEnabled: Boolean,
    max: Int,
    modifier: Modifier = Modifier,
    onRemove: (path: String) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val countStyle = uploadWordsStyle(progress = false)
    val progressStyle = uploadWordsStyle(progress = true)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = thumbnailColumns(maxWidth.value)
        val density = LocalDensity.current
        // Measured as the slot lays them out: its cell, less the frame and the words' padding on each side.
        val inCell = upload?.let {
            val cell = thumbnailCell(constraints.maxWidth, columns, with(density) { THUMB_GAP_DP.dp.roundToPx() })
            val width = cell - 2 * with(density) { ThumbFrame.roundToPx() + UploadWordsSide.roundToPx() }
            val height = cell - 2 * with(density) { ThumbFrame.roundToPx() + UploadWordsEnd.roundToPx() }
            val gap = with(density) { UploadWordsGap.roundToPx() }
            remember(uploadSlotLines(it), it.total, width, height, gap, measurer, countStyle, progressStyle) {
                uploadWordsInCell(it, width, height, gap) { text, progress ->
                    measurer.measure(text, if (progress) progressStyle else countStyle, softWrap = false).size
                }
            }
        }
        // The board's named list: its items are the photos and the upload when it speaks in its slot; the
        // dashed slots are drawing only. The children stay separate, so each photo keeps its own ✕.
        val items = paths.size + if (upload != null && inCell != null) 1 else 0
        Column {
            ThumbnailGrid(
                columns,
                Modifier
                    .padding(vertical = 4.dp)
                    .then(
                        if (thumbnailListNamed(items)) {
                            Modifier.semantics {
                                contentDescription = listName
                                collectionInfo = CollectionInfo(rowCount = items, columnCount = 1)
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                thumbnailSlots(paths.size, upload != null, columns, max).forEachIndexed { position, slot ->
                    // Keyed outermost, by the photo or the kind of slot, so each keeps its state when it moves:
                    // taking a photo out keeps the others' pictures, and the upload keeps its live region.
                    // A key inside one branch of the `when` could not move out of that branch's place.
                    key(if (slot is ThumbnailSlot.Photo) paths[slot.index] else slot) {
                        when (slot) {
                            is ThumbnailSlot.Photo -> {
                                val path = paths[slot.index]
                                PhotoThumbnail(
                                    path = path,
                                    description = "$description, ${slot.index + 1} de ${paths.size}",
                                    removeEnabled = removeEnabled,
                                    lastColumn = position % columns == columns - 1,
                                ) { onRemove(path) }
                            }
                            ThumbnailSlot.Upload -> if (upload != null) UploadThumbnail(upload, inCell)
                            is ThumbnailSlot.Room -> RoomThumbnail(roomAlpha(slot.rank))
                        }
                    }
                }
            }
            if (upload != null) UploadUnderGrid(upload, words = inCell == null)
        }
    }
}

/** Lays its children out in [columns] square cells, [THUMB_GAP_DP] apart, row by row. */
@Composable
private fun ThumbnailGrid(columns: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // One parent for every cell, so a keyed photo keeps its state when it moves to another row.
    Layout(content, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = THUMB_GAP_DP.dp.roundToPx()
        val cell = thumbnailCell(constraints.maxWidth, columns, gap)
        val placeables = measurables.map { it.measure(Constraints.fixed(cell, cell)) }
        val rows = (placeables.size + columns - 1) / columns
        layout(constraints.maxWidth, rows * cell + (rows - 1).coerceAtLeast(0) * gap) {
            placeables.forEachIndexed { index, placeable ->
                placeable.place((index % columns) * (cell + gap), (index / columns) * (cell + gap))
            }
        }
    }
}

/** A thumbnail's white frame, [ThumbFrame] wide, with its soft shadow, around a slot in the locked tone. */
@Composable
private fun ThumbnailPrint(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val palette = LocalPalette.current
    // As on the prints: white, or the dark notebook's tone on a dark palette.
    val paper = if (palette.isDark) palette.almanac.notebook else Color.White
    Box(
        modifier
            .fillMaxSize()
            .shadow(3.dp, RectangleShape, ambientColor = palette.almanac.shadow, spotColor = palette.almanac.shadow)
            .background(paper)
            .padding(ThumbFrame)
            .background(palette.locked),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * One photo of the grid, cropped to its square, with the round button that
 * takes it out at its corner. In the grid's [lastColumn] the button's circle
 * stops at the cell's edge, which is the page's 20 margin, instead of
 * crossing into it.
 */
@Composable
private fun PhotoThumbnail(path: String, description: String, removeEnabled: Boolean, lastColumn: Boolean, onRemove: () -> Unit) {
    val muted = LocalPalette.current.muted
    Box {
        ThumbnailPrint {
            RemotePhoto(
                path = path,
                description = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                maxSide = THUMB_MAX_SIDE,
            ) { failed ->
                // The slot's tone while it loads; the circled «!» when it cannot.
                Box(
                    Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = "$description. " + if (failed) "No se pudo cargar la foto." else "Cargando la foto…"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (failed) Icon(painterResource(R.drawable.armar_alert), contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
                }
            }
        }
        // The board's 32 dp circle sits 8 dp past the corner (flush with it on the right in the last column);
        // its touch area is the full 48 dp around it.
        RemovePhotoButton(
            enabled = removeEnabled,
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = if (lastColumn) 8.dp else 16.dp, y = (-16).dp),
        )
    }
}

/** The board's round «Quitar esta foto»: an ink circle ringed in paper, with a paper cross. */
@Composable
private fun RemovePhotoButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .size(48.dp)
            .clickable(
                interactionSource = null,
                indication = ripple(bounded = false, radius = 20.dp),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = "Quitar esta foto" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .alpha(if (enabled) 1f else 0.38f)
                .background(scheme.onSurface, CircleShape)
                .border(1.5.dp, scheme.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.armar_remove), contentDescription = null, tint = scheme.surface, modifier = Modifier.size(12.dp))
        }
    }
}

/** The upload slot's words (board Armar-Fotos): the count in medium, how far it is ([progress]) in regular, 11 sp on 13 sp lines. */
@Composable
private fun uploadWordsStyle(progress: Boolean): TextStyle = MaterialTheme.typography.bodySmall.copy(
    fontSize = 11.sp,
    lineHeight = 13.sp,
    fontWeight = if (progress) FontWeight.Normal else FontWeight.Medium,
)

/**
 * The upload's one live region for TalkBack, on the slot or on the line under
 * the grid, whichever shows its [lines]: it reads them whole, however they wrap.
 */
private fun Modifier.uploadAnnouncement(lines: List<String>): Modifier = clearAndSetSemantics {
    contentDescription = lines.joinToString(", ")
    liveRegion = LiveRegionMode.Polite
}

/**
 * The photo going up, in the next slot (board Armar-Fotos): its [words] when
 * they fit there ([uploadWordsInCell]), «Foto 2 de 3» over «Subiendo: 64 %»
 * wrapped only at their spaces, and the progress along its bottom edge.
 * With its words, TalkBack reads it as it changes, as the board's status;
 * without them ([words] null), it is drawing only and the words are under
 * the grid ([UploadUnderGrid]).
 */
@Composable
private fun UploadThumbnail(upload: PhotoUpload, words: List<String>?) {
    val scheme = MaterialTheme.colorScheme
    val muted = LocalPalette.current.muted
    ThumbnailPrint(if (words != null) Modifier.uploadAnnouncement(uploadSlotLines(upload)) else Modifier) {
        if (words != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(UploadWordsGap, Alignment.CenterVertically),
                modifier = Modifier.fillMaxSize().padding(horizontal = UploadWordsSide, vertical = UploadWordsEnd),
            ) {
                words.forEachIndexed { index, rows ->
                    // The count in ink, how far it is in the muted tone; the rows as measured, never wrapped again.
                    val progress = index == words.lastIndex
                    Text(
                        rows,
                        style = uploadWordsStyle(progress),
                        color = if (progress) muted else scheme.onSurface,
                        textAlign = TextAlign.Center,
                        softWrap = false,
                    )
                }
            }
        }
        upload.progress?.let { progress ->
            // Drawing only: the words, in the slot or under the grid, say how far it is.
            Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp)) {
                drawRect(muted.copy(alpha = 0.2f))
                drawRect(scheme.primary, size = size.copy(width = size.width * progress.coerceIn(0f, 1f)))
            }
        }
    }
}

/**
 * Under the grid while a photo goes up: its words when they don't fit its
 * slot ([words]), read by TalkBack as they change, then the reminder to keep
 * the window open, as the line under the buttons said before the grid.
 */
@Composable
private fun UploadUnderGrid(upload: PhotoUpload, words: Boolean) {
    val muted = LocalPalette.current.muted
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (words) {
            val lines = uploadSlotLines(upload)
            Column(Modifier.uploadAnnouncement(lines)) {
                lines.forEachIndexed { index, line ->
                    val progress = index == lines.lastIndex
                    Text(
                        line,
                        style = if (progress) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Text("No cierres esta ventana hasta que termine.", style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

/** A slot where another photo fits: a dashed square in the muted tone at [alpha]. Drawing only. */
@Composable
private fun RoomThumbnail(alpha: Float) {
    val color = LocalPalette.current.muted.copy(alpha = alpha)
    Canvas(Modifier.fillMaxSize()) {
        val width = 1.5.dp.toPx()
        drawRect(
            color = color,
            topLeft = Offset(width / 2, width / 2),
            size = Size(size.width - width, size.height - width),
            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.5.dp.toPx(), 3.dp.toPx()))),
        )
    }
}

/**
 * A photo from Storage, decoded no larger than [maxSide] needs; [placeholder]
 * shows while it loads and when it [failed][placeholder].
 */
@Composable
private fun RemotePhoto(
    path: String,
    description: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    contentScale: ContentScale = ContentScale.FillWidth,
    maxSide: Int = DISPLAY_MAX_SIDE,
    placeholder: @Composable (failed: Boolean) -> Unit = { failed ->
        Text(if (failed) "No se pudo cargar la foto." else "Cargando la foto…")
    },
) {
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(path) {
        try {
            val bytes = downloadPhoto(path)
            photo = withContext(Dispatchers.Default) { decodeForDisplay(bytes, maxSide) }?.asImageBitmap()
            failed = photo == null
        } catch (e: StorageException) {
            Log.w("RemotePhoto", "Could not download $path", e)
            failed = true
        }
    }
    val current = photo
    if (current != null) {
        Image(
            bitmap = current,
            contentDescription = description,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        placeholder(failed)
    }
}

/** The long side a photo on screen is decoded to, at most. */
private const val DISPLAY_MAX_SIDE = 1440

/** Decodes a photo no larger than the screen needs. */
private fun decodeForDisplay(bytes: ByteArray, maxSide: Int = DISPLAY_MAX_SIDE): Bitmap? {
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
    // «Reintentar» asks for the URL again.
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(path, attempt) {
        failed = false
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
        failed -> RetryStatus(
            if (isVideo) "No se pudo cargar el vídeo." else "No se pudo cargar el audio.",
            onRetry = { attempt++ },
        )
        isVideo -> MediaStatusLine(StatusMark.Working, "Cargando el vídeo…")
        else -> CassettePlaceholder("Cargando el audio…", failed = false)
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

            // While it plays, the app's sounds stay silent (U4.2).
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                MediaPlaying.app.changed(player, isPlaying)
            }
        }
        player.addListener(listener)
        playback.refresh()
        onDispose {
            player.removeListener(listener)
            MediaPlaying.app.disposed(player)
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

/**
 * Whether the film frame's controls show: paused, with the slider held, after
 * a tap on the picture ([tapped]) while it plays, and always while TalkBack
 * explores by touch, so its user can reach them.
 */
internal fun filmControlsShown(showsPlay: Boolean, tapped: Boolean, dragging: Boolean, touchExploring: Boolean): Boolean =
    showsPlay || tapped || dragging || touchExploring

/**
 * What a tap on the picture does, as TalkBack offers it: shows or hides the
 * controls. Null when they stay whatever a tap does (paused, the slider held,
 * TalkBack exploring by touch): then no tap is offered.
 */
internal fun filmTapLabel(showsPlay: Boolean, tapped: Boolean, dragging: Boolean, touchExploring: Boolean): String? = when {
    showsPlay || dragging || touchExploring -> null
    tapped -> "Ocultar los controles"
    else -> "Mostrar los controles"
}

/** How long the film frame's controls stay after a tap while the video plays. */
private const val CONTROLS_SHOWN_MS = 3_000L

/** The picture's ground before the first frame (board Abrir-Video). */
private val FilmPoster = Brush.verticalGradient(0f to Color(0xFF6B4A3A), 0.7f to Color(0xFF3A2629))

/**
 * The video's player (board Abrir-Video): the picture in a dark film frame
 * with sprocket holes on both sides, the round play button in the middle and
 * the length in a chip. While it plays the controls hide; a tap on the picture
 * brings them back, with the slider, for a few seconds. With TalkBack
 * exploring by touch they stay ([filmControlsShown]).
 */
@OptIn(UnstableApi::class)
@Composable
private fun FilmPlayer(player: Player, playback: Playback, aspectRatio: Float, description: String) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val tones = remember(palette) { cassetteTones(palette) }
    // Read once as the player opens: enough for a video watched with TalkBack on or off.
    val touchExploring = remember(context) {
        context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    }
    var controlsShown by remember(playback) { mutableStateOf(false) }
    var dragging by remember(playback) { mutableStateOf<Float?>(null) }
    val showsControls = filmControlsShown(playback.showsPlay, controlsShown, dragging != null, touchExploring)
    val tapLabel = filmTapLabel(playback.showsPlay, controlsShown, dragging != null, touchExploring)
    LaunchedEffect(controlsShown, playback.isPlaying, dragging) {
        if (controlsShown && playback.isPlaying && dragging == null && !touchExploring) {
            delay(CONTROLS_SHOWN_MS)
            controlsShown = false
        }
    }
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
                        // A tap only where it changes what shows, and TalkBack names what it does.
                        .then(
                            if (tapLabel != null) {
                                Modifier.clickable(interactionSource = null, indication = null, onClickLabel = tapLabel) {
                                    controlsShown = !controlsShown
                                }
                            } else {
                                Modifier
                            },
                        )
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
                    FilmControlsBar(
                        playback = playback,
                        dragging = dragging,
                        onDrag = { dragging = it },
                        onDragEnd = {
                            dragging?.let(playback::seekTo)
                            dragging = null
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                    )
                }
            }
        }
        // 8 dp under the frame, from the column's spacing (F5).
        if (playback.failed) {
            RetryStatus("No se pudo cargar el vídeo.", onRetry = playback::retry)
        }
    }
}

/**
 * The film frame's slider and chip. While the video plays they follow the
 * position every frame, so they read it here: only this bar recomposes then,
 * not the whole player.
 */
@Composable
private fun FilmControlsBar(
    playback: Playback,
    dragging: Float?,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownPosition = dragging?.let { (it * playback.durationMs).toLong() } ?: playback.positionMs
    Row(
        modifier,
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
                onDrag = onDrag,
                onDragEnd = onDragEnd,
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

/** What a status line shows beside its text (boards Abrir-Video, Abrir-Fotos; [EditorStatus]): working, done or a problem. */
internal enum class StatusMark { Working, Done, Problem }

/**
 * A media status line as the boards draw it: a spinner while loading or
 * saving, the pencil check once done, the circled «!» on a problem. The line
 * is one node for TalkBack, the silent mark merged with its text, so a live
 * region the caller puts on [modifier] reads the text out.
 */
@Composable
internal fun MediaStatusLine(mark: StatusMark, text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
