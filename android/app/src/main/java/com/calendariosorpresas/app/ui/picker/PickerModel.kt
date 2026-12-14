package com.calendariosorpresas.app.ui.picker

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction
import com.calendariosorpresas.app.calendar.cellPressHaptic
import com.calendariosorpresas.app.ui.almanac.Haptic
import java.time.MonthDay

/*
 * The picker's states and rules (U2.4, U2.5, U2.6 and Video Studio's
 * `storyboards/almanaque/selector-cumple/SPEC.md`): the three views, the
 * moves between them, the mark on a page and the touches each part takes.
 * The motion itself is in PickerMotion.kt and PickerScene.kt.
 */

/** Which date the picker sets: a person's birthday, or one of the couple's anniversaries (76 B, the same picker). */
internal enum class PickerMode { BIRTHDAY, ANNIVERSARY }

/** The result's text buttons: «Cambiar», an anniversary's «Cambiar nombre» (RENAME) and «Quitar». */
internal enum class ResultButton { CAMBIAR, RENAME, QUITAR }

/**
 * The result's buttons in [mode] on [layout], in the inline column's order
 * (the hero's block reads it bottom up): «Cambiar»; an anniversary's adds
 * «Quitar» under it (86 A), a birthday's never. On «Tu cuenta»'s hero an
 * anniversary also has «Cambiar nombre» between them (answer 105); beside the
 * inline sheet only the pair fits.
 */
internal fun resultButtons(mode: PickerMode, layout: ResultLayout = ResultLayout.INLINE): List<ResultButton> = when (mode) {
    PickerMode.BIRTHDAY -> listOf(ResultButton.CAMBIAR)
    PickerMode.ANNIVERSARY -> when (layout) {
        ResultLayout.INLINE -> listOf(ResultButton.CAMBIAR, ResultButton.QUITAR)
        ResultLayout.HERO -> listOf(ResultButton.CAMBIAR, ResultButton.RENAME, ResultButton.QUITAR)
    }
}

/** What the picker shows at rest. */
internal sealed interface PickerView {
    /** Step 1: the twelve month sheets, 3 × 4. */
    data object Grid : PickerView

    /** Step 2: [month]'s page, its days in 7 columns. */
    data class Page(val month: Int) : PickerView

    /** The month's sheet reading «7 / ABRIL», with «Cambiar» (and an anniversary's «Quitar»). */
    data class Result(val date: MonthDay) : PickerView
}

/**
 * Where the picker starts: on [saved]'s result when [startOnResult] («Tu
 * cuenta» with a saved birthday, an anniversary's row), with no motion;
 * otherwise, or with nothing saved, on the grid.
 */
internal fun initialView(saved: MonthDay?, startOnResult: Boolean): PickerView =
    if (startOnResult && saved != null) PickerView.Result(saved) else PickerView.Grid

/**
 * The day [month]'s page shows circled when it opens: [saved]'s, on its own
 * month only, drawn whole and still (the pencil draws only for a new choice).
 */
internal fun pageMark(month: Int, saved: MonthDay?): Int? = saved?.takeIf { it.monthValue == month }?.dayOfMonth

/** A move between two views, timed from the lift that starts it (R). */
internal sealed interface PickerMove {
    /** The view it ends on. */
    val to: PickerView

    /** M1-M2: a month sheet opens into its page. */
    data class OpenMonth(val month: Int) : PickerMove {
        override val to: PickerView get() = PickerView.Page(month)
    }

    /** M3: the page's arrow, a 3-button back or the back gesture: the page shrinks back into its sheet. */
    data class Back(val month: Int) : PickerMove {
        override val to: PickerView get() = PickerView.Grid
    }

    /** D3: after the circle and its hold, the number flies to the sheet while the page shrinks into it. */
    data class Choose(val date: MonthDay) : PickerMove {
        override val to: PickerView get() = PickerView.Result(date)
    }

    /** C1-C6: «Cambiar» opens the month again, the number going home into its cell. */
    data class Change(val date: MonthDay) : PickerMove {
        override val to: PickerView get() = PickerView.Page(date.monthValue)
    }

    // «Quitar» (A17, decided at T38) has no move here: the screen deletes the anniversary and closes back to
    // «Tu cuenta», with the picker as it is.
}

/** What a tap on a day of the page does. */
internal enum class DayTap {
    /** Nothing: it is the day whose circle is drawing or holding (A12); it still gets its touch feedback. */
    KEEP,

    /** A new choice: its circle draws from zero, `CONFIRM` when it closes, then the hold and the flight. */
    CHOOSE,
}

/**
 * A tap on [tapped], the page's [mark] being [choosing] (its circle drawing
 * or holding): the marked day changes nothing then (A12); any other day, or
 * any day once the page is still, is a new choice.
 */
internal fun dayTap(tapped: Int, mark: Int?, choosing: Boolean): DayTap =
    if (choosing && tapped == mark) DayTap.KEEP else DayTap.CHOOSE

/** The circle that fades out in 90 ms as a choice of [tapped] moves the [mark] (D1 "Moving the mark"); null: none. */
internal fun fadingMark(tapped: Int, mark: Int?): Int? = mark?.takeIf { it != tapped }

/** What a finger presses. */
internal enum class PressTarget { SHEET, DAY, ARROW, CAMBIAR, RENAME, QUITAR }

/**
 * The haptic of [interaction] on [target] (selector-cumple §7): a month sheet
 * and a day give `VIRTUAL_KEY` on the touch-down and `VIRTUAL_KEY_RELEASE` at
 * a lift inside, as the grid's cell does; the result's buttons («Cambiar»,
 * «Cambiar nombre», «Quitar») the touch-down only (A17); the back arrow none.
 * A cancelled press keeps only the touch-down's.
 */
internal fun pickerPressHaptic(target: PressTarget, interaction: Interaction): Haptic? = when (target) {
    PressTarget.SHEET, PressTarget.DAY -> cellPressHaptic(interaction, opens = true)
    PressTarget.CAMBIAR, PressTarget.RENAME, PressTarget.QUITAR -> Haptic.PRESS.takeIf { interaction is PressInteraction.Press }
    PressTarget.ARROW -> null
}

/** The parts that take touches. */
internal enum class PickerPart {
    /** The twelve sheets. */
    GRID,

    /** The page's days and its back arrow. */
    PAGE,

    CAMBIAR,

    /** «Cambiar nombre». */
    RENAME,
    QUITAR,
}

/**
 * Whether [part] takes touches, the picker at or heading for [rest] while
 * [move] runs (selector-cumple, "Finger and time"): only the view at rest,
 * so the page from M2e, the grid from M3e, the result from D4; but a tap on
 * «Cambiar» during D3, as it fades in, counts. «Cambiar nombre» leaves the
 * picker, as «Quitar» does, so it waits for the result at rest.
 */
internal fun takesTouches(part: PickerPart, rest: PickerView, move: PickerMove?): Boolean = when (part) {
    PickerPart.GRID -> rest == PickerView.Grid && move == null
    PickerPart.PAGE -> rest is PickerView.Page && move == null
    PickerPart.CAMBIAR -> rest is PickerView.Result && (move == null || move is PickerMove.Choose)
    PickerPart.RENAME, PickerPart.QUITAR -> rest is PickerView.Result && move == null
}

/** [view] as a saved string, kept through a configuration change. */
internal fun viewKey(view: PickerView): String = when (view) {
    PickerView.Grid -> "grid"
    is PickerView.Page -> "page:${view.month}"
    is PickerView.Result -> "result:${formatPickerDate(view.date)}"
}

/** The view [key] saved ([viewKey]); null for anything else. */
internal fun viewFromKey(key: String?): PickerView? = when {
    key == "grid" -> PickerView.Grid
    key?.startsWith("page:") == true -> key.removePrefix("page:").toIntOrNull()?.takeIf { it in 1..12 }?.let { PickerView.Page(it) }
    key?.startsWith("result:") == true -> parsePickerDate(key.removePrefix("result:"))?.let { PickerView.Result(it) }
    else -> null
}
