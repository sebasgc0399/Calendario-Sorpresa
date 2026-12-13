package com.calendariosorpresas.app.surprises

import androidx.compose.animation.core.CubicBezierEasing
import com.calendariosorpresas.app.ui.almanac.GridOpen
import com.calendariosorpresas.app.ui.almanac.SheetHandOff
import com.calendariosorpresas.app.ui.almanac.Timing

/*
 * The day's content slot, as data and rules (Video Studio's
 * `storyboards/almanaque/abrir-dia/SPEC.md` §4, W0-W6, and the sheet's path,
 * `../sorpresa/` H5-H6). The open never stretches: everything the day knows
 * before its read enters with the day, and only the block under the type
 * label waits, on a skeleton that rides the day's entrance. Times are uptime
 * ms; R is the lift, the open's start. Every value names its row.
 */

/** The path a day opened by: when its content enters, from R, and when the open lands. */
internal enum class DayOpening(entrance: Timing, val landsAtMs: Long) {
    /** From the grid's cell: the content enters with the day (O5), and the open lands at O6. */
    GRID(GridOpen.dayEnter, GridOpen.LANDED_MS),

    /** From the waiting sheet: the content rises once the day covers the sheet (H5), and the hand-off lands at H6. */
    SHEET(SheetHandOff.content, SheetHandOff.LANDED_MS),
    ;

    /** W1: the slot's first visible frame, the entrance's delay. A swap until then is a cut. */
    val showsAtMs: Long = entrance.delayMs.toLong()

    /** W2: the skeleton has come to rest with the entrance; a failure shows no sooner (W5). */
    val restsAtMs: Long = (entrance.delayMs + entrance.durationMs).toLong()
}

internal object DaySlotTiming {
    /** W3, W5 and W5r: the slot's crossfade, on the standard curve. */
    const val SWAP_MS = 200

    /** W4: the skeleton sits still this long once at rest, so a short wait does not look busy. */
    const val STILL_MS = 1_000L

    /** W5r: after «Reintentar», the breath starts this long after the tap. */
    const val RETRY_BREATH_MS = 1_200L

    /** W5: the read's patience, the 8 s «Otras ideas» waits too. Patience, not motion: never scaled. */
    const val TIMEOUT_MS = 8_000L

    /** W2: the skeleton's alpha at rest, where the breath starts. */
    const val REST_ALPHA = 0.85f

    /** W4: the breath's low point. */
    const val BREATH_ALPHA = 0.55f

    /** W4: each direction of the breath, a 2.4 s cycle. */
    const val BREATH_MS = 1_200

    /** W4: the breath's ease-in-out. */
    val BreathEasing = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)
}

/** What the content slot shows: the skeleton while the read waits, the content, or the error row. */
internal enum class SlotPhase { WAITING, READY, FAILED }

/** The slot's phase for the day's shared [read]. */
internal fun slotPhaseOf(read: DayReadState<*>): SlotPhase = when (read) {
    DayReadState.Waiting -> SlotPhase.WAITING
    is DayReadState.Ready -> SlotPhase.READY
    DayReadState.Failed -> SlotPhase.FAILED
}

/**
 * What the slot shows for its [read]: the content once read, even after the
 * timeout; the error row once the read [timedOut] (W5) or its failure is
 * [failureDue] ([SlotClock.failureShowsAt]); the skeleton until then.
 */
internal fun slotShows(read: SlotPhase, timedOut: Boolean, failureDue: Boolean): SlotPhase = when {
    read == SlotPhase.READY -> SlotPhase.READY
    timedOut || (read == SlotPhase.FAILED && failureDue) -> SlotPhase.FAILED
    else -> SlotPhase.WAITING
}

/**
 * One wait in the content slot: the [opening]'s clock from the lift
 * [liftAt] (R), restarted from the tap on «Reintentar» once [retryAt] (W5r).
 * [animate] is false with «Quitar animaciones»: every swap is a cut, while the
 * timeout and the breath's start keep their length (the slot then skips the
 * breath).
 */
internal data class SlotClock(
    val opening: DayOpening,
    val liftAt: Long,
    val retryAt: Long? = null,
    val animate: Boolean = true,
) {
    /** W1: whether the slot swaps at [at] with a cut: until it shows, so the content enters with the day, or without animations. */
    fun swapCuts(at: Long): Boolean = !animate || at <= liftAt + opening.showsAtMs

    /** W4 and W5r: when a skeleton still waiting starts to breathe. */
    val breathesAt: Long
        get() = retryAt?.plus(DaySlotTiming.RETRY_BREATH_MS) ?: (liftAt + opening.restsAtMs + DaySlotTiming.STILL_MS)

    /** W5 and W5r: when a read still waiting gives up. */
    val timesOutAt: Long get() = (retryAt ?: liftAt) + DaySlotTiming.TIMEOUT_MS

    /**
     * W5: when a read that failed at [failedAt] shows the error row: no sooner
     * than the open came to rest, so it never cuts the open's motion, nor
     * before the retry's crossfade back ended; at once without animations.
     */
    fun failureShowsAt(failedAt: Long): Long = if (!animate) {
        failedAt
    } else {
        maxOf(failedAt, retryAt?.plus(DaySlotTiming.SWAP_MS) ?: (liftAt + opening.restsAtMs))
    }

    /** W1 and W3: when content ready at [readyAt] is fully in the slot. */
    fun contentInAt(readyAt: Long): Long = if (swapCuts(readyAt)) readyAt else readyAt + DaySlotTiming.SWAP_MS

    /**
     * W6: when the first open's `CONFIRM` fires for content ready at
     * [readyAt]: once the open has landed and the content is in, whichever is
     * last. [DayArrival] meets the two as they happen.
     */
    fun confirmsAt(readyAt: Long): Long = maxOf(if (animate) liftAt + opening.landsAtMs else liftAt, contentInAt(readyAt))
}

/** The skeleton's shapes, each in its content's box (U1.8). */
internal enum class DaySkeletonShape {
    /** A message's rule lines. */
    LINES,

    /** A print's frame. */
    PHOTOS,

    /** A video's or an audio's [CassettePlaceholder]. */
    CASSETTE,

    /** A challenge's or a voucher's card outline. */
    CARD,
}

/** The skeleton for the [type] known before the read (the grid's fill, the sheet's surprise); a message's lines without one. */
internal fun daySkeletonShape(type: SurpriseType?): DaySkeletonShape = when (type) {
    SurpriseType.MESSAGE, null -> DaySkeletonShape.LINES
    SurpriseType.PHOTO -> DaySkeletonShape.PHOTOS
    SurpriseType.VIDEO, SurpriseType.AUDIO -> DaySkeletonShape.CASSETTE
    SurpriseType.CHALLENGE, SurpriseType.VOUCHER -> DaySkeletonShape.CARD
}

/** The message skeleton's three rule lines, as shares of the slot's width. */
internal val MESSAGE_LINE_WIDTHS = listOf(1f, 1f, 0.62f)

/**
 * W6, "content in": the open day's `CONFIRM` waits for both its landing (O6,
 * or the hand-off's H6) and its content fully in the slot, whichever comes
 * last, so it never fires over the skeleton or the error row. [left] clears
 * the landing at a back: content that comes in while the day leaves confirms
 * nothing, and the next open confirms. Content is counted per page, so a page
 * of the same day that is still leaving does not take a new page's out.
 *
 * While a back gesture holds the day under the finger ([landed]'s and
 * [contentIn]'s `held`), both are recorded but nothing is content in: a
 * cancel brings the day back to rest, where it lands again and confirms if
 * its content is in; a commit is a back, and confirms nothing.
 */
internal class DayArrival<K> {
    private var landed: K? = null
    private val pages = mutableMapOf<K, Int>()

    /** [key] has landed: true when its content is already in and no gesture [held] it, so content in is now. */
    fun landed(key: K, held: Boolean = false): Boolean {
        landed = key
        return !held && (pages[key] ?: 0) > 0
    }

    /** [key]'s content is fully in on one page: true when it has already landed and no gesture [held] it, so content in is now. */
    fun contentIn(key: K, held: Boolean = false): Boolean {
        pages[key] = (pages[key] ?: 0) + 1
        return !held && landed == key
    }

    /** [key]'s content left one page: a retry brought the skeleton back, or the page is gone. */
    fun contentOut(key: K) {
        val left = (pages[key] ?: 0) - 1
        if (left > 0) pages[key] = left else pages -= key
    }

    /** The open day left: nothing is content in until the next landing. */
    fun left() {
        landed = null
    }
}
