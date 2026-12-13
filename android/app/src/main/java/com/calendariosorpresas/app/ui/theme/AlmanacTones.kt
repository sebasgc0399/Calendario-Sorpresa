package com.calendariosorpresas.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The almanac's own tones (design direction C, board "Main"), derived from a
 * palette's tones so every palette keeps them (answers 39 and 64). On the
 * classic palette they are the board's colors.
 */
@Immutable
class AlmanacTones(
    /** The countdown's sheet. */
    val sheet: Color,
    /** The strip of torn pages under the band. */
    val sheetEdge: Color,
    /** The first page showing under the sheet. */
    val pageNear: Color,
    /** The second page showing under the sheet. */
    val pageFar: Color,
    /** The band at the top of the sheet. */
    val band: Color,
    /** The band's label ("ALMANAQUE 2026"). */
    val onBand: Color,
    /** The two rings on the band. */
    val rings: Color,
    /** The notebook card of «Las X». */
    val notebook: Color,
    /** The notebook's ruled lines. */
    val notebookRule: Color,
    /** The notebook's margin line. */
    val notebookMargin: Color,
    /** The soft shadow under a sheet or a card. */
    val shadow: Color,
)

/** The notebook's blue rule, as on the board (rgba(30, 90, 168, 0.16)). */
private val NotebookBlue = Color(red = 30, green = 90, blue = 168, alpha = 41)

/**
 * The light palettes keep the board's look: a dark band in [secondary] and a
 * white notebook with blue rules. The dark ones keep a dark sheet: the band is
 * the selected-segment tone ([locked] tinted with a quarter of [primary]) with
 * [ink] on it, and the notebook is [paper] a little toward [locked], with faint
 * [ink] rules. `AlmanacTonesTest` holds every palette's text to 4.5:1.
 */
internal fun almanacTones(
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    paper: Color,
    ink: Color,
    muted: Color,
    locked: Color,
): AlmanacTones = AlmanacTones(
    sheet = mix(paper, locked, 0.45f),
    sheetEdge = mix(paper, locked, 0.7f),
    pageNear = mix(locked, muted, 0.05f),
    pageFar = mix(paper, locked, 0.85f),
    band = if (isDark) mix(locked, primary, 0.25f) else secondary,
    onBand = if (isDark) ink else mix(paper, locked, 0.6f),
    rings = if (isDark) muted else locked,
    notebook = if (isDark) mix(paper, locked, 0.3f) else mix(paper, Color.White, 0.6f),
    notebookRule = if (isDark) ink.copy(alpha = 0.12f) else NotebookBlue,
    notebookMargin = primary.copy(alpha = 0.45f),
    shadow = if (isDark) Color.Black.copy(alpha = 0.35f) else ink.copy(alpha = 0.10f),
)
