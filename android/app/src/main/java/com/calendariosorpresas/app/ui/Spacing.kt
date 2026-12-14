package com.calendariosorpresas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The app's spacing (UX batch F7): one margin and five gaps, wherever a screen is laid out. */
internal object Spacing {
    /** Every page's side margin. */
    val Side = 20.dp

    /** From a title to its text. */
    val TitleToText = 8.dp

    /** From a text to the control under it. */
    val TextToControl = 16.dp

    /** From a control to its status line (EditorStatus brings it, F5). */
    val ControlToStatus = 8.dp

    /** Between stacked buttons ([ButtonStack]). */
    val StackedButtons = 12.dp

    /** Between sections. */
    val Section = 24.dp

    /** Under the bottom action block, over the navigation bar ([pinnedActionsPadding]). */
    val ActionBlockBottom = 24.dp

    /** From the top of a pinned block's band to its first button ([PinnedActions], UX window 2, item 5). */
    val PinnedBandTop = 16.dp
}

/** The rule at the top of a pinned block's band, while content sits under it. */
internal val PinnedBandRule = 1.dp

/**
 * The bottom action block's place (F7, F8): the side margins, and the
 * navigation bar's inset plus 24 dp under it. The inset part adds only what
 * nothing around the block has taken already. Composable, since it reads the
 * window's insets.
 */
@Composable
internal fun Modifier.pinnedActionsPadding(): Modifier =
    windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
        .padding(start = Spacing.Side, end = Spacing.Side, bottom = Spacing.ActionBlockBottom)

/** A pinned block's band: its fill, and the colour of the rule at its top, or null while no content sits under it. */
@Immutable
internal data class PinnedBandLook(val band: Color, val rule: Color?)

/**
 * The band's look (UX window 2, item 5): opaque in the page colour, so the
 * page never shows through it, with a [PinnedBandRule] of outlineVariant at
 * its top only while [contentUnder], to say more is below.
 */
internal fun pinnedBandLook(scheme: ColorScheme, contentUnder: Boolean): PinnedBandLook =
    PinnedBandLook(band = scheme.background, rule = if (contentUnder) scheme.outlineVariant else null)

/**
 * The bottom-pinned action block (F8's rule E1): put it last in a screen
 * whose content above takes the free space (`Modifier.weight(1f)`), so it
 * stays at the bottom. Its [content] is usually a status line placed for it
 * (`EditorStatus(…, placement = StatusPlacement.ABOVE_ACTIONS)`) over a
 * [ButtonStack] or one full-width button.
 *
 * The block sits on a band in the page colour ([pinnedBandLook]) that starts
 * [Spacing.PinnedBandTop] above its first line (the first button, or the
 * status line over it) and reaches down under the navigation bar. Pass
 * [contentUnder] from the scrolling content's state
 * (`scrollState.canScrollForward`): while true, the band's top draws its
 * rule. A screen that already leaves the side margins can widen the band to
 * the screen's edges through [modifier] (CoupleSetup's `bleed`).
 */
@Composable
internal fun PinnedActions(
    modifier: Modifier = Modifier,
    contentUnder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = pinnedBandLook(MaterialTheme.colorScheme, contentUnder)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(look.band)
            .drawBehind { look.rule?.let { drawRect(it, size = Size(size.width, PinnedBandRule.toPx())) } }
            .padding(top = Spacing.PinnedBandTop)
            .pinnedActionsPadding(),
        content = content,
    )
}
