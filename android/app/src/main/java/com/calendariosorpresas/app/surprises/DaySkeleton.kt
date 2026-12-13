package com.calendariosorpresas.app.surprises

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.almanac.StandardEasing
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.almanac.scaledDelay
import com.calendariosorpresas.app.ui.theme.LocalPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The skeleton's words, for TalkBack only (abrir-dia §4): the screen never shows them. */
private const val OPENING_SPOKEN = "Abriendo…"

/**
 * A challenge's or a voucher's card outline: a one-line title and two lines of
 * words (boards Abrir-Reto and Abrir-Vale). The cards grow with their words,
 * so this is the common case's height, and longer content grows downward.
 */
private val CardSkeletonHeight = 168.dp

/**
 * How a day's content slot waits ([DayContentSlot]): the clock of the
 * [opening] the day came by, the [skeleton]'s shape, and W6's "content in":
 * [onContentIn] once the content is fully in the slot, [onContentOut] once it
 * left (a retry, or the page is gone). The album's day has no open to land,
 * so its defaults confirm nothing.
 */
internal class DaySlot(
    val opening: DayOpening = DayOpening.GRID,
    val skeleton: DaySkeletonShape = DaySkeletonShape.LINES,
    val onContentIn: () -> Unit = {},
    val onContentOut: () -> Unit = {},
)

/**
 * The block under the day's type label that its read fills (abrir-dia §4).
 * Everything above it enters with the day as it always did; only this block
 * waits. From the slot's first frame, the open's start R:
 *
 * - [content] when the read is in by the slot's first visible frame (W1),
 *   with no skeleton;
 * - else the skeleton, which rides the day's entrance (W2), crossfades to
 *   the content in 200 ms when it comes (W3), and breathes from R + 1400
 *   (W4);
 * - the error row with [error] and «Reintentar» at R + 8000, or once a
 *   failed read no longer cuts the open (W5); «Reintentar» calls [onRetry],
 *   brings the skeleton back and restarts the timers from its tap (W5r).
 *
 * [phase] is the read's ([slotPhaseOf]). The timers are patience, not motion:
 * they use `delay()`, so «Quitar animaciones» keeps them, while every swap is
 * then a cut and the skeleton stays still. The rules are [SlotClock]'s.
 */
@Composable
internal fun DayContentSlot(
    phase: SlotPhase,
    slot: DaySlot = DaySlot(),
    error: String,
    onRetry: () -> Unit,
    content: @Composable () -> Unit,
) {
    val animate = remember { animatorsEnabled() }
    val liftAt = remember { SystemClock.uptimeMillis() }
    var retryAt by remember { mutableStateOf<Long?>(null) }
    val clock = SlotClock(slot.opening, liftAt, retryAt, animate)

    var timedOut by remember(retryAt) { mutableStateOf(false) }
    LaunchedEffect(retryAt) {
        delay(clock.timesOutAt - SystemClock.uptimeMillis())
        timedOut = true
    }
    val failed = phase == SlotPhase.FAILED
    var failureDue by remember(retryAt) { mutableStateOf(false) }
    LaunchedEffect(retryAt, failed) {
        if (!failed) return@LaunchedEffect
        val now = SystemClock.uptimeMillis()
        delay(clock.failureShowsAt(now) - now)
        failureDue = true
    }

    val shows = slotShows(phase, timedOut, failureDue)
    // Taken as the swap happens: a cut until the slot shows, or without animations.
    val cuts = remember(shows) { clock.swapCuts(SystemClock.uptimeMillis()) }
    val currentContent by rememberUpdatedState(content)
    Crossfade(
        targetState = shows,
        animationSpec = if (cuts) snap() else tween(DaySlotTiming.SWAP_MS, easing = StandardEasing),
        label = "day content",
    ) { shown ->
        when (shown) {
            SlotPhase.READY -> currentContent()
            SlotPhase.WAITING -> DaySkeleton(slot.skeleton, clock.breathesAt, animate)
            SlotPhase.FAILED -> SlotError(error) {
                retryAt = SystemClock.uptimeMillis()
                onRetry()
            }
        }
    }

    // W6: the content is fully in once its crossfade has ended, or at once after a cut.
    val scope = rememberCoroutineScope()
    val contentIn by rememberUpdatedState(slot.onContentIn)
    val contentOut by rememberUpdatedState(slot.onContentOut)
    val ready = shows == SlotPhase.READY
    DisposableEffect(ready) {
        var isIn = false
        val arrival: Job? = if (ready) {
            scope.launch {
                if (!cuts) scaledDelay(DaySlotTiming.SWAP_MS.toLong())
                isIn = true
                contentIn()
            }
        } else {
            null
        }
        onDispose {
            arrival?.cancel()
            if (isIn) contentOut()
        }
    }
}

/** W5: the board's error row (Abrir-Estados): [text] and «Reintentar». */
@Composable
private fun SlotError(text: String, onRetry: () -> Unit) {
    StateLine(StateTile.FAILED, text) {
        TextButton(onClick = onRetry) { Text("Reintentar", style = MaterialTheme.typography.labelLarge) }
    }
}

/**
 * The skeleton (W2, W4): [shape] in the grid's rule ink, at rest at 0.85,
 * breathing from [breathesAt] when [animate]. TalkBack hears «Abriendo…» as
 * a polite live region; the screen never shows it.
 */
@Composable
private fun DaySkeleton(shape: DaySkeletonShape, breathesAt: Long, animate: Boolean) {
    val alpha = remember { Animatable(DaySlotTiming.REST_ALPHA) }
    if (animate) {
        LaunchedEffect(breathesAt) {
            // Patience, not motion: delay() keeps its length.
            delay(breathesAt - SystemClock.uptimeMillis())
            alpha.animateTo(
                DaySlotTiming.BREATH_ALPHA,
                infiniteRepeatable(tween(DaySlotTiming.BREATH_MS, easing = DaySlotTiming.BreathEasing), RepeatMode.Reverse),
            )
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha.value }
            .clearAndSetSemantics {
                contentDescription = OPENING_SPOKEN
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        // The grid's rule ink (#6A5B5E at 28 %, as in Album-Mes).
        val ink = LocalPalette.current.muted.copy(alpha = 0.28f)
        when (shape) {
            DaySkeletonShape.LINES -> MessageLines(ink)
            DaySkeletonShape.PHOTOS -> PrintFrame(ink)
            DaySkeletonShape.CASSETTE -> CassettePlaceholder(text = "", failed = false)
            DaySkeletonShape.CARD -> Box(
                Modifier
                    .fillMaxWidth()
                    .height(CardSkeletonHeight)
                    .border(1.dp, ink),
            )
        }
    }
}

/** A message's lines: a 1 dp rule under each line, at the body's own line height ([MESSAGE_LINE_WIDTHS]). */
@Composable
private fun MessageLines(ink: Color) {
    val line = with(LocalDensity.current) { MessageBodyLineHeight.toDp() }
    Column(Modifier.fillMaxWidth()) {
        MESSAGE_LINE_WIDTHS.forEach { width ->
            Box(
                Modifier
                    .fillMaxWidth(width)
                    .height(line)
                    .drawBehind {
                        val rule = 1.dp.toPx()
                        drawRect(ink, Offset(0f, size.height - rule), Size(size.width, rule))
                    },
            )
        }
    }
}

/**
 * One print's frame and its photo's slot, at the album's size for a single
 * print ([PhotoAlbum]'s 36 dp sides and 8 dp top and bottom; the print 280 ×
 * 322, its photo inset 12 dp with a 40 dp bottom margin).
 */
@Composable
private fun PrintFrame(ink: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(280f / 322f)
                .border(1.dp, ink)
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 40.dp),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(1.dp, ink),
            )
        }
    }
}
