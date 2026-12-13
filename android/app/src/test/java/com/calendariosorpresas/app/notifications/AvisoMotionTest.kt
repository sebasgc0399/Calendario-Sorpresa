package com.calendariosorpresas.app.notifications

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.calendariosorpresas.app.ui.almanac.PencilEasing
import com.calendariosorpresas.app.ui.almanac.scaledMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The waiting sheet's entry (sorpresa SPEC §1 and §3): the corner's peel, the special day's circle, and the short variant. */
class AvisoMotionTest {

    private fun assertPoints(expected: List<Offset>, actual: List<Offset>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) ->
            assertEquals(e.x, a.x, 0.01f)
            assertEquals(e.y, a.y, 0.01f)
        }
    }

    @Test
    fun `at f 1 the pad's top sheet folds as the board does, a 71_28 by 71_04 dp corner`() {
        val p = peel(f = 1f, width = 148f, height = 132f)
        // The top sheet, clipped: the red sheet and its glyph show through the cut corner.
        assertPoints(
            listOf(Offset(0f, 0f), Offset(148f, 0f), Offset(148f, 60.72f), Offset(76.96f, 132f), Offset(0f, 132f)),
            p.sheet,
        )
        // The flap: the corner mirrored across the fold line.
        assertPoints(listOf(Offset(148f, 60.72f), Offset(76.96f, 132f), Offset(76.96f, 60.72f)), p.flap)
        // Its gradient runs from the crease's corner to the tip.
        assertPoints(listOf(Offset(148f, 132f), Offset(76.96f, 60.72f)), listOf(p.creaseEnd, p.tipEnd))
    }

    @Test
    fun `f scales the fold from flat to past the board's, as the spring overshoots`() {
        // Flat: the whole sheet, and a flap of no size at its corner.
        val flat = peel(f = 0f, width = 148f, height = 132f)
        assertPoints(listOf(Offset(0f, 0f), Offset(148f, 0f), Offset(148f, 132f), Offset(148f, 132f), Offset(0f, 132f)), flat.sheet)
        assertPoints(listOf(Offset(148f, 132f), Offset(148f, 132f), Offset(148f, 132f)), flat.flap)
        // Halfway, and the spring's peak (1.068): each end of the fold 4.8 dp past the board's, along its edge.
        assertPoints(listOf(Offset(148f, 96.36f), Offset(112.48f, 132f), Offset(112.48f, 96.36f)), peel(0.5f, 148f, 132f).flap)
        val peak = peel(1.068f, 148f, 132f).flap
        val rest = peel(1f, 148f, 132f).flap
        assertEquals(4.8f, rest[0].y - peak[0].y, 0.1f)
        assertEquals(4.8f, rest[1].x - peak[1].x, 0.1f)
    }

    @Test
    fun `the first sheet of a day peels, a special day's draws its circle too, and the same day's next one rises at rest`() {
        assertEquals(AvisoEntry.PEEL, avisoEntry(special = false, seenThatDay = false))
        assertEquals(AvisoEntry.PEEL_AND_CIRCLE, avisoEntry(special = true, seenThatDay = false))
        // «Más tarde», back, a drag or the app killed after the peel's moment: the short variant (§3).
        assertEquals(AvisoEntry.AT_REST, avisoEntry(special = false, seenThatDay = true))
        assertEquals(AvisoEntry.AT_REST, avisoEntry(special = true, seenThatDay = true))
    }

    @Test
    fun `the corner peels at 833 ms and the circle closes at 1402, on the pencil's curve`() {
        // E0 350, then E1's rise (333) and its stillness (150).
        assertEquals(833L, AvisoEntryTimes.RISE_WAIT_MS + AvisoEntryTimes.PEEL_WAIT_MS)
        // E3 starts 274 ms into the peel and draws in 450; the 1.1-turn circle passes its start 295 ms in.
        assertEquals(274, AvisoEntryTimes.circle.delayMs)
        assertEquals(450, AvisoEntryTimes.circle.durationMs)
        assertEquals(AvisoEntryTimes.CIRCLE_CLOSE, PencilEasing.transform(295f / 450f), 0.002f)
        assertEquals(1402L, 833L + AvisoEntryTimes.circle.delayMs + 295L)
    }

    @Test
    fun `the circle confirms once it closes as the entry draws it, never after a tap or on a sheet leaving`() {
        assertTrue(circleConfirms(AvisoEntry.PEEL_AND_CIRCLE, progress = AvisoEntryTimes.CIRCLE_CLOSE, tapped = false, leaving = false))
        assertFalse(circleConfirms(AvisoEntry.PEEL_AND_CIRCLE, progress = 0.91f, tapped = false, leaving = false))
        // A tap on «Abrir la sorpresa» snaps it: the touch has its own haptics (decision 9).
        assertFalse(circleConfirms(AvisoEntry.PEEL_AND_CIRCLE, progress = 1f, tapped = true, leaving = false))
        // «Más tarde» before the close: not seen, it plays in full next time.
        assertFalse(circleConfirms(AvisoEntry.PEEL_AND_CIRCLE, progress = 1f, tapped = false, leaving = true))
        // No circle on a normal day, and none drawn again on the short variant.
        assertFalse(circleConfirms(AvisoEntry.PEEL, progress = 1f, tapped = false, leaving = false))
        assertFalse(circleConfirms(AvisoEntry.AT_REST, progress = 1f, tapped = false, leaving = false))
    }

    @Test
    fun `with «Quitar animaciones» the sheet is at rest at once, and a special day's circle still confirms at entry`() {
        // Every wait of the entry is 0, and the circle's animation reaches 1 on its first frame (decision 10).
        assertEquals(0L, scaledMillis(AvisoEntryTimes.RISE_WAIT_MS, 0f))
        assertEquals(0L, scaledMillis(AvisoEntryTimes.PEEL_WAIT_MS, 0f))
        assertTrue(circleConfirms(AvisoEntry.PEEL_AND_CIRCLE, progress = 1f, tapped = false, leaving = false))
    }

    @Test
    fun `the flap's shadow is the palette's ink at 28 percent on a light palette, black on a dark one`() {
        val ink = Color(0xFF2B1A1D)
        assertEquals(ink.copy(alpha = 0.28f), flapShadow(isDark = false, ink = ink))
        assertEquals(Color.Black.copy(alpha = 0.28f), flapShadow(isDark = true, ink = Color(0xFFF2F0EC)))
    }
}
