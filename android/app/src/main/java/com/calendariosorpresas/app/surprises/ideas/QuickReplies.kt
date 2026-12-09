package com.calendariosorpresas.app.surprises.ideas

import com.calendariosorpresas.app.surprises.DayMessage
import com.calendariosorpresas.app.surprises.messageProblem

/** What a quick reply answers (functions/ai.js, quickReplies). */
sealed interface ReplyTarget {
    /** The partner's message [id] of the day's conversation. */
    data class Message(val id: String) : ReplyTarget

    /** The surprise itself: the recipient's reply before the builder writes. */
    data object Surprise : ReplyTarget
}

/**
 * What [myUid]'s quick replies answer in the day's [messages] (oldest first):
 * the last message, when the partner wrote it; with no message yet, the
 * surprise, for the recipient ([isRecipient]) only, as the server allows. Null
 * when there is nothing to answer: the last message is mine, or the builder
 * waits for the first word.
 */
fun replyTarget(messages: List<DayMessage>, myUid: String?, isRecipient: Boolean): ReplyTarget? {
    if (myUid == null) return null
    val last = messages.lastOrNull() ?: return if (isRecipient) ReplyTarget.Surprise else null
    return if (last.authorUid != myUid) ReplyTarget.Message(last.id) else null
}

/** The conversation's row of quick replies. */
sealed interface QuickRepliesState {
    /** Nothing to show: nothing to answer, no reply came (an explicit message gets none), or no AI here. */
    data object Hidden : QuickRepliesState

    data object Loading : QuickRepliesState

    data class Ready(val replies: List<String>) : QuickRepliesState

    data object Failed : QuickRepliesState

    data object Cap : QuickRepliesState
}

/**
 * The row after a call: its [replies] the conversation can send (its own
 * rules, [messageProblem]), or its [failure]. No replies and a missing
 * service show nothing: the person writes their own, with no lecture
 * (CLAUDE.md, "Sexual content") and no fixed lines (L20).
 */
fun quickRepliesState(replies: List<String>?, failure: IdeasFailure?): QuickRepliesState = when (failure) {
    null -> replies.orEmpty()
        .filter { messageProblem(it.trim(), isFirstReply = false) == null }
        .let { if (it.isEmpty()) QuickRepliesState.Hidden else QuickRepliesState.Ready(it) }
    IdeasFailure.CAP -> QuickRepliesState.Cap
    IdeasFailure.MISSING -> QuickRepliesState.Hidden
    IdeasFailure.CLOSED, IdeasFailure.FAILED -> QuickRepliesState.Failed
}

/** The row's line when it has no replies to show, in «Otras ideas»'s approved words; null for none. */
fun quickRepliesLine(state: QuickRepliesState): String? = when (state) {
    QuickRepliesState.Loading -> WRITING_LABEL
    QuickRepliesState.Failed -> "No llegaron ideas nuevas. Revisa tu conexión."
    QuickRepliesState.Cap -> CAP_LINE
    QuickRepliesState.Hidden, is QuickRepliesState.Ready -> null
}
