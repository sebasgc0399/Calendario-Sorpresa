package com.calendariosorpresas.app.surprises.ideas

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The pencil's hand (otras-ideas SPEC, "The rhythm" and "The waiting cycle"):
 * the per-word speeds seeded by the idea's text, the 1.1 s cap, and the tip's
 * taps while it waits. The vectors are the SPEC's table.
 */
class IdeasRhythmTest {
    private val line1 = "Hoy el plan es no tener plan: solo tú y yo."
    private val line2 = "Gracias por reírte de mis chistes malos."

    @Test
    fun theSeedIsFnv1aOfTheTextAndTheFirstDrawMatchesTheStoryboard() {
        assertEquals(0x4c96b1b1, fnv1a(line1))
        assertEquals(0x60be0de2, fnv1a(line2))
        assertEquals(0.722498, mulberry32(fnv1a(line1))(), 1e-6)
    }

    @Test
    fun eachWordGetsItsOwnSpeed() {
        val rhythm = lineRhythm(line1)
        assertEquals("Hoy ", line1.substring(rhythm.words[0].from, rhythm.words[0].to))
        assertEquals(1.044, rhythm.words[0].f, 5e-4)
        assertEquals(1.041, rhythm.words[1].f, 5e-4)
        assertEquals(0.974, rhythm.words.last().f, 5e-4)
    }

    @Test
    fun aLineTakesItsNaturalTimeUpToOnePointOneSeconds() {
        val long = lineRhythm(line1)
        assertEquals(1137.0, long.naturalMs, 1.0)
        assertEquals(1100.0, long.totalMs, 1e-6)
        val short = lineRhythm(line2)
        assertEquals(1066.0, short.naturalMs, 1.0)
        assertEquals(short.naturalMs, short.totalMs, 1e-6)
    }

    @Test
    fun theBulletTakesTwoCharactersThenTheWordsFollowInOrder() {
        val rhythm = lineRhythm(line2)
        val at = rhythm.at(rhythm.bulletMs / 2)
        assertEquals(-1, at.word)
        assertEquals(0.5, at.progress, 1e-9)
        assertEquals(0, rhythm.at(rhythm.bulletMs).word)
        assertEquals(rhythm.words.lastIndex, rhythm.at(rhythm.totalMs - 1).word)
        assertEquals(1.0, rhythm.at(rhythm.totalMs + 50).progress, 1e-9)
    }

    @Test
    fun theTipTapsThreeTimesLeavingADotEachThenSlidesBack() {
        val rest = waitCycle(0.0)
        assertEquals(0.0, rest.dx, 1e-9)
        assertEquals(1.6, rest.lift, 1e-9)
        val firstTap = waitCycle(80.0)
        assertEquals(0.0, firstTap.lift, 1e-9)
        assertEquals(listOf(1.0, 0.0, 0.0), firstTap.dots)
        val third = waitCycle(400.0)
        assertEquals(10.0, third.dx, 1e-9)
        assertEquals(listOf(1.0, 1.0, 1.0), third.dots)
        val back = waitCycle(715.0)
        assertEquals(0.0, back.dx, 1e-9)
        assertEquals(listOf(0.0, 0.0, 0.0), back.dots)
    }
}
