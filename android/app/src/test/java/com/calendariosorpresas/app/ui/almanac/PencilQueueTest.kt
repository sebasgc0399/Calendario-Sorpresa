package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The pencil X's draw-on and its queue (x-lapiz, sections 1 to 3 and the author's decisions). */
class PencilQueueTest {

    private fun date(day: Int) = LocalDate.of(2026, 12, day)

    private fun grid(day: Int, owner: String? = "luis") =
        PendingMark(MarkIds.grid("cal-1", date(day)), date(day), MarkSurface.GRID, owner = owner)

    private fun card(day: Int) = PendingMark(MarkIds.debt(date(day)), date(day), MarkSurface.CARD, owner = "ana")

    @Test
    fun `an X draws its first stroke, lifts the pencil 70 ms, then draws the second`() {
        val x = PencilDraw.X
        assertEquals(430L, x.durationMs)
        assertEquals(0f, x.progress(0f, 0), 0f)
        // The pencil curve puts 78 % of a stroke in its first half.
        assertEquals(0.776f, x.progress(90f, 0), 0.001f)
        assertEquals(0f, x.progress(90f, 1), 0f)
        // At 500 ms in the preview (200 into the draw): stroke 1 done, the pencil lifted.
        assertEquals(1f, x.progress(200f, 0), 0f)
        assertEquals(0f, x.progress(200f, 1), 0f)
        assertEquals(0.776f, x.progress(340f, 1), 0.001f)
        assertEquals(1f, x.progress(430f, 0), 0f)
        assertEquals(1f, x.progress(430f, 1), 0f)
    }

    @Test
    fun `today's circle draws in one 450 ms stroke`() {
        val circle = PencilDraw.CIRCLE
        assertEquals(450L, circle.durationMs)
        assertEquals(0f, circle.progress(0f, 0), 0f)
        assertEquals(0.776f, circle.progress(225f, 0), 0.001f)
        assertEquals(1f, circle.progress(450f, 0), 0f)
    }

    @Test
    fun `new X queue by date, the grid's before the card's on the same date`() {
        val marks = listOf(card(7), grid(9), card(5), grid(7))
        assertEquals(listOf(card(5), grid(7), card(7), grid(9)), drawOrder(marks))
    }

    @Test
    fun `Cal-Deuda's three X start 120 ms apart after the read delay, and end at 730, 850 and 970`() {
        val schedule = queueSchedule(listOf(card(7), card(5), card(6)), first = PENCIL_READ_MS)
        assertEquals(listOf(card(5) to 300L, card(6) to 420L, card(7) to 540L), schedule)
        assertEquals(listOf(730L, 850L, 970L), schedule.map { (mark, start) -> start + mark.draw.durationMs })
    }

    @Test
    fun `a mark in view draws in its slot`() {
        assertEquals(540L, drawStart(scheduled = 540, inViewAt = 0))
    }

    @Test
    fun `a mark below the fold starts its read delay when it scrolls into view`() {
        assertEquals(2300L, drawStart(scheduled = 540, inViewAt = 2000))
        // In view only just before its slot: it still gets the whole read delay.
        assertEquals(800L, drawStart(scheduled = 540, inViewAt = 500))
    }

    @Test
    fun `a mark is on screen while its middle is between the screen's top and bottom`() {
        assertTrue(markOnScreen(centerY = 700f, viewportBottom = 800f))
        assertTrue(markOnScreen(centerY = 0f, viewportBottom = 800f))
        assertFalse(markOnScreen(centerY = 820f, viewportBottom = 800f))
        // Flung past, above the screen, it is off screen again: it never draws up there (A2).
        assertFalse(markOnScreen(centerY = -300f, viewportBottom = 800f))
    }

    @Test
    fun `the count waits for its new X, then shows its value`() {
        assertEquals(0L, countBefore(count = 1, landing = 1))
        assertEquals(1L, countBefore(count = 3, landing = 2))
        assertEquals(3L, countBefore(count = 3, landing = 0))
    }

    @Test
    fun `more new X than the count holds (some from before a payment) leave the count as it is`() {
        assertEquals(1L, countBefore(count = 1, landing = 2))
        assertEquals(0L, countBefore(count = 0, landing = 1))
    }

    @Test
    fun `each count waits for all of its own new X, counted once per date`() {
        val marks = listOf(grid(7, owner = "ana"), card(7), card(8), grid(6, owner = "luis"))
        val ids = marks.map { it.id }
        // The grid's X and the card's X of the 7th are one X.
        assertEquals(2, xToLand(marks, unlanded = ids, owner = "ana"))
        assertEquals(1, xToLand(marks, unlanded = ids, owner = "luis"))
        // One of Ana's still drawing holds both of hers.
        assertEquals(2, xToLand(marks, unlanded = listOf(card(8).id), owner = "ana"))
        assertEquals(0, xToLand(marks, unlanded = listOf(card(8).id), owner = "luis"))
        assertEquals(0, xToLand(marks, unlanded = emptyList(), owner = "ana"))
    }
}
