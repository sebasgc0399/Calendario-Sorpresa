package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.ui.almanac.MemoryPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P5's clock (emparejar SPEC, J1-J7), its one landing (J4, P5-A1) and its
 * seen flag (P5-A2), in ms from t0, the moment the paired state reaches the
 * screen.
 */
class PairingMomentTest {

    @Test
    fun `J2's paper and J3's ink end together at t0 + 300, where J4 lands`() {
        assertEquals(300, TogetherTiming.PAPER_MS)
        assertEquals(100, TogetherTiming.INK_DELAY_MS)
        assertEquals(200, TogetherTiming.INK_MS)
        assertEquals(300L, landsAtMs(animate = true))
        assertEquals(landsAtMs(animate = true), (TogetherTiming.INK_DELAY_MS + TogetherTiming.INK_MS).toLong())
    }

    @Test
    fun `J1's waiting copy leaves in 90 ms, on the inviter's phone only`() {
        assertEquals(90, TogetherTiming.WAITING_OUT_MS)
        assertTrue(waitingCopyLeaves(TogetherArrival.INVITER))
        assertFalse(waitingCopyLeaves(TogetherArrival.JOINER))
    }

    @Test
    fun `J5's words come in over 210 ms from the landing, and J7 starts at t0 + 2000`() {
        assertEquals(210, TogetherTiming.WORDS_IN_MS)
        assertEquals(510L, wordsInAtMs(animate = true))
        assertEquals(1700L, TogetherTiming.HOLD_MS)
        assertEquals(2000L, leavesAtMs(animate = true))
    }

    @Test
    fun `J7 is the fade-through, out 90 ms and in 210 ms from + 90`() {
        assertEquals(90, TogetherTiming.OUT_MS)
        assertEquals(210, TogetherTiming.IN_MS)
    }

    @Test
    fun `with «Quitar animaciones» everything cuts at t0, CONFIRM lands then, and the calendar comes at t0 + 1700`() {
        assertEquals(0L, landsAtMs(animate = false))
        assertEquals(0L, wordsInAtMs(animate = false))
        assertEquals(1700L, leavesAtMs(animate = false))
    }

    @Test
    fun `the joiner reaches t0 after P4's fade-through, and the inviter at once`() {
        assertEquals(300L, arrivalMs(TogetherArrival.JOINER, animate = true))
        assertEquals(0L, arrivalMs(TogetherArrival.JOINER, animate = false))
        assertEquals(0L, arrivalMs(TogetherArrival.INVITER, animate = true))
    }

    // J4: CONFIRM, and the point T9's chime plugs into.

    @Test
    fun `the landing fires once`() {
        var fired = 0
        val landing = TogetherLanding { fired++ }
        landing.land()
        landing.land()
        assertEquals(1, fired)
        assertTrue(landing.landed)
    }

    @Test
    fun `a back before the landing skips it, with no CONFIRM then or later`() {
        var fired = 0
        val landing = TogetherLanding { fired++ }
        assertTrue(landing.back())
        landing.land()
        assertEquals(0, fired)
        assertFalse(landing.landed)
    }

    @Test
    fun `a back in the hold leaves without a second CONFIRM`() {
        var fired = 0
        val landing = TogetherLanding { fired++ }
        landing.land()
        assertFalse(landing.back())
        landing.land()
        assertEquals(1, fired)
    }

    // P5-A2: once per couple, even after process death.

    @Test
    fun `P5 plays while its couple's flag is unset, and never after t0 sets it`() {
        val moments = PairedMoments(MemoryPreferences())
        assertTrue(moments.plays("couple-1"))
        moments.markSeen("couple-1")
        assertFalse(moments.plays("couple-1"))
    }

    @Test
    fun `the flag outlives the process, kept in the phone's preferences`() {
        val preferences = MemoryPreferences()
        PairedMoments(preferences).markSeen("couple-1")
        assertFalse(PairedMoments(preferences).plays("couple-1"))
    }

    @Test
    fun `each couple has its own flag`() {
        val moments = PairedMoments(MemoryPreferences())
        moments.markSeen("couple-1")
        assertTrue(moments.plays("couple-2"))
    }

    @Test
    fun `a cold start plays P5 only for a couple this phone waited on, while its flag is unset`() {
        val moments = PairedMoments(MemoryPreferences())
        assertFalse(moments.playsOnStart("couple-1"))
        moments.markAwaited("couple-1")
        assertTrue(moments.playsOnStart("couple-1"))
        moments.markSeen("couple-1")
        assertFalse(moments.playsOnStart("couple-1"))
    }

    @Test
    fun `the landing gives CONFIRM and then the pairing chime, once`() {
        val cues = mutableListOf<String>()
        val landing = TogetherLanding { togetherLanded(confirm = { cues += "confirm" }, chime = { cues += "chime" }) }
        landing.land()
        landing.land()
        assertEquals(listOf("confirm", "chime"), cues)
    }

    @Test
    fun `the calendar keeps the pairing screen while P5 is due or playing, until it ends or can't load`() {
        // Due on a start (this phone waited, P5 not seen), or held from P5's own t0 on.
        assertTrue(holdsPairingScreen(due = true, held = false, released = false))
        assertTrue(holdsPairingScreen(due = false, held = true, released = false))
        // P5 ended (onPaired), or the pairing screen couldn't load: the calendar shows.
        assertFalse(holdsPairingScreen(due = true, held = true, released = true))
        // Nothing to play: the calendar as before.
        assertFalse(holdsPairingScreen(due = false, held = false, released = false))
    }
}
