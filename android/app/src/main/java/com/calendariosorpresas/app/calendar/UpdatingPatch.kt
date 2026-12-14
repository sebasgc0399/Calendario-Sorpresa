package com.calendariosorpresas.app.calendar

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** How long the page must show the phone's cache before «Actualizando…» shows: a fast answer shows nothing. */
internal const val UPDATING_SHOWS_AFTER_MS = 500L

/** Once shown, «Actualizando…» stays this long at least, so it never flashes. */
internal const val UPDATING_STAYS_MS = 800L

/**
 * When «Actualizando…» shows over the page (phone pass 1, UX's answer): only
 * once the page has shown the phone's cache for [UPDATING_SHOWS_AFTER_MS], and
 * then for [UPDATING_STAYS_MS] at least. Both are patience, not motion, so the
 * animator scale does not touch them. [clock] (elapsed milliseconds) and [wait]
 * are the device's, replaced in the JVM tests.
 */
@Stable
internal class UpdatingHintState(
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) {
    var shown by mutableStateOf(false)
        private set
    private var shownAt = 0L

    /**
     * Follows whether the page shows the cache ([provisional]). The page starts
     * it again on each change, which cancels a wait under way: a cache answered
     * within the first wait never shows it.
     */
    suspend fun follow(provisional: Boolean) {
        if (provisional) {
            if (shown) return
            wait(UPDATING_SHOWS_AFTER_MS)
            shown = true
            shownAt = clock()
        } else if (shown) {
            wait((shownAt + UPDATING_STAYS_MS - clock()).coerceAtLeast(0))
            shown = false
        }
    }
}

/**
 * Whether the shown «Actualizando…» is drawn: it yields its slot to a tap's
 * notice ([noticeShows]), which scrolls into view at the bottom, and to pairing
 * ([pairingShows]), whose action block is pinned there.
 */
internal fun updatingPatchVisible(shown: Boolean, noticeShows: Boolean, pairingShows: Boolean): Boolean =
    shown && !noticeShows && !pairingShows

/**
 * «Actualizando…» while the page shows the phone's cache ([provisional]): out
 * of the page's flow, so nothing under the header moves when it comes or goes.
 * A dark toast (UX's ruling on window 2): the paper's words on the ink, fully
 * round, so where it lies over the grid it reads as on top of it, not as a
 * hole in it. No outline, no shadow and no Alfa type, so it never reads as a
 * button; taps go through it to the grid. It fades in and out over 150 ms.
 * [modifier] places it.
 */
@Composable
internal fun UpdatingPatch(provisional: Boolean, noticeShows: Boolean, pairingShows: Boolean, modifier: Modifier = Modifier) {
    val hint = remember { UpdatingHintState() }
    LaunchedEffect(provisional) { hint.follow(provisional) }
    AnimatedVisibility(
        visible = updatingPatchVisible(hint.shown, noticeShows, pairingShows),
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(150)),
        modifier = modifier,
    ) {
        Text(
            text = "Actualizando…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            maxLines = 1,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.inverseSurface, CircleShape)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                // Read out when it appears, as the status line it was.
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
