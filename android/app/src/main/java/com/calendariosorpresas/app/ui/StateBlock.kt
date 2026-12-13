package com.calendariosorpresas.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.R
import com.calendariosorpresas.app.ui.almanac.LockGlyph
import com.calendariosorpresas.app.ui.theme.LocalPalette

/** «Reintentar»: an error's action. */
internal const val RETRY_TEXT = "Reintentar"

/** «Volver al calendario» (text 98): a locked or still-preparing day's action. */
internal const val BACK_TO_CALENDAR_TEXT = "Volver al calendario"

/** What a screen or a slot can't show yet (UX batch F4, K10). */
internal enum class StateKind { LOADING, EMPTY, LOCKED, ERROR }

/** The mark above a [StateBlock]'s message. */
internal enum class StateGlyph {
    /** A small progress indicator. */
    PROGRESS,

    /** A blank sheet: nothing here. */
    SHEET,

    /** The boards' lock. */
    LOCK,

    /** The circled «!» of the failures (armar_alert). */
    ALERT,
}

/** A [StateBlock]'s action, a Secondary. */
internal enum class StateAction(val text: String) {
    RETRY(RETRY_TEXT),
    BACK_TO_CALENDAR(BACK_TO_CALENDAR_TEXT),
}

/** The mark of a [kind]: the alert for an error, the lock for a locked day. */
internal fun stateGlyph(kind: StateKind): StateGlyph = when (kind) {
    StateKind.LOADING -> StateGlyph.PROGRESS
    StateKind.EMPTY -> StateGlyph.SHEET
    StateKind.LOCKED -> StateGlyph.LOCK
    StateKind.ERROR -> StateGlyph.ALERT
}

/** The action a [kind] offers unless its screen says otherwise: an error is never bare text. */
internal fun stateAction(kind: StateKind): StateAction? = when (kind) {
    StateKind.ERROR -> StateAction.RETRY
    StateKind.LOCKED -> StateAction.BACK_TO_CALENDAR
    StateKind.LOADING, StateKind.EMPTY -> null
}

/** Whether a caller's skeleton takes the block's place: only while loading. */
internal fun showsSkeleton(kind: StateKind, hasSkeleton: Boolean): Boolean = kind == StateKind.LOADING && hasSkeleton

/** A blank sheet with a folded corner, a 24-unit outline for `Icon`'s tint. */
private val SheetGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "StateSheet",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes("M6 3.75h8.25l4.25 4.25v12.25H6z M14.25 3.75v4.25h4.25"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.5f,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}

/**
 * One state for loading, empty, locked and error (F4), centred in the space
 * it is given (give it the free space, `Modifier.weight(1f)` in a column):
 * its 24 dp mark, the [message] in body, then [action] as a compact
 * Secondary when there is an [onAction]. While loading, a caller's
 * [skeleton] takes the whole place instead. It adds no side margin of its
 * own: every caller's page already keeps [Spacing.Side].
 */
@Composable
internal fun StateBlock(
    kind: StateKind,
    message: String,
    modifier: Modifier = Modifier,
    action: StateAction? = stateAction(kind),
    onAction: (() -> Unit)? = null,
    skeleton: (@Composable () -> Unit)? = null,
) {
    if (skeleton != null && showsSkeleton(kind, hasSkeleton = true)) {
        Box(modifier) { skeleton() }
        return
    }
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize(),
    ) {
        StateMark(stateGlyph(kind))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.TitleToText),
        )
        if (action != null && onAction != null) {
            SecondaryButton(
                text = action.text,
                onClick = onAction,
                compact = true,
                modifier = Modifier.padding(top = Spacing.TextToControl),
            )
        }
    }
}

/** A [StateBlock]'s 24 dp mark: the error's in the error colour, the others muted, the progress in primary. */
@Composable
private fun StateMark(glyph: StateGlyph) {
    val muted = LocalPalette.current.muted
    val size = Modifier.size(24.dp)
    when (glyph) {
        StateGlyph.PROGRESS -> CircularProgressIndicator(size, color = MaterialTheme.colorScheme.primary, strokeWidth = 2.5.dp)
        StateGlyph.SHEET -> Icon(SheetGlyph, contentDescription = null, tint = muted, modifier = size)
        StateGlyph.LOCK -> Icon(LockGlyph, contentDescription = null, tint = muted, modifier = size)
        StateGlyph.ALERT -> Icon(
            painterResource(R.drawable.armar_alert),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = size,
        )
    }
}
