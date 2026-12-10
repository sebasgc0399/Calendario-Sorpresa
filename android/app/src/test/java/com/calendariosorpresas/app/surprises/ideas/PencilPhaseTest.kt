package com.calendariosorpresas.app.surprises.ideas

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One phase of the pencil list (otras-ideas SPEC, section 4): when a request
 * ends with fewer than five new lines, "if (written < 5) showError(undoEraser
 * = written == 0)" (SPEC.md:348). With nothing new the eraser is undone and the
 * old lines come back (E3); with some, they stay and the rest of the rows stay
 * empty with the smudge (P3).
 */
class PencilPhaseTest {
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
    private val old = listOf("Te espero esta noche.", "Gracias por el plan.", "Yo llevo las palomitas.", "Hoy te toca elegir.", "Nos vemos a las ocho.")
    private val new = listOf("Ya quiero que sea de noche.", "Llevo la manta.")

    /** What the list hands the pencil: the lines it shows and whether more are on their way. */
    private class Source(var lines: List<String>, var writing: Boolean)

    /** Lets frames pass until [done], within a bound. */
    private suspend fun framesUntil(done: () -> Boolean) {
        repeat(20_000) {
            if (done()) return
            yield()
        }
        throw AssertionError("The pencil never got there")
    }

    /** Runs one erasing phase over the [old] lines; [steps] play the request while it runs. */
    private fun phase(steps: suspend (Pen, Source) -> Unit) = runBlocking(FrameClock() + Normal) {
        val pen = Pen(old)
        val source = Source(lines = emptyList(), writing = true)
        val running = launch { pen.runPhase(erase = true, density, { source.lines }, { source.writing }) }
        // The eraser wipes the old lines, then the tip waits on the first row.
        framesUntil { pen.rows.isEmpty() && !pen.wiping && pen.tipAlpha == 1f }
        steps(pen, source)
        running.join()
        pen
    }

    @Test
    fun aRequestThatBringsNothingUndoesTheEraserAndTheOldLinesComeBack() {
        val pen = phase { _, source ->
            // The request ends with nothing new: the lines shown are the old ones again.
            source.lines = old
            source.writing = false
        }
        assertEquals(old, pen.rows.map { it.text })
        // E3: they fade back whole; the pencil does not write them again.
        assertTrue(pen.rows.all { it.writtenMs == null && it.alpha == 1f })
        // The eraser is undone: no smudge stays behind them.
        assertEquals(0f, pen.smudge)
        assertTrue(pen.erasedWidths.isEmpty())
        assertFalse(pen.busy)
        assertEquals(0f, pen.tipAlpha)
    }

    @Test
    fun theIdeasWrittenStayAndTheEmptyRowsKeepTheSmudge() {
        val pen = phase { p, source ->
            source.lines = new
            framesUntil { p.rows.size == new.size && p.rows.all { it.writtenMs == null } }
            // Two ideas came, then the request ended.
            source.writing = false
        }
        // P3: the two stay in pencil; the eraser is not undone, so the old lines do not come back.
        assertEquals(new, pen.rows.map { it.text })
        assertEquals(1f, pen.smudge)
        assertEquals(old.size, pen.erasedWidths.size)
        assertFalse(pen.busy)
    }

    @Test
    fun theOldLinesBackAreNotWrittenButNewOnesAre() {
        // While ideas are on their way the pencil waits for each row, then writes it.
        assertEquals(PencilStep.Wait, pencilStep(0, emptyList(), writing = true, erased = old))
        assertEquals(PencilStep.Write(new[1]), pencilStep(1, new, writing = true, erased = old))
        assertEquals(PencilStep.Write(new[0]), pencilStep(0, new, writing = false, erased = old))
        // Once they stop: the old lines back (the editor's stored ones, or the replies the
        // conversation's eraser wiped, also when only some of them were on the paper) stop it.
        assertEquals(PencilStep.Stop, pencilStep(0, old, writing = false, erased = old))
        assertEquals(PencilStep.Stop, pencilStep(0, old, writing = false, erased = old.take(2)))
        assertEquals(PencilStep.Stop, pencilStep(2, new, writing = false, erased = old))
        assertEquals(PencilStep.Stop, pencilStep(0, emptyList(), writing = false, erased = old))
        // A phase that erased nothing writes whatever it gets (the first preparation).
        assertEquals(PencilStep.Write(old[0]), pencilStep(0, old, writing = false, erased = emptyList()))
    }

    @Test
    fun onlyAPhaseThatErasedAndWroteNothingUndoesItsEraser() {
        assertTrue(undoesEraser(old, written = 0))
        assertFalse(undoesEraser(old, written = 2))
        assertFalse(undoesEraser(emptyList(), written = 0))
    }
}
