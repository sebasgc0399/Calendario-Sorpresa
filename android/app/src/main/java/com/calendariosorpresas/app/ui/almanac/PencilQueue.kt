package com.calendariosorpresas.app.ui.almanac

import java.time.LocalDate

/** x-lapiz's read delay: the screen is there, the new mark is not yet. */
const val PENCIL_READ_MS = 300L

/** One stroke of an X, and the pencil lifted between its two strokes. */
const val PENCIL_STROKE_MS = 180L
const val PENCIL_LIFT_MS = 70L

/** New marks start this far apart, start to start, so they overlap. */
const val PENCIL_STAGGER_MS = 120L

/** The «Las X» count's crossfade once its X have landed ("fundido de 150 ms después de la X"). */
const val COUNT_FADE_MS = 150

/** How a pencil mark draws on: each stroke's progress, 0 to 1, by the time since the mark started. */
enum class PencilDraw(val durationMs: Long) {
    /** x-lapiz: two strokes of 180 ms with the pencil lifted 70 ms between them. */
    X(PENCIL_STROKE_MS * 2 + PENCIL_LIFT_MS),

    /** ritual U3: today's circle, one stroke. */
    CIRCLE(450L),
    ;

    /** Stroke [stroke]'s progress [elapsedMs] after the mark started, on the pencil curve; 1 is the whole stroke. */
    fun progress(elapsedMs: Float, stroke: Int): Float {
        val start = if (this == X) stroke * (PENCIL_STROKE_MS + PENCIL_LIFT_MS) else 0L
        val length = if (this == X) PENCIL_STROKE_MS else durationMs
        val linear = (elapsedMs - start) / length
        return when {
            linear <= 0f -> 0f
            linear >= 1f -> 1f
            else -> PencilEasing.transform(linear)
        }
    }
}

/** Where a mark sits. For the same date the grid's X comes before the card's: the cause before the tally. */
enum class MarkSurface { GRID, CARD }

/**
 * A mark a screen shows: its [id] in the seen store ([MarkIds]), the [date]
 * it records, its [surface] and how it [draw]s. [owner]: whose X it is, for
 * the «Las X» count; null for a mark no count includes. [stored]: whether
 * drawing it is written to the seen store (today's circle is the ritual's).
 */
data class PendingMark(
    val id: String,
    val date: LocalDate,
    val surface: MarkSurface = MarkSurface.GRID,
    val draw: PencilDraw = PencilDraw.X,
    val owner: String? = null,
    val stored: Boolean = true,
)

/** New marks in one queue: by date, the grid before the card on the same date (decision 1, x-lapiz §2). */
fun drawOrder(marks: Collection<PendingMark>): List<PendingMark> =
    marks.sortedWith(compareBy<PendingMark>({ it.date }, { it.surface }))

/** Each of [marks] with its slot: in draw order from [first], 120 ms apart, start to start. */
fun queueSchedule(marks: Collection<PendingMark>, first: Long): List<Pair<PendingMark, Long>> =
    drawOrder(marks).mapIndexed { i, mark -> mark to first + PENCIL_STAGGER_MS * i }

/**
 * When a mark starts drawing: in its [scheduled] slot, but never before it
 * has been in view for the read delay. A mark below the fold starts its read
 * delay when it scrolls into view ([inViewAt]), so it is seen drawing (the
 * off-screen trigger, approved by the user).
 */
fun drawStart(scheduled: Long, inViewAt: Long): Long = maxOf(scheduled, inViewAt + PENCIL_READ_MS)

/**
 * Whether a mark is on screen: its middle ([centerY]) between the screen's top
 * and its bottom. A mark flung past, above the screen, is off it again, so it
 * never draws up there (L28: it draws once it is seen).
 */
fun markOnScreen(centerY: Float, viewportBottom: Float): Boolean = centerY >= 0f && centerY < viewportBottom

/**
 * The «Las X» count while [landing] new X of it are still to land: the count
 * without them, then its value (x-lapiz §3). When more X are landing than it
 * holds (some X came before a payment), it shows its value.
 */
fun countBefore(count: Long, landing: Int): Long = if (landing in 1..count) count - landing else count

/**
 * How many of [owner]'s new X the count still waits for, once per date (a
 * day's X on the grid and on the card is one X): all of them while any is
 * [unlanded], none after the last one lands.
 */
fun xToLand(newMarks: List<PendingMark>, unlanded: Collection<String>, owner: String): Int {
    val own = newMarks.filter { it.owner == owner }
    return if (own.none { it.id in unlanded }) 0 else own.map { it.date }.distinct().size
}
