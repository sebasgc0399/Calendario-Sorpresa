package com.calendariosorpresas.app.calendar

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * «Actualizando…» over the page while it shows the phone's cache (phone pass 1,
 * UX's answer): it shows only after 500 ms of cache, stays 800 ms at least once
 * shown, and yields its slot to a tap's notice and to pairing.
 */
class UpdatingPatchTest {
    /** A hint on a clock the test moves: each wait asked for is recorded, then passes at once. */
    private class Hint {
        var now = 0L
        val waits = mutableListOf<Long>()
        val state = UpdatingHintState(clock = { now }, wait = { waits += it; now += it })
    }

    @Test
    fun `the cache shows it only after half a second`() = runBlocking {
        val hint = Hint()
        hint.state.follow(provisional = true)
        assertEquals(listOf(500L), hint.waits)
        assertTrue(hint.state.shown)
    }

    @Test
    fun `a server answer within half a second shows nothing`() = runBlocking {
        val hint = Hint()
        val held = CompletableDeferred<Unit>()
        val state = UpdatingHintState(clock = { hint.now }, wait = { held.await() })
        // The page restarts the hint's follow on each change, cancelling the wait under way.
        val first = launch(start = CoroutineStart.UNDISPATCHED) { state.follow(provisional = true) }
        first.cancel()
        state.follow(provisional = false)
        assertFalse(state.shown)
    }

    @Test
    fun `once shown it stays 800 ms at least`() = runBlocking {
        val hint = Hint()
        hint.state.follow(provisional = true)
        // Shown at 500; the answer comes 300 ms later.
        hint.now += 300
        hint.state.follow(provisional = false)
        assertEquals(listOf(500L, 500L), hint.waits)
        assertFalse(hint.state.shown)
    }

    @Test
    fun `shown long enough it goes as soon as the answer comes`() = runBlocking {
        val hint = Hint()
        hint.state.follow(provisional = true)
        hint.now += 2_000
        hint.state.follow(provisional = false)
        assertEquals(listOf(500L, 0L), hint.waits)
        assertFalse(hint.state.shown)
    }

    @Test
    fun `a new cache while it shows keeps it, with no second wait`() = runBlocking {
        val hint = Hint()
        hint.state.follow(provisional = true)
        hint.state.follow(provisional = true)
        assertEquals(listOf(500L), hint.waits)
        assertTrue(hint.state.shown)
    }

    @Test
    fun `it yields its slot to a tap's notice and to pairing`() {
        assertTrue(updatingPatchVisible(shown = true, noticeShows = false, pairingShows = false))
        assertFalse(updatingPatchVisible(shown = true, noticeShows = true, pairingShows = false))
        assertFalse(updatingPatchVisible(shown = true, noticeShows = false, pairingShows = true))
        assertFalse(updatingPatchVisible(shown = false, noticeShows = false, pairingShows = false))
    }
}
