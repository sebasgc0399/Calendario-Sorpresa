package com.calendariosorpresas.app.surprises.ideas

import com.calendariosorpresas.app.surprises.SurpriseType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * «Otras ideas» in an editor (otras-ideas SPEC, answer 16): the app stops
 * waiting after 8 s, but the server may answer up to 150 s later. A late
 * answer belongs to its own request, never to a newer one.
 */
class EditorIdeasStateTest {
    private val old = listOf("a", "b", "c", "d", "e")

    /** An editor whose otherIdeas calls wait until the test answers them, on a clock the test sets. */
    private class Editor {
        var now = 0L
        val calls = mutableListOf<CompletableDeferred<Int>>()
        val state = EditorIdeasState(
            calendarId = "cal",
            dayId = "12",
            type = SurpriseType.MESSAGE,
            clock = { now },
            callOtherIdeas = { CompletableDeferred<Int>().also { calls += it }.await() },
        )
    }

    /**
     * Runs [steps] after request 1 gave up at 8 s with nothing new and
     * request 2 started at 9 s; both calls are still out.
     */
    private fun afterASecondRequest(steps: suspend (Editor) -> Unit) = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            val editor = Editor()
            editor.state.onIdeas(DayIdeas(mapOf(SurpriseType.MESSAGE to old)))
            editor.state.startOtherIdeas(scope)
            yield()
            editor.now = 8_000
            editor.state.update { it.onTick(editor.now) }
            assertFalse(editor.state.request!!.isRunning)
            editor.now = 9_000
            editor.state.startOtherIdeas(scope)
            yield()
            assertEquals(2, editor.calls.size)
            steps(editor)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aLateFailureOfAnEarlierRequestLeavesTheNewOneRunning() = afterASecondRequest { editor ->
        editor.calls[0].completeExceptionally(IdeasCallFailed(IdeasFailure.FAILED, null))
        yield()
        assertTrue(editor.state.request!!.isRunning)
        assertNull(editor.state.line)
        // The new request's own answer still ends it.
        editor.calls[1].complete(0)
        yield()
        assertFalse(editor.state.request!!.isRunning)
        assertEquals("No llegaron ideas nuevas. Revisa tu conexión.", editor.state.line?.text)
    }

    @Test
    fun aLateRefusalOfAnEarlierRequestLeavesTheNewOneRunning() = afterASecondRequest { editor ->
        editor.calls[0].complete(0)
        yield()
        assertTrue(editor.state.request!!.isRunning)
        assertNull(editor.state.line)
    }

    @Test
    fun aLateCountOfAnEarlierRequestIsNotTakenAsTheNewOnes() = afterASecondRequest { editor ->
        editor.calls[0].complete(3)
        yield()
        assertNull(editor.state.request!!.expected)
    }

    /**
     * Runs [steps] with IdeasPreparer's server call counted (the days it was
     * asked for, the month's pass left out) and its clock fixed, then restores both.
     */
    private fun withCountedPreparation(steps: suspend (asked: List<String>) -> Unit) = runBlocking {
        val prepare = IdeasPreparer.prepare
        val clock = IdeasPreparer.clock
        val asked = mutableListOf<String>()
        IdeasPreparer.clock = { 0L }
        IdeasPreparer.prepare = { _, dayId ->
            dayId?.let { asked += it }
            PrepareResult(emptyList(), 0)
        }
        try {
            steps(asked)
        } finally {
            IdeasPreparer.prepare = prepare
            IdeasPreparer.clock = clock
        }
    }

    @Test
    fun aDayThatAlreadyHoldsASurpriseAsksForNoPreparationAndNeverWrites() = withCountedPreparation { asked ->
        // The server skips a filled day, so asking would only show «Escribiendo…» and then nothing.
        val state = EditorIdeasState(calendarId = "cal-filled", dayId = "17", type = SurpriseType.MESSAGE, holdsSurprise = true)
        state.onIdeas(DayIdeas(emptyMap()))
        withTimeout(5_000) { state.prepare() }
        assertEquals(emptyList<String>(), asked)
        assertFalse(state.writing)
    }

    @Test
    fun anEmptyDayStillAsksForItsPreparation() = withCountedPreparation { asked ->
        val state = EditorIdeasState(calendarId = "cal-empty", dayId = "18", type = SurpriseType.MESSAGE, holdsSurprise = false)
        state.onIdeas(DayIdeas(emptyMap()))
        withTimeout(5_000) { state.prepare() }
        assertEquals(listOf("18"), asked)
        assertFalse(state.writing)
    }

    @Test
    fun theFieldOffersAnIdeaOnlyOnceOneIsOnThePaperOrBeingWritten() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            val editor = Editor()
            // Answer 101: no idea line, no idea offered.
            editor.state.onIdeas(DayIdeas(emptyMap()))
            assertEquals("Escribe aquí.", editor.state.placeholder)
            // «Otras ideas» is writing: the lines are on their way.
            editor.state.startOtherIdeas(scope)
            yield()
            assertTrue(editor.state.writing)
            assertEquals("Escribe aquí, o toca una idea.", editor.state.placeholder)
            editor.calls[0].complete(0)
            yield()
            assertFalse(editor.state.writing)
            assertEquals("Escribe aquí.", editor.state.placeholder)
            // Lines on the paper.
            editor.state.onIdeas(DayIdeas(mapOf(SurpriseType.MESSAGE to old)))
            assertEquals("Escribe aquí, o toca una idea.", editor.state.placeholder)
            // A flying idea still takes the placeholder away.
            editor.state.flying = true
            assertNull(editor.state.placeholder)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun theFormUnderTheListWaitsOnlyUntilTheDaysIdeasAreReadOrTheAiIsMissing() {
        // Window 2, X1: the list arrived about 200 ms after the form and pushed «Guardar» down 64 dp.
        val read = Editor().state
        assertFalse(read.settled)
        read.onIdeas(DayIdeas(emptyMap()))
        assertTrue(read.settled)

        val missing = Editor().state
        assertFalse(missing.settled)
        missing.available = false
        assertTrue(missing.settled)
    }
}
