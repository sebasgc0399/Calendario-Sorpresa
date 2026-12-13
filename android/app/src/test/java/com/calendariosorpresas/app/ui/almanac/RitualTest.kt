package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The daily ritual's decisions and timings (ritual SPEC, sections 1, 3 and the Compose mapping). */
class RitualTest {

    private val today = LocalDate.of(2026, 12, 9)

    @Test
    fun `the ritual plays once a day, the first time`() {
        assertTrue(ritualRuns(lastRitual = null, today = today))
        assertTrue(ritualRuns(lastRitual = LocalDate.of(2026, 12, 8), today = today))
        assertTrue(ritualRuns(lastRitual = LocalDate.of(2026, 12, 1), today = today))
        assertFalse(ritualRuns(lastRitual = today, today = today))
    }

    @Test
    fun `the torn sheet shows the last count seen, one sheet whatever the gap`() {
        assertEquals(16L, tornCount(lastSeen = 16, today = 15))
        assertEquals(18L, tornCount(lastSeen = 18, today = 15))
    }

    @Test
    fun `without a count seen before, the torn sheet is yesterday's`() {
        assertEquals(16L, tornCount(lastSeen = null, today = 15))
        // A count from before that is not ahead of today's (another calendar's): yesterday's too.
        assertEquals(16L, tornCount(lastSeen = 12, today = 15))
        assertEquals(1L, tornCount(lastSeen = null, today = 0))
    }

    @Test
    fun `the unlock waits until the falling sheet clears today's row`() {
        assertEquals(500L, unlockDelay(1))
        assertEquals(540L, unlockDelay(2))
        assertEquals(590L, unlockDelay(3))
        assertEquals(620L, unlockDelay(4))
        assertEquals(620L, unlockDelay(6))
        assertEquals(620L, unlockDelay(null))
    }

    @Test
    fun `on the board, today in row 2 unlocks at 840, its circle draws at 940 and the ritual ends at 1390`() {
        val plan = ritualPlan(runs = true, tear = true, todayRow = 2, todayUnlocks = true)
        assertEquals(RitualPlan(tear = true, unlockAt = 840, queueStart = 940, settledAt = 1040), plan)
        assertEquals(1390L, ritualEnd(plan, circleStart = 940))
    }

    @Test
    fun `after the tear, yesterday's X comes 120 ms before today's circle, and the ritual ends later`() {
        val yesterday = LocalDate.of(2026, 12, 8)
        val x = PendingMark(MarkIds.grid("cal-1", yesterday), yesterday, owner = "luis")
        val circle = PendingMark("ritual/2026-12-09", today, draw = PencilDraw.CIRCLE, stored = false)
        val plan = ritualPlan(runs = true, tear = true, todayRow = 2, todayUnlocks = true)
        assertEquals(listOf(x to 940L, circle to 1060L), queueSchedule(listOf(circle, x), first = plan.queueStart))
        assertEquals(1510L, ritualEnd(plan, circleStart = 1060))
    }

    @Test
    fun `with today in another month the tear plays and the queue waits for the fall's end`() {
        val plan = ritualPlan(runs = true, tear = true, todayRow = null, todayUnlocks = false)
        assertEquals(RitualPlan(tear = true, unlockAt = null, queueStart = 1020, settledAt = 920), plan)
        assertEquals(920L, ritualEnd(plan, circleStart = null))
    }

    @Test
    fun `without a sheet to tear (owing, or the date passed) the unlock starts at R0`() {
        val plan = ritualPlan(runs = true, tear = false, todayRow = 2, todayUnlocks = true)
        assertEquals(RitualPlan(tear = false, unlockAt = 300, queueStart = 400, settledAt = 500), plan)
    }

    @Test
    fun `a day already seen, or today empty, does not unlock`() {
        assertNull(ritualPlan(runs = true, tear = true, todayRow = 2, todayUnlocks = false).unlockAt)
    }

    @Test
    fun `without the ritual, new marks wait only the pencil's read delay`() {
        assertEquals(
            RitualPlan(tear = false, unlockAt = null, queueStart = 300, settledAt = 0),
            ritualPlan(runs = false, tear = true, todayRow = 2, todayUnlocks = true),
        )
    }

    @Test
    fun `mulberry32 matches the kit's test vector`() {
        val random = mulberry32(20261209)
        assertEquals(0.0194913945, random(), 1e-10)
        assertEquals(0.4958713413, random(), 1e-10)
        assertEquals(0.4658929107, random(), 1e-10)
    }

    @Test
    fun `the 9 December tear turns left with the preview's edge`() {
        val tear = tearFor(today)
        assertEquals(-1f, tear.sign)
        assertEquals(27, tear.edge.size)
        val expected = listOf(0f to 3.593f, 0.0377f to 1.247f, 0.0834f to 3.508f)
        expected.zip(tear.edge.take(3)).forEach { (want, got) ->
            assertEquals(want.first, got.first, 0.0005f)
            assertEquals(want.second, got.second, 0.0005f)
        }
        assertEquals(0.967f, tear.edge[25].first, 0.0005f)
        assertEquals(0.946f, tear.edge[25].second, 0.0005f)
        assertEquals(1f, tear.edge[26].first, 0f)
        assertEquals(3.708f, tear.edge[26].second, 0.0005f)
    }

    @Test
    fun `the same day always tears the same way, another day differently`() {
        assertEquals(tearFor(today), tearFor(today))
        assertTrue(tearFor(today) != tearFor(today.plusDays(1)))
    }

    @Test
    fun `without animations the day's first page sounds the tear at the cut, once a day, only when the sheet tears`() {
        val today = LocalDate.of(2026, 12, 13)
        assertTrue(tearsAtCut(animate = false, lastRitual = today.minusDays(1), today = today, tears = true))
        assertTrue(tearsAtCut(animate = false, lastRitual = null, today = today, tears = true))
        // Already today's: silent.
        assertFalse(tearsAtCut(animate = false, lastRitual = today, today = today, tears = true))
        // No countdown sheet to tear: silent.
        assertFalse(tearsAtCut(animate = false, lastRitual = null, today = today, tears = false))
        // With animations the ritual sounds its own tear at the lift's end.
        assertFalse(tearsAtCut(animate = true, lastRitual = null, today = today, tears = true))
    }

    @Test
    fun `the torn edge stays within its depths, even teeth deeper than odd ones`() {
        tearFor(LocalDate.of(2027, 2, 3)).edge.forEachIndexed { i, (_, depth) ->
            val range = if (i % 2 == 0) 0.6f * 4.5f..4.5f else 0.15f * 4.5f..0.5f * 4.5f
            assertTrue("point $i at $depth", depth in range)
        }
    }
}
