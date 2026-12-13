package com.calendariosorpresas.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
}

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

/**
 * The bottom-pinned action block (F8's rule E1): put it last in a screen
 * whose content above takes the free space (`Modifier.weight(1f)`), so it
 * stays at the bottom. Its [content] is usually a status line placed for it
 * (`EditorStatus(…, placement = StatusPlacement.ABOVE_ACTIONS)`) over a
 * [ButtonStack] or one full-width button.
 */
@Composable
internal fun PinnedActions(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pinnedActionsPadding(),
        content = content,
    )
}
