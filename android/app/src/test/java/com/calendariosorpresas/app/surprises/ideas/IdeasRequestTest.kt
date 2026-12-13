package com.calendariosorpresas.app.surprises.ideas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * One «Otras ideas» request (otras-ideas SPEC, sections 1 and 4, answers 7
 * and 16): the ideas arrive in the day's document, the 8 s start again at
 * each arrival, and the line that explains a short or failed request.
 */
class IdeasRequestTest {
    private val old = listOf("Vieja 1", "Vieja 2", "Vieja 3", "Vieja 4", "Vieja 5")
    private val new = listOf("Nueva 1", "Nueva 2", "Nueva 3", "Nueva 4", "Nueva 5")
    private val started = IdeasRequest.start(baseline = old, nowMs = 500)

    @Test
    fun theDocumentAsItWasBringsNoIdea() {
        val request = started.onLines(old, nowMs = 900)
        assertEquals(emptyList<String>(), request.arrived)
        assertEquals(500L, request.lastArrivalMs)
    }

    @Test
    fun theFirstNewLineReplacesTheOldOnesAndEachArrivalRestartsTheWait() {
        val one = started.onLines(new.take(1), nowMs = 1_500)
        assertEquals(new.take(1), one.arrived)
        assertEquals(1_500L, one.lastArrivalMs)
        assertEquals(9_500L, one.deadlineMs)
        assertEquals(new.take(2), one.onLines(new.take(2), nowMs = 3_000).arrived)
    }

    @Test
    fun eightSecondsWithoutAnIdeaEndTheRequestWithWhatArrived() {
        assertNull(started.onTick(nowMs = 8_499).outcome)
        assertEquals(RequestOutcome.Short(0), started.onTick(nowMs = 8_500).outcome)
        val two = started.onLines(new.take(1), 1_500).onLines(new.take(2), 3_000)
        assertNull(two.onTick(nowMs = 10_999).outcome)
        assertEquals(RequestOutcome.Short(2), two.onTick(nowMs = 11_000).outcome)
    }

    @Test
    fun fiveIdeasCompleteTheRequest() {
        assertEquals(RequestOutcome.Complete, started.onLines(new, nowMs = 7_349).outcome)
    }

    @Test
    fun aCallThatWroteNothingEndsAtOnceAndTheOldLinesComeBack() {
        val request = started.onLines(new.take(1), 1_500).onCallReturned(count = 0, nowMs = 2_000)
        assertEquals(RequestOutcome.Short(0), request.outcome)
        assertEquals(emptyList<String>(), request.arrived)
    }

    @Test
    fun aCallThatReturnedWaitsForItsIdeasToShowInTheDocument() {
        val request = started.onLines(new.take(2), 3_000).onCallReturned(count = 3, nowMs = 3_100)
        assertNull(request.outcome)
        assertEquals(RequestOutcome.Short(3), request.onLines(new.take(3), 3_200).outcome)
    }

    @Test
    fun theCapReachedBeforeAnyIdeaShowsTheCapLine() {
        assertEquals(RequestOutcome.Cap, started.onCallFailed(IdeasFailure.CAP).outcome)
    }

    @Test
    fun aFailedCallKeepsTheIdeasItWrote() {
        val request = started.onLines(new.take(2), 3_000).onCallFailed(IdeasFailure.FAILED)
        assertEquals(RequestOutcome.Short(2), request.outcome)
        assertEquals(new.take(2), request.arrived)
    }

    @Test
    fun anEndedRequestIgnoresLaterEvents() {
        val ended = started.onCallFailed(IdeasFailure.FAILED)
        assertEquals(ended, ended.onLines(new.take(1), 9_000))
        assertEquals(ended, ended.onTick(20_000))
    }

    @Test
    fun theStateLineSaysHowManyIdeasCameOrThatTheCapIsReached() {
        assertEquals("No llegaron ideas nuevas. Revisa tu conexión.", ideasLineText(RequestOutcome.Short(0)))
        assertEquals("Solo llegó 1 idea nueva. Revisa tu conexión.", ideasLineText(RequestOutcome.Short(1)))
        assertEquals("Solo llegaron 2 ideas nuevas. Revisa tu conexión.", ideasLineText(RequestOutcome.Short(2)))
        assertEquals("Por hoy no hay más ideas nuevas. Mañana vuelven.", ideasLineText(RequestOutcome.Cap))
        assertNull(ideasLineText(RequestOutcome.Complete))
    }
}
