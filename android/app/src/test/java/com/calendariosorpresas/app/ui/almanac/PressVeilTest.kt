package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The press veil's alpha over its press and release (abrir-dia "Conventions", A0 and A0v; album O0; otras-ideas 2a). */
class PressVeilTest {

    /** A frame every 10 ms, as fast as the test runs. */
    private class FrameClock : MonotonicFrameClock {
        private var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            nanos += 10_000_000L
            return onFrame(nanos)
        }
    }

    /** A target's press veil: its interactions, its alpha, and the alpha on every frame it drew. */
    private class Veil {
        val interactions = MutableSharedFlow<Interaction>(extraBufferCapacity = 16)
        val alpha = Animatable(0f)
        val frames = mutableListOf<Float>()

        suspend fun send(interaction: Interaction) = interactions.emit(interaction)

        /** Lets the veil move until [done]. */
        suspend fun until(done: Veil.() -> Boolean) {
            repeat(10_000) {
                if (done()) return
                yield()
            }
            error("the veil never got there")
        }

        suspend fun settled(at: Float) = until { alpha.value == at && !alpha.isRunning }
    }

    private fun veilTest(animate: Boolean = true, test: suspend (Veil) -> Unit) = runBlocking(FrameClock()) {
        val veil = Veil()
        val follow = launch { followPresses(veil.interactions, veil.alpha, { animate }) { veil.frames += veil.alpha.value } }
        veil.until { interactions.subscriptionCount.value > 0 }
        test(veil)
        follow.cancel()
    }

    @Test
    fun `the veil rises to 6 % in 100 ms on STD, holds, and leaves in 120 ms on ACC`() = veilTest { veil ->
        val press = PressInteraction.Press(Offset.Zero)
        veil.send(press)
        veil.settled(0.06f)
        // abrir-dia SPEC.md:600-601 (R = 140): 0 at the touch-down, 0.053 at 50 ms, 0.06 at 100-140 ms.
        assertEquals(11, veil.frames.size)
        assertEquals(0f, veil.frames[0])
        assertEquals(0.053f, veil.frames[5], 0.001f)
        assertEquals(0.06f, veil.frames[10], 1e-6f)
        val released = veil.frames.size
        veil.send(PressInteraction.Release(press))
        veil.settled(0f)
        // 0.038 at 200 ms (60 ms after the lift), 0 from 260 ms.
        assertEquals(13, veil.frames.size - released)
        assertEquals(0.06f, veil.frames[released], 1e-6f)
        assertEquals(0.038f, veil.frames[released + 6], 0.001f)
        assertEquals(0f, veil.frames[released + 12])
    }

    @Test
    fun `a release during the rise sends the veil out from wherever it was`() = veilTest { veil ->
        val press = PressInteraction.Press(Offset.Zero)
        veil.send(press)
        veil.until { frames.size >= 5 }
        veil.send(PressInteraction.Release(press))
        veil.settled(0f)
        val peak = veil.frames.indexOf(veil.frames.max())
        assertTrue(veil.frames.max() < 0.06f)
        veil.frames.drop(peak).zipWithNext { a, b -> assertTrue("$a then $b", b <= a) }
    }

    @Test
    fun `a cancelled press leaves like a release`() = veilTest { veil ->
        val press = PressInteraction.Press(Offset.Zero)
        veil.send(press)
        veil.settled(0.06f)
        val cancelled = veil.frames.size
        veil.send(PressInteraction.Cancel(press))
        veil.settled(0f)
        assertEquals(0.038f, veil.frames[cancelled + 6], 0.001f)
    }

    @Test
    fun `focus and hover do not disturb the press`() = veilTest { veil ->
        veil.send(PressInteraction.Press(Offset.Zero))
        veil.until { frames.size >= 3 }
        veil.send(FocusInteraction.Focus())
        veil.settled(0.06f)
        assertEquals(11, veil.frames.size)
    }

    @Test
    fun `the veil stays while any finger is still down`() = veilTest { veil ->
        val first = PressInteraction.Press(Offset.Zero)
        val second = PressInteraction.Press(Offset(10f, 0f))
        veil.send(first)
        veil.send(second)
        veil.settled(0.06f)
        val held = veil.frames.size
        veil.send(PressInteraction.Release(first))
        repeat(20) { yield() }
        assertEquals(0.06f, veil.alpha.value)
        assertEquals(held, veil.frames.size)
        veil.send(PressInteraction.Release(second))
        veil.settled(0f)
    }

    @Test
    fun `with animations removed the veil cuts in at the touch-down and out at the lift`() = veilTest(animate = false) { veil ->
        val press = PressInteraction.Press(Offset.Zero)
        veil.send(press)
        veil.settled(0.06f)
        assertEquals(listOf(0.06f), veil.frames)
        veil.send(PressInteraction.Release(press))
        veil.settled(0f)
        assertEquals(listOf(0.06f, 0f), veil.frames)
    }

    @Test
    fun `the veil is centred in its target, the target's size where it gives none`() {
        // The cell's 48 dp disc in its 53.1 x 57 dp cell (abrir-dia SPEC.md:58, :63-64).
        assertEquals(Rect(2.55f, 4.5f, 50.55f, 52.5f), pressVeilRect(Size(53.1f, 57f), 48f, 48f).round())
        // The arrow's 48 dp target, all of it (SPEC.md:302-303).
        assertEquals(Rect(0f, 0f, 48f, 48f), pressVeilRect(Size(48f, 48f), null, null))
        // «Otras ideas»: a 36 dp pill in its 87 x 48 target (otras-ideas SPEC.md:105, :385).
        assertEquals(Rect(0f, 6f, 87f, 42f), pressVeilRect(Size(87f, 48f), null, 36f))
    }

    @Test
    fun `the veil's ink is the palette's, and a new ink is a new veil`() {
        val classic = PressVeil(CircleShape, Color(0xFF2B1A1D), PressVeilMotion.DISC)
        assertEquals(classic, PressVeil(CircleShape, Color(0xFF2B1A1D), PressVeilMotion.DISC))
        assertEquals(classic.hashCode(), PressVeil(CircleShape, Color(0xFF2B1A1D), PressVeilMotion.DISC).hashCode())
        assertNotEquals(classic, PressVeil(CircleShape, Color(0xFFF3F1EE), PressVeilMotion.DISC))
        assertNotEquals(classic, PressVeil(RoundedCornerShape(4.dp), Color(0xFF2B1A1D), PressVeilMotion.DISC))
        assertNotEquals(classic, PressVeil(CircleShape, Color(0xFF2B1A1D)))
        assertEquals(DpSize(48.dp, 48.dp), PressVeilMotion.DISC)
    }

    @Test
    fun `the veil's numbers are abrir-dia's`() {
        assertEquals(0.06f, PressVeilMotion.ALPHA)
        assertEquals(Timing(100, 0, StandardEasing), PressVeilMotion.rise)
        assertEquals(Timing(120, 0, AccelerateEasing), PressVeilMotion.fall)
    }

    private fun Rect.round() = Rect(r(left), r(top), r(right), r(bottom))

    private fun r(x: Float) = Math.round(x * 100) / 100f
}
