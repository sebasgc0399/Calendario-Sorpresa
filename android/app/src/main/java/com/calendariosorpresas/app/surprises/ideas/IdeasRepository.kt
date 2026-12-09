package com.calendariosorpresas.app.surprises.ideas

import android.os.SystemClock
import android.util.Log
import com.calendariosorpresas.app.surprises.SurpriseType
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/*
 * The AI's lines from the server (functions/ai.js): the day's stored ideas in
 * Firestore, readable by the calendar's builder only (firestore.rules), and
 * the three callables. Nothing here is logged but what failed: never a
 * message, a hint or a suggestion.
 */

private const val TAG = "Ideas"

/** A callable that gave nothing, and why ([failure]). */
class IdeasCallFailed(val failure: IdeasFailure, cause: Throwable?) : Exception(cause)

/**
 * The ideas of [dayId] in [calendarId], updated as the server writes them
 * («Otras ideas» writes each idea as it finishes). The flow ends with
 * [IdeasCallFailed] when the listener fails: [IdeasFailure.MISSING] for a
 * denial (the rules for ideas not deployed), otherwise [IdeasFailure.FAILED].
 */
fun dayIdeas(calendarId: String, dayId: String): Flow<DayIdeas> = callbackFlow {
    val ref = FirebaseFirestore.getInstance()
        .collection("calendars").document(calendarId)
        .collection("ideas").document(dayId)
    val registration = ref.addSnapshotListener { snapshot, error ->
        if (error != null) {
            Log.w(TAG, "ideas listener failed: ${error.code}")
            close(IdeasCallFailed(listenFailureOf(error.code.name), error))
            return@addSnapshotListener
        }
        trySend(dayIdeasOf(snapshot?.data))
    }
    awaitClose { registration.remove() }
}

/**
 * Calls the callable [name] with [data], waiting up to [timeoutSeconds] (the
 * function's own timeout), and reads its answer with [read]. Throws
 * [IdeasCallFailed]: a function that is not deployed reads as
 * [IdeasFailure.MISSING], the daily cap as [IdeasFailure.CAP].
 */
private suspend fun <T> callAi(name: String, data: Map<String, Any>, timeoutSeconds: Long, read: (Any?) -> T): T {
    try {
        val callable = FirebaseFunctions.getInstance().getHttpsCallable(name)
        callable.setTimeout(timeoutSeconds, TimeUnit.SECONDS)
        return read(callable.call(data).await().getData())
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFunctionsException) {
        Log.w(TAG, "$name failed: ${e.code}")
        throw IdeasCallFailed(ideasFailureOf(e.code.name), e)
    } catch (e: Exception) {
        Log.w(TAG, "$name failed", e)
        throw IdeasCallFailed(IdeasFailure.FAILED, e)
    }
}

/**
 * Point 1: prepares [dayId] alone, or with null the next days of the month
 * that are due. The server answers once the days are written.
 */
suspend fun prepareIdeas(calendarId: String, dayId: String?): PrepareResult {
    val data = buildMap<String, Any> {
        put("calendarId", calendarId)
        if (dayId != null) put("dayId", dayId)
    }
    return callAi("prepareIdeas", data, timeoutSeconds = 300, read = ::prepareResultOf)
}

/** Point 3, «Otras ideas»: new ideas of [type] for [dayId], written into the day's ideas as they finish; returns how many. */
suspend fun requestOtherIdeas(calendarId: String, dayId: String, type: SurpriseType): Int =
    callAi("otherIdeas", mapOf("calendarId" to calendarId, "dayId" to dayId, "type" to type.id), timeoutSeconds = 150, read = ::otherIdeasCountOf)

/** Point 4: replies to [target] in the conversation of [dayId]; empty when nothing is suggested. */
suspend fun fetchQuickReplies(calendarId: String, dayId: String, target: ReplyTarget): List<String> {
    val data = buildMap<String, Any> {
        put("calendarId", calendarId)
        put("dayId", dayId)
        if (target is ReplyTarget.Message) put("messageId", target.id)
    }
    return callAi("quickReplies", data, timeoutSeconds = 150, read = ::repliesOf)
}

/**
 * The builder's preparation of the month (point 1: "while the builder fills
 * the month, a function prepares for each empty day"). Opening a day's editor
 * asks for that day first, then walks the month four days a call while the
 * server says some are left. It runs in the app's own scope, so leaving the
 * editor does not stop it; each day and each month is asked at most once per
 * ten minutes in this process.
 */
object IdeasPreparer {
    private const val WINDOW_MS = 10 * 60 * 1000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val throttle = PrepareThrottle(WINDOW_MS)
    private val days = ConcurrentHashMap<String, Deferred<PrepareResult>>()

    /** The prepareIdeas function and the device's clock (elapsed milliseconds), replaced in the JVM tests. */
    internal var prepare: suspend (calendarId: String, dayId: String?) -> PrepareResult = ::prepareIdeas
    internal var clock: () -> Long = { SystemClock.elapsedRealtime() }

    /**
     * Prepares [dayId] of [calendarId] in the background, then the rest of the
     * month. The result is the day's own call, which ends with the day's
     * answer: the month's pass runs on its own after it, so an editor waiting
     * on the day is not held for minutes. Asked again shortly after, the result
     * is the same call, running or ended, so its answer (a missing function,
     * say) still counts.
     */
    fun prepareDay(calendarId: String, dayId: String): Deferred<PrepareResult>? {
        val key = "$calendarId/$dayId"
        if (!throttle.take(key, clock())) return days[key]
        val call = scope.async { prepare(calendarId, dayId) }
        days[key] = call
        scope.launch {
            // The month only after the day: a failed day (no AI) asks nothing more.
            try {
                call.await()
            } catch (e: IdeasCallFailed) {
                return@launch
            }
            prepareMonth(calendarId)
        }
        return call
    }

    /** The month's pass: four days a call while some are due ([shouldPrepareMore]). A failure ends it quietly. */
    private suspend fun prepareMonth(calendarId: String) {
        if (!throttle.take(calendarId, clock())) return
        var round = 0
        try {
            do {
                round++
                val result = prepare(calendarId, null)
            } while (shouldPrepareMore(result, round))
        } catch (e: IdeasCallFailed) {
            // No suggestions for the days left; the next pass tries again.
        }
    }
}

/**
 * The daily cap of «Otras ideas», once the server has said it: the next tap
 * that day shows the cap's line at once, with no eraser and no request
 * (otras-ideas SPEC, C1). Kept for this process only.
 */
object OtherIdeasCap {
    @Volatile private var reachedOn: LocalDate? = null

    fun isReached(today: LocalDate): Boolean = reachedOn == today

    fun reached(today: LocalDate) {
        reachedOn = today
    }
}

/**
 * The quick replies already fetched, by calendar, day and what they answer,
 * so a conversation opened again does not ask (and spend the cap) twice.
 * Kept for this process only.
 */
object QuickRepliesCache {
    private val replies = ConcurrentHashMap<String, List<String>>()

    fun key(calendarId: String, dayId: String, target: ReplyTarget): String = when (target) {
        is ReplyTarget.Message -> "$calendarId/$dayId/m/${target.id}"
        ReplyTarget.Surprise -> "$calendarId/$dayId/surprise"
    }

    operator fun get(key: String): List<String>? = replies[key]

    operator fun set(key: String, value: List<String>) {
        replies[key] = value
    }
}
