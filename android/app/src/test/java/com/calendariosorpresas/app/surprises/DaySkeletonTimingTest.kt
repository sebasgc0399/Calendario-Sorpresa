package com.calendariosorpresas.app.surprises

import androidx.compose.animation.core.CubicBezierEasing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The content slot's clock (abrir-dia SPEC §4, W0-W6, and the sheet's path,
 * sorpresa H5-H6), in uptime ms from the lift R: when the skeleton shows,
 * breathes and gives up, when the content is in, and when the first open's
 * CONFIRM fires (U1.7, U1.9, U1.10, U1.12).
 */
class DaySkeletonTimingTest {

    private val r = 10_000L

    private fun grid(retryAt: Long? = null, animate: Boolean = true) = SlotClock(DayOpening.GRID, r, retryAt, animate)

    private fun sheet(retryAt: Long? = null, animate: Boolean = true) = SlotClock(DayOpening.SHEET, r, retryAt, animate)

    @Test
    fun `the grid's slot shows with O5 at R + 100, rests with it at R + 400, and the open lands at O6`() {
        assertEquals(100L, DayOpening.GRID.showsAtMs)
        assertEquals(400L, DayOpening.GRID.restsAtMs)
        assertEquals(400L, DayOpening.GRID.landsAtMs)
    }

    @Test
    fun `the sheet's slot rises with H5 at R + 200, rests at R + 500, and the hand-off lands at H6, R + 462`() {
        assertEquals(200L, DayOpening.SHEET.showsAtMs)
        assertEquals(500L, DayOpening.SHEET.restsAtMs)
        assertEquals(462L, DayOpening.SHEET.landsAtMs)
    }

    // U1.7, W1: the content enters with the day, and no skeleton ever shows.
    @Test
    fun `data by R + 100 swaps with a cut, before the slot is visible`() {
        assertTrue(grid().swapCuts(r))
        assertTrue(grid().swapCuts(r + 60))
        assertTrue(grid().swapCuts(r + 100))
        assertEquals(r + 60, grid().contentInAt(r + 60))
    }

    // U1.7, W2 and W3: the skeleton rides the entrance, and the content crossfades over it.
    @Test
    fun `data after R + 100 crossfades over the skeleton in 200 ms, even mid-entrance`() {
        assertFalse(grid().swapCuts(r + 101))
        assertEquals(r + 350, grid().contentInAt(r + 150))
        assertEquals(r + 450, grid().contentInAt(r + 250))
        assertEquals(r + 2_200, grid().contentInAt(r + 2_000))
        assertEquals(200, DaySlotTiming.SWAP_MS)
    }

    @Test
    fun `on the sheet's path data by R + 200 rises with H5 and later data crossfades`() {
        assertTrue(sheet().swapCuts(r + 200))
        assertFalse(sheet().swapCuts(r + 201))
        assertEquals(r + 500, sheet().contentInAt(r + 300))
    }

    // U1.7, W4: a second of stillness once the skeleton came to rest.
    @Test
    fun `a skeleton still waiting breathes from R + 1400, or R + 1500 on the sheet's path`() {
        assertEquals(r + 1_400, grid().breathesAt)
        assertEquals(r + 1_500, sheet().breathesAt)
    }

    @Test
    fun `the breath goes from its 0,85 rest down to 0,55 in 1200 ms per direction, ease-in-out`() {
        assertEquals(0.85f, DaySlotTiming.REST_ALPHA)
        assertEquals(0.55f, DaySlotTiming.BREATH_ALPHA)
        assertEquals(1_200, DaySlotTiming.BREATH_MS)
        assertEquals(CubicBezierEasing(0.37f, 0f, 0.63f, 1f), DaySlotTiming.BreathEasing)
    }

    // U1.9, W5.
    @Test
    fun `a read still waiting gives up at R + 8000`() {
        assertEquals(r + 8_000, grid().timesOutAt)
        assertEquals(r + 8_000, sheet().timesOutAt)
    }

    @Test
    fun `a fast failure shows at max(R + 400, the failure), so it never cuts the open`() {
        assertEquals(r + 400, grid().failureShowsAt(r + 50))
        assertEquals(r + 400, grid().failureShowsAt(r + 400))
        assertEquals(r + 900, grid().failureShowsAt(r + 900))
    }

    @Test
    fun `on the sheet's path a fast failure shows at max(R + 500, the failure)`() {
        assertEquals(r + 500, sheet().failureShowsAt(r + 120))
        assertEquals(r + 640, sheet().failureShowsAt(r + 640))
    }

    // U1.9, W5r: «Reintentar» restarts the read and the timers from its tap.
    @Test
    fun `after Reintentar the breath starts 1200 ms after the tap and the timeout 8 s after it`() {
        val tap = r + 9_000
        assertEquals(tap + 1_200, grid(retryAt = tap).breathesAt)
        assertEquals(tap + 1_200, sheet(retryAt = tap).breathesAt)
        assertEquals(tap + 8_000, grid(retryAt = tap).timesOutAt)
    }

    @Test
    fun `after Reintentar a fast failure waits for the slot's crossfade back to the skeleton`() {
        val tap = r + 9_000
        assertEquals(tap + 200, grid(retryAt = tap).failureShowsAt(tap + 30))
        assertEquals(tap + 700, grid(retryAt = tap).failureShowsAt(tap + 700))
        assertFalse(grid(retryAt = tap).swapCuts(tap))
    }

    @Test
    fun `the content wins over the timeout, the error row shows once due, and else the skeleton waits`() {
        assertEquals(SlotPhase.READY, slotShows(SlotPhase.READY, timedOut = true, failureDue = false))
        assertEquals(SlotPhase.FAILED, slotShows(SlotPhase.WAITING, timedOut = true, failureDue = false))
        assertEquals(SlotPhase.FAILED, slotShows(SlotPhase.FAILED, timedOut = false, failureDue = true))
        assertEquals(SlotPhase.WAITING, slotShows(SlotPhase.FAILED, timedOut = false, failureDue = false))
        assertEquals(SlotPhase.WAITING, slotShows(SlotPhase.WAITING, timedOut = false, failureDue = false))
    }

    @Test
    fun `the read's waiting, ready and failed states are the slot's phases`() {
        assertEquals(SlotPhase.WAITING, slotPhaseOf(DayReadState.Waiting))
        assertEquals(SlotPhase.READY, slotPhaseOf(DayReadState.Ready("day")))
        assertEquals(SlotPhase.FAILED, slotPhaseOf(DayReadState.Failed))
    }

    // U1.10, W6.
    @Test
    fun `the first open's CONFIRM fires at max(R + 400, ready + 200)`() {
        assertEquals(r + 400, grid().confirmsAt(r + 50))
        assertEquals(r + 400, grid().confirmsAt(r + 200))
        assertEquals(r + 450, grid().confirmsAt(r + 250))
        assertEquals(r + 3_200, grid().confirmsAt(r + 3_000))
    }

    @Test
    fun `on the sheet's path CONFIRM fires at max(R + 462, ready + 200)`() {
        assertEquals(r + 462, sheet().confirmsAt(r + 100))
        assertEquals(r + 462, sheet().confirmsAt(r + 262))
        assertEquals(r + 500, sheet().confirmsAt(r + 300))
    }

    // U1.12: «Quitar animaciones».
    @Test
    fun `without animations every swap is a cut, CONFIRM fires at that cut, and a failure shows at once`() {
        val still = grid(animate = false)
        assertTrue(still.swapCuts(r + 3_000))
        assertEquals(r + 3_000, still.contentInAt(r + 3_000))
        assertEquals(r + 3_000, still.confirmsAt(r + 3_000))
        assertEquals(r, still.confirmsAt(r - 20))
        assertEquals(r + 50, still.failureShowsAt(r + 50))
    }

    @Test
    fun `without animations the timeout keeps its 8 s and the breath its time, which the slot then skips`() {
        assertEquals(r + 8_000, grid(animate = false).timesOutAt)
        assertEquals(r + 1_400, grid(animate = false).breathesAt)
    }

    @Test
    fun `the skeleton takes the shape of the type known before the read`() {
        assertEquals(DaySkeletonShape.LINES, daySkeletonShape(SurpriseType.MESSAGE))
        assertEquals(DaySkeletonShape.LINES, daySkeletonShape(null))
        assertEquals(DaySkeletonShape.PHOTOS, daySkeletonShape(SurpriseType.PHOTO))
        assertEquals(DaySkeletonShape.CASSETTE, daySkeletonShape(SurpriseType.VIDEO))
        assertEquals(DaySkeletonShape.CASSETTE, daySkeletonShape(SurpriseType.AUDIO))
        assertEquals(DaySkeletonShape.CARD, daySkeletonShape(SurpriseType.CHALLENGE))
        assertEquals(DaySkeletonShape.CARD, daySkeletonShape(SurpriseType.VOUCHER))
    }

    @Test
    fun `the skeleton's message lines are 100, 100 and 62 percent wide on the message's own line height`() {
        assertEquals(listOf(1f, 1f, 0.62f), MESSAGE_LINE_WIDTHS)
        // The message's body is the body style since the audit's type scale (S6): 15/22.
        assertEquals(22f, MessageBodyLineHeight.value)
    }
}

/**
 * W6, "content in" (abrir-dia §4): the open day's CONFIRM waits for both its
 * landing and its content fully in, whichever comes last, and a back before
 * then confirms nothing.
 */
class DayArrivalTest {

    @Test
    fun `content in after the landing is the moment`() {
        val arrival = DayArrival<String>()
        assertFalse(arrival.landed("A"))
        assertTrue(arrival.contentIn("A"))
    }

    @Test
    fun `content in before the landing makes the landing the moment`() {
        val arrival = DayArrival<String>()
        assertFalse(arrival.contentIn("A"))
        assertTrue(arrival.landed("A"))
    }

    @Test
    fun `a back before content in confirms nothing, and the next landing does`() {
        val arrival = DayArrival<String>()
        assertFalse(arrival.landed("A"))
        arrival.left()
        assertFalse(arrival.contentIn("A"))
        assertTrue(arrival.landed("A"))
    }

    @Test
    fun `another day's content never stands for the landed day's`() {
        val arrival = DayArrival<String>()
        assertFalse(arrival.contentIn("A"))
        assertFalse(arrival.landed("B"))
        assertTrue(arrival.contentIn("B"))
    }

    @Test
    fun `content in during a back gesture is held, and the cancel's landing confirms`() {
        val arrival = DayArrival<String>()
        assertFalse(arrival.landed("A"))
        assertFalse(arrival.contentIn("A", held = true))
        // The cancel brings the day back to rest, where it lands again.
        assertTrue(arrival.landed("A"))
    }

    @Test
    fun `a landing during a back gesture is held too`() {
        val arrival = DayArrival<String>()
        assertFalse(arrival.contentIn("A"))
        assertFalse(arrival.landed("A", held = true))
        assertTrue(arrival.landed("A"))
    }

    @Test
    fun `a gesture that commits confirms nothing, and the next open confirms at its own content in`() {
        val arrival = DayArrival<String>()
        assertFalse(arrival.landed("A"))
        assertFalse(arrival.contentIn("A", held = true))
        // The commit closes the day and its page goes.
        arrival.left()
        arrival.contentOut("A")
        // The next open of A lands on a skeleton, then its content comes in.
        assertFalse(arrival.landed("A"))
        assertTrue(arrival.contentIn("A"))
    }

    @Test
    fun `a page that leaves takes its content out, while another page of the same day keeps it in`() {
        val arrival = DayArrival<String>()
        arrival.contentIn("A")
        arrival.contentIn("A")
        arrival.contentOut("A")
        assertTrue(arrival.landed("A"))
        arrival.left()
        arrival.contentOut("A")
        assertFalse(arrival.landed("A"))
    }
}
