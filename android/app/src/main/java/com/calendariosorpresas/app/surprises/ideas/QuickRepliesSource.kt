package com.calendariosorpresas.app.surprises.ideas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * What the quick replies for a message show first: nothing with nothing to
 * answer ([hasTarget] false); the replies already [known] for it; nothing
 * while the function is known [missing] for this process (fcbaf27: no
 * «Escribiendo…» on every open); otherwise [QuickRepliesState.Loading], since
 * the request for them runs at once. Never a hidden first frame before a
 * request: it would take the whole list away for that frame (the box jumps
 * up, a reply in flight is lost, TalkBack loses its place).
 */
internal fun quickRepliesStart(hasTarget: Boolean, known: List<String>?, missing: Boolean): QuickRepliesState = when {
    !hasTarget -> QuickRepliesState.Hidden
    known != null -> quickRepliesState(known, failure = null)
    missing -> QuickRepliesState.Hidden
    else -> QuickRepliesState.Loading
}

/**
 * The conversation's quick replies (AI point 4) for [target] in the
 * conversation of [dayId]: loaded once per message answered and kept for the
 * process ([QuickRepliesCache]), so the cap is not spent twice on the same
 * message. Nothing to answer ([target] null) shows nothing. A new message to
 * answer starts as [quickRepliesStart] says.
 */
@Composable
fun rememberQuickReplies(calendarId: String, dayId: String, target: ReplyTarget?): QuickRepliesState {
    val key = target?.let { QuickRepliesCache.key(calendarId, dayId, it) }
    var state by remember(key) {
        mutableStateOf(quickRepliesStart(key != null, key?.let { QuickRepliesCache[it] }, QuickRepliesMissing.missing))
    }
    LaunchedEffect(key) {
        // Read again: since the first frame another conversation may have found the
        // function missing, or stored these replies; a Loading start must not stay.
        val start = quickRepliesStart(key != null, key?.let { QuickRepliesCache[it] }, QuickRepliesMissing.missing)
        state = start
        if (start != QuickRepliesState.Loading || key == null) return@LaunchedEffect
        state = try {
            val replies = fetchQuickReplies(calendarId, dayId, target)
            QuickRepliesCache[key] = replies
            quickRepliesState(replies, failure = null)
        } catch (e: IdeasCallFailed) {
            if (e.failure == IdeasFailure.MISSING) QuickRepliesMissing.missing = true
            quickRepliesState(null, e.failure)
        }
    }
    return state
}

/**
 * Whether the quick replies were found missing (the function or its rules not
 * deployed), kept for this process like [OtherIdeasCap]: the conversation
 * then stops asking, so it does not show «Escribiendo…» on each open.
 */
internal object QuickRepliesMissing {
    @Volatile var missing = false
}
