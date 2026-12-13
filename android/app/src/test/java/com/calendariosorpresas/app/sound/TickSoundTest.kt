package com.calendariosorpresas.app.sound

import com.calendariosorpresas.app.ui.almanac.SegmentTicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** U4.4, event 1: the roulette's tick, its rate by peg and its 50 ms gate. */
class TickSoundTest {

    @Test
    fun `each peg of a turn has its own rate, the same every turn`() {
        val rates = listOf(1.00f, 0.97f, 1.02f, 0.99f, 1.03f, 0.98f)

        rates.forEachIndexed { peg, rate ->
            assertEquals(rate, tickRate(peg), 0f)
            assertEquals(rate, tickRate(peg + 6), 0f)
            assertEquals(rate, tickRate(peg - 6), 0f)
        }
        assertEquals(0.98f, tickRate(-1), 0f)
    }

    @Test
    fun `a crossing sounds at its peg's rate`() {
        val tick = TickSound()

        assertEquals(tickRate(4), tick.onCrossing(peg = 4, nowMs = 1_000))
        assertEquals(tickRate(5), tick.onCrossing(peg = 5, nowMs = 1_069))
    }

    @Test
    fun `a hard fling keeps the sound's ticks at least 50 ms apart`() {
        val tick = TickSound()
        // At 2160 deg/s a peg passes every 28 ms (ruleta SPEC), then the wheel slows down.
        val crossings = (0 until 12).map { 1_000L + it * 28 } + listOf(1_340L, 1_400L, 1_470L)

        val sounded = crossings.withIndex().filter { (peg, at) -> tick.onCrossing(peg, at) != null }.map { it.value }

        assertEquals(listOf(1_000L, 1_056L, 1_112L, 1_168L, 1_224L, 1_280L, 1_340L, 1_400L, 1_470L), sounded)
        sounded.zipWithNext().forEach { (a, b) -> assertTrue("$a then $b", b - a >= 50) }
    }

    @Test
    fun `a crossing the haptic skips for touch is skipped for sound`() {
        val tick = TickSound()
        // Below API 34 the haptic's ticker skips a crossing within 50 ms of its last tick.
        val haptic = SegmentTicker(sdk = 33)
        val crossings = listOf(1_000L, 1_030L, 1_050L, 1_090L, 1_100L, 1_149L, 1_200L, 1_228L, 1_256L)

        crossings.forEachIndexed { peg, at ->
            val touch = haptic.onCrossing(at)
            val sound = tick.onCrossing(peg, at)
            if (touch == null) assertNull("crossing at $at", sound) else assertNotNull("crossing at $at", sound)
        }
    }
}
