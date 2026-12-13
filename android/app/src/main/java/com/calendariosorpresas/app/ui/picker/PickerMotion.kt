package com.calendariosorpresas.app.ui.picker

import com.calendariosorpresas.app.ui.almanac.AccelerateEasing
import com.calendariosorpresas.app.ui.almanac.DecelerateEasing
import com.calendariosorpresas.app.ui.almanac.NumberFlight
import com.calendariosorpresas.app.ui.almanac.PencilEasing
import com.calendariosorpresas.app.ui.almanac.StandardEasing
import com.calendariosorpresas.app.ui.almanac.Timing

/*
 * The picker's timing table (Video Studio's
 * `storyboards/almanaque/selector-cumple/SPEC.md`, §1-§4 and "The step
 * caption"): every row's numbers, timed from the lift R that starts its
 * move. The press veil (M1, D0, C0, Q0) is the batch's `PressVeilMotion`.
 * «Quitar» (§5, Q1-Q4) moves nothing in the picker: the screen closes. With
 * «Quitar animaciones» every move is a cut and the circle is whole at once;
 * the hold (D2) stays, a pause to read the mark, not motion (A11).
 */
internal object PickerTiming {
    /** M2a-M2b, C1: the sheet grows into the page, its band 14.4 → 28 (14 → 28) riding the bounds. */
    val sheetGrow = Timing(400, 0, StandardEasing)

    /** M2c: the other 11 sheets and the sheet's face leave (Main's O4). */
    val gridLeave = Timing(90, 0, AccelerateEasing)

    /** M2d, C4: the page's content enters; the days and the arrow also rise [RISE_DP] (abrir-dia's O5). */
    val pageEnter = Timing(300, 100, StandardEasing)

    /** M2d, C4: the rise. */
    const val RISE_DP = 24f

    /** M3b: the page's content leaves (abrir-dia's A2). */
    val pageLeave = Timing(90, 0, AccelerateEasing)

    /** M3c: the page shrinks back into its sheet, band 28 → 14.4 (abrir-dia's A3). */
    val sheetShrink = Timing(300, 0, DecelerateEasing)

    /** M3d: the other 11 sheets and the face return (abrir-dia's A4). */
    val gridReturn = Timing(210, 90, DecelerateEasing)

    /** D1: the pencil circle draws on, 44 × 50 around the number; `CONFIRM` at its end, once per choice. */
    val circle = Timing(450, 0, PencilEasing)

    /** D2: the person sees their mark; a delay, not motion. */
    const val HOLD_MS = 200L

    /** Moving the mark: the old circle fades out while the new one draws from zero. */
    val markFade = Timing(90, 0, AccelerateEasing)

    /** D3a-D3b, C2: the number and its circle fly as a pair on one ArcAbove leg (abrir-dia's O3). */
    val flight = NumberFlight.Arc(400, StandardEasing)

    /** D3c: the page shrinks into the month's sheet, band 28 → 14. */
    val sheetToResult = Timing(400, 0, StandardEasing)

    /** D3d: the other days, the arrow and the band's name leave. */
    val pageFade = Timing(90, 0, AccelerateEasing)

    /** D3e: «Cambiar» (and an anniversary's «Quitar») and the sheet's caps enter. */
    val resultEnter = Timing(300, 100, StandardEasing)

    /** C3: «Cambiar» (and an anniversary's «Quitar») and the caps leave. */
    val resultLeave = Timing(90, 0, AccelerateEasing)

    /**
     * «Tu cuenta»'s hero page (B3): its action block leaves on «Cambiar» as
     * the other sheets leave on M2 (M2c, Main's O4). The same row, not a new one.
     */
    val actionsLeave: Timing get() = gridLeave

    /**
     * The hero page's action block enters on D3 as «Cambiar» does beside the
     * inline sheet (D3e: O5's tween, 300 ms STD from D3's start + 100). The
     * same row, not a new one.
     */
    val actionsEnter: Timing get() = resultEnter

    /** D3f, C5: the region's height, 464.8 ↔ 126; on P1 and P4 the button under it rides with it. */
    val region = Timing(400, 0, StandardEasing)

    /**
     * M2s, M3s, D3s, C1s: the step caption's crossfade, the old line out and
     * the new one in, from its step's own trigger (M2's and «Cambiar»'s lift,
     * the arrow's lift or the back's commit, D3's start).
     */
    val captionFade = Timing(150, 0, StandardEasing)

    /** D4: from the lift on a day to the result at rest, 450 + 200 + 400. */
    const val CHOICE_AT_REST_MS = 1050L
}

/** How long [move] runs from its lift: until its longest row ends (M2e, M3e, D4, C6). */
internal fun moveDurationMs(move: PickerMove): Int = when (move) {
    is PickerMove.OpenMonth -> PickerTiming.sheetGrow.durationMs
    is PickerMove.Back -> PickerTiming.sheetShrink.durationMs
    is PickerMove.Choose -> PickerTiming.sheetToResult.durationMs
    is PickerMove.Change -> PickerTiming.sheetGrow.durationMs
}

/** This row's eased share of its way [ms] after its move's lift: 0 until its delay ends, 1 from its end. */
internal fun Timing.fractionAt(ms: Float): Float {
    val linear = (ms - delayMs) / durationMs
    return when {
        linear <= 0f -> 0f
        linear >= 1f -> 1f
        else -> easing.transform(linear)
    }
}

/**
 * The predictive back's play time (selector-cumple §2, as abrir-dia's day
 * screen does it): the gesture's [progress] seeks [move] (M3), so its rows
 * run on their own curves under the finger.
 */
internal fun seekMs(move: PickerMove, progress: Float): Float = progress.coerceIn(0f, 1f) * moveDurationMs(move)
