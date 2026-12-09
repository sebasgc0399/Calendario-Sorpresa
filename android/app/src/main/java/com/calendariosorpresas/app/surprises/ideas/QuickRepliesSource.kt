package com.calendariosorpresas.app.surprises.ideas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The conversation's quick replies (AI point 4) for [target] in the
 * conversation of [dayId]: loaded once per message answered and kept for the
 * process ([QuickRepliesCache]), so the cap is not spent twice on the same
 * message. Nothing to answer ([target] null) shows nothing.
 */
@Composable
fun rememberQuickReplies(calendarId: String, dayId: String, target: ReplyTarget?): QuickRepliesState {
    val key = target?.let { QuickRepliesCache.key(calendarId, dayId, it) }
    var state by remember(key) {
        mutableStateOf(key?.let { QuickRepliesCache[it] }?.let { quickRepliesState(it, failure = null) } ?: QuickRepliesState.Hidden)
    }
    LaunchedEffect(key) {
        if (key == null || QuickRepliesMissing.missing || QuickRepliesCache[key] != null) return@LaunchedEffect
        state = QuickRepliesState.Loading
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
