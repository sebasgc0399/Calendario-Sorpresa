package com.calendariosorpresas.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.R
import kotlin.math.ceil

/*
 * The almanac's two fonts (design direction C), bundled so every phone shows
 * them, both under the SIL Open Font License 1.1, whose texts ship in
 * assets/licenses. Alfa Slab One is the unmodified font from the google/fonts
 * repository (ofl/alfaslabone): a subset would be a modified version, which
 * may not keep its reserved name "Alfa Slab". Roboto, which reserves no name,
 * is Google Fonts' Latin subset (v51), which holds Spanish's letters and signs
 * (á, ñ, ¡, ¿, «», …); a glyph outside it falls back to the system font.
 */

/**
 * Lines as the boards' CSS sets them: the line height split evenly above and
 * below the text, the first line's and the last's included, so a 24-high line
 * sits on a notebook rule.
 */
private val BoardLines = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * One line of [style]'s text in px, as Compose lays it out: under Android 14's
 * nonlinear font scaling a line keeps its ratio to the font, which grows more
 * than the line's own sp would (at 130 %, 15 sp on 24 drew 31,2 dp, 24 sp
 * alone 26,4), and each line takes whole px. Something drawn one text line
 * apart, such as a notebook's rules, is spaced by this, not by the line's sp.
 */
internal fun Density.textLinePx(style: TextStyle): Float {
    val px = style.fontSize.toPx() * style.lineHeight.value / style.fontSize.value
    // A hair under, so float noise on a whole line (90,000004) doesn't add a px.
    return ceil(px - 0.001f)
}

/** Alfa Slab One: titles and numbers. */
val AlfaSlabOne = FontFamily(Font(R.font.alfa_slab_one, FontWeight.Normal))

/** Roboto: text, in the boards' three weights. */
val Roboto = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_bold, FontWeight.Bold),
)

/** Alfa Slab One at [size] sp on a [line] sp line. */
private fun alfa(size: Int, line: Float) = TextStyle(
    fontFamily = AlfaSlabOne,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = line.sp,
    lineHeightStyle = BoardLines,
)

/** Roboto at [size] sp on a [line] sp line, in [weight]. */
private fun roboto(size: Int, line: Float, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Roboto,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    lineHeightStyle = BoardLines,
)

/**
 * The app's type scale (UX batch K8, S6): seven styles and nothing else. A
 * screen takes them through the Material roles in [AlmanacTypography]; a size
 * written over a role is a stray, except inside a drawing (day numbers, the
 * countdown, the picker's numbers).
 */
object AppType {
    /** A screen's big title or code: Alfa 36/40, shrinking to 24 to stay on its line ([DisplayText]). */
    val display = alfa(36, 40f)

    /** A page's or a dialog's title: Alfa 24/28. */
    val title = alfa(24, 28f)

    /** A Primary button's words: Alfa 18/22. */
    val button = alfa(18, 22f)

    /** Running text: Roboto 15/22; on the notebook's lines, 24 ([AlmanacType.notebookLine]). */
    val body = roboto(15, 22f)

    /** A row's name, a Secondary button's words: Roboto Medium 15/20. */
    val bodyStrong = roboto(15, 20f, FontWeight.Medium)

    /** A summary, a context line, a footnote: Roboto 13/18. */
    val small = roboto(13, 18f)

    /** A label in capitals, tracked a quarter em: Roboto Medium 11. The caller writes the capitals. */
    val overline = roboto(11, 15f, FontWeight.Medium).copy(letterSpacing = 0.25.em)
}

/**
 * [AppType] on Material's roles. Each style has its role: display is
 * `displaySmall`, title `headlineSmall`, button `titleMedium`, body
 * `bodyLarge`, bodyStrong `labelLarge` and `titleSmall`, small `bodySmall`,
 * overline `labelSmall`. The roles outside the scale point at the nearest
 * style, so a screen that still names one gets the scale: `displayMedium` and
 * `headlineLarge` (32) the display, `headlineMedium` (28) and `titleLarge`
 * (21) the title, `bodyMedium` (14) the body, `labelMedium` (12) small.
 *
 * `displayLarge` alone stays outside: it is the drawings' Alfa number, the
 * countdown's 84 on the calendar's sheet, and every other drawing sizes it
 * itself (the login's and the pairing's numbers, the day's header, the
 * palette's mini pages).
 *
 * Built on first use, not with this file's other values: [AppType] reads the
 * fonts above as it starts, so a file that built this while [AppType] was
 * still starting (whichever is touched first) would get its styles as null.
 */
val AlmanacTypography: Typography by lazy { almanacTypography() }

private fun almanacTypography() = Typography(
    // The countdown's number; the other drawings set their own size on it.
    displayLarge = alfa(84, 84 * 0.92f),
    displayMedium = AppType.display,
    displaySmall = AppType.display,
    headlineLarge = AppType.display,
    headlineMedium = AppType.title,
    headlineSmall = AppType.title,
    titleLarge = AppType.title,
    titleMedium = AppType.button,
    titleSmall = AppType.bodyStrong,
    bodyLarge = AppType.body,
    bodyMedium = AppType.body,
    bodySmall = AppType.small,
    labelLarge = AppType.bodyStrong,
    labelMedium = AppType.small,
    labelSmall = AppType.overline,
)

/** The boards' styles that no Material role holds: all of them inside drawings. */
object AlmanacType {
    /** The band's label ("ALMANAQUE 2026"). */
    val bandLabel = TextStyle(
        fontFamily = Roboto,
        fontWeight = FontWeight.Medium,
        fontSize = 8.sp,
        lineHeight = 8.sp,
        letterSpacing = 0.3.em,
        lineHeightStyle = BoardLines,
    )

    /** A day's number in the grid. */
    val dayNumber = alfa(25, 25f)

    /** The weekdays over the grid. */
    val weekday = alfa(13, 13f)

    /** An X count in the notebook. */
    val xCount = TextStyle(fontFamily = AlfaSlabOne, fontSize = 18.sp, lineHeight = 24.sp, lineHeightStyle = BoardLines)

    /** A line of the notebook: the body on its rules, 24 apart. */
    val notebookLine = AppType.body.copy(lineHeight = 24.sp)
}
