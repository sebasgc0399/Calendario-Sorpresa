package com.calendariosorpresas.app.ui.theme

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** The smallest a [DisplayText] shrinks to (S6: «auto-shrinking to 24»). */
val DisplayMinSize = 24.sp

/**
 * [style] with its line height as a share of its size (40/36 for the display),
 * so the line shrinks with the words when the size steps down.
 */
internal fun TextStyle.lineInEm(): TextStyle = copy(lineHeight = (lineHeight.value / fontSize.value).em)

/**
 * The display style (Alfa 36/40, `displaySmall`) for a title or a code that
 * must stay on [maxLines] lines: it steps down 1 sp at a time, to
 * [DisplayMinSize] at most, until the words fit, and past that they end in «…».
 */
@Composable
fun DisplayText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
) {
    val style = MaterialTheme.typography.displaySmall
    Text(
        text = text,
        modifier = modifier,
        color = color,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = style.lineInEm(),
        autoSize = TextAutoSize.StepBased(minFontSize = DisplayMinSize, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}
