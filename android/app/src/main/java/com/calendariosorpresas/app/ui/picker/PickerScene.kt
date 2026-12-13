package com.calendariosorpresas.app.ui.picker

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import java.time.MonthDay
import androidx.compose.ui.util.lerp as lerpFloat

/*
 * The picker's frames (selector-cumple §1-§5): what it draws [ms] after the
 * lift that starts a move, as the SPEC's rows give it, or at rest. The
 * region holds one sheet that is the shared element in its three states
 * (grid sheet, page, result sheet): one surface that grows and shrinks, its
 * contents fading, never a crossfade of the sheet. The page's content keeps
 * the page's size inside it and is revealed as it grows (A3). The chosen
 * day's number and its circle fly as a pair (A8). Pure, so the tables are
 * tested here and the composable only paints them.
 */

/**
 * The one sheet that moves, [month]'s: its [bounds] in the region, its
 * [band]'s height, and the opacity of the whole ([alpha]) and of each part
 * inside it: the grid [face]'s abbreviation, the [page]'s content (risen
 * [pageRise] dp), the page band's month name ([label]), and the result's
 * caps with its buttons ([result]).
 */
internal data class MovingSheet(
    val month: Int,
    val bounds: Rect,
    val band: Float,
    val alpha: Float = 1f,
    val face: Float = 0f,
    val page: Float = 0f,
    val pageRise: Float = 0f,
    val label: Float = 0f,
    val result: Float = 0f,
)

/**
 * The chosen [date]'s number and circle while they are not the page's: on
 * the result sheet and flying. [number] is the number's box, [ring] the
 * circle's, [primary] its colour's share of primary over ink.
 */
internal data class FlyingNumber(
    val date: MonthDay,
    val number: Rect,
    val ring: Rect,
    val primary: Float,
    val alpha: Float = 1f,
)

/**
 * One frame: the region's height, the grid's twelve sheets ([grid] opacity,
 * risen [gridRise] dp; [gridHides] the one the moving [sheet] stands for), the
 * moving sheet and the flying [number].
 */
internal data class PickerFrame(
    val regionHeight: Float,
    val grid: Float,
    val gridRise: Float = 0f,
    val gridHides: Int? = null,
    val sheet: MovingSheet? = null,
    val number: FlyingNumber? = null,
)

/** The frame [ms] after [move]'s lift, or [rest] at rest when no move runs. */
internal fun pickerFrame(rest: PickerView, move: PickerMove?, ms: Float, geometry: PickerGeometry): PickerFrame =
    if (move == null) restFrame(rest, geometry) else moveFrame(move, ms, geometry)

/** [view] at rest: the grid's twelve sheets; a page filling the region; the result in its 126 dp. */
internal fun restFrame(view: PickerView, geometry: PickerGeometry): PickerFrame = when (view) {
    PickerView.Grid -> PickerFrame(regionHeight = PickerSize.GRID_HEIGHT, grid = 1f)
    is PickerView.Page -> PickerFrame(
        regionHeight = PickerSize.GRID_HEIGHT,
        grid = 0f,
        sheet = MovingSheet(view.month, geometry.page, PickerSize.PAGE_BAND, page = 1f, label = 1f),
    )
    is PickerView.Result -> PickerFrame(
        regionHeight = PickerSize.RESULT_HEIGHT,
        grid = 0f,
        sheet = MovingSheet(view.date.monthValue, PickerSize.RESULT, PickerSize.RESULT_BAND, result = 1f),
        number = FlyingNumber(view.date, geometry.resultNumber, geometry.resultRing, primary = 1f),
    )
}

/** [move]'s frame [ms] after its lift. */
internal fun moveFrame(move: PickerMove, ms: Float, geometry: PickerGeometry): PickerFrame = when (move) {
    is PickerMove.OpenMonth -> openMonth(move.month, ms, geometry)
    is PickerMove.Back -> back(move.month, ms, geometry)
    is PickerMove.Choose -> choose(move.date, ms, geometry)
    is PickerMove.Change -> change(move.date, ms, geometry)
    is PickerMove.Remove -> remove(move.date, ms, geometry)
}

/** M2: the sheet grows into the page (M2a, its band riding it, M2b), the rest leaves (M2c), the page enters (M2d). */
private fun openMonth(month: Int, ms: Float, g: PickerGeometry): PickerFrame {
    val grow = PickerTiming.sheetGrow.fractionAt(ms)
    val leave = 1f - PickerTiming.gridLeave.fractionAt(ms)
    val enter = PickerTiming.pageEnter.fractionAt(ms)
    return PickerFrame(
        regionHeight = PickerSize.GRID_HEIGHT,
        grid = leave,
        gridHides = month,
        sheet = MovingSheet(
            month = month,
            bounds = lerp(g.sheet(month), g.page, grow),
            band = lerpFloat(PickerSize.SHEET_BAND, PickerSize.PAGE_BAND, grow),
            face = leave,
            page = enter,
            pageRise = PickerTiming.RISE_DP * (1f - enter),
            label = enter,
        ),
    )
}

/** M3: the page's content leaves (M3b), the page shrinks into its sheet (M3c), the rest returns (M3d). */
private fun back(month: Int, ms: Float, g: PickerGeometry): PickerFrame {
    val shrink = PickerTiming.sheetShrink.fractionAt(ms)
    val leave = 1f - PickerTiming.pageLeave.fractionAt(ms)
    val back = PickerTiming.gridReturn.fractionAt(ms)
    return PickerFrame(
        regionHeight = PickerSize.GRID_HEIGHT,
        grid = back,
        gridHides = month,
        sheet = MovingSheet(
            month = month,
            bounds = lerp(g.page, g.sheet(month), shrink),
            band = lerpFloat(PickerSize.PAGE_BAND, PickerSize.SHEET_BAND, shrink),
            face = back,
            page = leave,
            label = leave,
        ),
    )
}

/**
 * D3, from its start at R + 650 of the day's lift: the number and its circle
 * fly to the sheet (D3a-b), the page shrinks into it (D3c), the rest of the
 * page leaves (D3d), «Cambiar» and the caps enter (D3e), the region falls
 * to 126 (D3f).
 */
private fun choose(date: MonthDay, ms: Float, g: PickerGeometry): PickerFrame {
    val shrink = PickerTiming.sheetToResult.fractionAt(ms)
    val leave = 1f - PickerTiming.pageFade.fractionAt(ms)
    val day = date.dayOfMonth
    return PickerFrame(
        regionHeight = lerpFloat(PickerSize.GRID_HEIGHT, PickerSize.RESULT_HEIGHT, PickerTiming.region.fractionAt(ms)),
        grid = 0f,
        sheet = MovingSheet(
            month = date.monthValue,
            bounds = lerp(g.page, PickerSize.RESULT, shrink),
            band = lerpFloat(PickerSize.PAGE_BAND, PickerSize.RESULT_BAND, shrink),
            page = leave,
            label = leave,
            result = PickerTiming.resultEnter.fractionAt(ms),
        ),
        number = FlyingNumber(
            date = date,
            number = flightAt(g.dayNumber(day), g.resultNumber, ms),
            ring = flightAt(g.dayRing(day), g.resultRing, ms),
            primary = PickerTiming.sheetToResult.fractionAt(ms),
        ),
    )
}

/**
 * «Cambiar»: the sheet grows into the page (C1), the number and its circle
 * go home into the cell (C2), the buttons and the caps leave (C3), the
 * page's content enters (C4), the region grows to 464.8 (C5).
 */
private fun change(date: MonthDay, ms: Float, g: PickerGeometry): PickerFrame {
    val grow = PickerTiming.sheetGrow.fractionAt(ms)
    val enter = PickerTiming.pageEnter.fractionAt(ms)
    val day = date.dayOfMonth
    return PickerFrame(
        regionHeight = lerpFloat(PickerSize.RESULT_HEIGHT, PickerSize.GRID_HEIGHT, PickerTiming.region.fractionAt(ms)),
        grid = 0f,
        sheet = MovingSheet(
            month = date.monthValue,
            bounds = lerp(PickerSize.RESULT, g.page, grow),
            band = lerpFloat(PickerSize.RESULT_BAND, PickerSize.PAGE_BAND, grow),
            page = enter,
            pageRise = PickerTiming.RISE_DP * (1f - enter),
            label = enter,
            result = 1f - PickerTiming.resultLeave.fractionAt(ms),
        ),
        number = FlyingNumber(
            date = date,
            number = flightAt(g.resultNumber, g.dayNumber(day), ms),
            ring = flightAt(g.resultRing, g.dayRing(day), ms),
            primary = 1f - grow,
        ),
    )
}

/**
 * «Quitar»: the result sheet, its number and its buttons fade where they are
 * (Q1, no flight home), the empty grid rises in (Q2), the region grows (Q3).
 */
private fun remove(date: MonthDay, ms: Float, g: PickerGeometry): PickerFrame {
    val leave = 1f - PickerTiming.resultLeave.fractionAt(ms)
    val enter = PickerTiming.gridEnter.fractionAt(ms)
    return PickerFrame(
        regionHeight = lerpFloat(PickerSize.RESULT_HEIGHT, PickerSize.GRID_HEIGHT, PickerTiming.region.fractionAt(ms)),
        grid = enter,
        gridRise = PickerTiming.RISE_DP * (1f - enter),
        sheet = MovingSheet(date.monthValue, PickerSize.RESULT, PickerSize.RESULT_BAND, alpha = leave, result = 1f),
        number = FlyingNumber(date, g.resultNumber, g.resultRing, primary = 1f, alpha = leave),
    )
}

/** A box on the number's flight from [from] to [to], [ms] into it: one ArcAbove leg (D3a, C2). */
private fun flightAt(from: Rect, to: Rect, ms: Float): Rect = when {
    ms <= 0f -> from
    ms >= PickerTiming.flight.durationMs -> to
    else -> TargetBasedAnimation(PickerTiming.flight.spec(from, to), Rect.VectorConverter, from, to)
        .getValueFromNanos((ms * 1_000_000).toLong())
}
