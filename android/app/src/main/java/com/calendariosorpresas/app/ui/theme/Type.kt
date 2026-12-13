package com.calendariosorpresas.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.R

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

/** Alfa Slab One: titles and numbers. */
val AlfaSlabOne = FontFamily(Font(R.font.alfa_slab_one, FontWeight.Normal))

/** Roboto: text, in the boards' three weights. */
val Roboto = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_bold, FontWeight.Bold),
)

private fun alfa(size: Int, lineHeight: Float) = TextStyle(
    fontFamily = AlfaSlabOne,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = (size * lineHeight).sp,
    lineHeightStyle = BoardLines,
)

private fun roboto(size: Int, lineHeight: Float, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Roboto,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * lineHeight).sp,
    lineHeightStyle = BoardLines,
)

/**
 * The type scale on Material's roles, sized as on the boards: Alfa Slab One for
 * the display, headline and larger title roles, Roboto for the rest.
 */
val AlmanacTypography = Typography(
    // The countdown's number.
    displayLarge = alfa(84, 0.92f),
    displayMedium = alfa(45, 1.0f),
    displaySmall = alfa(36, 1.05f),
    // The screen's title ("Navidad 2026").
    headlineLarge = alfa(32, 1.04f),
    headlineMedium = alfa(28, 1.05f),
    // "días para Navidad" and the dialogs' titles.
    headlineSmall = alfa(22, 1.05f),
    // The month's name.
    titleLarge = alfa(21, 1.1f),
    // The tabs ("El que abro").
    titleMedium = alfa(19, 1.15f),
    // "Faltan".
    titleSmall = roboto(15, 1.2f, FontWeight.Medium),
    bodyLarge = roboto(16, 1.4f),
    bodyMedium = roboto(14, 1.4f),
    // The countdown's date.
    bodySmall = roboto(13, 1.3f),
    labelLarge = roboto(14, 1.3f, FontWeight.Medium),
    // "Las X".
    labelMedium = roboto(12, 1.35f, FontWeight.Medium),
    labelSmall = roboto(11, 1.35f, FontWeight.Medium),
)

/** The boards' styles that no Material role holds. */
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
    val dayNumber = alfa(25, 1.0f)

    /** The weekdays over the grid. */
    val weekday = alfa(13, 1.0f)

    /** An X count in the notebook. */
    val xCount = TextStyle(fontFamily = AlfaSlabOne, fontSize = 18.sp, lineHeight = 24.sp, lineHeightStyle = BoardLines)

    /** A line of the notebook: its rules are 24 apart. */
    val notebookLine = TextStyle(fontFamily = Roboto, fontSize = 14.sp, lineHeight = 24.sp, lineHeightStyle = BoardLines)
}
