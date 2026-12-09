package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/**
 * A screen's motion time from its first frame with data (t = 0), in app ms
 * under the animator duration scale, so the batch's waits follow "Quitar
 * animaciones" as its tweens do.
 */
class MotionClock private constructor(private val startNanos: Long, private val scale: Float) {
    private fun realMs() = (System.nanoTime() - startNanos) / 1_000_000

    /** App ms since t = 0. */
    fun now(): Long = if (scale <= 0f) 0L else (realMs() / scale).toLong()

    /** Waits until [ms] after t = 0. */
    suspend fun until(ms: Long) {
        val wait = scaledMillis(ms, scale) - realMs()
        if (wait > 0) delay(wait)
    }

    companion object {
        /** t = 0 is now, under the calling coroutine's animator duration scale. */
        suspend fun start(): MotionClock =
            MotionClock(System.nanoTime(), coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f)
    }
}

/**
 * One pencil mark's draw-on: its time runs 0 → 1 over [draw]'s duration and
 * gives each stroke's progress. A mark already seen, or shown while animations
 * are off, starts [drawn] and stays still.
 */
@Stable
class MarkInk(val draw: PencilDraw, drawn: Boolean) {
    /** Whether it was whole from its first frame, so nothing queues it. */
    val startedDrawn: Boolean = drawn

    private val time = Animatable(if (drawn) 1f else 0f)

    /** Whether the mark has been in view, or scrolled past (the off-screen trigger). */
    internal var reached by mutableStateOf(false)

    /** Stroke [stroke]'s progress now. Read it while drawing, so the motion only redraws. */
    fun progress(stroke: Int): Float = draw.progress(time.value * draw.durationMs, stroke)

    /** Draws the mark on from where it is: its strokes carry their own curve. */
    suspend fun drawOn() {
        time.animateTo(1f, tween(draw.durationMs.toInt(), easing = LinearEasing))
    }

    /** Shows the whole mark at once. */
    suspend fun finish() {
        time.snapTo(1f)
    }
}

/** Tells [ink] when its mark comes into view, or is scrolled past; nothing for a still mark. */
fun Modifier.markInView(ink: MarkInk?): Modifier =
    if (ink == null || ink.startedDrawn) {
        this
    } else {
        onGloballyPositioned { coordinates ->
            if (!ink.reached) {
                val center = coordinates.positionInRoot().y + coordinates.size.height / 2f
                ink.reached = markReached(center, coordinates.findRootCoordinates().size.height.toFloat())
            }
        }
    }

/**
 * The pencil marks of one screen for one [person] (x-lapiz, "Finger and
 * time"): the seen set, read once when the screen opens, each mark's ink, and
 * the queue that draws the new ones. Remember one per screen and day: what it
 * draws is written as seen, so the next one shows it still.
 */
@Stable
class MarkQueue(private val person: String, private val seen: PencilSeen, val animate: Boolean) {
    private val entry: Set<String> = seen.snapshot(person)
    private val inks = HashMap<String, MarkInk>()
    private val queued = HashSet<String>()
    private val newMarks = mutableStateListOf<PendingMark>()
    private val unlanded = mutableStateListOf<String>()

    /** [mark]'s ink: still once [person] has seen it, or with animations off; to draw otherwise. */
    fun ink(mark: PendingMark): MarkInk =
        inks.getOrPut(mark.id) { MarkInk(mark.draw, drawn = !animate || mark.id in entry) }

    /**
     * Queues the new marks among [marks], each with its ink, from [first] ms
     * after t = 0 ([queueSchedule]), and returns each one's slot by id. A mark
     * already queued keeps its place. With animations off every mark is whole
     * already: the new ones are only written as seen.
     */
    fun play(
        scope: CoroutineScope,
        clock: MotionClock,
        marks: List<Pair<PendingMark, MarkInk>>,
        first: Long,
    ): Map<String, Long> {
        val waiting = marks.filter { (mark, _) -> mark.id !in queued }
        waiting.forEach { (mark, _) -> queued += mark.id }
        if (!animate) {
            waiting.forEach { (mark, _) -> if (mark.stored && mark.id !in entry) seen.markSeen(person, mark.id) }
            return emptyMap()
        }
        val inkOf = waiting.toMap()
        val schedule = queueSchedule(waiting.filter { (_, ink) -> !ink.startedDrawn }.map { it.first }, first)
        schedule.forEach { (mark, slot) ->
            newMarks += mark
            unlanded += mark.id
            scope.launch {
                try {
                    drawWhenInView(clock, mark, inkOf.getValue(mark), slot)
                } finally {
                    unlanded -= mark.id
                }
            }
        }
        return schedule.associate { (mark, slot) -> mark.id to slot }
    }

    /**
     * Draws [mark] in its [slot], once it has been in view for the read delay.
     * It is seen from its first stroke: leaving mid-draw keeps it seen, leaving
     * before keeps it new, and a mark that never came into view stays new.
     */
    private suspend fun drawWhenInView(clock: MotionClock, mark: PendingMark, ink: MarkInk, slot: Long) {
        snapshotFlow { ink.reached }.first { it }
        clock.until(drawStart(slot, clock.now()))
        if (mark.stored) seen.markSeen(person, mark.id)
        ink.drawOn()
    }

    /** How many of [owner]'s new X the «Las X» count still waits for ([xToLand]). */
    fun landing(owner: String): Int = xToLand(newMarks, unlanded, owner)
}
