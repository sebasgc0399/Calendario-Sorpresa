package com.calendariosorpresas.app.ui.picker

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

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

    /** The step caption: 4 dp under the question line, a 20 dp line in every view (A20), Roboto 400 14 sp. */
    const val CAPTION_TOP = 4f
    const val CAPTION_LINE = 20f
    const val CAPTION_TEXT = 14f

    /** The region follows 12 dp under the caption's line. */
    const val CAPTION_GAP = 12f

    /** Where the region starts under the question line: on P1 at 197.4 + 36 = 233.4 dp. */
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

    /** The page's days: 7 columns between 6 dp margins, rows of 72 dp from y 88, a grid line on each cell's top. */
    const val DAYS_X = 6f
    const val DAYS_TOP = 88f
    const val ROW_HEIGHT = 72f

    /** A day's number (Main's cell type, as `dayNumberSp` caps it). */
    const val DAY_NUMBER = 25f

    /** The pencil circle around a day's number: the kit's today circle. */
    const val DAY_RING_WIDTH = 44f
    const val DAY_RING_HEIGHT = 50f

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
     * the app's secondary outlined button (account's PlainButton look), 48 dp
     * tall, the column centred on the sheet's height.
     */
    const val BUTTONS_X = 194f
    const val BUTTON_HEIGHT = 48f
    const val BUTTON_GAP = 12f

    /** A button's words with this much on each side: beside the sheet its width wraps them. */
    const val BUTTON_PADDING = 16f

    /** «Quitar»'s leading cross (armar_remove), this size and this far before its word. */
    const val QUITAR_ICON = 14f
    const val QUITAR_ICON_GAP = 8f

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

/**
 * The result sheet in the region: its [bounds] and [band]; the month's caps,
 * [caps] dp with [capsSpacing] between letters, from [capsTop] on the sheet;
 * the number, [number] dp around [numberCentre]; its pencil circle,
 * [ringWidth] × [ringHeight].
 */
internal data class ResultSheet(
    val bounds: Rect,
    val band: Float,
    val caps: Float,
    val capsTop: Float,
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
}

/** P1's and P4's result: the 178 × 118 sheet at the region's top left. */
private val INLINE_RESULT = ResultSheet(
    bounds = PickerSize.RESULT,
    band = PickerSize.RESULT_BAND,
    caps = PickerSize.CAPS,
    capsTop = PickerSize.CAPS_TOP,
    capsSpacing = PickerSize.BAND_LETTER_SPACING,
    number = PickerSize.RESULT_NUMBER,
    numberCentre = PickerSize.RESULT_NUMBER_CENTRE,
    ringWidth = PickerSize.RESULT_RING_WIDTH,
    ringHeight = PickerSize.RESULT_RING_HEIGHT,
)

/** The hero with its top left at ([left], [top]): [INLINE_RESULT] × [PickerSize.HERO_SCALE]. */
private fun heroResult(left: Float, top: Float) = ResultSheet(
    bounds = Rect(left, top, left + PickerSize.HERO_WIDTH, top + PickerSize.HERO_HEIGHT),
    band = PickerSize.HERO_BAND,
    caps = PickerSize.CAPS * PickerSize.HERO_SCALE,
    capsTop = PickerSize.CAPS_TOP * PickerSize.HERO_SCALE,
    capsSpacing = PickerSize.BAND_LETTER_SPACING * PickerSize.HERO_SCALE,
    number = PickerSize.HERO_NUMBER,
    numberCentre = Offset(left + PickerSize.HERO_WIDTH / 2f, top + PickerSize.RESULT_NUMBER_CENTRE.y * PickerSize.HERO_SCALE),
    ringWidth = PickerSize.HERO_RING_WIDTH,
    ringHeight = PickerSize.HERO_RING_HEIGHT,
)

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
 * [layout]: how the result shows. The grid and the page are the same in
 * every layout.
 */
internal class PickerGeometry(
    val width: Float,
    val dayNumber: Float = PickerSize.DAY_NUMBER,
    val mode: PickerMode = PickerMode.BIRTHDAY,
    val layout: ResultLayout = ResultLayout.INLINE,
) {
    /**
     * Where the hero page's action block starts: 24 dp under the picking
     * states, so a page's days never reach it.
     */
    val actionsTop: Float get() = PickerSize.GRID_HEIGHT + PickerSize.ACTIONS_GAP

    /**
     * The hero page's one height, in every view and move: the picking states,
     * the gap and the action block. Its page never resizes, so the block stays
     * where the thumb is and nothing rides D3f or C5.
     */
    private val heroHeight: Float get() = actionsTop + stackHeight()

    /** The region's height while the grid or a page is up. */
    val pickingHeight: Float get() = when (layout) {
        ResultLayout.INLINE -> PickerSize.GRID_HEIGHT
        ResultLayout.HERO -> heroHeight
    }

    /** The region's height on the result. */
    val resultHeight: Float get() = when (layout) {
        ResultLayout.INLINE -> PickerSize.RESULT_HEIGHT
        ResultLayout.HERO -> heroHeight
    }

    /**
     * The result sheet: inline, [PickerSize.RESULT]; the hero, centred across
     * the region and, on the way down, between the page's title (the region
     * starts [PickerSize.REGION_TOP] under it) and the action block.
     */
    val result: ResultSheet get() = when (layout) {
        ResultLayout.INLINE -> INLINE_RESULT
        ResultLayout.HERO -> heroResult(
            left = (width - PickerSize.HERO_WIDTH) / 2f,
            top = (actionsTop - PickerSize.REGION_TOP) / 2f - PickerSize.HERO_HEIGHT / 2f,
        )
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

    /** The result's pencil circle. */
    val resultRing: Rect get() = result.ring

    /**
     * [button]'s place, 48 dp tall, its column 12 dp apart. Inline: beside the
     * sheet from [PickerSize.BUTTONS_X] to the region's edge, the column
     * centred on the sheet's height, «Cambiar» on top. The hero: across the
     * region from [actionsTop], ending it, «Cambiar» at the bottom, nearest the
     * thumb. A button the result does not have has no place.
     */
    fun button(button: ResultButton): Rect {
        val order = when (layout) {
            ResultLayout.INLINE -> resultButtons(mode)
            ResultLayout.HERO -> resultButtons(mode).asReversed()
        }
        val index = order.indexOf(button)
        require(index >= 0) { "A ${mode.name.lowercase()} result has no $button" }
        val step = index * (PickerSize.BUTTON_HEIGHT + PickerSize.BUTTON_GAP)
        return when (layout) {
            ResultLayout.INLINE -> {
                val top = (PickerSize.RESULT.height - stackHeight()) / 2f + step
                Rect(PickerSize.BUTTONS_X, top, width, top + PickerSize.BUTTON_HEIGHT)
            }
            ResultLayout.HERO -> Rect(0f, actionsTop + step, width, actionsTop + step + PickerSize.BUTTON_HEIGHT)
        }
    }

    /** The result's buttons' column, top to bottom. */
    private fun stackHeight(): Float {
        val count = resultButtons(mode).size
        return count * PickerSize.BUTTON_HEIGHT + (count - 1) * PickerSize.BUTTON_GAP
    }
}
