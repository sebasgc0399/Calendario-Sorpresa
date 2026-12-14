package com.calendariosorpresas.app.ui.picker

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Indication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.calendar.cellPressEnd
import com.calendariosorpresas.app.calendar.dayNumberSp
import com.calendariosorpresas.app.calendar.followsFinger
import com.calendariosorpresas.app.surprises.EditorStatus
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.ui.almanac.Haptic
import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.PencilMark
import com.calendariosorpresas.app.ui.almanac.PressVeilMotion
import com.calendariosorpresas.app.ui.almanac.animatorsEnabled
import com.calendariosorpresas.app.ui.almanac.rememberHaptics
import com.calendariosorpresas.app.ui.almanac.rememberPressVeil
import com.calendariosorpresas.app.ui.outlinedButtonTextStyle
import com.calendariosorpresas.app.ui.theme.AlfaSlabOne
import com.calendariosorpresas.app.ui.theme.AlmanacTones
import com.calendariosorpresas.app.ui.theme.AlmanacType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.Roboto
import java.time.MonthDay
import kotlin.coroutines.cancellation.CancellationException

/** A sheet's outline: its 3.2 dp top corners (the album thumbnail's 2 dp × 1.6). */
private val SheetShape = RoundedCornerShape(topStart = PickerSize.SHEET_CORNER.dp, topEnd = PickerSize.SHEET_CORNER.dp)

/** The pencil circle's opacity, as the grid's today circle. */
private const val CIRCLE_ALPHA = 0.92f

/** The page's grid line on each cell's top: muted at 28 %. */
private const val GRID_LINE_ALPHA = 0.28f

/**
 * The month-day picker (U2.4-U2.6; Video Studio's
 * `storyboards/almanaque/selector-cumple/SPEC.md`, T38): the step caption
 * under the screen's question line, then the region with the twelve month
 * sheets, a month's page of days, or the result sheet «7 / ABRIL» with
 * «Cambiar» and, in [PickerMode.ANNIVERSARY], «Quitar». It owns every view
 * and move between them. The screen owns the question line («¿Cuál es tu
 * cumpleaños?», «Aniversario»), the button under the picker, which rides
 * the picker's height (D3f, C5), and the close after «Quitar».
 *
 * [value] is the saved date as "--MM-DD", or null; with [startOnResult] and
 * a saved date the picker opens on its result, at rest. [onChosen] gets the
 * new date at D1's end, with `CONFIRM`: the choice is complete then, so
 * «Invitar» and «Unirme» can enable as a cut. [onRemoved] is «Quitar»'s
 * lift: the screen deletes the anniversary and closes. The page's back (its
 * arrow, a 3-button back, the predictive back) is the picker's own; a back
 * on the grid or the result goes to [onBack], or to the screen's handler
 * when [onBack] is null. The picker opens from [value] as it first shows and
 * adopts later values for its next page and «Cambiar», so a screen that
 * loads the saved date shows the picker once it has it.
 *
 * [resultLayout] is how the result shows: beside its sheet on P1 and P4
 * ([ResultLayout.INLINE]), or as «Tu cuenta»'s hero page
 * ([ResultLayout.HERO]), whose region ends with the action block, so the
 * screen puts only its bottom margin under it. Given the [height] the screen
 * has for the picker, the hero's region fills it, so the block shows where
 * the thumb is without a scroll (UX 1.1.0, item a); the grid and the pages
 * keep their own height when the room is shorter. There a
 * failed save, [actionsStatus], shows directly above the action block (UX
 * batch F5), with it.
 *
 * With [onRemoveAsked], «Quitar» first asks the screen, which shows its
 * question and runs the `remove` it gets once the person confirms
 * ([tapQuitar]); only then is [onRemoved] reported.
 *
 * An anniversary's hero adds «Cambiar nombre» between «Quitar» and «Cambiar
 * fecha» (answer 105): [onRename] is its tap, which the screen answers with
 * its own name page; the picker stays as it is.
 */
@Composable
internal fun MonthDayPicker(
    value: String?,
    mode: PickerMode,
    startOnResult: Boolean,
    onChosen: (String) -> Unit,
    onRemoved: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    resultLayout: ResultLayout = ResultLayout.INLINE,
    actionsStatus: String? = null,
    onRemoveAsked: ((remove: () -> Unit) -> Unit)? = null,
    onRename: () -> Unit = {},
    height: Dp = Dp.Unspecified,
) {
    val date = remember(value) { parsePickerDate(value) }
    val animate = animatorsEnabled()
    val haptics = rememberHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val currentChosen by rememberUpdatedState(onChosen)
    val currentRemoved by rememberUpdatedState(onRemoved)
    val scope = rememberCoroutineScope()
    var savedView by rememberSaveable { mutableStateOf<String?>(null) }
    val state = remember {
        PickerState(
            initial = viewFromKey(savedView) ?: initialView(date, startOnResult),
            saved = date,
            scope = scope,
            events = PickerEvents(
                confirm = { currentHaptics.perform(Haptic.CONFIRM) },
                chosen = { currentChosen(formatPickerDate(it)) },
                removed = { currentRemoved() },
            ),
            animate = animate,
        )
    }
    SideEffect { state.animate = animate }
    LaunchedEffect(date) { state.adopt(date) }
    LaunchedEffect(state) { snapshotFlow { viewKey(state.rest) }.collect { savedView = it } }

    // M3 on the page: a 3-button back takes the arrow's path; the gesture seeks it under the finger (§2).
    PredictiveBackHandler(enabled = state.rest is PickerView.Page && !state.removed) { progress ->
        try {
            progress.collect { event -> if (followsFinger(event)) state.seekBack(event.progress) }
            state.commitBack()
        } catch (cancelled: CancellationException) {
            state.cancelBack()
            throw cancelled
        }
    }
    BackHandler(enabled = onBack != null && state.rest !is PickerView.Page) { onBack?.invoke() }
    val latestRemoveAsked by rememberUpdatedState(onRemoveAsked)
    val latestRename by rememberUpdatedState(onRename)

    Column(modifier.fillMaxWidth()) {
        StepCaption(state.caption, animate)
        Spacer(Modifier.height(PickerSize.CAPTION_GAP.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val fontScale = density.fontScale
            val width = if (constraints.hasBoundedWidth) maxWidth.value else PickerSize.DESIGN_WIDTH
            val measurer = rememberTextMeasurer()
            val numerals = remember(measurer, density) { numeralEms(measurer, density) }
            // The hero's room (UX 1.1.0, item a): the screen's height for the picker less the caption's block.
            val captionLine = with(density) { captionStyle(MaterialTheme.typography).lineHeight.toDp() }
            val room = if (height.isSpecified && resultLayout == ResultLayout.HERO) {
                height.value - PickerSize.CAPTION_TOP - captionBoxHeight(captionLine.value) - PickerSize.CAPTION_GAP
            } else {
                null
            }
            val geometry = remember(width, fontScale, mode, resultLayout, numerals, room) {
                // A day's number as the grid's cell sizes it, so the flight starts and lands on the same type.
                PickerGeometry(
                    width = width,
                    dayNumber = dayNumberSp(PickerGeometry(width).columnWidth, fontScale) * fontScale,
                    mode = mode,
                    layout = resultLayout,
                    numeralEm = { day -> numerals[day - 1] },
                    room = room,
                )
            }
            Region(
                state = state,
                frame = state.frame(geometry),
                g = geometry,
                status = actionsStatus,
                onQuitar = { tapQuitar(latestRemoveAsked, state::remove) },
                onRename = { latestRename() },
            )
        }
    }
}

/**
 * The step caption (80 A): a line of at least 20 dp kept in every view
 * (A20), as tall as its text at a larger font ([captionBoxHeight]),
 * crossfading in 150 ms from each step's own trigger, a cut with «Quitar
 * animaciones». A polite live region with only the new step's words.
 */
@Composable
private fun StepCaption(step: String?, animate: Boolean) {
    val muted = LocalPalette.current.muted
    val style = captionStyle(MaterialTheme.typography)
    val textLine = with(LocalDensity.current) { style.lineHeight.toDp() }
    val fade: FiniteAnimationSpec<Float> = if (animate) PickerTiming.captionFade.tween() else snap()
    Box(
        Modifier
            .padding(top = PickerSize.CAPTION_TOP.dp)
            .fillMaxWidth()
            .height(captionBoxHeight(textLine.value).dp)
            .clearAndSetSemantics {
                if (step != null) {
                    contentDescription = step
                    liveRegion = LiveRegionMode.Polite
                }
            },
    ) {
        Crossfade(targetState = step, animationSpec = fade, label = "step caption") { line ->
            if (line != null) {
                Text(text = line, style = style, color = muted, maxLines = 1)
            }
        }
    }
}

/**
 * The region in [frame]: the grid, the one moving sheet with its page or its
 * result, the result's buttons (beside the inline sheet with its caps, or the
 * hero page's action block, with a failed save's [status] directly above it),
 * the number. [onQuitar] is «Quitar»'s tap, [onRename] «Cambiar nombre»'s.
 */
@Composable
private fun Region(state: PickerState, frame: PickerFrame, g: PickerGeometry, status: String?, onQuitar: () -> Unit, onRename: () -> Unit) {
    val buttons = when (g.layout) {
        ResultLayout.INLINE -> frame.sheet?.result ?: 0f
        ResultLayout.HERO -> frame.actions
    }
    Box(Modifier.fillMaxWidth().height(frame.regionHeight.dp)) {
        if (frame.grid > 0f) GridSheets(state, frame, g)
        frame.sheet?.let { sheet -> MovingSheetView(state, sheet, flying = frame.number?.date?.dayOfMonth, g) }
        if (buttons > 0f) ResultButtons(state, buttons, g, onQuitar, onRename)
        if (g.layout == ResultLayout.HERO && status != null && buttons > 0f) {
            Box(Modifier.placeAbove(bottom = g.actionsTop, width = g.width).graphicsLayer { alpha = buttons }) {
                EditorStatus(status, failed = true, placement = StatusPlacement.ABOVE_ACTIONS)
            }
        }
        frame.number?.let { FlyingNumberView(it) }
    }
}

/** M1: the twelve sheets, each a button described by its month («abril»); the one moving is [PickerFrame.gridHides]. */
@Composable
private fun GridSheets(state: PickerState, frame: PickerFrame, g: PickerGeometry) {
    val tones = LocalPalette.current.almanac
    val takes = state.takes(PickerPart.GRID)
    // The sheet-shaped veil, over the paper and the band, under the abbreviation.
    val veil = rememberPressVeil(SheetShape)
    for (month in 1..12) {
        if (month == frame.gridHides) continue
        key(month) {
            Pressable(
                target = PressTarget.SHEET,
                enabled = takes,
                veil = veil,
                onClick = { state.openMonth(month) },
                description = monthDescription(month),
                modifier = Modifier
                    .place(g.sheet(month))
                    .graphicsLayer { alpha = frame.grid }
                    .sheetPaper(PickerSize.SHEET_BAND, tones),
            ) {
                Abbreviation(month, PickerSize.SHEET_BAND)
            }
        }
    }
}

/**
 * The sheet that moves (M2, M3, D3, C1) or rests as the page or the result:
 * one surface, its band and rings, its face's abbreviation, the page band's
 * name, the page's content kept at the page's size and revealed as the sheet
 * grows (A3), and the result's caps. The day [flying] is the number's, not
 * the page's.
 */
@Composable
private fun MovingSheetView(state: PickerState, sheet: MovingSheet, flying: Int?, g: PickerGeometry) {
    val palette = LocalPalette.current
    val result = (state.rest as? PickerView.Result)?.date?.takeIf { state.move == null }
    Box(
        Modifier
            .place(sheet.bounds)
            .sheetPaper(sheet.band, palette.almanac)
            .clip(SheetShape)
            .then(if (result != null) Modifier.semantics { contentDescription = resultText(result).spoken } else Modifier),
    ) {
        if (sheet.face > 0f) Abbreviation(sheet.month, sheet.band, sheet.face)
        if (sheet.label > 0f) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sheet.band.dp)
                    .graphicsLayer { alpha = sheet.label }
                    .clearAndSetSemantics {},
            ) {
                Text(
                    text = pageBandLabel(sheet.month),
                    style = drawnText(Roboto, FontWeight.Medium, PickerSize.BAND_LABEL, PickerSize.BAND_LETTER_SPACING),
                    color = palette.almanac.onBand,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (sheet.result > 0f) {
            // The result's face: the month in the board's caps, centred on the result sheet (178 dp from y 31;
            // on the hero, on a baseline clear of the circle, UX window 2, item 7).
            val face = g.result
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .place(Rect(Offset.Zero, face.bounds.size))
                    .graphicsLayer { alpha = sheet.result }
                    .clearAndSetSemantics {},
            ) {
                Text(
                    text = pageBandLabel(sheet.month),
                    style = drawnText(Roboto, FontWeight.Medium, face.caps, face.capsSpacing),
                    color = palette.muted,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.hangAt(face.capsPlace).wrapContentSize(unbounded = true),
                )
            }
        }
        if (sheet.page > 0f) PageContent(state, sheet, flying, g)
    }
}

/**
 * A month's page: the back arrow and the days, each a button described like
 * «7 de abril», with the grid line on each cell's top; the mark's pencil
 * circle drawing or whole, and the one fading as the mark moved.
 */
@Composable
private fun PageContent(state: PickerState, sheet: MovingSheet, flying: Int?, g: PickerGeometry) {
    val month = sheet.month
    val takes = state.takes(PickerPart.PAGE)
    val ink = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val line = LocalPalette.current.muted.copy(alpha = GRID_LINE_ALPHA)
    val dayVeil = rememberPressVeil(CircleShape, PressVeilMotion.DISC)
    val arrowVeil = rememberPressVeil(CircleShape)
    val numberSize = drawnSize(g.dayNumber)
    Box(
        Modifier
            .place(g.page)
            .graphicsLayer {
                alpha = sheet.page
                translationY = sheet.pageRise.dp.toPx()
            },
    ) {
        Pressable(
            target = PressTarget.ARROW,
            enabled = takes,
            veil = arrowVeil,
            onClick = state::back,
            description = MONTH_PAGE_BACK_LABEL,
            modifier = Modifier.place(PickerSize.BACK),
        ) {
            Icon(
                painter = painterResource(R.drawable.album_back),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        for (day in 1..daysInMonth(month)) {
            key(day) {
                Pressable(
                    target = PressTarget.DAY,
                    enabled = takes,
                    veil = dayVeil,
                    onClick = { state.tapDay(day) },
                    description = dayDescription(MonthDay.of(month, day)),
                    selected = day == state.mark,
                    modifier = Modifier
                        .place(g.dayCell(day))
                        .drawBehind { drawRect(line, size = Size(size.width, 1.dp.toPx())) },
                )
                if (day != flying) DayNumber(day, g.dayNumber(day), numberSize, ink)
            }
        }
        val mark = state.mark
        if (mark != null && mark != flying) {
            PencilMark(
                asset = PencilAsset.TODAY_CIRCLE,
                color = primary,
                alpha = CIRCLE_ALPHA,
                progress = { state.circle },
                modifier = Modifier.place(g.dayRing(mark)).clearAndSetSemantics {},
            )
        }
        state.fading?.let { fading ->
            PencilMark(
                asset = PencilAsset.TODAY_CIRCLE,
                color = primary,
                alpha = CIRCLE_ALPHA * state.fadingAlpha,
                progress = { state.fadingCircle },
                modifier = Modifier.place(g.dayRing(fading)).clearAndSetSemantics {},
            )
        }
    }
}

/**
 * «Cambiar» and an anniversary's «Quitar» at [alpha]: beside the inline
 * result each as wide as its words (A), on the hero page across the region
 * as its action block (B2), where an anniversary also has «Cambiar nombre».
 */
@Composable
private fun ResultButtons(state: PickerState, alpha: Float, g: PickerGeometry, onQuitar: () -> Unit, onRename: () -> Unit) {
    for (button in resultButtons(g.mode, g.layout)) {
        key(button) {
            ResultButtonView(
                state = state,
                button = button,
                g = g,
                onQuitar = onQuitar,
                onRename = onRename,
                modifier = Modifier
                    .place(g.button(button), wrapWidth = g.layout == ResultLayout.INLINE)
                    .graphicsLayer { this.alpha = alpha },
            )
        }
    }
}

/**
 * One of the result's buttons, drawn with the button set's tokens (the
 * theme's small shape, [resultButtonLook], [outlinedButtonTextStyle], and
 * [g]'s sizes: beside the inline sheet the compact Secondary, 44 drawn in a
 * 48 touch box with 14 dp to its words; on the hero full width, 52):
 * «Cambiar» and «Cambiar nombre» Secondaries, their words in ink on the
 * outline, so they don't compete with a filled primary button; «Quitar» a
 * Destructive, its line, its 18 dp leading cross and its words in primary,
 * no fill. Pressed, the button's own bounded ripple inside its drawn shape,
 * and `VIRTUAL_KEY` on the touch-down ([Pressable]): a Material button
 * inside a scroll would hold that haptic until the lift, so the picker keeps
 * its own press handling. A button for TalkBack, read by its words.
 * [onQuitar] is «Quitar»'s tap, [onRename] «Cambiar nombre»'s.
 */
@Composable
private fun ResultButtonView(
    state: PickerState,
    button: ResultButton,
    g: PickerGeometry,
    onQuitar: () -> Unit,
    onRename: () -> Unit,
    modifier: Modifier,
) {
    val look = resultButtonLook(MaterialTheme.colorScheme, button)
    val words = look.content
    val shape = MaterialTheme.shapes.small
    val inline = g.layout == ResultLayout.INLINE
    Pressable(
        target = when (button) {
            ResultButton.CAMBIAR -> PressTarget.CAMBIAR
            ResultButton.RENAME -> PressTarget.RENAME
            ResultButton.QUITAR -> PressTarget.QUITAR
        },
        enabled = state.takes(
            when (button) {
                ResultButton.CAMBIAR -> PickerPart.CAMBIAR
                ResultButton.RENAME -> PickerPart.RENAME
                ResultButton.QUITAR -> PickerPart.QUITAR
            },
        ),
        veil = ripple(color = words),
        onClick = when (button) {
            ResultButton.CAMBIAR -> state::change
            ResultButton.RENAME -> onRename
            ResultButton.QUITAR -> onQuitar
        },
        modifier = modifier,
        // Drawn at the set's size inside the touch box (compact: 44 in 48), the ripple bounded to it.
        face = Modifier
            .height(g.buttonFace.dp)
            .then(if (inline) Modifier else Modifier.fillMaxWidth())
            .border(look.line, shape)
            .clip(shape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = g.buttonPadding.dp),
        ) {
            if (button == ResultButton.QUITAR) {
                Icon(
                    painter = painterResource(R.drawable.armar_remove),
                    contentDescription = null,
                    tint = words,
                    modifier = Modifier.size(PickerSize.QUITAR_ICON.dp),
                )
                Spacer(Modifier.width(PickerSize.QUITAR_ICON_GAP.dp))
            }
            Text(text = buttonLabel(button, g.mode), style = outlinedButtonTextStyle(), color = words, maxLines = 1)
        }
    }
}

/** The chosen number and its circle, flying (D3a-b, C2) or on the result: ink to primary on the way. */
@Composable
private fun FlyingNumberView(number: FlyingNumber) {
    val ink = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    PencilMark(
        asset = PencilAsset.TODAY_CIRCLE,
        color = primary,
        alpha = CIRCLE_ALPHA,
        modifier = Modifier.place(number.ring).clearAndSetSemantics {},
    )
    DayNumber(number.date.dayOfMonth, number.number, drawnSize(number.number.height), lerp(ink, primary, number.primary))
}

/**
 * Each day's numeral, 1 to 31, as wide per em as [DayNumber] draws it: what
 * the result's circle sizes itself from (UX 1.1.0, item d).
 */
private fun numeralEms(measurer: TextMeasurer, density: Density): FloatArray {
    val size = 100.sp
    val style = AlmanacType.dayNumber.copy(fontSize = size, lineHeight = 1.em)
    val em = with(density) { size.toPx() }
    return FloatArray(31) { i -> measurer.measure("${i + 1}", style, softWrap = false, maxLines = 1).size.width / em }
}

/** [day]'s number in Main's cell type, [size] tall, centred in [box]. */
@Composable
private fun DayNumber(day: Int, box: Rect, size: TextUnit, color: Color) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.place(box).clearAndSetSemantics {}) {
        Text(
            text = "$day",
            style = AlmanacType.dayNumber.copy(fontSize = size, lineHeight = 1.em),
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentSize(unbounded = true),
        )
    }
}

/** A grid sheet's face: its month's abbreviation (Alfa Slab 28, muted), centred under the band. */
@Composable
private fun BoxScope.Abbreviation(month: Int, band: Float, alpha: Float = 1f) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .matchParentSize()
            .padding(top = band.dp)
            .graphicsLayer { this.alpha = alpha }
            .clearAndSetSemantics {},
    ) {
        Text(
            text = monthAbbreviation(month),
            style = TextStyle(fontFamily = AlfaSlabOne, fontSize = drawnSize(PickerSize.ABBREVIATION), lineHeight = 1.em),
            color = LocalPalette.current.muted,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Something the finger presses (selector-cumple §7): the [veil] from the
 * touch-down, read before the click as the grid's cell does, `VIRTUAL_KEY`
 * on the press and the rest by [pickerPressHaptic]; a button for TalkBack.
 * A part that does not take touches now ([enabled] false) answers nothing.
 * With a [face], the part is drawn smaller than its touch box: the face,
 * centred in it, holds the [content] and the veil.
 */
@Composable
private fun Pressable(
    target: PressTarget,
    enabled: Boolean,
    veil: Indication,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    selected: Boolean? = null,
    face: Modifier? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val press = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    LaunchedEffect(press, target) {
        press.interactions.collect { interaction -> pickerPressHaptic(target, interaction)?.let(haptics::perform) }
    }
    Box(
        content = {
            if (face == null) {
                content()
            } else {
                Box(contentAlignment = Alignment.Center, modifier = face.align(Alignment.Center).indication(press, veil), content = content)
            }
        },
        modifier = modifier
            .then(if (face == null) Modifier.indication(press, veil) else Modifier)
            .pointerInput(press, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
                    val pressing = PressInteraction.Press(down.position)
                    press.tryEmit(pressing)
                    var lifted = false
                    try {
                        lifted = waitForUpOrCancellation(PointerEventPass.Initial) != null
                    } finally {
                        press.tryEmit(cellPressEnd(pressing, lifted))
                    }
                }
            }
            .clickable(interactionSource = null, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                if (description != null) contentDescription = description
                if (selected != null) this.selected = selected
            },
    )
}

/** Hangs a line of type at [place]: its top, or its first baseline, that far down its parent. */
private fun Modifier.hangAt(place: CapsPlace): Modifier = when (place) {
    is CapsPlace.Top -> padding(top = place.y.dp)
    is CapsPlace.Baseline -> paddingFromBaseline(top = place.y.dp)
}

/** Places this across [width] dp with its bottom at [bottom] dp in its parent: a line over the hero's action block. */
private fun Modifier.placeAbove(bottom: Float, width: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = width.dp.roundToPx().coerceAtLeast(0)))
    layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) {
        placeable.place(0, bottom.dp.roundToPx() - placeable.height)
    }
}

/**
 * Places this at [box] (dp in its parent), [box]'s size whatever room the
 * parent leaves, so a sheet can outgrow the region as it moves; with
 * [wrapWidth] its width is its content's, up to [box]'s.
 */
private fun Modifier.place(box: Rect, wrapWidth: Boolean = false): Modifier = layout { measurable, constraints ->
    val width = box.width.dp.roundToPx().coerceAtLeast(0)
    val height = box.height.dp.roundToPx().coerceAtLeast(0)
    val placeable = measurable.measure(
        if (wrapWidth) Constraints(maxWidth = width, minHeight = height, maxHeight = height) else Constraints.fixed(width, height),
    )
    layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) {
        placeable.place(box.left.dp.roundToPx(), box.top.dp.roundToPx())
    }
}

/** A sheet's paper: its 2 dp shadow, the face, the band [band] dp tall and its two rings (13 × 4, 23.5 % in). */
private fun Modifier.sheetPaper(band: Float, tones: AlmanacTones): Modifier = drawBehind {
    val corner = CornerRadius(PickerSize.SHEET_CORNER.dp.toPx())
    fun topRounded(rect: Rect) = Path().apply { addRoundRect(RoundRect(rect, topLeft = corner, topRight = corner)) }
    val shadow = 2.dp.toPx()
    drawPath(topRounded(Rect(0f, shadow, size.width, size.height + shadow)), tones.shadow)
    drawPath(topRounded(Rect(Offset.Zero, size)), tones.sheet)
    val bandHeight = band.dp.toPx().coerceAtMost(size.height)
    drawPath(topRounded(Rect(0f, 0f, size.width, bandHeight)), tones.band)
    val ring = Size(PickerSize.RING_WIDTH.dp.toPx(), PickerSize.RING_HEIGHT.dp.toPx())
    val inset = size.width * PickerSize.RING_INSET
    val top = (bandHeight - ring.height) / 2f
    listOf(inset, size.width - inset - ring.width).forEach { left ->
        drawRoundRect(tones.rings, Offset(left, top), ring, CornerRadius(1.dp.toPx()))
    }
}

/** A size in dp as text units: the sheets' type is a drawing, fixed whatever the phone's font size. */
@Composable
private fun drawnSize(dp: Float): TextUnit = with(LocalDensity.current) { dp.dp.toSp() }

/** A drawn line of type on a sheet, [size] dp with [spacing] dp between letters. */
@Composable
private fun drawnText(family: FontFamily, weight: FontWeight, size: Float, spacing: Float) =
    TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = drawnSize(size),
        lineHeight = drawnSize(size),
        letterSpacing = drawnSize(spacing),
    )
