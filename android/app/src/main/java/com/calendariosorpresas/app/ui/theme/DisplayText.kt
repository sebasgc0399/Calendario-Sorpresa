package com.calendariosorpresas.app.ui.theme

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** The smallest a [DisplayText] shrinks to (S6: «auto-shrinking to 24»). */
val DisplayMinSize = 24.sp

/**
 * [style] with its line height as a share of its size (40/36 for the display),
 * so the line shrinks with the words when the size steps down.
 */
internal fun TextStyle.lineInEm(): TextStyle = copy(lineHeight = (lineHeight.value / fontSize.value).em)

/** How display words lay out at one size: their [lines], and whether they [overflows] their lines or width. */
internal data class DisplayFit(val lines: Int, val overflows: Boolean)

/**
 * A display text's size in whole sp, from [maxSp] down to [minSp], 1 sp a
 * step ([fitAt] lays the words out at a size): the largest that keeps them
 * on one line; when none does, the largest that fits them in their lines;
 * when none does either, [minSp], where they end in «…».
 */
internal fun displaySizeSp(maxSp: Int, minSp: Int, fitAt: (Int) -> DisplayFit): Int {
    var wrapped: Int? = null
    for (sp in maxSp downTo minSp) {
        val fit = fitAt(sp)
        if (fit.overflows) continue
        if (fit.lines == 1) return sp
        if (wrapped == null) wrapped = sp
    }
    return wrapped ?: minSp
}

/** [displaySizeSp] as Compose's auto-size: one line first, from [maxSp] down to [minSp]. */
private data class DisplayAutoSize(val maxSp: Int, val minSp: Int) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        displaySizeSp(maxSp, minSp) { sp ->
            val layout = performLayout(constraints, text, sp.sp)
            DisplayFit(layout.lineCount, layout.hasVisualOverflow)
        }.sp
}

/**
 * The display style (Alfa 36/40, `displaySmall`) for a title or a code
 * (S6): it shrinks 1 sp at a time, to [DisplayMinSize] at most, to stay on
 * one line; only words that don't fit one line even then wrap, onto
 * [maxLines] lines at the largest size that holds them, and past that they
 * end in «…».
 */
@Composable
fun DisplayText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    textDecoration: TextDecoration? = null,
    maxLines: Int = 1,
) {
    val style = MaterialTheme.typography.displaySmall
    Text(
        text = text,
        modifier = modifier,
        color = color,
        textAlign = textAlign,
        textDecoration = textDecoration,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = style.lineInEm(),
        autoSize = DisplayAutoSize(maxSp = style.fontSize.value.toInt(), minSp = DisplayMinSize.value.toInt()),
    )
}
