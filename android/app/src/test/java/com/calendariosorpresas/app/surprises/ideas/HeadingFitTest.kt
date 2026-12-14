package com.calendariosorpresas.app.surprises.ideas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

/**
 * UX window 2, item 8: the ideas list's heading never wraps beside «Otras
 * ideas». It keeps the overline when it fits; else its tracking tightens, down
 * to 0.5 sp; else its size steps down to 10 sp.
 */
class HeadingFitTest {
    /**
     * A heading measured as the platform does, in whole px: its glyphs grow
     * with the size, and each of its [letters] carries the tracking. «MENSAJES
     * RÁPIDOS» at fs 1.3 on a 2.8125 density: 139 dp of glyphs at 11 sp.
     */
    private fun measured(letters: Int = 16, glyphsDpAt11: Float = 139f, fontScale: Float = 1.3f, density: Float = 2.8125f) =
        { sizeSp: Float, spacingSp: Float ->
            ceil((glyphsDpAt11 * sizeSp / 11f + letters * spacingSp * fontScale) * density)
        }

    @Test
    fun aHeadingThatFitsKeepsTheOverline() {
        // «IDEAS», and «MENSAJES RÁPIDOS» at fs 1.0: a quarter em of tracking at 11 sp.
        val wide = 300f * 2.8125f
        assertEquals(HeadingCut(11f, 2.75f), fitHeading(wide, measured()))
        assertEquals(HeadingCut(11f, 2.75f), fitHeading(185f * 2.8125f, measured(letters = 5, glyphsDpAt11 = 40f)))
    }

    @Test
    fun aHeadingElevenDpShortTightensItsTrackingFirst() {
        val available = 185f * 2.8125f
        val width = measured()
        assertTrue("short at the overline", width(11f, 2.75f) > available)

        val cut = fitHeading(available, width)

        assertEquals(11f, cut.sizeSp)
        assertTrue("never under 0.5 sp", cut.letterSpacingSp >= 0.5f)
        assertTrue("on one line", width(cut.sizeSp, cut.letterSpacingSp) <= available)
        assertTrue("the widest tracking that fits", width(cut.sizeSp, cut.letterSpacingSp + 0.05f) > available)
        assertEquals(2.2f, cut.letterSpacingSp, 0.001f)
    }

    @Test
    fun aHeadingShortEvenAtHalfAnSpStepsDownToTenSp() {
        // Beside the button at a large font size: 0.5 sp of tracking at 11 sp is still too wide.
        val width = measured(fontScale = 1.6f, glyphsDpAt11 = 171f)
        val available = 178f * 2.8125f
        assertTrue("short at 11 sp and 0.5 sp", width(11f, 0.5f) > available)

        val cut = fitHeading(available, width)

        assertEquals(10f, cut.sizeSp)
        assertTrue("never under 0.5 sp", cut.letterSpacingSp >= 0.5f)
        assertTrue("never over a quarter em", cut.letterSpacingSp <= 2.5f)
        assertTrue("on one line", width(cut.sizeSp, cut.letterSpacingSp) <= available)
        assertTrue("the widest tracking that fits", width(cut.sizeSp, cut.letterSpacingSp + 0.05f) > available)
    }

    @Test
    fun aHeadingThatFitsNowhereGetsTheTightestCut() {
        // The caller keeps it on one line and ends it with an ellipsis.
        assertEquals(HeadingCut(10f, 0.5f), fitHeading(60f, measured()))
    }
}
