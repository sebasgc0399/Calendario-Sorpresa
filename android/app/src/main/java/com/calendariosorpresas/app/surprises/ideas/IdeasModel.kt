package com.calendariosorpresas.app.surprises.ideas

import com.calendariosorpresas.app.surprises.SurpriseType

/*
 * The AI's lines as the app reads them (CLAUDE.md, "AI", points 1, 3 and 4;
 * the server is functions/ai.js). Pure: the repository hands these functions
 * what Firestore and the callables return, so the JVM tests run them as they
 * are. There is no fixed fallback: when the AI fails or the cap is hit, the
 * person sees no suggestions (L20).
 */

/** Lines per type and replies per message: "5 respuestas/mensajes rápidas" (requirement 10). */
const val IDEAS_PER_LIST = 5

/** A day's stored lines, `calendars/{id}/ideas/{dayId}.types.<type>.items`, by surprise type. */
data class DayIdeas(val lines: Map<SurpriseType, List<String>>) {
    fun linesFor(type: SurpriseType): List<String> = lines[type].orEmpty()
}

/** Text lines of [value], blank ones and anything else left out, at most [IDEAS_PER_LIST]. */
private fun linesOf(value: Any?): List<String> =
    (value as? List<*>).orEmpty().filterIsInstance<String>().filter { it.isNotBlank() }.take(IDEAS_PER_LIST)

/**
 * The day's ideas from the document's data ([data], null when there is no
 * document yet): only the six surprise types, each a list of text lines.
 */
fun dayIdeasOf(data: Map<String, Any?>?): DayIdeas {
    val types = data?.get("types") as? Map<*, *> ?: return DayIdeas(emptyMap())
    val lines = SurpriseType.entries.associateWith { type -> linesOf((types[type.id] as? Map<*, *>)?.get("items")) }
    return DayIdeas(lines.filterValues { it.isNotEmpty() })
}

/** What one `prepareIdeas` call did: the days it [prepared] and how many are still due ([remaining]). */
data class PrepareResult(val prepared: List<String>, val remaining: Int)

fun prepareResultOf(data: Any?): PrepareResult {
    val map = data as? Map<*, *>
    return PrepareResult(
        prepared = (map?.get("prepared") as? List<*>).orEmpty().filterIsInstance<String>(),
        remaining = (map?.get("remaining") as? Number)?.toInt() ?: 0,
    )
}

/** The calls of one pass over the month: four days a call (PREPARE_BATCH), so 8 cover 31 days. */
const val PREPARE_ROUNDS_MAX = 8

/**
 * Whether the month's pass calls `prepareIdeas` again after its [round]-th
 * call returned [result]: "the app calls again while remaining > 0 and the
 * call prepared something" (functions/ai.js), within [PREPARE_ROUNDS_MAX].
 */
fun shouldPrepareMore(result: PrepareResult, round: Int): Boolean =
    result.remaining > 0 && result.prepared.isNotEmpty() && round < PREPARE_ROUNDS_MAX

/**
 * At most one call per key (a day, or a calendar's month) per [windowMs]: an
 * editor opened again soon after reads the stored ideas without asking the
 * server. A call that finds nothing due costs no cap, but it still reads the
 * month on the server.
 */
class PrepareThrottle(private val windowMs: Long) {
    private val last = mutableMapOf<String, Long>()

    /** True, and remembered, when [key] was not taken in the [windowMs] before [nowMs]. */
    @Synchronized
    fun take(key: String, nowMs: Long): Boolean {
        val previous = last[key]
        if (previous != null && nowMs - previous < windowMs) return false
        last[key] = nowMs
        return true
    }
}

/** A placeholder the server did not turn back into a name ("[PAREJA]", "[QUIEN_RESPONDE]"). */
private val leftoverPlaceholder = Regex("""\[[A-ZÁÉÍÓÚÑ_]+]""")

/**
 * The replies of `quickReplies`. The server puts the names back before it
 * answers and drops a reply it cannot complete; a line that still carries a
 * placeholder is dropped here too, so nobody sends "[PAREJA]".
 */
fun repliesOf(data: Any?): List<String> =
    linesOf((data as? Map<*, *>)?.get("replies")).filterNot { leftoverPlaceholder.containsMatchIn(it) }

/** How many ideas `otherIdeas` wrote; 0 means none came. */
fun otherIdeasCountOf(data: Any?): Int = ((data as? Map<*, *>)?.get("count") as? Number)?.toInt() ?: 0

/** Why the AI gave nothing. */
enum class IdeasFailure {
    /** The daily cap ("resource-exhausted"): «Por hoy no hay más ideas nuevas. Mañana vuelven.». */
    CAP,

    /** Not there for this person: the functions or the rules are not deployed, or the caller is not allowed. */
    MISSING,

    /** The day can no longer be filled ("failed-precondition"). */
    CLOSED,

    /** Anything else: the AI, the network or a timeout. */
    FAILED,
}

/*
 * The failures are read by the name of the SDK's code
 * (FirebaseFunctionsException.Code, FirebaseFirestoreException.Code): those
 * enums build their tables with android.util.SparseArray when they load, so
 * they cannot be loaded in a JVM test.
 */

/** A callable's error, by the name of its FirebaseFunctionsException.Code, as the app reads it. */
fun ideasFailureOf(code: String): IdeasFailure = when (code) {
    "RESOURCE_EXHAUSTED" -> IdeasFailure.CAP
    "NOT_FOUND", "UNIMPLEMENTED", "PERMISSION_DENIED", "UNAUTHENTICATED" -> IdeasFailure.MISSING
    "FAILED_PRECONDITION" -> IdeasFailure.CLOSED
    else -> IdeasFailure.FAILED
}

/**
 * A failed listener on the day's ideas, by the name of its
 * FirebaseFirestoreException.Code: a denial means the rules for them are not
 * deployed yet.
 */
fun listenFailureOf(code: String): IdeasFailure =
    if (code == "PERMISSION_DENIED") IdeasFailure.MISSING else IdeasFailure.FAILED

/** The list's heading: the written message's are its quick messages (board Armar-Mensaje), the other types' its ideas. */
fun ideasHeading(type: SurpriseType): String = if (type == SurpriseType.MESSAGE) "MENSAJES RÁPIDOS" else "IDEAS"

/** The heading as a screen reader says it. */
fun ideasHeadingSpoken(type: SurpriseType): String = if (type == SurpriseType.MESSAGE) "Mensajes rápidos" else "Ideas"
