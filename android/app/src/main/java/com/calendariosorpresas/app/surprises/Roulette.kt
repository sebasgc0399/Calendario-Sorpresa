package com.calendariosorpresas.app.surprises

import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker1D
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.calendariosorpresas.app.sound.AppSound
import com.calendariosorpresas.app.sound.AppSounds
import com.calendariosorpresas.app.sound.TickSound
import com.calendariosorpresas.app.ui.AppButtonSize
import com.calendariosorpresas.app.ui.PrimaryState
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.primaryLabel
import com.calendariosorpresas.app.ui.primaryLook
import com.calendariosorpresas.app.ui.primaryState
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.Haptics
import com.calendariosorpresas.app.ui.almanac.SegmentTicker
import com.calendariosorpresas.app.ui.almanac.rememberHaptics
import com.calendariosorpresas.app.ui.almanac.scaledDelay
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

/** Material 3's standard (emphasized) curve: the chip, the spotlight and the flight. */
private val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Material 3's standard accelerate curve: the error row leaving. */
private val StandardAccelerate = CubicBezierEasing(0.3f, 0f, 1f, 1f)

private const val FADE_MS = 150
private const val SPOTLIGHT_MS = 240

/** R5b and R5d start this long after the stop, or after a save that confirms late. */
private const val RESULT_AT_MS = 200L
private const val FLIGHT_AT_MS = 260L

/** The result stays on screen this long before the editor opens. */
private const val RESULT_PAUSE_MS = 700L

/** The other five segments dim to this (R5a). */
private const val DIMMED = 0.4f

/*
 * The board's wheel (Armar-Ruleta), in its own units: 300 across. Everything
 * scales with the wheel on screen.
 */
private const val BOARD = 300f
private const val SEGMENT_RADIUS = 140f
private const val SEPARATOR_WIDTH = 1.5f
private const val RIM_RADIUS = 144f
private const val RIM_WIDTH = 8f
private const val PEG_RADIUS = 2.4f
private const val HUB_RADIUS = 24f
private const val HUB_WIDTH = 3f
private const val HUB_DOT = 6f
private const val GLYPH_RADIUS = 106f
private const val GLYPH_SIZE = 20f
private const val LABEL_BASELINE = 70f
private const val LABEL_SIZE = 13f
private const val RING_WIDTH = 3f
private const val POINTER_HALF_WIDTH = 13f
private const val POINTER_LENGTH = 28f
private const val POINTER_STROKE = 2f

/** The pointer turns about this point, near its top (the spec's 9 of 48). */
private const val POINTER_PIVOT_Y = POINTER_LENGTH * 0.1875f

/** What the row under the wheel shows: «¡Girar!», the «Girando…» chip, or the result line (R5b). */
private sealed interface SpinRow {
    data object Ready : SpinRow
    data object Spinning : SpinRow
    data class Result(val type: SurpriseType) : SpinRow
}

/** The winner's flight from its slot on the wheel into the day header (R5d), in the roulette's coordinates. */
private class Flight(
    val type: SurpriseType,
    val from: Offset,
    val to: Offset,
    val fromSize: Float,
    val toSize: Float,
    val fromAngle: Float,
    val toAngle: Float,
)

/**
 * The roulette of an empty day (board Armar-Ruleta, Video Studio's ruleta
 * spec with its "Almanaque skin"). A drag on the wheel or a tap on «¡Girar!»
 * spins it; the type is decided at the release ("lo que sale es ley") and
 * [save]d at once while the wheel lands on it ([RouletteDraw]). Once it
 * stands, the winning shape flies into the day header's [header] slot,
 * [onFilled] fills the header, and [onLanded] opens the editor. A failed save
 * keeps the wheel where it stopped and «Reintentar» saves the same type again.
 *
 * [save] returns the type that stands and throws [FirebaseFirestoreException].
 * [room] is the height the roulette fills under the day's header: the page's
 * content padding ends it 24 dp over the navigation bar, so «¡Girar!» is
 * pinned there, with the wheel centred above it (UX window 2, item 10).
 */
@Composable
internal fun Roulette(
    save: suspend (SurpriseType) -> SurpriseType,
    header: DayHeaderSlot,
    onFilled: (SurpriseType) -> Unit,
    onLanded: (SurpriseType) -> Unit,
    room: Dp = 0.dp,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val currentSave by rememberUpdatedState(save)
    val currentOnFilled by rememberUpdatedState(onFilled)
    val currentOnLanded by rememberUpdatedState(onLanded)
    val screen = remember {
        RouletteScreen(scope, haptics, header, onFilled = { currentOnFilled(it) }, onLanded = { currentOnLanded(it) })
    }
    val draw = remember {
        RouletteDraw(
            save = { type ->
                try {
                    currentSave(type)
                } catch (e: FirebaseFirestoreException) {
                    Log.w("Roulette", "Could not save the draw", e)
                    null
                }
            },
        )
    }
    val glyphs = SurpriseType.entries.map { painterResource(it.glyph) }
    val scheme = MaterialTheme.colorScheme

    // R3 onwards ignores new touches: the wheel spins once.
    fun release(omega: Float, dir: Float) {
        if (screen.row != SpinRow.Ready) return
        screen.row = SpinRow.Spinning
        scope.launch { draw.spin(screen, omega, dir) }
    }

    Box(Modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = room),
        ) {
            Text(
                text = "Gira la ruleta para saber qué sorpresa va este día.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.fillMaxWidth(),
            )
            // The wheel centred between the intro line and the pinned block: the two
            // spacers share what [room] leaves, and fold to nothing on a short screen,
            // where the page scrolls instead.
            Spacer(Modifier.weight(1f))
            Wheel(
                screen = screen,
                glyphs = glyphs,
                spins = screen.row == SpinRow.Ready,
                onRelease = ::release,
                // At least a section's gap from the intro line and from the block, the same both ways.
                modifier = Modifier
                    .padding(vertical = Spacing.Section)
                    .widthIn(max = BOARD.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            Spacer(Modifier.weight(1f))
            // The pinned block. «¡Girar!», «Girando…» and the result line share one slot,
            // so nothing moves between them; a failed save puts its line and «Reintentar»
            // under the slot, and «Reintentar» takes the pinned place.
            SpinRowView(
                row = screen.row,
                haptics = haptics,
                onSpin = {
                    screen.startTicks()
                    screen.row = SpinRow.Spinning
                    scope.launch {
                        screen.windUp()
                        draw.spin(screen, omega = 0f, dir = 1f)
                    }
                },
                modifier = Modifier,
            )
            // The block grows upward from its pinned bottom: the slot and the wheel slide
            // to make room for the failure rather than jump.
            AnimatedVisibility(
                visible = screen.showsError,
                enter = fadeIn(tween(FADE_MS)) + expandVertically(tween(FADE_MS, easing = Standard)),
                exit = fadeOut(tween(FADE_MS, easing = StandardAccelerate)) +
                    shrinkVertically(tween(FADE_MS, easing = StandardAccelerate)),
            ) {
                // The failure under «¡Girar!» (F5), with «Reintentar» under it.
                RetryStatus(
                    text = "No se pudo guardar el sorteo. Revisa tu conexión.",
                    onRetry = {
                        screen.retrying = true
                        scope.launch {
                            draw.retry(screen)
                            screen.retrying = false
                        }
                    },
                    retryEnabled = !screen.retrying,
                    placement = StatusPlacement.UNDER_CONTROL,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        // The winner's flight, over everything, into the header above.
        Canvas(
            Modifier
                .matchParentSize()
                .onGloballyPositioned { screen.overlayCoordinates = it },
        ) {
            val flight = screen.flight ?: return@Canvas
            val eased = Standard.transform(screen.flightTime.value)
            val glyphSize = lerp(flight.fromSize, flight.toSize, eased)
            val centre = lerp(flight.from, flight.to, eased)
            val tint = lerp(scheme.onPrimary, scheme.primary, eased)
            translate(centre.x - glyphSize / 2, centre.y - glyphSize / 2) {
                rotate(lerp(flight.fromAngle, flight.toAngle, eased), pivot = Offset(glyphSize / 2, glyphSize / 2)) {
                    drawGlyph(glyphs[flight.type.ordinal], glyphSize, tint)
                }
            }
        }
    }
}

/**
 * The roulette on screen: the wheel's angle, its pointer and spotlight, the
 * row under it and the winner's flight. It plays a [RouletteDraw] ([RouletteStage]).
 */
@Stable
private class RouletteScreen(
    private val scope: CoroutineScope,
    private val haptics: Haptics,
    private val header: DayHeaderSlot,
    private val onFilled: (SurpriseType) -> Unit,
    private val onLanded: (SurpriseType) -> Unit,
) : RouletteStage {
    val phi = Animatable(REST_PHI)

    /** The pointer's release spring, 16 to 0 after each crossing. */
    val flap = Animatable(0f)

    /** R5a's spotlight, 0 to 1. */
    val dim = Animatable(0f)

    /** R5d's time fraction, 0 to 1. */
    val flightTime = Animatable(0f)

    /** The direction of the spin: the pointer is pushed against it. */
    var dir = 1f
    var row: SpinRow by mutableStateOf(SpinRow.Ready)
    var showsError by mutableStateOf(false)
    var retrying by mutableStateOf(false)

    /** The segment the wheel stopped on, under the spotlight. */
    var winner: SurpriseType? by mutableStateOf(null)

    /** The shape that flew out of the wheel into the header. */
    var flown: SurpriseType? by mutableStateOf(null)
    var flight: Flight? by mutableStateOf(null)
    var wheelCoordinates: LayoutCoordinates? = null
    var overlayCoordinates: LayoutCoordinates? = null

    private var pitch = pitchOf(REST_PHI)
    private var ticker = SegmentTicker()
    private var tickSound = TickSound()

    override val omega: Float get() = phi.velocity

    /** A new spin: one ticker per spin, for touch and sound, counting crossings from where the wheel is. */
    fun startTicks() {
        ticker = SegmentTicker()
        tickSound = TickSound()
        pitch = pitchOf(phi.value)
    }

    /**
     * The wheel moved to [angle]: a crossing ticks, by touch and by sound at
     * the same instant (U4.4), and snaps the pointer back (tick, flap).
     */
    fun onAngle(angle: Float) {
        val now = pitchOf(angle)
        if (now == pitch) return
        // One tick even when a dropped frame skipped two pegs.
        val peg = crossedPeg(from = pitch, to = now)
        pitch = now
        val at = SystemClock.uptimeMillis()
        haptics.tick(ticker, at)
        tickSound.onCrossing(peg, at)?.let { rate -> AppSounds.play(AppSound.ROULETTE_TICK, rate) }
        scope.launch {
            flap.snapTo(FLAP_MAX_DEG)
            flap.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 1500f))
        }
    }

    /** R2: the wheel follows the finger's [angle] 1:1, with its ticks. */
    fun follow(angle: Float) {
        scope.launch { phi.snapTo(angle) }
        onAngle(angle)
    }

    /** B2: the tap's wind-up, back 6 deg. */
    suspend fun windUp() {
        // A second finger's drag can interrupt the wind-up (its snapTo); the tap
        // still spins rather than leaving "Girando…" with nothing drawn.
        try {
            phi.animateTo(phi.value - WIND_UP_DEG, tween(WIND_UP_MS, easing = Standard)) { onAngle(value) }
        } catch (interrupted: CancellationException) {
            currentCoroutineContext().ensureActive()
        }
    }

    override suspend fun land(omega: Float, dir: Float, target: SurpriseType) {
        winner = null
        dim.snapTo(0f)
        this.dir = dir
        // R3k: a weak release (answer 62: it counts anyway) or the tap's B3 kicks up to 1080 deg/s first.
        val kick = weakReleaseKick(omega)
        if (kick != null) {
            phi.animateTo(phi.value + dir * kick.distance, tween(KICK_MS, easing = kickEasing(kick.startSlope))) {
                onAngle(value)
            }
        }
        // R3: the landing, solved once, from the speed the wheel has.
        val speed = if (kick != null) KICK_OMEGA else abs(omega)
        val start = phi.value
        val jitter = (Random.nextFloat() * 2f - 1f) * LANDING_JITTER
        val landing = checkNotNull(solveLanding(start, dir * speed, target.ordinal, jitter)) {
            "Every release from $MIN_LANDING_OMEGA to $MAX_OMEGA deg/s lands"
        }
        phi.animateTo(start + landing.distance, tween(landing.durationMs, easing = landingEasing(landing.k))) {
            onAngle(value)
        }
        // R4: the stop, and its settle back 2 deg; R5a: the spotlight. The result sounds with
        // the stop's CONFIRM (U4.4), with «Quitar animaciones» too; the shape's flight is silent.
        haptics.perform(Haptic.CONFIRM)
        AppSounds.play(AppSound.RESULT)
        winner = target
        scope.launch {
            phi.animateTo(start + landing.rest, spring(dampingRatio = 0.75f, stiffness = 200f)) { onAngle(value) }
        }
        scope.launch { dim.animateTo(1f, tween(SPOTLIGHT_MS, easing = Standard)) }
    }

    override suspend fun reveal(type: SurpriseType) {
        val retried = showsError
        if (!retried) scaledDelay(RESULT_AT_MS)
        // R5b: the chip gives way to the result line (already there after a failed save).
        row = SpinRow.Result(type)
        // The error row leaves as the shape flies.
        showsError = false
        if (!retried) scaledDelay(FLIGHT_AT_MS - RESULT_AT_MS)
        fly(type)
        onFilled(type)
        // Time to read the result, not motion: it stays with "Quitar animaciones".
        delay(RESULT_PAUSE_MS)
        onLanded(type)
    }

    override suspend fun failed(type: SurpriseType) {
        if (row !is SpinRow.Result) scaledDelay(RESULT_AT_MS)
        row = SpinRow.Result(type)
        showsError = true
    }

    /** R5d: the winning shape flies from its slot on the wheel into the header's box, and turns upright. */
    private suspend fun fly(type: SurpriseType) {
        flown = type
        val overlay = overlayCoordinates
        val wheel = wheelCoordinates
        val slot = header.coordinates
        if (overlay == null || wheel == null || slot == null ||
            !overlay.isAttached || !wheel.isAttached || !slot.isAttached
        ) {
            header.dashedAlpha = 0f
            return
        }
        val unit = wheel.size.width / BOARD
        val angle = SEGMENT_DEG * type.ordinal + SEGMENT_DEG / 2 + phi.value
        val centre = Offset(wheel.size.width / 2f, wheel.size.height / 2f)
        val fromAngle = floorMod(angle, 360f)
        flight = Flight(
            type = type,
            from = overlay.localPositionOf(wheel, centre + polar(angle, GLYPH_RADIUS * unit)),
            to = overlay.localPositionOf(slot, Offset(slot.size.width / 2f, slot.size.height / 2f)),
            fromSize = GLYPH_SIZE * unit,
            toSize = slot.size.width.toFloat(),
            fromAngle = fromAngle,
            toAngle = nearestUpright(fromAngle),
        )
        flightTime.snapTo(0f)
        flightTime.animateTo(1f, tween(FLIGHT_MS, easing = LinearEasing)) { header.dashedAlpha = dashedBoxAlpha(value) }
        header.dashedAlpha = 0f
        flight = null
    }
}

/** The wheel with its pointer: drawn once per frame from the screen's state; a drag spins it (R1, R2). */
@Composable
private fun Wheel(
    screen: RouletteScreen,
    glyphs: List<Painter>,
    spins: Boolean,
    onRelease: (omega: Float, dir: Float) -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tones = LocalPalette.current.almanac
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val segments = listOf(scheme.primary, scheme.secondary)
    Canvas(
        modifier
            .shadow(12.dp, CircleShape, clip = false, ambientColor = tones.shadow, spotColor = tones.shadow)
            .onGloballyPositioned { screen.wheelCoordinates = it }
            .semantics { contentDescription = "Ruleta con los seis tipos de sorpresa" }
            .pointerInput(spins) {
                if (!spins) return@pointerInput
                val tracker = VelocityTracker1D(isDataDifferential = false)
                var angle = 0f
                var lastDir = 1f
                var lastMove = 0L
                detectDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        angle = screen.phi.value
                        screen.startTicks()
                    },
                    // Lifting commits; a cancelled drag is not a lift, so the wheel stays as it is.
                    onDragEnd = {
                        val omega = releaseOmega(tracker.calculateVelocity(), lastMove, SystemClock.uptimeMillis())
                        onRelease(omega, releaseDirection(omega, lastDir))
                    },
                ) { change, _ ->
                    val centre = Offset(size.width / 2f, size.height / 2f)
                    val from = change.previousPosition - centre
                    val to = change.position - centre
                    val step = wrapDegrees(angleOf(to.x, to.y) - angleOf(from.x, from.y))
                    if (step != 0f) lastDir = sign(step)
                    angle += step
                    tracker.addDataPoint(change.uptimeMillis, angle)
                    lastMove = change.uptimeMillis
                    change.consume()
                    screen.dir = lastDir
                    screen.follow(angle)
                }
            },
    ) {
        val unit = size.minDimension / BOARD
        val textScale = size.minDimension / BOARD.dp.toPx()
        val centre = center
        val radius = SEGMENT_RADIUS * unit
        val phi = screen.phi.value
        val dim = screen.dim.value
        val winner = screen.winner
        rotate(phi, pivot = centre) {
            SurpriseType.entries.forEachIndexed { index, type ->
                val alpha = if (winner == null || winner == type) 1f else lerp(1f, DIMMED, dim)
                drawArc(
                    color = segments[index % segments.size],
                    startAngle = -90f + index * SEGMENT_DEG,
                    sweepAngle = SEGMENT_DEG,
                    useCenter = true,
                    topLeft = centre - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2),
                    alpha = alpha,
                )
                rotate(index * SEGMENT_DEG + SEGMENT_DEG / 2, pivot = centre) {
                    if (screen.flown != type) {
                        val glyphSize = GLYPH_SIZE * unit
                        translate(centre.x - glyphSize / 2, centre.y - GLYPH_RADIUS * unit - glyphSize / 2) {
                            drawGlyph(glyphs[index], glyphSize, scheme.onPrimary.copy(alpha = alpha))
                        }
                    }
                    val label = textMeasurer.measure(type.label, labelStyle.copy(fontSize = LABEL_SIZE.sp * textScale))
                    drawText(
                        textLayoutResult = label,
                        color = scheme.onPrimary,
                        alpha = alpha,
                        topLeft = Offset(
                            x = centre.x - label.size.width / 2f,
                            y = centre.y - LABEL_BASELINE * unit - label.firstBaseline,
                        ),
                    )
                }
            }
            repeat(SurpriseType.entries.size) { index ->
                rotate(index * SEGMENT_DEG, pivot = centre) {
                    drawLine(scheme.surface, centre, centre - Offset(0f, radius), SEPARATOR_WIDTH * unit)
                }
            }
            if (winner != null && dim > 0f) {
                drawArc(
                    color = scheme.onSurface,
                    startAngle = -90f + winner.ordinal * SEGMENT_DEG,
                    sweepAngle = SEGMENT_DEG,
                    useCenter = true,
                    topLeft = centre - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2),
                    alpha = dim,
                    style = Stroke(RING_WIDTH * unit, join = StrokeJoin.Round),
                )
            }
            drawCircle(scheme.onSurface, RIM_RADIUS * unit, centre, style = Stroke(RIM_WIDTH * unit))
            repeat(SurpriseType.entries.size) { index ->
                rotate(index * SEGMENT_DEG, pivot = centre) {
                    drawCircle(scheme.surface, PEG_RADIUS * unit, centre - Offset(0f, RIM_RADIUS * unit))
                }
            }
        }
        drawCircle(scheme.surface, HUB_RADIUS * unit, centre)
        drawCircle(scheme.onSurface, HUB_RADIUS * unit, centre, style = Stroke(HUB_WIDTH * unit))
        drawCircle(scheme.onSurface, HUB_DOT * unit, centre)
        // The pointer (flap): pushed by the coming peg, snapped back at the crossing.
        val pointer = Path().apply {
            moveTo(centre.x - POINTER_HALF_WIDTH * unit, 0f)
            lineTo(centre.x + POINTER_HALF_WIDTH * unit, 0f)
            lineTo(centre.x, POINTER_LENGTH * unit)
            close()
        }
        rotate(flapperRotation(phi, screen.dir, screen.flap.value), pivot = Offset(centre.x, POINTER_PIVOT_Y * unit)) {
            drawPath(pointer, scheme.onSurface)
            drawPath(pointer, scheme.surface, style = Stroke(POINTER_STROKE * unit, join = StrokeJoin.Round))
        }
    }
}

/** A type glyph, [size] square, tinted [color]. */
private fun DrawScope.drawGlyph(glyph: Painter, size: Float, color: Color) {
    with(glyph) { draw(Size(size, size), colorFilter = ColorFilter.tint(color)) }
}

/** «¡Girar!», the wheel's Primary. */
private const val SPIN_TEXT = "¡Girar!"

/** «¡Girar!» while the wheel turns (text 100). */
private const val SPIN_BUSY_TEXT = "Girando…"

/** «¡Girar!»'s state: ready until the wheel is released, then busy until the result takes its place. */
internal fun spinButtonState(ready: Boolean): PrimaryState = primaryState(enabled = true, busy = !ready)

/** «¡Girar!»'s words, «Girando…» while the wheel turns. */
internal fun spinLabel(ready: Boolean): String = primaryLabel(SPIN_TEXT, busy = !ready, busyText = SPIN_BUSY_TEXT)

/**
 * The row under the wheel. «¡Girar!» spins it with a tap (B1: pressed to 0.96
 * with a key haptic); at the release it becomes the busy «Girando…», its fill
 * and label crossfading in 150 ms; once the wheel stopped, the result line
 * takes its place (R5b).
 */
@Composable
private fun SpinRowView(row: SpinRow, haptics: Haptics, onSpin: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val alfa = MaterialTheme.typography.titleMedium
    Crossfade(
        targetState = row as? SpinRow.Result,
        animationSpec = tween(FADE_MS, easing = Standard),
        label = "spinRow",
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppButtonSize.Full),
    ) { result ->
        if (result == null) {
            SpinButton(ready = row == SpinRow.Ready, haptics = haptics, onSpin = onSpin)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppButtonSize.Full)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            ) {
                Icon(
                    painter = painterResource(result.type.glyph),
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "Sorpresa: ${result.type.label}",
                    color = scheme.primary,
                    style = alfa,
                )
            }
        }
    }
}

/**
 * «¡Girar!», the set's Primary (UX batch F2), drawn here because it keeps its
 * own press: pressed to 0.96 with the key haptic on the touch-down (B1), which
 * a Material button would hold until the lift inside the day's scroll. Its
 * look is the set's ([primaryLook]): the primary with its tinted shadow, then
 * busy, «Girando…» on the primary at 85 %, until the result takes its place.
 */
@Composable
private fun SpinButton(ready: Boolean, haptics: Haptics, onSpin: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    val interaction = remember { MutableInteractionSource() }
    val currentReady by rememberUpdatedState(ready)
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Press && currentReady) haptics.perform(Haptic.PRESS) }
    }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && ready) 0.96f else 1f,
        animationSpec = if (pressed && ready) tween(100, easing = Standard) else spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "press",
    )
    val look = primaryLook(scheme, spinButtonState(ready), pressed)
    val chip = tween<Color>(FADE_MS, easing = Standard)
    val fill by animateColorAsState(look.container, chip, label = "fill")
    val elevation by animateDpAsState(look.shadow, tween(FADE_MS, easing = Standard), label = "lift")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppButtonSize.Full)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation, shape, clip = false, ambientColor = scheme.primary, spotColor = scheme.primary)
            .clip(shape)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = ready,
                role = Role.Button,
                onClick = onSpin,
            )
            .padding(horizontal = AppButtonSize.FullPadding),
    ) {
        Crossfade(targetState = ready, animationSpec = tween(FADE_MS, easing = Standard), label = "label") { isReady ->
            Text(
                text = spinLabel(isReady),
                color = look.content,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = if (isReady) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
