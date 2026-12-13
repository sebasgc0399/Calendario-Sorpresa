package com.calendariosorpresas.app.calendar

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which month lies over the album's list as it opens and leaves: gone at
 * edge-on, and never closed by a leave that a new open overtook.
 */
class AlbumFlipStateTest {
    /** A frame every 16 ms, as fast as the test runs. */
    private class FrameClock : MonotonicFrameClock {
        private var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            nanos += 16_000_000L
            return onFrame(nanos)
        }
    }

    private fun flipTest(test: suspend CoroutineScope.(AlbumFlip) -> Unit) = runBlocking {
        val scope = this + FrameClock()
        scope.test(AlbumFlip(initialId = null, scope = scope))
    }

    /** Lets the running flip move until [done]. */
    private suspend fun AlbumFlip.until(done: AlbumFlip.() -> Boolean) {
        repeat(1_000) {
            if (done()) return
            yield()
        }
        error("the flip never got there")
    }

    @Test
    fun anOpenedMonthComesDownFlat() = flipTest { flip ->
        flip.open("navidad")
        assertEquals("navidad", flip.openId)
        flip.until { angle.value == 0f && !angle.isRunning }
    }

    @Test
    fun aLeftMonthIsGoneTheFrameItReachesEdgeOn() = flipTest { flip ->
        flip.open("navidad")
        flip.until { angle.value == 0f && !angle.isRunning }
        flip.leave()
        flip.until { openId == null }
        // Gone while the spring still runs toward 96°, not once it settles.
        assertTrue(flip.angle.value >= 90f)
        assertTrue(flip.angle.isRunning)
        assertTrue(flip.angle.value < FLIP_LEAVE_TARGET)
    }

    @Test
    fun aMonthOpenedWhileTheLastOneStillLiftsStaysOpen() = flipTest { flip ->
        flip.open("navidad")
        flip.until { angle.value == 0f && !angle.isRunning }
        flip.leave()
        // Gone at edge-on, while its spring still swings behind the binding.
        flip.until { openId == null }
        flip.open("navidad")
        flip.until { angle.value == 0f && !angle.isRunning }
        assertEquals("navidad", flip.openId)
    }

    @Test
    fun aMonthRestoredOpenIsFlat() = flipTest { flip ->
        val restored = AlbumFlip(initialId = "navidad", scope = this)
        assertEquals(0f, restored.angle.value)
        assertNull(flip.openId)
        assertEquals(90f, flip.angle.value)
    }
}
