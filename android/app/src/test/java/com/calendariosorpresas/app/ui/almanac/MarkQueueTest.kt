package com.calendariosorpresas.app.ui.almanac

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * The pencil queue at run time (x-lapiz §1 and L28): a new mark draws once it
 * has been on screen, with nothing covering the page, for the whole read
 * delay, and only then is it written as seen. Real time, so the margins are wide.
 */
class MarkQueueTest {
    /** A frame each time the test lets it, 16 ms apart: a draw-on ends in a few yields. */
    private class FrameClock : MonotonicFrameClock {
        private var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            nanos += 16_000_000L
            return onFrame(nanos)
        }
    }

    private val day = LocalDate.of(2026, 12, 8)
    private val mark = PendingMark(MarkIds.grid("cal-1", day), day, owner = "luis")

    /** Runs [test] on Ana's queue over an empty seen store; the queue's coroutines end with it. */
    private fun queueTest(test: suspend (queue: MarkQueue, seen: PencilSeen, scope: CoroutineScope) -> Unit) =
        runBlocking(FrameClock()) {
            val seen = PencilSeen(MemoryPreferences())
            val queue = MarkQueue("ana", seen, animate = true)
            val scope = CoroutineScope(coroutineContext + Job())
            try {
                test(queue, seen, scope)
            } finally {
                scope.cancel()
            }
        }

    /** What the page's frame does for state written outside composition. */
    private fun applied() = Snapshot.sendApplyNotifications()

    private fun PencilSeen.has(mark: PendingMark) = mark.id in snapshot("ana")

    @Test
    fun `a mark on screen draws after the read delay and is written as seen`() = queueTest { queue, seen, scope ->
        val ink = queue.ink(mark)
        ink.reached = true
        queue.play(scope, MotionClock.start(), listOf(mark to ink), first = PENCIL_READ_MS)
        delay(150)
        assertFalse(seen.has(mark))
        delay(450)
        assertTrue(seen.has(mark))
        assertEquals(1f, ink.progress(1), 0f)
    }

    @Test
    fun `a mark covered during its read delay stays new, and its read delay starts over once uncovered`() =
        queueTest { queue, seen, scope ->
            val ink = queue.ink(mark)
            ink.reached = true
            queue.play(scope, MotionClock.start(), listOf(mark to ink), first = PENCIL_READ_MS)
            delay(100)
            // The album, the surprise dialog or the waiting window comes over the page.
            queue.covered = true
            applied()
            delay(500)
            // Past its slot, under the cover: not drawn, not seen.
            assertFalse(seen.has(mark))
            assertEquals(0f, ink.progress(0), 0f)
            queue.covered = false
            applied()
            delay(150)
            // The read delay runs again from the uncovering.
            assertFalse(seen.has(mark))
            assertEquals(0f, ink.progress(0), 0f)
            delay(450)
            assertTrue(seen.has(mark))
            assertEquals(1f, ink.progress(1), 0f)
        }

    @Test
    fun `a mark that leaves the screen before its first stroke waits until it is back, for the whole read delay`() =
        queueTest { queue, seen, scope ->
            val ink = queue.ink(mark)
            ink.reached = true
            queue.play(scope, MotionClock.start(), listOf(mark to ink), first = PENCIL_READ_MS)
            delay(150)
            // Flung past within the read delay (A2).
            ink.reached = false
            applied()
            delay(450)
            assertFalse(seen.has(mark))
            assertEquals(0f, ink.progress(0), 0f)
            ink.reached = true
            applied()
            delay(150)
            assertFalse(seen.has(mark))
            delay(450)
            assertTrue(seen.has(mark))
        }

    private fun debtX(day: Int): PendingMark {
        val date = LocalDate.of(2026, 12, day)
        return PendingMark(MarkIds.debt(date), date, MarkSurface.CARD, owner = "ana")
    }

    @Test
    fun `the count waits for its planned new X from its first frame, before the queue plays, until they land`() =
        runBlocking {
            val queue = MarkQueue("ana", PencilSeen(MemoryPreferences()), animate = true)
            val partners = mark to queue.ink(mark)
            val planned = listOf(partners, debtX(5).let { it to queue.ink(it) })
            // Composition, before t = 0: nothing played yet, and both counts already wait.
            assertEquals(1, xWaiting(planned, "luis"))
            assertEquals(1, xWaiting(planned, "ana"))
            assertEquals(2L, countBefore(3, xWaiting(planned, "luis")))
            partners.second.finish()
            assertEquals(0, xWaiting(planned, "luis"))
            assertEquals(1, xWaiting(planned, "ana"))
        }

    @Test
    fun `marks seen before do not hold the count, and the debt card's X not placed yet do`() {
        val seen = PencilSeen(MemoryPreferences())
        val debt = Instant.parse("2026-12-08T05:00:00Z")
        seen.keepDebtCard("ana", setOf(debtX(5).id), debt)
        seen.markSeen("ana", debtX(5).id)
        val queue = MarkQueue("ana", seen, animate = true)
        val planned = listOf(debtX(5).let { it to queue.ink(it) })
        assertEquals(0, xWaiting(planned, "ana"))
        // While the card's dates load, its X not seen yet are counted without their marks.
        assertEquals(2, xWaiting(emptyList(), "ana", unplaced = 2))
        // A day's X on the grid and on the card is one X: the larger count, not the sum.
        val grid = PendingMark(MarkIds.grid("cal-1", LocalDate.of(2026, 12, 7)), LocalDate.of(2026, 12, 7), owner = "ana")
        assertEquals(1, xWaiting(listOf(grid to queue.ink(grid)), "ana", unplaced = 1))
        // The seen debt X count only for the debt the store was kept to.
        assertEquals(1, queue.seenDebtX(debt))
        assertEquals(0, queue.seenDebtX(Instant.parse("2026-12-20T05:00:00Z")))
        assertEquals(0, queue.seenDebtX(null))
    }

    @Test
    fun `with animations off nothing holds the count`() {
        val queue = MarkQueue("ana", PencilSeen(MemoryPreferences()), animate = false)
        assertEquals(0, xWaiting(listOf(mark to queue.ink(mark)), "luis"))
    }

    @Test
    fun `a mark seen before stays whole and the queue leaves it alone`() = queueTest { queue, seen, scope ->
        seen.markSeen("ana", mark.id)
        val later = MarkQueue("ana", seen, animate = true)
        val ink = later.ink(mark)
        assertTrue(ink.startedDrawn)
        assertEquals(emptyMap<String, Long>(), later.play(scope, MotionClock.start(), listOf(mark to ink), first = 0))
        assertEquals(1f, ink.progress(1), 0f)
        assertTrue(queue.animate)
    }
}
