package com.calendariosorpresas.app.surprises.ideas

import kotlin.math.floor

/** A one-line heading's size and tracking, both in sp. */
data class HeadingCut(val sizeSp: Float, val letterSpacingSp: Float)

/** The overline's size, and the one a heading steps down to when tightening is not enough. */
private val HeadingSizes = listOf(11f, 10f)

/** The overline's tracking, a quarter em, and the tightest a heading may take. */
private const val TRACKING_EM = 0.25f
private const val MIN_TRACKING_SP = 0.5f

/** How finely the tracking is chosen. */
private const val TRACKING_STEP_SP = 0.05f

/**
 * The cut that keeps a list's heading on one line in [available] px (UX
 * window 2, item 8), [width] measuring it at a size and a tracking, both in
 * sp. The overline as it is when it fits; else its tracking tightens, down to
 * 0.5 sp; else its size steps down to 10 sp, with the widest tracking that
 * fits there. When even that is too wide, the tightest cut: the caller keeps
 * it on one line and ends it in «…».
 */
fun fitHeading(available: Float, width: (sizeSp: Float, letterSpacingSp: Float) -> Float): HeadingCut {
    for (size in HeadingSizes) {
        val widest = size * TRACKING_EM
        val atWidest = width(size, widest)
        if (atWidest <= available) return HeadingCut(size, widest)
        val atTightest = width(size, MIN_TRACKING_SP)
        if (atTightest > available) continue
        // The width grows in step with the tracking: interpolate, then step back until the measure agrees.
        val share = (available - atTightest) / (atWidest - atTightest)
        var spacing = floor((MIN_TRACKING_SP + (widest - MIN_TRACKING_SP) * share) / TRACKING_STEP_SP) * TRACKING_STEP_SP
        while (spacing > MIN_TRACKING_SP && width(size, spacing) > available) spacing -= TRACKING_STEP_SP
        return HeadingCut(size, spacing.coerceAtLeast(MIN_TRACKING_SP))
    }
    return HeadingCut(HeadingSizes.last(), MIN_TRACKING_SP)
}
