package com.calendariosorpresas.app.ui.picker

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextStyle
import com.calendariosorpresas.app.ui.AppButtonSize
import com.calendariosorpresas.app.ui.OutlinedLook
import com.calendariosorpresas.app.ui.almanac.todayCircleWidth
import com.calendariosorpresas.app.ui.destructiveLook
import com.calendariosorpresas.app.ui.secondaryLook

/*
 * The picker's layout (selector-cumple SPEC.md, "Conventions" and "Layout",
 * and the kit's `AK.screens.PICKER`), in dp in the picker's region: 372 dp
 * wide on the storyboard's 412 dp phone, the screen's margins outside it. A
 * narrower region keeps the outer grid columns and the page's days at its
 * edges. Above the region, under the screen's question line, the step
 * caption.
 */
internal object PickerSize {
    /** The storyboard's region width. */
    const val DESIGN_WIDTH = 372f

    /** The region with the grid or a page. */
    const val GRID_HEIGHT = 464.8f

    /** The region with the result. */
    const val RESULT_HEIGHT = 126f

    /**
     * The step caption: 4 dp under the question line, a line of at least 20 dp
     * in every view (A20), in the small role ([captionStyle], [captionBoxHeight]).
     */
    const val CAPTION_TOP = 4f
    const val CAPTION_LINE = 20f

    /** The region follows 12 dp under the caption's line. */
    const val CAPTION_GAP = 12f

    /**
     * Where the region starts under the question line at the phone's normal
     * font size: on P1 at 197.4 + 36 = 233.4 dp. A larger font's caption
     * pushes it down ([captionBoxHeight]).
     */
    const val REGION_TOP = CAPTION_TOP + CAPTION_LINE + CAPTION_GAP

    /** A grid sheet: the album thumbnail × 1.6. */
    const val SHEET_WIDTH = 96f
    const val SHEET_HEIGHT = 107.2f
    const val SHEET_BAND = 14.4f

    /** Every sheet's top corners: the album thumbnail's 2 dp × 1.6. */
    const val SHEET_CORNER = 3.2f

    /** The grid's rows (its columns follow the width: [PickerGeometry.sheet]). */
    val ROWS = listOf(0f, 119.2f, 238.4f, 357.6f)

    /** A grid sheet's abbreviation (Alfa Slab). */
    const val ABBREVIATION = 28f

    /** The band's two rings, 23.5 % in from each side, centred on the band's height. */
    const val RING_WIDTH = 13f
    const val RING_HEIGHT = 4f
    const val RING_INSET = 0.235f

    /** The page's band, with the month's name (Roboto 500, letter spacing 2.4). */
    const val PAGE_BAND = 28f
    const val BAND_LABEL = 12f
    const val BAND_LETTER_SPACING = 2.4f

    /** The page's back arrow: its 48 dp target. */
    val BACK = Rect(4f, 32f, 52f, 80f)

    /**
     * The page's days: 7 columns across the whole page (UX batch K7: with the
     * screens' 20 dp margins a day is 49 dp on a 384 dp phone), rows of 72 dp
     * from y 88, a grid line on each cell's top.
     */
    const val DAYS_X = 0f
    const val DAYS_TOP = 88f
    const val ROW_HEIGHT = 72f

    /** A day's number (Main's cell type, as `dayNumberSp` caps it). */
    const val DAY_NUMBER = 25f

    /** The pencil circle around a day's number: the kit's today circle. */
    const val DAY_RING_WIDTH = 44f
    const val DAY_RING_HEIGHT = 50f

    /**
     * Where the pencil circle's ink starts, as a share of its box's height:
     * assets/pencil/circle.txt's top stroke at 7.83 of 100, its half width
     * included, rounded down.
     */
    const val RING_INK_TOP = 0.078f

    /** The result: the board's chosen page without its torn strip, unrotated. */
    val RESULT = Rect(0f, 0f, 178f, 118f)
    const val RESULT_BAND = 14f

    /** The result's caps («ABRIL», Roboto 500, letter spacing 2.4) from this y, centred on the sheet. */
    const val CAPS_TOP = 31f
    const val CAPS = 10f

    /** The result's number (Alfa Slab, primary), centred on the sheet's face, and its circle. */
    val RESULT_NUMBER_CENTRE = Offset(89f, 72f)
    const val RESULT_NUMBER = 58f
    const val RESULT_RING_WIDTH = 92f
    const val RESULT_RING_HEIGHT = 78f

    /**
     * «Cambiar» and, 12 dp under it, an anniversary's «Quitar», from this x:
     * drawn with the button set's Secondary and Destructive tokens
     * ([resultButtonLook]), the column centred on the sheet's height. Their
     * sizes are the set's ([PickerGeometry.buttonHeight]).
     */
    const val BUTTONS_X = 194f
    const val BUTTON_GAP = 12f

    /** «Quitar»'s leading cross (armar_remove): the set's leading icon, this far before its word (F2). */
    val QUITAR_ICON: Float = AppButtonSize.Icon.value
    val QUITAR_ICON_GAP: Float = AppButtonSize.IconGap.value

    /**
     * «Tu cuenta»'s hero (B1): the result sheet × 1.38, so that its number is
     * the day screen's 80 sp header number. Everything on the sheet scales with
     * it; these are the spec's rounded sizes.
     */
    const val HERO_SCALE = 1.38f
    const val HERO_WIDTH = 246f
    const val HERO_HEIGHT = 163f
    const val HERO_BAND = 19f
    const val HERO_NUMBER = 80f
    const val HERO_RING_WIDTH = 127f
    const val HERO_RING_HEIGHT = 108f

    /**
     * The least the hero shrinks to, only when it truly does not fit between
     * the page's title and the action block (UX 1.1.0, item a); below that
     * the region outgrows the screen's room and the page scrolls.
     */
    const val HERO_MIN_SCALE = 0.6f

    /**
     * On every result sheet, the hero and P1's and P4's inline one, the
     * month's caps keep their baseline this far above the circle's ink (UX
     * window 2, item 7, where the circle crossed «JULIO»): the 6 dp UX asks
     * for, and 1 more for the pixel each edge rounds to. The label moves up;
     * the circle keeps its size.
     */
    const val CAPS_RING_GAP = 7f

    /** On the hero page the action block starts this far under the picking states' 464.8 (B2). */
    const val ACTIONS_GAP = 24f
}

/** How the picker shows its result. */
internal enum class ResultLayout {
    /** P1 and P4: the sheet at [PickerSize.RESULT], the buttons beside it from [PickerSize.BUTTONS_X] (A7). */
    INLINE,

    /**
     * «Tu cumpleaños» and «Aniversario» in «Tu cuenta» (B): the hero sheet,
     * centred between the page's title and the action block, which ends the
     * region with full-width buttons.
     */
    HERO,
}

/** Where the month's caps hang on the result sheet, in dp from the sheet's top. */
internal sealed interface CapsPlace {
    /** Their line's top at [y]: the storyboard's first inline result, before item 7 (unused). */
    data class Top(val y: Float) : CapsPlace

    /** Their baseline at [y], kept clear of the pencil circle ([PickerSize.CAPS_RING_GAP]). */
    data class Baseline(val y: Float) : CapsPlace
}

/**
 * The result sheet in the region: its [bounds] and [band]; the month's caps,
 * [caps] dp with [capsSpacing] between letters, at [capsPlace] on the sheet;
 * the number, [number] dp around [numberCentre]; its pencil circle,
 * [ringWidth] × [ringHeight].
 */
internal data class ResultSheet(
    val bounds: Rect,
    val band: Float,
    val caps: Float,
    val capsPlace: CapsPlace,
    val capsSpacing: Float,
    val number: Float,
    val numberCentre: Offset,
    val ringWidth: Float,
    val ringHeight: Float,
) {
    /** The number's box, where its flight lands (D3a) and starts (C2). */
    val numberBox: Rect get() = Rect(numberCentre, number / 2f)

    /** The number's pencil circle. */
    val ring: Rect get() = around(numberCentre, ringWidth, ringHeight)

    /**
     * The circle around a numeral [numeral] dp wide (UX 1.1.0, item d): wider
     * than [ring] when the numeral needs it, as tall and on the same centre, so
     * the caps keep their place over its ink.
     */
    fun ringAround(numeral: Float): Rect = around(numberCentre, todayCircleWidth(numeral, ringWidth), ringHeight)
}

/**
 * Where the month's caps hang over a circle [ringHeight] high around a number
 * centred [numberY] down the sheet: their baseline [PickerSize.CAPS_RING_GAP]
 * above the circle's ink.
 */
private fun capsOverRing(numberY: Float, ringHeight: Float): CapsPlace =
    CapsPlace.Baseline(numberY - ringHeight / 2f + PickerSize.RING_INK_TOP * ringHeight - PickerSize.CAPS_RING_GAP)

/**
 * P1's and P4's result: the 178 × 118 sheet at the region's top left. Its
 * caps hang over the circle as the hero's do (Video Studio: the storyboard's
 * 0,2 dp was no decision).
 */
private val INLINE_RESULT = ResultSheet(
    bounds = PickerSize.RESULT,
    band = PickerSize.RESULT_BAND,
    caps = PickerSize.CAPS,
    capsPlace = capsOverRing(PickerSize.RESULT_NUMBER_CENTRE.y, PickerSize.RESULT_RING_HEIGHT),
    capsSpacing = PickerSize.BAND_LETTER_SPACING,
    number = PickerSize.RESULT_NUMBER,
    numberCentre = PickerSize.RESULT_NUMBER_CENTRE,
    ringWidth = PickerSize.RESULT_RING_WIDTH,
    ringHeight = PickerSize.RESULT_RING_HEIGHT,
)

/**
 * The hero with its top left at ([left], [top]): [INLINE_RESULT] ×
 * [PickerSize.HERO_SCALE], everything × [scale] when it shrinks to fit,
 * except the month's caps, whose baseline keeps [PickerSize.CAPS_RING_GAP]
 * above the circle's ink.
 */
private fun heroResult(left: Float, top: Float, scale: Float = 1f): ResultSheet {
    val numberY = PickerSize.RESULT_NUMBER_CENTRE.y * PickerSize.HERO_SCALE * scale
    val ringHeight = PickerSize.HERO_RING_HEIGHT * scale
    return ResultSheet(
        bounds = Rect(left, top, left + PickerSize.HERO_WIDTH * scale, top + PickerSize.HERO_HEIGHT * scale),
        band = PickerSize.HERO_BAND * scale,
        caps = PickerSize.CAPS * PickerSize.HERO_SCALE * scale,
        capsPlace = capsOverRing(numberY, ringHeight),
        capsSpacing = PickerSize.BAND_LETTER_SPACING * PickerSize.HERO_SCALE * scale,
        number = PickerSize.HERO_NUMBER * scale,
        numberCentre = Offset(left + PickerSize.HERO_WIDTH * scale / 2f, top + numberY),
        ringWidth = PickerSize.HERO_RING_WIDTH * scale,
        ringHeight = ringHeight,
    )
}

private fun around(centre: Offset, width: Float, height: Float) =
    Rect(centre.x - width / 2f, centre.y - height / 2f, centre.x + width / 2f, centre.y + height / 2f)

/**
 * The picker's whole height under the screen's question line with its region
 * [regionHeight] tall: the caption's block and the region. A button under it
 * rides D3f and C5 with the region.
 */
internal fun pickerHeight(regionHeight: Float): Float = PickerSize.REGION_TOP + regionHeight

/**
 * The picker's places in a region [width] dp wide; [dayNumber]: a day's
 * number in dp, as the cell shows it; [mode]: which buttons the result has;
 * [layout]: how the result shows; [numeralEm]: a day's numeral's width per
 * em of its type, as measured, so the result's circle holds it; [room]: the
 * hero region's height the screen gives it under the caption, or null for
 * the fixed height ([PickerSize.GRID_HEIGHT], the gap and the block). The
 * grid and the page are the same in every layout.
 */
internal class PickerGeometry(
    val width: Float,
    val dayNumber: Float = PickerSize.DAY_NUMBER,
    val mode: PickerMode = PickerMode.BIRTHDAY,
    val layout: ResultLayout = ResultLayout.INLINE,
    private val numeralEm: (day: Int) -> Float = { 0f },
    private val room: Float? = null,
) {
    /** The hero's room: the screen's, or the fixed height that keeps a page's days 24 dp over the block. */
    private val heroRoom: Float get() = room ?: (PickerSize.GRID_HEIGHT + PickerSize.ACTIONS_GAP + stackHeight())

    /**
     * The hero page's region on the result (UX 1.1.0, item a): the whole room,
     * which the action block ends, so the block sits where the thumb is and
     * shows without a scroll; taller only when even the shrunk sheet does not
     * fit over the block, and then the page scrolls.
     */
    private val heroResultHeight: Float get() = maxOf(
        heroRoom,
        PickerSize.HERO_MIN_SCALE * PickerSize.HERO_HEIGHT + PickerSize.REGION_TOP + stackHeight(),
    )

    /**
     * Where the action block starts: inline, 24 dp under the picking states;
     * on the hero page, its column's height over the region's end. While a
     * day is picked the block is away, so the page's days may reach its place.
     */
    val actionsTop: Float get() = when (layout) {
        ResultLayout.INLINE -> PickerSize.GRID_HEIGHT + PickerSize.ACTIONS_GAP
        ResultLayout.HERO -> heroResultHeight - stackHeight()
    }

    /** The region's height while the grid or a page is up: on the hero page, the room, or the grid's if it is taller. */
    val pickingHeight: Float get() = when (layout) {
        ResultLayout.INLINE -> PickerSize.GRID_HEIGHT
        ResultLayout.HERO -> maxOf(heroRoom, PickerSize.GRID_HEIGHT)
    }

    /** The region's height on the result. */
    val resultHeight: Float get() = when (layout) {
        ResultLayout.INLINE -> PickerSize.RESULT_HEIGHT
        ResultLayout.HERO -> heroResultHeight
    }

    /**
     * The hero's size: whole, unless it does not fit between the page's title
     * and the action block; then as much as fits, [PickerSize.HERO_MIN_SCALE]
     * at least.
     */
    private val heroScale: Float get() =
        ((actionsTop - PickerSize.REGION_TOP) / PickerSize.HERO_HEIGHT).coerceIn(PickerSize.HERO_MIN_SCALE, 1f)

    /**
     * The result sheet: inline, [PickerSize.RESULT]; the hero, centred across
     * the region and, on the way down, between the page's title (the region
     * starts [PickerSize.REGION_TOP] under it) and the action block.
     */
    val result: ResultSheet get() = when (layout) {
        ResultLayout.INLINE -> INLINE_RESULT
        ResultLayout.HERO -> {
            val scale = heroScale
            heroResult(
                left = (width - PickerSize.HERO_WIDTH * scale) / 2f,
                top = (actionsTop - PickerSize.REGION_TOP) / 2f - PickerSize.HERO_HEIGHT * scale / 2f,
                scale = scale,
            )
        }
    }

    /** [month]'s grid sheet (1-12): 3 columns, the outer ones at the region's edges. */
    fun sheet(month: Int): Rect {
        val column = (month - 1) % 3
        val left = column * (width - PickerSize.SHEET_WIDTH) / 2f
        val top = PickerSize.ROWS[(month - 1) / 3]
        return Rect(left, top, left + PickerSize.SHEET_WIDTH, top + PickerSize.SHEET_HEIGHT)
    }

    /** The page: the whole region. */
    val page: Rect get() = Rect(0f, 0f, width, PickerSize.GRID_HEIGHT)

    /** A day's column. */
    val columnWidth: Float get() = (width - 2 * PickerSize.DAYS_X) / 7f

    /** [day]'s cell on the page, day 1 in the first column. */
    fun dayCell(day: Int): Rect {
        val left = PickerSize.DAYS_X + (day - 1) % 7 * columnWidth
        val top = PickerSize.DAYS_TOP + (day - 1) / 7 * PickerSize.ROW_HEIGHT
        return Rect(left, top, left + columnWidth, top + PickerSize.ROW_HEIGHT)
    }

    /** The centre of [day]'s number: its cell's, under the cell's 1 dp grid line. */
    fun dayCentre(day: Int): Offset {
        val cell = dayCell(day)
        return Offset(cell.center.x, cell.top + 1f + (PickerSize.ROW_HEIGHT - 1f) / 2f)
    }

    /** [day]'s number's box, [dayNumber] square around its centre: where its flight starts or ends. */
    fun dayNumber(day: Int): Rect = Rect(dayCentre(day), dayNumber / 2f)

    /** [day]'s pencil circle. */
    fun dayRing(day: Int): Rect = around(dayCentre(day), PickerSize.DAY_RING_WIDTH, PickerSize.DAY_RING_HEIGHT)

    /** The result's number's box. */
    val resultNumber: Rect get() = result.numberBox

    /** The result's pencil circle around [day]'s number: wider for a numeral that needs it (UX 1.1.0, item d). */
    fun resultRing(day: Int): Rect = result.ringAround(numeralEm(day) * result.number)

    /**
     * A result button's touch box, which [button] places (F2): beside the
     * inline sheet the compact Secondary's 48, the hero's full-width buttons
     * their least 52.
     */
    val buttonHeight: Float get() = when (layout) {
        ResultLayout.INLINE -> AppButtonSize.CompactTouch.value
        ResultLayout.HERO -> AppButtonSize.Full.value
    }

    /** A result button as drawn, centred in its touch box: compact, 44; full width, the whole 52. */
    val buttonFace: Float get() = when (layout) {
        ResultLayout.INLINE -> AppButtonSize.Compact.value
        ResultLayout.HERO -> AppButtonSize.Full.value
    }

    /** A result button's words from its sides: the compact Secondary's 14 (its width wraps them), or the full width's 16. */
    val buttonPadding: Float get() = when (layout) {
        ResultLayout.INLINE -> AppButtonSize.SecondaryCompactPadding.value
        ResultLayout.HERO -> AppButtonSize.FullPadding.value
    }

    /**
     * [button]'s place, [buttonHeight] tall, its column 12 dp apart. Inline:
     * beside the sheet from [PickerSize.BUTTONS_X] to the region's edge, the
     * column centred on the sheet's height, «Cambiar» on top. The hero: across
     * the region from [actionsTop], ending it, «Cambiar» at the bottom, nearest
     * the thumb (an anniversary's reads «Quitar», «Cambiar nombre», «Cambiar
     * fecha»). A button the result does not have has no place.
     */
    fun button(button: ResultButton): Rect {
        val order = when (layout) {
            ResultLayout.INLINE -> resultButtons(mode, layout)
            ResultLayout.HERO -> resultButtons(mode, layout).asReversed()
        }
        val index = order.indexOf(button)
        require(index >= 0) { "A ${mode.name.lowercase()} result has no $button" }
        val step = index * (buttonHeight + PickerSize.BUTTON_GAP)
        return when (layout) {
            ResultLayout.INLINE -> {
                val top = (PickerSize.RESULT.height - stackHeight()) / 2f + step
                Rect(PickerSize.BUTTONS_X, top, width, top + buttonHeight)
            }
            ResultLayout.HERO -> Rect(0f, actionsTop + step, width, actionsTop + step + buttonHeight)
        }
    }

    /** The result's buttons' column, top to bottom. */
    private fun stackHeight(): Float {
        val count = resultButtons(mode, layout).size
        return count * buttonHeight + (count - 1) * PickerSize.BUTTON_GAP
    }
}

/** The step caption's type: the small role, with no size of its own (UX batch K8). */
internal fun captionStyle(typography: Typography): TextStyle = typography.bodySmall

/**
 * The step caption's box for a text line [lineDp] dp tall (its sp at the
 * phone's font size): the 20 dp line, or the text's own when it is taller,
 * so a larger font pushes the region down instead of reaching the grid (K11).
 */
internal fun captionBoxHeight(lineDp: Float): Float = maxOf(PickerSize.CAPTION_LINE, lineDp)

/** A result button's line and words: «Cambiar» and «Cambiar nombre» a Secondary's, «Quitar» a Destructive's (F2). */
internal fun resultButtonLook(scheme: ColorScheme, button: ResultButton): OutlinedLook = when (button) {
    ResultButton.CAMBIAR, ResultButton.RENAME -> secondaryLook(scheme, enabled = true)
    ResultButton.QUITAR -> destructiveLook(scheme, enabled = true)
}

/**
 * «Quitar»'s tap: through the screen's question when it [ask]s one, which
 * gets [remove] to run once the person confirms (K4); [remove] at once
 * otherwise. A question left unanswered removes nothing.
 */
internal fun tapQuitar(ask: ((remove: () -> Unit) -> Unit)?, remove: () -> Unit) {
    if (ask != null) ask(remove) else remove()
}
