package com.calendariosorpresas.app.surprises.ideas

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pencil when a phase is cancelled: a new phase number cancels the one
 * running (`LaunchedEffect(phase)`). The cancelled phase puts the pencil down,
 * but only while no newer phase holds it: a newer request's state is its own
 * (as b4705ba keeps a late answer to its own request).
 */
class PencilTurnTest {
    /** A frame each time the test lets it, 16 ms apart. */
    private class FrameClock : MonotonicFrameClock {
        private var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            nanos += 16_000_000L
            return onFrame(nanos)
        }
    }

    /** Animations on, at their normal speed. */
    private object Normal : MotionDurationScale {
        override val scaleFactor = 1f
    }

    private val density = Density(1f)
    private val old = listOf("Gracias por el plan.", "Yo llevo las palomitas.", "Nos vemos a las ocho.")
    private val new = listOf("Ya quiero que sea de noche.", "Llevo la manta.")

    /** What the list hands a phase: the lines it shows and whether more are on their way. */
    private class Source(var lines: List<String>, var writing: Boolean)

    /** Lets frames pass until [done], within a bound. */
    private suspend fun framesUntil(done: () -> Boolean) {
        repeat(20_000) {
            if (done()) return
            yield()
        }
        throw AssertionError("The pencil never got there")
    }

    private fun Pen.atRest(): Boolean = !busy && !wiping && tipAlpha == 0f && dots.isEmpty()

    @Test
    fun aPhaseCancelledWhileItWaitsPutsThePencilDown() = runBlocking(FrameClock() + Normal) {
        val pen = Pen(old)
        val source = Source(emptyList(), writing = true)
        val phase = launch { pen.runPhase(erase = true, density, { source.lines }, { source.writing }) }
        framesUntil { pen.rows.isEmpty() && pen.tipAlpha == 1f && pen.dots.isNotEmpty() }
        phase.cancelAndJoin()
        assertTrue(pen.atRest())
    }

    @Test
    fun aPhaseCancelledWhileItErasesPutsThePencilDown() = runBlocking(FrameClock() + Normal) {
        val pen = Pen(old)
        val source = Source(emptyList(), writing = true)
        val phase = launch { pen.runPhase(erase = true, density, { source.lines }, { source.writing }) }
        framesUntil { pen.wiping && pen.front > 0.3f }
        phase.cancelAndJoin()
        assertTrue(pen.atRest())
    }

    @Test
    fun aCancelledPhaseThatEndsAfterANewerOneBeganLeavesTheNewerOneAlone() = runBlocking(FrameClock() + Normal) {
        val pen = Pen(old)
        val first = Source(emptyList(), writing = true)
        val one = launch { pen.runPhase(erase = true, density, { first.lines }, { first.writing }) }
        framesUntil { pen.rows.isEmpty() && pen.tipAlpha == 1f }
        // The new phase begins before the cancelled one has put the pencil down.
        one.cancel()
        val second = Source(emptyList(), writing = true)
        val two = launch(start = CoroutineStart.UNDISPATCHED) {
            pen.runPhase(erase = false, density, { second.lines }, { second.writing })
        }
        one.join()
        assertTrue(pen.busy)
        second.lines = new
        second.writing = false
        two.join()
        assertEquals(new, pen.rows.map { it.text })
        assertTrue(pen.atRest())
    }

    /**
     * The conversation keeps its list through a new message to answer (no
     * hidden frame, no new pencil): the new phase starts on the same pencil,
     * cancelling one still writing, before that one's cleanup runs.
     */
    @Test
    fun aPhaseStartedWhileOneWritesTakesThePencilCleanAndWritesItsOwn() = runBlocking(FrameClock() + Normal) {
        val pen = Pen(emptyList())
        val first = Source(old, writing = false)
        val one = launch { pen.runPhase(erase = false, density, { first.lines }, { first.writing }) }
        // The first reply is being written, the tip at its edge.
        framesUntil { pen.rows.size == 1 && pen.rows[0].writtenMs != null && pen.tipAlpha == 1f }
        one.cancel()
        val second = Source(emptyList(), writing = true)
        val two = launch(start = CoroutineStart.UNDISPATCHED) {
            pen.runPhase(erase = true, density, { second.lines }, { second.writing })
        }
        one.join()
        // The eraser wipes what the first phase wrote; no tip hangs where it stopped.
        assertTrue(pen.wiping)
        assertEquals(0f, pen.tipAlpha)
        assertTrue(pen.dots.isEmpty())
        assertTrue(pen.busy)
        framesUntil { !pen.wiping && pen.rows.isEmpty() && pen.tipAlpha == 1f }
        second.lines = new
        second.writing = false
        two.join()
        assertEquals(new, pen.rows.map { it.text })
        assertTrue(pen.rows.all { it.writtenMs == null })
        assertTrue(pen.atRest())
    }
}
