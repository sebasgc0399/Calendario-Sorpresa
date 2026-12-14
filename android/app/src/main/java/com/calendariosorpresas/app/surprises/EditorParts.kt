package com.calendariosorpresas.app.surprises

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.PrimaryButton
import com.calendariosorpresas.app.ui.RETRY_TEXT
import com.calendariosorpresas.app.ui.SecondaryButton
import com.calendariosorpresas.app.ui.Spacing
import com.calendariosorpresas.app.ui.almanac.NotebookBlock
import com.calendariosorpresas.app.ui.almanac.notebookRulesUnder
import com.calendariosorpresas.app.ui.theme.AppType
import com.calendariosorpresas.app.ui.theme.LocalPalette
import com.calendariosorpresas.app.ui.theme.textLinePx

/*
 * The builder's editor in the Almanaque boards (Armar-Especial, Armar-Mensaje,
 * Armar-Fotos, Armar-Vale, Armar-Visto): its buttons, status lines, fields and
 * rules. Every color comes from the palette on screen.
 */

/** Where a field's label sits: from this far in, centered on the top border. */
private val LabelInset = 12.dp

/**
 * The boards' filled button, now the set's Primary (UX batch F2): [compact]
 * is 44 high in a 48 touch target («Enviar»); otherwise it is full width, at
 * least 52 high. [busy] while its tap works: the busy look, taking no other.
 */
@Composable
internal fun EditorPrimaryButton(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    busy: Boolean = false,
    onClick: () -> Unit,
) {
    PrimaryButton(text = text, onClick = onClick, modifier = modifier, enabled = enabled, busy = busy, compact = compact)
}

/** The boards' outlined button, now the set's compact Secondary (F2): as wide as its words, 44 drawn in a 48 target. */
@Composable
internal fun EditorOutlinedButton(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    SecondaryButton(text = text, onClick = onClick, modifier = modifier, enabled = enabled, compact = true)
}

/** Where an [EditorStatus] goes (UX batch F5). */
internal enum class StatusPlacement {
    /** 8 dp under the control it speaks of: the line brings that gap above it. */
    UNDER_CONTROL,

    /** That control is in the bottom-pinned action block: directly above the block, 8 dp over it. */
    ABOVE_ACTIONS,
}

/** The gap an [EditorStatus] brings above it; none without a [placement]. */
internal fun statusGapAbove(placement: StatusPlacement?): Dp =
    if (placement == StatusPlacement.UNDER_CONTROL) Spacing.ControlToStatus else 0.dp

/** The gap an [EditorStatus] brings under it; none without a [placement]. */
internal fun statusGapBelow(placement: StatusPlacement?): Dp =
    if (placement == StatusPlacement.ABOVE_ACTIONS) Spacing.ControlToStatus else 0.dp

/**
 * The mark before an [EditorStatus]: the check only for a finished success,
 * the circled «!» for a failure, and none while [waiting] (a line such as
 * «Esperando…» is not a success yet).
 */
internal fun editorStatusMark(failed: Boolean, waiting: Boolean): StatusMark? = when {
    failed -> StatusMark.Problem
    waiting -> null
    else -> StatusMark.Done
}

/**
 * The status line, the only one for an inline status or failure (F5): the
 * pencil check before what went well, the circled «!» before a failure, in
 * the error color; a line still [waiting] has no mark and is muted
 * ([editorStatusMark]). With a [placement] it brings its own gap (8 dp,
 * [Spacing.ControlToStatus]): put it right after its control in a column
 * that adds no gap of its own, or first in the pinned action block. Without
 * one it brings none, and its column spaces it, as before F5. [announce]
 * reads it out when it appears or changes.
 */
@Composable
internal fun EditorStatus(
    text: String,
    failed: Boolean,
    modifier: Modifier = Modifier,
    announce: Boolean = true,
    placement: StatusPlacement? = null,
    waiting: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val mark = editorStatusMark(failed, waiting)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .padding(top = statusGapAbove(placement), bottom = statusGapBelow(placement))
            .semantics(mergeDescendants = true) {
                if (announce) liveRegion = LiveRegionMode.Polite
            },
    ) {
        if (mark != null) {
            Icon(
                painter = painterResource(if (mark == StatusMark.Problem) R.drawable.armar_alert else R.drawable.armar_check),
                contentDescription = null,
                tint = if (mark == StatusMark.Problem) scheme.error else scheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = when (mark) {
                StatusMark.Problem -> scheme.error
                null -> scheme.onSurfaceVariant
                else -> scheme.onSurface
            },
        )
    }
}

/**
 * A failure that can be tried again (UX batch K10): [text] as a failed
 * [EditorStatus] at its [placement], with «Reintentar», a compact Secondary,
 * under it ([Spacing.TextToControl]); [retryEnabled] false while a retry runs.
 */
@Composable
internal fun RetryStatus(
    text: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryEnabled: Boolean = true,
    placement: StatusPlacement? = null,
) {
    Column(modifier) {
        EditorStatus(text, failed = true, placement = placement)
        SecondaryButton(
            text = RETRY_TEXT,
            onClick = onRetry,
            enabled = retryEnabled,
            compact = true,
            modifier = Modifier.padding(top = Spacing.TextToControl),
        )
    }
}

/** The boards' dashed rule between a day's parts. */
@Composable
internal fun DashedRule(modifier: Modifier = Modifier) {
    val color = LocalPalette.current.muted.copy(alpha = 0.45f)
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        val dash = 3.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
        )
    }
}

/** The line of a ruled [NotebookField]'s text; each rule sits under one. */
internal val NotebookLine = 28.sp

/**
 * Where a ruled [NotebookField]'s rules go, down from the top of its paper,
 * [paperHeight] high: under each line of its [text], whose first and last
 * baselines the field lays out, then one every [NotebookLine] of the body's
 * text as it is laid out ([textLinePx]), none in the paper's last 4. The
 * notebook page places its rules the same way ([notebookRulesUnder]): with a
 * larger font, Android's nonlinear scaling included, they move with the lines
 * and stay under the letters. No text laid out yet: plain paper.
 */
internal fun Density.notebookRules(paperHeight: Float, text: NotebookBlock?): List<Float> =
    notebookRulesUnder(
        blocks = listOfNotNull(text),
        line = textLinePx(AppType.body.copy(lineHeight = NotebookLine)),
        end = paperHeight - 4.dp.toPx(),
    )

/** How far a field's label, [labelHeight] px high and centered on the top border, reaches into the paper. */
internal fun labelHalf(labelHeight: Int): Int = (labelHeight + 1) / 2

/**
 * Where a [NotebookField]'s text starts under its paper's top: below the
 * label's lower half ([labelHalf] of [labelHeight] px), by the gap it has at
 * the default font size, 3 for a [ruled] field (12 under the top) and 5 for
 * one line (14, where the 52-high field centered its 24-high line). The label
 * is measured, not computed from its sp: with nonlinear font scaling its line
 * does not grow as its size does, and with a larger font the label never
 * prints over the text.
 */
internal fun Density.notebookTextTop(labelHeight: Int, ruled: Boolean): Int =
    labelHalf(labelHeight) + (if (ruled) 3.dp else 5.dp).roundToPx()

/**
 * A text field on the notebook's paper (boards Armar-Mensaje and Armar-Vale):
 * its [label] on the top border, which leaves a gap for it; a muted border,
 * 2 wide in the primary while focused. [ruled] gives it the notebook's rules,
 * one under each [NotebookLine] ([notebookRules]); otherwise it is one 52-high line. The label is
 * part of the field, so a screen reader names the field with it.
 *
 * It takes a String, as the OutlinedTextField it replaces did, so the editor
 * keeps its saved strings and cuts a long paste at its limit; the
 * TextFieldState overload would change that, hence the suppression.
 */
@Suppress("DEPRECATION")
@Composable
internal fun NotebookField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    ruled: Boolean = false,
    minLines: Int = 1,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val text = notebookText(ruled)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = !ruled,
        minLines = minLines,
        textStyle = text,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = interaction,
        modifier = modifier.notebookField(),
        decorationBox = { field -> NotebookPaper(label, ruled, focused, field = field) },
    )
}

/**
 * A [NotebookField] whose value carries its cursor, for an editor that
 * inserts a chosen idea where the cursor is (otras-ideas, answer 15). While
 * it is empty it shows [placeholder] in the muted role; [onTextLayout] and
 * [onTextPositioned] give the text's layout and place, where the idea flies.
 * [isError] draws its border and label in the error color and tells a screen
 * reader the field is in error, with [errorText] as what is wrong. When
 * [readOnly] the text can't change, but the field keeps its focus and cursor.
 */
@Suppress("DEPRECATION")
@Composable
internal fun NotebookField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    ruled: Boolean = false,
    minLines: Int = 1,
    placeholder: String? = null,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    onTextPositioned: (LayoutCoordinates) -> Unit = {},
    isError: Boolean = false,
    errorText: String = "",
    readOnly: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val text = notebookText(ruled)
    val muted = LocalPalette.current.muted
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        singleLine = !ruled,
        minLines = minLines,
        textStyle = text,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = interaction,
        onTextLayout = onTextLayout,
        modifier = modifier
            .notebookField()
            .then(if (isError) Modifier.semantics { error(errorText) } else Modifier),
        decorationBox = { field ->
            NotebookPaper(label, ruled, focused, isError) {
                Box(Modifier.onGloballyPositioned(onTextPositioned)) {
                    if (placeholder != null && value.text.isEmpty()) Text(placeholder, style = text.copy(color = muted))
                    field()
                }
            }
        },
    )
}

/** A [NotebookField]'s text: the body's, on the notebook's lines when [ruled]. */
@Composable
private fun notebookText(ruled: Boolean): TextStyle =
    MaterialTheme.typography.bodyLarge
        .let { if (ruled) it.copy(lineHeight = NotebookLine) else it }
        .copy(color = MaterialTheme.colorScheme.onSurface)

/** A [NotebookField]'s place: the whole width; one node for a screen reader. */
private fun Modifier.notebookField(): Modifier =
    fillMaxWidth()
        .semantics(mergeDescendants = true) {}

/**
 * The paper around a [NotebookField]'s [field]: the notebook, its rules when
 * [ruled], the border and [label]. The label sits on the top border, its
 * middle on the line whatever its height, and the text starts below it
 * ([notebookTextTop]); above the paper there is room for the label's upper
 * half. Laid out from the label's measured height, so at a larger font size
 * the label grows and moves with its text instead of printing over the field's.
 * In error ([isError]) the border and the label take the error color.
 */
@Composable
private fun NotebookPaper(label: String, ruled: Boolean, focused: Boolean, isError: Boolean = false, field: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val tones = palette.almanac
    var labelSize by remember { mutableStateOf(IntSize.Zero) }
    // The text's first and last baselines on the paper, as the layout measures them; read in the draw phase only.
    var textLines by remember { mutableStateOf<NotebookBlock?>(null) }
    val accent = when {
        isError -> scheme.error
        focused -> scheme.primary
        else -> null
    }
    Layout(
        content = {
            Box(contentAlignment = Alignment.CenterStart) { field() }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent ?: palette.muted,
                modifier = Modifier
                    .onSizeChanged { labelSize = it }
                    .padding(horizontal = 6.dp),
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val half = labelHalf(labelSize.height).toFloat()
                val paper = Size(size.width, size.height - half)
                val border = (if (focused) 2.dp else 1.dp).toPx()
                val inset = LabelInset.toPx()
                translate(top = half) {
                    // The label's gap: the border and the paper stop under it.
                    clipRect(inset, -border, inset + labelSize.width, half, ClipOp.Difference) {
                        val corner = CornerRadius(4.dp.toPx())
                        drawRoundRect(tones.notebook, size = paper, cornerRadius = corner)
                        if (ruled) {
                            val rule = 1.dp.toPx()
                            for (y in notebookRules(paper.height, textLines)) {
                                drawRect(tones.notebookRule, Offset(rule, y), Size(paper.width - 2 * rule, rule))
                            }
                        }
                        drawRoundRect(
                            color = accent ?: palette.muted.copy(alpha = 0.45f),
                            topLeft = Offset(border / 2, border / 2),
                            size = Size(paper.width - border, paper.height - border),
                            cornerRadius = corner,
                            style = Stroke(border),
                        )
                    }
                }
            },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val inset = LabelInset.roundToPx()
        val labelPlaceable = measurables[1].measure(Constraints(maxWidth = (width - 2 * inset).coerceAtLeast(0)))
        val half = labelHalf(labelPlaceable.height)
        val side = (if (ruled) 12.dp else 14.dp).roundToPx()
        val textTop = notebookTextTop(labelPlaceable.height, ruled)
        val fieldPlaceable = measurables[0].measure(Constraints(maxWidth = (width - 2 * side).coerceAtLeast(0)))
        val first = fieldPlaceable[FirstBaseline]
        val last = fieldPlaceable[LastBaseline]
        textLines = if (first == AlignmentLine.Unspecified) {
            null
        } else {
            NotebookBlock(textTop + first, textTop + if (last == AlignmentLine.Unspecified) first else last)
        }
        // Under the text: 8 on the ruled paper; 14 on one line, at least 52 high in all.
        val paper = if (ruled) {
            textTop + fieldPlaceable.height + 8.dp.roundToPx()
        } else {
            maxOf(52.dp.roundToPx(), textTop + fieldPlaceable.height + 14.dp.toPx().toInt())
        }
        layout(width, constraints.constrainHeight(half + paper)) {
            fieldPlaceable.place(side, half + textTop)
            labelPlaceable.place(inset, 0)
        }
    }
}
