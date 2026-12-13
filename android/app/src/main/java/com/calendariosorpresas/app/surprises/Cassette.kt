package com.calendariosorpresas.app.surprises

import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.Palette
import com.calendariosorpresas.app.ui.theme.mix
import java.time.Duration
import kotlin.math.PI
import kotlin.math.sqrt

// The audio day's cassette (board Abrir-Audio) and the controls it shares with
// the video's film frame. The reels are an honest progress indicator, not a
// loop (motion index, "The cassette reels"): the tape packs and the spokes are
// pure functions of the playback position, so pausing stops them, seeking
// jumps them, and nothing turns while nothing plays.

/** The bare hub's radius on the board, in dp. */
internal const val REEL_HUB_DP = 13f

/** The bare hub's area term, 13², in dp². */
private const val REEL_A = REEL_HUB_DP * REEL_HUB_DP

/** The tape's area term, in dp²: it fits the board's frame at 0:42 of 6:40. */
private const val REEL_B = 371f

/** How fast the tape passes, in dp per second: an empty hub turns about half a turn a second. */
private const val TAPE_DP_PER_SECOND = 40.0

/** How much of the file has played, from 0 to 1; 0 while the length is unknown (Media3's TIME_UNSET is negative). */
internal fun playbackFraction(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0) 0f else (positionMs.toDouble() / durationMs).coerceIn(0.0, 1.0).toFloat()

/** The right reel's pack, which winds the tape on: a bare hub at the start. */
internal fun takeUpRadius(fraction: Float): Float = sqrt(REEL_A + REEL_B * fraction)

/** The left reel's pack, which gives the tape out: all of it at the start. */
internal fun supplyRadius(fraction: Float): Float = sqrt(REEL_A + REEL_B * (1 - fraction))

/** The right reel's turn, in radians, clockwise: ω = v / r integrated over the position. */
internal fun takeUpTurn(fraction: Float, durationSeconds: Double): Double =
    TAPE_DP_PER_SECOND * durationSeconds * (2.0 / REEL_B) * (takeUpRadius(fraction) - REEL_HUB_DP)

/** The left reel's turn, in radians, clockwise; the fuller pack turns slower. */
internal fun supplyTurn(fraction: Float, durationSeconds: Double): Double =
    TAPE_DP_PER_SECOND * durationSeconds * (2.0 / REEL_B) * (sqrt(REEL_A + REEL_B) - supplyRadius(fraction))

/** The two reels at one position: the packs' radii in dp and the spokes' angles in degrees, clockwise. */
@Immutable
internal data class ReelPose(
    val supplyRadius: Float,
    val takeUpRadius: Float,
    val supplyDegrees: Float,
    val takeUpDegrees: Float,
)

/**
 * The reels at [positionMs] of [durationMs]. Without [spin] ("Quitar
 * animaciones") the spokes hold still, but the packs still show the progress,
 * as the slider does.
 */
internal fun reelPose(positionMs: Long, durationMs: Long, spin: Boolean): ReelPose {
    val fraction = playbackFraction(positionMs, durationMs)
    val seconds = durationMs.coerceAtLeast(0) / 1000.0
    fun degrees(radians: Double) = if (spin) (radians * 180 / PI % 360).toFloat() else 0f
    return ReelPose(
        supplyRadius = supplyRadius(fraction),
        takeUpRadius = takeUpRadius(fraction),
        supplyDegrees = degrees(supplyTurn(fraction, seconds)),
        takeUpDegrees = degrees(takeUpTurn(fraction, seconds)),
    )
}

/** A player's clock, «0:42»: whole seconds; an unknown or negative time reads «0:00». */
internal fun playerTime(ms: Long): String = clockLabel(Duration.ofMillis(ms.coerceAtLeast(0)))

/** What the slider says, «0:42 de 6:40»; only the position while the length is unknown. */
internal fun playerPositionText(positionMs: Long, durationMs: Long): String =
    if (durationMs > 0) "${playerTime(positionMs)} de ${playerTime(durationMs)}" else playerTime(positionMs)

/**
 * What the custom controls read from a Media3 [player], as Compose state.
 * Play and pause go through Media3's own button rules (play at the end starts
 * over, play after an error prepares again), as its standard controls did.
 */
@Stable
internal class Playback(private val player: Player) {
    var showsPlay by mutableStateOf(true)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set

    /** Whether it ever played or was moved: the video's chip then shows the position. */
    var started by mutableStateOf(false)
        private set

    /** The player stopped on an error; the play button prepares it again. */
    var failed by mutableStateOf(false)
        private set

    @OptIn(UnstableApi::class)
    fun refresh() {
        showsPlay = Util.shouldShowPlayButton(player)
        isPlaying = player.isPlaying
        positionMs = player.currentPosition
        durationMs = player.duration
        failed = player.playerError != null
        if (isPlaying) started = true
    }

    /** After an error: prepares the file again, as «Reintentar» asks. */
    fun retry() {
        player.prepare()
    }

    /** Read every frame while it plays, for the reels and the slider. */
    fun refreshPosition() {
        positionMs = player.currentPosition
    }

    @OptIn(UnstableApi::class)
    fun playOrPause() {
        Util.handlePlayPauseButtonAction(player)
    }

    fun seekTo(fraction: Float) {
        if (durationMs <= 0 || !player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) return
        val target = (fraction.coerceIn(0f, 1f) * durationMs).toLong()
        player.seekTo(target)
        positionMs = target
        started = true
    }
}

/** The tape's brown: the tape is the same on every palette. */
private val Tape = Color(0xFF7A5440)

/** The cassette's and the film frame's tones, from the palette (answers 39 and 64). */
@Immutable
internal class CassetteTones(
    val body: Color,
    val screw: Color,
    val window: Color,
    val label: Color,
    val onLabel: Color,
    val strip: Color,
    val onStrip: Color,
    val shadow: Color,
)

/**
 * On the light palettes, the board's look: a body in the palette's ink, the
 * label in its paper. A dark palette's paper is dark, so the plastic takes its
 * locked tone and the label the light ink, which keeps the label readable.
 */
internal fun cassetteTones(palette: Palette): CassetteTones {
    val scheme = palette.colorScheme
    val body = if (palette.isDark) palette.locked else scheme.onSurface
    val toward = if (palette.isDark) scheme.onSurface else scheme.surface
    return CassetteTones(
        body = body,
        screw = mix(body, toward, 0.12f),
        window = mix(body, toward, 0.06f),
        label = if (palette.isDark) scheme.onSurface else scheme.surface,
        onLabel = if (palette.isDark) scheme.surface else scheme.onSurface,
        strip = scheme.primary,
        onStrip = if (palette.isDark) scheme.onPrimary else scheme.surface,
        shadow = palette.almanac.shadow,
    )
}

/**
 * The audio day's player (board Abrir-Audio): the cassette with «LADO A», the
 * [title] on its label and the reels, then the play button and the slider
 * with the time played and the length. [special]: the label's ★, as on the
 * board's special day.
 */
@Composable
internal fun CassettePlayer(playback: Playback, title: String, special: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val tones = remember(palette) { cassetteTones(palette) }
    // "Quitar animaciones": the spokes hold still; the packs keep showing the progress.
    val spin = remember { animatorsEnabled() }
    var dragging by remember(playback) { mutableStateOf<Float?>(null) }
    fun shownPosition(): Long = dragging?.let { (it * playback.durationMs).toLong() } ?: playback.positionMs

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        CassetteBody(
            tones = tones,
            title = title,
            special = special,
            pose = { reelPose(shownPosition(), playback.durationMs, spin) },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        // The controls and, under them 8 dp apart, the line when it fails (F5); play prepares it again.
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PlayPauseButton(
                    showsPlay = playback.showsPlay,
                    playLabel = "Reproducir el audio",
                    pauseLabel = "Pausar el audio",
                    size = 56.dp,
                    iconSize = 22.dp,
                    onClick = playback::playOrPause,
                )
                CassetteSeekBar(
                    playback = playback,
                    dragging = dragging,
                    shownPosition = ::shownPosition,
                    onDrag = { dragging = it },
                    onDragEnd = {
                        dragging?.let(playback::seekTo)
                        dragging = null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (playback.failed) {
                EditorStatus("No se pudo cargar el audio.", failed = true, placement = StatusPlacement.UNDER_CONTROL)
            }
        }
    }
}

/**
 * The cassette's slider and its two times. The playing position is read here,
 * every frame while it plays, so only this bar redraws, not the cassette and
 * its button (the verifier's advisory 4, doc L65).
 */
@Composable
private fun CassetteSeekBar(
    playback: Playback,
    dragging: Float?,
    shownPosition: () -> Long,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        val known = playback.durationMs > 0
        val stateText by remember(playback) { derivedStateOf { playerPositionText(shownPosition(), playback.durationMs) } }
        PlayerSeekBar(
            fraction = dragging ?: playbackFraction(playback.positionMs, playback.durationMs),
            enabled = known,
            label = "Posición del audio",
            stateText = stateText,
            inactive = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
            onDrag = onDrag,
            onDragEnd = onDragEnd,
        )
        val elapsed by remember(playback) { derivedStateOf { playerTime(shownPosition()) } }
        // The slider already says both times to TalkBack.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            Text(elapsed, style = playerClockStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (known) {
                Text(playerTime(playback.durationMs), style = playerClockStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The clock's style: the board's 12 sp medium, with figures of one width so it does not jiggle. */
@Composable
internal fun playerClockStyle() = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")

@Composable
private fun CassetteBody(
    tones: CassetteTones,
    title: String,
    special: Boolean,
    pose: () -> ReelPose,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .widthIn(max = 300.dp)
            .fillMaxWidth()
            .height(188.dp)
            .shadow(12.dp, shape, ambientColor = tones.shadow, spotColor = tones.shadow)
            .background(tones.body, shape)
            .drawBehind { drawCassetteShell(tones) },
    ) {
        Column(
            Modifier
                .padding(start = 14.dp, end = 14.dp, top = 12.dp)
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(tones.label),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(tones.strip)
                    .padding(horizontal = 10.dp)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "LADO A",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 9.sp, letterSpacing = 2.sp),
                    color = tones.onStrip,
                )
                Spacer(Modifier.weight(1f))
                if (special) Text("★", style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, lineHeight = 12.sp), color = tones.onStrip)
            }
            if (title.isNotBlank()) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp, lineHeight = 19.sp),
                    color = tones.onLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                )
            }
        }
        // The tape window sits 10 dp above the label's bottom edge: 12 + 118 - 10 - 50.
        CassetteReels(
            tones = tones,
            pose = pose,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 70.dp)
                .size(width = 190.dp, height = 50.dp),
        )
    }
}

/** The screws in the corners and the tape guide at the bottom, under the label. */
private fun DrawScope.drawCassetteShell(tones: CassetteTones) {
    val screw = 3.dp.toPx()
    val inset = 9.dp.toPx()
    for (x in listOf(inset, size.width - inset)) {
        for (y in listOf(inset, size.height - inset)) drawCircle(tones.screw, screw, Offset(x, y))
    }
    // A trapezoid 62 dp in from each side, 40 high, its top 10 % narrower on each side.
    val left = 62.dp.toPx()
    val width = size.width - 2 * left
    val top = size.height - 40.dp.toPx()
    val guide = Path().apply {
        moveTo(left + width * 0.1f, top)
        lineTo(left + width * 0.9f, top)
        lineTo(left + width, size.height)
        lineTo(left, size.height)
        close()
    }
    drawPath(guide, tones.window)
    val hole = 4.dp.toPx()
    val holeY = top + 20.dp.toPx()
    drawCircle(tones.body, hole, Offset(left + width * 0.3f + hole, holeY))
    drawCircle(tones.body, hole, Offset(left + width * 0.7f - hole, holeY))
}

/** The tape window: the two packs and the two hubs with their six spokes, read each frame from [pose]. */
@Composable
private fun CassetteReels(tones: CassetteTones, pose: () -> ReelPose, modifier: Modifier = Modifier) {
    Canvas(modifier.clearAndSetSemantics {}) {
        val now = pose()
        drawRoundRect(tones.window, cornerRadius = CornerRadius(size.height / 2))
        val supply = Offset(48.dp.toPx(), size.height / 2)
        val takeUp = Offset(142.dp.toPx(), size.height / 2)
        drawCircle(Tape, now.supplyRadius.dp.toPx(), supply)
        drawCircle(Tape, now.takeUpRadius.dp.toPx(), takeUp)
        drawHub(tones, supply, now.supplyDegrees)
        drawHub(tones, takeUp, now.takeUpDegrees)
    }
}

/** A hub: the label's tone with six dark spokes of 16° every 60°, turned [degrees] clockwise. */
private fun DrawScope.drawHub(tones: CassetteTones, center: Offset, degrees: Float) {
    drawCircle(tones.label, REEL_HUB_DP.dp.toPx(), center)
    val spokes = 7.dp.toPx()
    rotate(degrees, pivot = center) {
        for (spoke in 0 until 6) {
            drawArc(
                color = tones.window,
                startAngle = -90f + spoke * 60f,
                sweepAngle = 16f,
                useCenter = true,
                topLeft = Offset(center.x - spokes, center.y - spokes),
                size = Size(spokes * 2, spokes * 2),
            )
        }
    }
}

/**
 * The board's look while the audio loads or when it fails: a small grey
 * cassette, with a tangled tape on failure, beside the text.
 */
@Composable
internal fun CassettePlaceholder(text: String, failed: Boolean) {
    val placeholder = MaterialTheme.colorScheme.surfaceVariant
    val hub = MaterialTheme.colorScheme.surface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(width = 64.dp, height = 40.dp).clearAndSetSemantics {}) {
            drawRoundRect(placeholder, cornerRadius = CornerRadius(5.dp.toPx()))
            if (failed) {
                val unit = size.width / 64f
                val tangle = Path().apply {
                    moveTo(18 * unit, 26 * unit)
                    cubicTo(24 * unit, 18 * unit, 28 * unit, 30 * unit, 32 * unit, 22 * unit)
                    cubicTo(36 * unit, 14 * unit, 40 * unit, 28 * unit, 46 * unit, 20 * unit)
                }
                drawPath(tangle, muted, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
            } else {
                val ring = 6.5.dp.toPx()
                val stroke = Stroke(width = 3.dp.toPx())
                drawCircle(hub, ring, Offset(20.dp.toPx(), size.height / 2), style = stroke)
                drawCircle(hub, ring, Offset(size.width - 20.dp.toPx(), size.height / 2), style = stroke)
            }
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (failed) MaterialTheme.colorScheme.onSurface else muted,
        )
    }
}

/** The round play and pause button of the players, in the palette's primary. */
@Composable
internal fun PlayPauseButton(
    showsPlay: Boolean,
    playLabel: String,
    pauseLabel: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    FilledIconButton(
        onClick = onClick,
        modifier = modifier
            .shadow(6.dp, CircleShape, ambientColor = primary.copy(alpha = 0.25f), spotColor = primary.copy(alpha = 0.25f))
            .size(size),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Icon(
            painter = painterResource(if (showsPlay) R.drawable.media_play else R.drawable.media_pause),
            contentDescription = if (showsPlay) playLabel else pauseLabel,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * The players' slider (board Abrir-Audio): a 4 dp track, primary where it has
 * played, and a primary thumb ringed in paper. [stateText] is what TalkBack
 * says, «0:42 de 6:40»; [onDrag] follows the finger and [onDragEnd] seeks.
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerSeekBar(
    fraction: Float,
    enabled: Boolean,
    label: String,
    stateText: String,
    inactive: Color,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.surface
    // Material 1.5's slider keeps its value in a state; the player's position drives it.
    val slider = remember { SliderState() }
    SideEffect { slider.value = fraction }
    Slider(
        state = slider,
        onValueChange = {
            slider.value = it
            onDrag(it)
        },
        onValueChangeFinished = onDragEnd,
        enabled = enabled,
        modifier = modifier.semantics {
            contentDescription = label
            stateDescription = stateText
        },
        thumb = {
            Box(
                Modifier
                    .shadow(2.dp, CircleShape)
                    .size(16.dp)
                    .background(ring, CircleShape)
                    .padding(2.dp)
                    .background(active, CircleShape),
            )
        },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val corner = CornerRadius(size.height / 2)
                // The state's range is the default 0..1: its value is the fraction played.
                val played = state.value.coerceIn(0f, 1f)
                drawRoundRect(inactive, cornerRadius = corner)
                drawRoundRect(active, size = Size(size.width * played, size.height), cornerRadius = corner)
            }
        },
    )
}
