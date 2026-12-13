package com.calendariosorpresas.app.notifications

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.calendariosorpresas.app.calendar.PressStep
import com.calendariosorpresas.app.calendar.cellPressHaptic
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.PencilEasing
import com.calendariosorpresas.app.ui.almanac.SheetHandOff
import com.calendariosorpresas.app.ui.almanac.SpringMotion
import com.calendariosorpresas.app.ui.almanac.Timing

/*
 * The waiting sheet's own motion (board Abrir-Aviso; Video Studio's
 * `storyboards/almanaque/sorpresa/SPEC.md`): the pad's corner peel (E2), the
 * special day's pencil circle (E3), the short variant of a sheet already
 * seen that day (§3), and the press on «Abrir la sorpresa» that starts the
 * hand-off (§2, H1-H2), as data and rules the sheet draws from. Every value
 * names its row; the waits go through `scaledDelay`, so «Quitar animaciones»
 * shows the sheet at rest at once.
 */

/** The entry, timed from the first frame with data, once the daily ritual has ended (sorpresa §1). */
internal object AvisoEntryTimes {
    /** E0: the page alone, so the person sees where they are, before the sheet rises. */
    const val RISE_WAIT_MS = 350L

    /** E1's rise (within 0.4 dp at 333) and its 150 ms of stillness: the corner peels at 833. */
    const val PEEL_WAIT_MS = 333L + 150L

    /** E2: the fold `f` 0 → 1, peaking at 1.068 (+169) and settling (+273.5). */
    val peel = SpringMotion(dampingRatio = 0.65f, stiffness = 600f)

    /** E3: the special day's circle draws in 450 ms, 274 after the peel starts, on the pencil's curve. */
    val circle = Timing(450, 274, PencilEasing)

    /** E3: the 1.1-turn circle passes its start here, 295 ms into its draw (1402): it closes. */
    const val CIRCLE_CLOSE = 0.9144f
}

/** Board Abrir-Aviso's fold: from 54 % of the top sheet's height up its right edge to 48 % of its width along its foot. */
private const val FOLD_UP = 0.54f
private const val FOLD_ALONG = 0.48f

/**
 * The pad's top sheet folded to [f] (sorpresa, "The peel's geometry"): the
 * [sheet] polygon to clip it to, the [flap] triangle (the cut corner mirrored
 * across the fold line), and the ends of the flap's gradient, from the
 * crease's corner ([creaseEnd], dark) to its tip ([tipEnd], light).
 */
internal data class Peel(val sheet: List<Offset>, val flap: List<Offset>, val creaseEnd: Offset, val tipEnd: Offset)

/**
 * The fold at [f] on a top sheet [width] × [height]: `a = f × 0.54 × height`
 * up the right edge and `b = f × 0.48 × width` along the foot (71.28 and
 * 71.04 dp on the board's 148 × 132). f = 0 is flat, f = 1 the board's rest
 * picture; the spring's overshoot (1.068) follows the same formulas.
 */
internal fun peel(f: Float, width: Float, height: Float): Peel {
    val a = f * FOLD_UP * height
    val b = f * FOLD_ALONG * width
    val onEdge = Offset(width, height - a)
    val onFoot = Offset(width - b, height)
    val tip = Offset(width - b, height - a)
    return Peel(
        sheet = listOf(Offset.Zero, Offset(width, 0f), onEdge, onFoot, Offset(0f, height)),
        flap = listOf(onEdge, onFoot, tip),
        creaseEnd = Offset(width, height),
        tipEnd = tip,
    )
}

/** The flap's shadow (−1, 2 dp, blurred 2 dp): the ink at 28 % on a light palette, black on a dark one, as the scrim. */
internal fun flapShadow(isDark: Boolean, ink: Color): Color = (if (isDark) Color.Black else ink).copy(alpha = 0.28f)

/** How the sheet comes in (sorpresa §3), chosen once at its entry. */
internal enum class AvisoEntry {
    /** A normal day, the first sheet of that day: E0-E2, the sheet rises flat, then the corner peels. */
    PEEL,

    /** A special day, the first sheet of that day: E0-E3, the peel, then the circle, with `CONFIRM` at its close. */
    PEEL_AND_CIRCLE,

    /** A sheet seen that day already: E0-E1 only, the corner at rest and a special day's circle drawn; no haptic. */
    AT_REST,
}

/**
 * The entry for a [special] day's sheet, or a normal one's: at rest once it
 * was [seenThatDay] (the device's flag, written at the peel's start on a
 * normal day and at the circle's close on a special one).
 */
internal fun avisoEntry(special: Boolean, seenThatDay: Boolean): AvisoEntry = when {
    seenThatDay -> AvisoEntry.AT_REST
    special -> AvisoEntry.PEEL_AND_CIRCLE
    else -> AvisoEntry.PEEL
}

/**
 * Whether the circle, drawn to [progress], closes now with its `CONFIRM`
 * (the couple's answer 63) and marks the sheet seen: only on the entry that
 * draws it, once it passes its start, unless a tap on «Abrir la sorpresa»
 * [tapped] it to rest first (decision 9) or the sheet is [leaving] (not seen:
 * it plays in full next time). At scale 0 the draw reaches 1 at once, so it
 * confirms at entry (decision 10).
 */
internal fun circleConfirms(entry: AvisoEntry, progress: Float, tapped: Boolean, leaving: Boolean): Boolean =
    entry == AvisoEntry.PEEL_AND_CIRCLE && progress >= AvisoEntryTimes.CIRCLE_CLOSE && !tapped && !leaving

/**
 * «Abrir la sorpresa» on each [interaction] of its press, read from the
 * touch-down (sorpresa H1, H2): down to 0.96 on STD over 100 ms, held while
 * the finger stays; back on the lift's spring, and on a cancel's the same.
 */
internal fun sheetPress(interaction: Interaction): PressStep? = when (interaction) {
    is PressInteraction.Press -> PressStep(SheetHandOff.PRESS_SCALE, press = SheetHandOff.press)
    is PressInteraction.Release, is PressInteraction.Cancel -> PressStep(1f, settle = SheetHandOff.pressRelease)
    else -> null
}

/** The press's haptic (sorpresa, "Haptics"): `VIRTUAL_KEY` at the touch-down, `VIRTUAL_KEY_RELEASE` at a lift inside, as a cell that opens. */
internal fun sheetPressHaptic(interaction: Interaction): Haptic? = cellPressHaptic(interaction, opens = true)
