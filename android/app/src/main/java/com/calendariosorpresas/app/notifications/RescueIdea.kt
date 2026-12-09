package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.surprises.SurpriseResult
import com.calendariosorpresas.app.surprises.SurpriseType
import com.calendariosorpresas.app.surprises.ideas.DayIdeas
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/*
 * The rescue before midnight (CLAUDE.md, "AI", point 2): the 18-19 h fill
 * reminder shows one of the ideas the server already stored for the day that
 * opens at the coming midnight (`calendars/{id}/ideas/{dayId}`, written by
 * functions/ai.js). It only reads them: it never calls the AI. The decisions
 * are pure, so the JVM tests run them as they are.
 */

/** One stored idea, [line], for the day [dayNumber], which opens at the coming midnight and is still to fill. */
data class RescueIdea(val dayNumber: Int, val line: String)

/**
 * The day of [month] that opens at the coming midnight in [zone] (the
 * calendar's: its midnights open the days), seen from [now]; null when that
 * midnight opens no day of the month, as on the evenings before it starts.
 */
fun rescueDayNumber(month: YearMonth, zone: ZoneId, now: Instant): Int? {
    val tomorrow = now.atZone(zone).toLocalDate().plusDays(1)
    return if (YearMonth.from(tomorrow) == month) tomorrow.dayOfMonth else null
}

/**
 * The idea the reminder shows for [dayNumber], from the day's stored
 * [surprise] and its stored [ideas]: the first line of the type the roulette
 * drew ("lo que sale es ley", so never another type's), or, while nothing is
 * drawn, the first of its quick messages (the "5 ready messages to fill a day",
 * requirement 10). Null when the day is already filled, its surprise cannot be
 * read or has a type the app does not know, or nothing is stored for the type.
 */
fun rescueIdea(dayNumber: Int, surprise: SurpriseResult, ideas: DayIdeas): RescueIdea? {
    val type = when (surprise) {
        SurpriseResult.Empty -> SurpriseType.MESSAGE
        SurpriseResult.Locked -> return null
        is SurpriseResult.Ready -> surprise.surprise.takeUnless { it.isFilled }?.type ?: return null
    }
    val line = ideas.linesFor(type).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return RescueIdea(dayNumber, line)
}

/**
 * The rescue's read of [dayNumber]: its surprise ([fetchSurprise]) and the
 * first snapshot of its stored [ideas], together, judged by [rescueIdea]. Taking
 * the first snapshot ends the flow, which removes its listener; when either
 * read fails, the other is cancelled and the failure is thrown.
 */
internal suspend fun readRescueIdea(
    dayNumber: Int,
    fetchSurprise: suspend () -> SurpriseResult,
    ideas: () -> Flow<DayIdeas>,
): RescueIdea? = coroutineScope {
    val stored = async { ideas().first() }
    rescueIdea(dayNumber, fetchSurprise(), stored.await())
}

/**
 * Runs [read] for at most [timeoutMs]. Null when it does not answer in time
 * or fails ([onFailure] hears why; a denial means the rules for the ideas are
 * not deployed yet): the reminder then goes out as it does without an idea.
 * A cancellation of the caller propagates; one thrown by the read on its own
 * (a cancelled Play Services task) is a failure like any other.
 */
suspend fun rescueWithin(
    timeoutMs: Long,
    onFailure: (Exception) -> Unit,
    read: suspend () -> RescueIdea?,
): RescueIdea? = try {
    withTimeoutOrNull(timeoutMs) { read() }
} catch (e: CancellationException) {
    currentCoroutineContext().ensureActive()
    onFailure(e)
    null
} catch (e: Exception) {
    onFailure(e)
    null
}
