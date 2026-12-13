package com.calendariosorpresas.app.surprises.ideas

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Point 1 when an editor opens: the day is prepared first, then the month.
 * The editor waits for the day's answer only, so «Otras ideas» is not held
 * on «Escribiendo…» while the month's pass runs for minutes.
 */
class IdeasPreparerTest {
    @Test
    fun theDaysAnswerDoesNotWaitForTheMonthsPass() = runBlocking {
        val prepare = IdeasPreparer.prepare
        val clock = IdeasPreparer.clock
        val month = CompletableDeferred<PrepareResult>()
        val monthAsked = CompletableDeferred<Unit>()
        IdeasPreparer.clock = { 0L }
        IdeasPreparer.prepare = { _, dayId ->
            if (dayId != null) {
                PrepareResult(listOf(dayId), remaining = 3)
            } else {
                monthAsked.complete(Unit)
                month.await()
            }
        }
        try {
            val day = IdeasPreparer.prepareDay("cal-month-pass", "12")!!
            assertEquals(PrepareResult(listOf("12"), 3), withTimeout(5_000) { day.await() })
            // The month's pass still runs, after the day.
            withTimeout(5_000) { monthAsked.await() }
        } finally {
            month.complete(PrepareResult(emptyList(), 0))
            IdeasPreparer.prepare = prepare
            IdeasPreparer.clock = clock
        }
    }
}
