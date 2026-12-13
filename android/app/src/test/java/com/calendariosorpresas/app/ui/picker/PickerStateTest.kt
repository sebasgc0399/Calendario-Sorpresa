package com.calendariosorpresas.app.ui.picker

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import java.time.MonthDay

/**
 * The picker's sequence through its state (selector-cumple §1-§6 and "The
 * step caption"): the circle, `CONFIRM` once per choice with the choice
 * reported at D1's end, the hold and the flight; moving the mark; «Cambiar»,
 * back and «Quitar»; the predictive back; the step caption; and «Quitar
 * animaciones».
 */
class PickerStateTest {

    @get:Rule
    val timeout: Timeout = Timeout.seconds(30)

    /** A frame every 10 ms, as fast as the test runs. */
    private class FrameClock : MonotonicFrameClock {
        private var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            nanos += 10_000_000L
            return onFrame(nanos)
        }
    }

    private val april7 = MonthDay.of(4, 7)
    private val december4 = MonthDay.of(12, 4)

    /** What the picker told the outside, in order: "confirm", "chosen:--04-07", "removed". */
    private class Log {
        val events = mutableListOf<String>()
        var circleAtConfirm: Float? = null
        var chosenAtMs: Long = 0L

        fun events(state: () -> PickerState) = PickerEvents(
            confirm = {
                events += "confirm"
                circleAtConfirm = state().circle
            },
            chosen = {
                events += "chosen:${formatPickerDate(it)}"
                chosenAtMs = System.nanoTime() / 1_000_000
            },
            removed = { events += "removed" },
        )
    }

    private fun picker(
        initial: PickerView,
        saved: MonthDay? = null,
        animate: Boolean = true,
        test: suspend CoroutineScope.(PickerState, Log) -> Unit,
    ) = runBlocking(FrameClock()) {
        val log = Log()
        lateinit var state: PickerState
        state = PickerState(initial, saved, this, log.events { state }, animate)
        test(state, log)
        state.idle()
    }

    private suspend fun onPage(state: PickerState, month: Int) {
        state.openMonth(month)
        state.idle()
        assertEquals(PickerView.Page(month), state.rest)
    }

    /** Waits frame by frame, the frames running as fast as the test, until [condition] holds; fails rather than hang. */
    private suspend fun until(condition: () -> Boolean) = withTimeout(5_000) {
        while (!condition()) yield()
    }

    @Test
    fun `a day's circle draws, CONFIRM and the choice come as it closes, then the hold and the flight to the result`() =
        picker(PickerView.Grid) { state, log ->
            onPage(state, 4)
            state.tapDay(7)
            assertEquals(7, state.mark)
            assertTrue(state.choosing)
            until { log.events.isNotEmpty() }
            // D1's end: the circle whole, CONFIRM, and the choice, before the hold; the page still shown.
            assertEquals(listOf("confirm", "chosen:--04-07"), log.events)
            assertEquals(1f, log.circleAtConfirm!!, 0f)
            assertEquals(PickerView.Page(4), state.rest)
            assertEquals(april7, state.saved)
            until { state.move != null }
            assertEquals(PickerMove.Choose(april7), state.move)
            assertEquals(PickerView.Result(april7), state.rest)
            state.idle()
            assertNull(state.move)
            assertEquals(PickerView.Result(april7), state.rest)
            assertEquals(listOf("confirm", "chosen:--04-07"), log.events)
        }

    @Test
    fun `another day during the hold moves the mark, the old circle fading and the new one drawing and confirming again`() =
        picker(PickerView.Grid) { state, log ->
            onPage(state, 4)
            state.tapDay(14)
            until { log.events.size == 2 }
            state.tapDay(7)
            assertEquals(7, state.mark)
            assertEquals(14, state.fading)
            state.idle()
            assertEquals(listOf("confirm", "chosen:--04-14", "confirm", "chosen:--04-07"), log.events)
            assertEquals(PickerView.Result(april7), state.rest)
            assertEquals(april7, state.saved)
        }

    @Test
    fun `a mark moved before its circle closed never confirms, and the new one does`() =
        picker(PickerView.Grid) { state, log ->
            onPage(state, 4)
            state.tapDay(14)
            until { state.circle > 0.2f }
            state.tapDay(7)
            state.idle()
            assertEquals(listOf("confirm", "chosen:--04-07"), log.events)
        }

    @Test
    fun `a tap on the day whose circle draws changes nothing (A12)`() =
        picker(PickerView.Grid) { state, log ->
            onPage(state, 4)
            state.tapDay(7)
            until { state.circle > 0.2f }
            state.tapDay(7)
            assertNull(state.fading)
            assertTrue(state.circle > 0.2f)
            state.idle()
            assertEquals(listOf("confirm", "chosen:--04-07"), log.events)
        }

    @Test
    fun `nothing takes a tap while the picker moves`() =
        picker(PickerView.Grid) { state, log ->
            state.openMonth(4)
            state.openMonth(5)
            state.tapDay(7)
            state.idle()
            assertEquals(PickerView.Page(4), state.rest)
            assertNull(state.mark)
            assertTrue(log.events.isEmpty())
        }

    @Test
    fun `«Cambiar» opens the saved month with its circle whole and still, and nothing buzzes`() =
        picker(PickerView.Result(april7), saved = april7) { state, log ->
            assertNull(state.caption)
            state.change()
            assertEquals(PickerMove.Change(april7), state.move)
            assertEquals(PickerView.Page(4), state.rest)
            assertEquals(7, state.mark)
            assertEquals(1f, state.circle, 0f)
            state.idle()
            assertNull(state.move)
            assertTrue(log.events.isEmpty())
        }

    @Test
    fun `back after «Cambiar» goes to the grid and keeps the saved day, which its month's page shows again (A15)`() =
        picker(PickerView.Result(april7), saved = april7) { state, log ->
            state.change()
            state.idle()
            state.back()
            assertEquals(PickerMove.Back(4), state.move)
            state.idle()
            assertEquals(PickerView.Grid, state.rest)
            assertEquals(april7, state.saved)
            onPage(state, 5)
            assertNull(state.mark)
            state.back()
            state.idle()
            onPage(state, 4)
            assertEquals(7, state.mark)
            assertEquals(1f, state.circle, 0f)
            assertTrue(log.events.isEmpty())
        }

    @Test
    fun `back while a circle draws ends the choice, with no CONFIRM and nothing chosen`() =
        picker(PickerView.Grid) { state, log ->
            onPage(state, 4)
            state.tapDay(7)
            until { state.circle > 0.2f }
            state.back()
            state.idle()
            assertEquals(PickerView.Grid, state.rest)
            assertNull(state.saved)
            assertTrue(log.events.isEmpty())
        }

    @Test
    fun `«Quitar» reports the removal at the lift with no CONFIRM, and the result stays as it is, taking no more touches (A17)`() =
        picker(PickerView.Result(december4), saved = december4) { state, log ->
            state.remove()
            assertEquals(listOf("removed"), log.events)
            // The screen deletes the anniversary and closes back to «Tu cuenta»: the picker changes no view.
            assertNull(state.move)
            assertEquals(PickerView.Result(december4), state.rest)
            PickerPart.entries.forEach { assertFalse(state.takes(it)) }
            state.remove()
            state.change()
            state.idle()
            assertNull(state.move)
            assertEquals(PickerView.Result(december4), state.rest)
            assertEquals(listOf("removed"), log.events)
        }

    @Test
    fun `a tap on «Cambiar» during the flight counts, and the month opens once the result has landed`() =
        picker(PickerView.Grid) { state, log ->
            onPage(state, 4)
            state.tapDay(7)
            until { state.move is PickerMove.Choose }
            state.change()
            assertEquals(PickerMove.Choose(april7), state.move)
            until { state.move is PickerMove.Change }
            state.idle()
            assertEquals(PickerView.Page(4), state.rest)
            assertEquals(7, state.mark)
            assertEquals(listOf("confirm", "chosen:--04-07"), log.events)
        }

    @Test
    fun `«Quitar» waits for the result at rest`() =
        picker(PickerView.Grid, saved = null) { state, log ->
            onPage(state, 12)
            state.tapDay(4)
            until { state.move is PickerMove.Choose }
            state.remove()
            state.idle()
            assertEquals(PickerView.Result(december4), state.rest)
            assertEquals(listOf("confirm", "chosen:--12-04"), log.events)
        }

    @Test
    fun `the back gesture seeks M3 under the finger, a cancel bringing the page back and a commit landing on the grid`() =
        picker(PickerView.Grid) { state, _ ->
            onPage(state, 4)
            state.seekBack(0.5f)
            assertEquals(PickerMove.Back(4), state.move)
            assertEquals(150f, state.ms, 0.001f)
            // Still the page until the lift: it takes no touch meanwhile.
            assertEquals(PickerView.Page(4), state.rest)
            state.cancelBack()
            state.idle()
            assertNull(state.move)
            assertEquals(PickerView.Page(4), state.rest)
            assertEquals(0f, state.ms, 0f)

            state.seekBack(0.3f)
            state.commitBack()
            assertEquals(PickerView.Grid, state.rest)
            state.idle()
            assertNull(state.move)
            assertEquals(PickerView.Grid, state.rest)
        }

    @Test
    fun `the step caption changes at each step's own trigger, and keeps asking for the day while the back gesture seeks (A21)`() =
        picker(PickerView.Grid) { state, log ->
            assertEquals("¿En qué mes?", state.caption)
            state.openMonth(4)
            assertEquals("¿Qué día?", state.caption) // M2s, at the sheet's lift
            state.idle()

            state.seekBack(0.6f)
            assertEquals("¿Qué día?", state.caption)
            state.cancelBack()
            state.idle()
            assertEquals("¿Qué día?", state.caption)
            state.seekBack(0.4f)
            state.commitBack()
            assertEquals("¿En qué mes?", state.caption) // M3s, at the gesture's commit
            state.idle()

            onPage(state, 4)
            state.back()
            assertEquals("¿En qué mes?", state.caption) // M3s, at the arrow's lift
            state.idle()

            onPage(state, 4)
            state.tapDay(7)
            until { log.events.size == 2 }
            assertEquals("¿Qué día?", state.caption) // D1 and the hold: the page is still up
            until { state.move is PickerMove.Choose }
            assertNull(state.caption) // D3s, at D3's start
            state.idle()
            assertNull(state.caption)
            state.change()
            assertEquals("¿Qué día?", state.caption) // C1s, at «Cambiar»'s lift
        }

    @Test
    fun `a back while a page opens runs once the page has landed, so nothing jumps`() =
        picker(PickerView.Result(april7), saved = april7) { state, _ ->
            state.change()
            state.commitBack() // a 3-button back during C1
            assertEquals(PickerMove.Change(april7), state.move)
            until { state.move is PickerMove.Back }
            state.idle()
            assertEquals(PickerView.Grid, state.rest)
            assertEquals(april7, state.saved)

            state.openMonth(5)
            state.commitBack() // during M2
            assertEquals(PickerMove.OpenMonth(5), state.move)
            until { state.move is PickerMove.Back }
            state.idle()
            assertEquals(PickerView.Grid, state.rest)
        }

    @Test
    fun `a back with no gesture progress takes the arrow's path`() =
        picker(PickerView.Grid) { state, _ ->
            onPage(state, 4)
            state.commitBack()
            assertEquals(PickerMove.Back(4), state.move)
            state.idle()
            assertEquals(PickerView.Grid, state.rest)
        }

    @Test
    fun `with «Quitar animaciones» every move is a cut, the circle whole and CONFIRM at the lift, the hold kept`() =
        picker(PickerView.Grid, animate = false) { state, log ->
            state.openMonth(4)
            state.idle()
            assertNull(state.move)
            assertEquals(PickerView.Page(4), state.rest)
            val lift = System.nanoTime() / 1_000_000
            state.tapDay(7)
            until { log.events.size == 2 }
            assertEquals(listOf("confirm", "chosen:--04-07"), log.events)
            assertEquals(1f, log.circleAtConfirm!!, 0f)
            assertTrue(log.chosenAtMs - lift < PickerTiming.HOLD_MS)
            assertEquals(PickerView.Page(4), state.rest)
            state.idle()
            // The 200 ms hold is a pause to read the mark, kept at scale 0 (A11).
            assertTrue(System.nanoTime() / 1_000_000 - log.chosenAtMs >= PickerTiming.HOLD_MS - 5)
            assertEquals(PickerView.Result(april7), state.rest)
            assertNull(state.move)
            // The gesture does not seek: the page stays still; the commit cuts to the grid.
            state.change()
            state.idle()
            state.seekBack(0.5f)
            assertNull(state.move)
            state.commitBack()
            state.idle()
            assertNull(state.move)
            assertEquals(PickerView.Grid, state.rest)
        }
}
