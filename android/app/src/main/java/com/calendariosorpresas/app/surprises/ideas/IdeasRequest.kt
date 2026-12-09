package com.calendariosorpresas.app.surprises.ideas

/** How long «Otras ideas» waits for an idea: from the request, then from each arrival (answer 16). */
const val IDEA_TIMEOUT_MS = 8_000L

/** How a request ended. */
sealed interface RequestOutcome {
    /** Five new ideas. */
    data object Complete : RequestOutcome

    /** Fewer than five ([count]): the wait ran out or the call ended without them. */
    data class Short(val count: Int) : RequestOutcome

    /** The daily cap, before any idea. */
    data object Cap : RequestOutcome
}

/**
 * One «Otras ideas» request (otras-ideas SPEC, sections 1 and 4). The server
 * writes each idea into the day's document as it finishes; the first one
 * replaces the type's lines, so every line that differs from the [baseline]
 * (the lines shown at the tap) is a new idea, in order. The wait starts at the
 * request and again at each arrival ([lastArrivalMs]); it is network time, so
 * "Quitar animaciones" does not scale it. Immutable: each event returns the
 * next state, and an ended request ([outcome] set) ignores the rest.
 */
data class IdeasRequest(
    val baseline: List<String>,
    val arrived: List<String> = emptyList(),
    val lastArrivalMs: Long,
    /** What the call said it wrote, once it returned. */
    val expected: Int? = null,
    val outcome: RequestOutcome? = null,
) {
    /** When the wait runs out with no new idea. */
    val deadlineMs: Long get() = lastArrivalMs + IDEA_TIMEOUT_MS

    val isRunning: Boolean get() = outcome == null

    /** The type's lines in the document changed to [current] at [nowMs]. */
    fun onLines(current: List<String>, nowMs: Long): IdeasRequest {
        if (!isRunning) return this
        val now = if (current == baseline) emptyList() else current.take(IDEAS_PER_LIST)
        val next = copy(arrived = now, lastArrivalMs = if (now.size > arrived.size) nowMs else lastArrivalMs)
        return next.settled()
    }

    /**
     * The call returned at [nowMs]: it wrote [count] ideas. None: it ends now
     * and the old lines come back (a refusal takes back what it wrote). Some:
     * the document may still be on its way, so the wait restarts from the
     * return and the request ends once they show.
     */
    fun onCallReturned(count: Int, nowMs: Long): IdeasRequest {
        if (!isRunning) return this
        if (count <= 0) return copy(arrived = emptyList(), expected = 0, outcome = RequestOutcome.Short(0))
        return copy(expected = count, lastArrivalMs = maxOf(lastArrivalMs, nowMs)).settled()
    }

    /** The call failed with [failure]: the ideas already written stay ("partial arrivals stay written"). */
    fun onCallFailed(failure: IdeasFailure): IdeasRequest {
        if (!isRunning) return this
        val outcome = if (failure == IdeasFailure.CAP && arrived.isEmpty()) RequestOutcome.Cap else endOf(arrived.size)
        return copy(outcome = outcome)
    }

    /** The clock reached [nowMs]: past the deadline, the request ends with what arrived. */
    fun onTick(nowMs: Long): IdeasRequest =
        if (isRunning && nowMs >= deadlineMs) copy(outcome = endOf(arrived.size)) else this

    private fun settled(): IdeasRequest = when {
        arrived.size >= IDEAS_PER_LIST -> copy(outcome = RequestOutcome.Complete)
        expected != null && arrived.size >= expected -> copy(outcome = endOf(arrived.size))
        else -> this
    }

    companion object {
        /** A request sent at [nowMs] while the list showed [baseline]. */
        fun start(baseline: List<String>, nowMs: Long) = IdeasRequest(baseline = baseline, lastArrivalMs = nowMs)

        private fun endOf(count: Int): RequestOutcome =
            if (count >= IDEAS_PER_LIST) RequestOutcome.Complete else RequestOutcome.Short(count)
    }
}

/**
 * The line under the editor after a request (boards Armar-Ideas; L14, L18):
 * how many ideas came when fewer than five did, or the daily cap. Approved
 * texts, word for word; null when nothing needs saying.
 */
fun ideasLineText(outcome: RequestOutcome): String? = when (outcome) {
    RequestOutcome.Complete -> null
    RequestOutcome.Cap -> CAP_LINE
    is RequestOutcome.Short -> when (outcome.count) {
        0 -> "No llegaron ideas nuevas. Revisa tu conexión."
        1 -> "Solo llegó 1 idea nueva. Revisa tu conexión."
        else -> "Solo llegaron ${outcome.count} ideas nuevas. Revisa tu conexión."
    }
}

/** The daily cap's line, for «Otras ideas» and the quick replies. */
const val CAP_LINE = "Por hoy no hay más ideas nuevas. Mañana vuelven."

/** What shows in place of «Otras ideas» while the pencil writes. */
const val WRITING_LABEL = "Escribiendo…"
