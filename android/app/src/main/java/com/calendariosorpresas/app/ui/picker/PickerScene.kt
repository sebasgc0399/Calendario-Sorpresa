package com.calendariosorpresas.app.ui.picker

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import java.time.MonthDay
import androidx.compose.ui.util.lerp as lerpFloat

/*
 * The picker's frames (selector-cumple §1-§4): what it draws [ms] after the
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
 * [band]'s height, and the opacity of each part inside it: the grid [face]'s
 * abbreviation, the [page]'s content (risen [pageRise] dp), the page band's
 * month name ([label]), and the result's caps with its buttons ([result]).
 */
internal data class MovingSheet(
    val month: Int,
    val bounds: Rect,
    val band: Float,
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
)

/**
 * One frame: the region's height, the grid's twelve sheets ([grid] opacity;
 * [gridHides] the one the moving [sheet] stands for), the moving sheet, the
 * flying [number], and the result's buttons' opacity ([actions]): the hero
 * page's action block paints it; beside the inline sheet the buttons ride
 * [MovingSheet.result] with the caps (D3e, C3).
 */
internal data class PickerFrame(
    val regionHeight: Float,
    val grid: Float,
    val gridHides: Int? = null,
    val sheet: MovingSheet? = null,
    val number: FlyingNumber? = null,
    val actions: Float = 0f,
)

/** The frame [ms] after [move]'s lift, or [rest] at rest when no move runs. */
internal fun pickerFrame(rest: PickerView, move: PickerMove?, ms: Float, geometry: PickerGeometry): PickerFrame =
    if (move == null) restFrame(rest, geometry) else moveFrame(move, ms, geometry)

/** [view] at rest: the grid's twelve sheets; a page filling its 464.8 dp; the result sheet with its buttons. */
internal fun restFrame(view: PickerView, geometry: PickerGeometry): PickerFrame = when (view) {
    PickerView.Grid -> PickerFrame(regionHeight = geometry.pickingHeight, grid = 1f)
    is PickerView.Page -> PickerFrame(
        regionHeight = geometry.pickingHeight,
        grid = 0f,
        sheet = MovingSheet(view.month, geometry.page, PickerSize.PAGE_BAND, page = 1f, label = 1f),
    )
    is PickerView.Result -> PickerFrame(
        regionHeight = geometry.resultHeight,
        grid = 0f,
        sheet = MovingSheet(view.date.monthValue, geometry.result.bounds, geometry.result.band, result = 1f),
        number = FlyingNumber(view.date, geometry.resultNumber, geometry.resultRing(view.date.dayOfMonth), primary = 1f),
        actions = 1f,
    )
}

/** [move]'s frame [ms] after its lift. */
internal fun moveFrame(move: PickerMove, ms: Float, geometry: PickerGeometry): PickerFrame = when (move) {
    is PickerMove.OpenMonth -> openMonth(move.month, ms, geometry)
    is PickerMove.Back -> back(move.month, ms, geometry)
    is PickerMove.Choose -> choose(move.date, ms, geometry)
    is PickerMove.Change -> change(move.date, ms, geometry)
}

/** M2: the sheet grows into the page (M2a, its band riding it, M2b), the rest leaves (M2c), the page enters (M2d). */
private fun openMonth(month: Int, ms: Float, g: PickerGeometry): PickerFrame {
    val grow = PickerTiming.sheetGrow.fractionAt(ms)
    val leave = 1f - PickerTiming.gridLeave.fractionAt(ms)
    val enter = PickerTiming.pageEnter.fractionAt(ms)
    return PickerFrame(
        regionHeight = g.pickingHeight,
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
        regionHeight = g.pickingHeight,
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
 * fly to the result sheet (D3a-b), the page shrinks into it (D3c), the rest
 * of the page leaves (D3d), «Cambiar» and the caps enter (D3e), the region
 * falls to 126 (D3f). On the hero page the number lands on the hero's 80 dp,
 * the region keeps its height and the action block enters on D3e's row.
 */
private fun choose(date: MonthDay, ms: Float, g: PickerGeometry): PickerFrame {
    val shrink = PickerTiming.sheetToResult.fractionAt(ms)
    val leave = 1f - PickerTiming.pageFade.fractionAt(ms)
    val day = date.dayOfMonth
    val result = g.result
    return PickerFrame(
        regionHeight = lerpFloat(g.pickingHeight, g.resultHeight, PickerTiming.region.fractionAt(ms)),
        grid = 0f,
        sheet = MovingSheet(
            month = date.monthValue,
            bounds = lerp(g.page, result.bounds, shrink),
            band = lerpFloat(PickerSize.PAGE_BAND, result.band, shrink),
            page = leave,
            label = leave,
            result = PickerTiming.resultEnter.fractionAt(ms),
        ),
        number = FlyingNumber(
            date = date,
            number = flightAt(g.dayNumber(day), g.resultNumber, ms),
            ring = flightAt(g.dayRing(day), g.resultRing(day), ms),
            primary = PickerTiming.sheetToResult.fractionAt(ms),
        ),
        actions = PickerTiming.actionsEnter.fractionAt(ms),
    )
}

/**
 * «Cambiar»: the result sheet grows into the page (C1, M2 from its bounds),
 * the number and its circle go home into the cell (C2), the buttons and the
 * caps leave (C3), the page's content enters (C4), the region grows to 464.8
 * (C5). On the hero page the region keeps its height and the action block
 * leaves on M2's O4 row.
 */
private fun change(date: MonthDay, ms: Float, g: PickerGeometry): PickerFrame {
    val grow = PickerTiming.sheetGrow.fractionAt(ms)
    val enter = PickerTiming.pageEnter.fractionAt(ms)
    val day = date.dayOfMonth
    val result = g.result
    return PickerFrame(
        regionHeight = lerpFloat(g.resultHeight, g.pickingHeight, PickerTiming.region.fractionAt(ms)),
        grid = 0f,
        sheet = MovingSheet(
            month = date.monthValue,
            bounds = lerp(result.bounds, g.page, grow),
            band = lerpFloat(result.band, PickerSize.PAGE_BAND, grow),
            page = enter,
            pageRise = PickerTiming.RISE_DP * (1f - enter),
            label = enter,
            result = 1f - PickerTiming.resultLeave.fractionAt(ms),
        ),
        number = FlyingNumber(
            date = date,
            number = flightAt(g.resultNumber, g.dayNumber(day), ms),
            ring = flightAt(g.resultRing(day), g.dayRing(day), ms),
            primary = 1f - grow,
        ),
        actions = 1f - PickerTiming.actionsLeave.fractionAt(ms),
    )
}

/** A box on the number's flight from [from] to [to], [ms] into it: one ArcAbove leg (D3a, C2). */
private fun flightAt(from: Rect, to: Rect, ms: Float): Rect = when {
    ms <= 0f -> from
    ms >= PickerTiming.flight.durationMs -> to
    else -> TargetBasedAnimation(PickerTiming.flight.spec(from, to), Rect.VectorConverter, from, to)
        .getValueFromNanos((ms * 1_000_000).toLong())
}
