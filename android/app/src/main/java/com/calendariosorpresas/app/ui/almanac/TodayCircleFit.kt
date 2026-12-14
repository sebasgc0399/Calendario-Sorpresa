package com.calendariosorpresas.app.ui.almanac

/**
 * How far in from each side today's pencil circle ([PencilAsset.TODAY_CIRCLE])
 * reaches at mid-height, as a share of its box's width: its core and graphite
 * ink, read from the asset (TodayCircleFitTest), rounded up.
 */
const val TODAY_CIRCLE_INSET = 0.153f

/** The paper, in dp, a numeral keeps on each side inside today's circle (UX 1.1.0, items d and g). */
const val TODAY_CIRCLE_CLEARANCE = 6f

/**
 * The width, in dp, of today's circle around a numeral [numeral] dp wide:
 * wide enough that [TODAY_CIRCLE_CLEARANCE] of paper stays between the glyph
 * and the ink on each side, so «10» never crosses it; never under [least],
 * the circle's own width. A two-digit numeral turns it into a wider ellipse.
 */
fun todayCircleWidth(numeral: Float, least: Float = 0f): Float =
    maxOf(least, (numeral + 2f * TODAY_CIRCLE_CLEARANCE) / (1f - 2f * TODAY_CIRCLE_INSET))
