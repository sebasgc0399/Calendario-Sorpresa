package com.calendariosorpresas.app.ui.almanac

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * UX 1.1.0, item g, answer A: today's pencil circles the date number in the
 * grid, as a pencil does on paper, not the whole day. The guards, in UX's words:
 * centred on the numeral's ink; width ≥ height; the top stroke, its overlap
 * flick included, ≥ 1.5 dp under the row's rule; the glyph row outside; ≥ 2 dp
 * from the neighbour numerals; ≥ 1.5 dp from the number's own ink corners, and
 * when that can't hold, a superellipse (n 2.5) before anything else shrinks.
 */
class TodayOvalTest {

    // Unit tests run from the module's directory (android/app).
    private val circle = TodayCircle(parsePencilShape(File("src/main/assets/pencil/${PencilAsset.TODAY_CIRCLE.file}.txt").readText()))

    // The grid's cells: the screen less its 20 dp margins, over seven days.
    private val cell384 = (384f - 40f) / 7f
    private val cell360 = (360f - 40f) / 7f

    // Alfa Slab One at 25 sp, as the emulator draws it: digits 21 dp tall; «2» 13, «10» 30 and
    // «28» 34.4 dp wide; «20», the widest a neighbour can show, about 35.
    private val widest = 35f

    // The builder's grid: the numeral's ink 8 to 29 dp down the 56 dp row, its glyph row from 36.5.
    private fun builder(cell: Float, width: Float) = Rect(cell / 2f - width / 2f, 8f, cell / 2f + width / 2f, 29f)
    private val builderBelow = 36.5f

    // The recipient's grid with nothing under the number: the numeral centred, the next row's rule at 56.
    private fun recipient(cell: Float, width: Float) = Rect(cell / 2f - width / 2f, 16f, cell / 2f + width / 2f, 37f)
    private val recipientBelow = 56f

    private fun oval(cell: Float, numeral: Rect, below: Float) =
        todayOval(cellWidth = cell, numeral = numeral, neighbour = widest, above = 1f, below = below, circle = circle)

    private fun assertGuards(name: String, cell: Float, numeral: Rect, below: Float, oval: TodayOval) {
        val ink = circle.ink(oval.squareness)
        val a = oval.box.width / 2f
        val b = oval.box.height / 2f
        val centre = oval.box.center
        assertEquals("$name: centred across its ink", numeral.center.x, centre.x, 0.01f)
        assertEquals("$name: centred down its ink", numeral.center.y, centre.y, 0.01f)
        assertTrue("$name: as wide as tall, as drawn", a * (ink.left + ink.right) >= b * (ink.top + ink.bottom) - 0.01f)
        assertTrue("$name: the top stroke 1.5 dp under the rule", centre.y - b * ink.top >= 1f + 1.5f - 0.01f)
        assertTrue("$name: what's under the number stays outside", centre.y + b * ink.bottom <= below - 1.5f + 0.01f)
        assertTrue("$name: 2 dp from the left neighbour", centre.x - a * ink.left >= -cell / 2f + widest / 2f + 2f - 0.01f)
        assertTrue("$name: 2 dp from the right neighbour", centre.x + a * ink.right <= cell * 1.5f - widest / 2f - 2f + 0.01f)
    }

    @Test
    fun `the circle's ink is read from its asset`() {
        val round = circle.ink(TODAY_ROUND)
        // The overlap flick reaches 7.83 of 100 from the top (PickerSize.RING_INK_TOP).
        assertEquals(0.843f, round.top, 0.002f)
        assertEquals(0.843f, round.bottom, 0.002f)
        assertEquals(0.832f, round.left, 0.002f)
        assertEquals(0.831f, round.right, 0.002f)
        // The inner edge is nearest the centre just left of the top, where the pen starts and ends.
        assertTrue(round.innerAt(-0.17f, -1f) < 0.70f)
        assertTrue(round.innerAt(1f, 0f) > 0.72f)
    }

    @Test
    fun `a single digit keeps a round circle that holds it`() {
        val numeral = builder(cell384, 13f)
        val oval = oval(cell384, numeral, builderBelow)
        assertGuards("«2»", cell384, numeral, builderBelow, oval)
        assertEquals(TODAY_ROUND, oval.squareness)
        assertTrue(circle.holds(oval, numeral, TODAY_CORNER_GAP))
    }

    @Test
    fun `a wider numeral gets a wider oval`() {
        val two = oval(cell384, builder(cell384, 13f), builderBelow)
        val ten = oval(cell384, builder(cell384, 30f), builderBelow)
        assertTrue("${ten.box.width} over ${two.box.width}", ten.box.width > two.box.width)
    }

    @Test
    fun `two digits keep every guard in both grids and both widths`() {
        listOf(30f to "«10»", 34.4f to "«28»").forEach { (width, name) ->
            listOf(cell384 to "384 dp", cell360 to "360 dp").forEach { (cell, phone) ->
                val forBuilder = builder(cell, width)
                assertGuards("$name builder $phone", cell, forBuilder, builderBelow, oval(cell, forBuilder, builderBelow))
                val forRecipient = recipient(cell, width)
                assertGuards("$name recipient $phone", cell, forRecipient, recipientBelow, oval(cell, forRecipient, recipientBelow))
            }
        }
    }

    @Test
    fun `when the round oval can't clear the corners it squares before anything shrinks`() {
        // «28» at 360 dp: 45.7 dp cells, the tightest grid.
        val numeral = builder(cell360, 34.4f)
        val round = circle.ink(TODAY_ROUND)
        val square = circle.ink(TODAY_SQUARE)
        val biggest = roundOvalLimit(cell360, numeral, round)
        assertFalse("no round oval holds it", circle.holds(biggest, numeral, TODAY_CORNER_GAP))
        val oval = oval(cell360, numeral, builderBelow)
        assertEquals(TODAY_SQUARE, oval.squareness)
        // As big as the neighbours and the rules let it be: its side at the neighbours' 2 dp,
        // or its top at the rule's 1.5 dp.
        val side = cell360 * 1.5f - widest / 2f - 2f - (oval.box.center.x + oval.box.width / 2f * square.right)
        val top = oval.box.center.y - oval.box.height / 2f * square.top - (1f + 1.5f)
        assertTrue("side $side, top $top", side < 0.3f || top < 0.3f)
    }

    /** The biggest round oval the neighbours and the builder's rules allow around [numeral]. */
    private fun roundOvalLimit(cell: Float, numeral: Rect, ink: CircleInk): TodayOval {
        val centre = numeral.center
        val a = (cell * 1.5f - widest / 2f - 2f - centre.x) / ink.right
        val b = minOf((centre.y - 2.5f) / ink.top, (builderBelow - 1.5f - centre.y) / ink.bottom)
        return TodayOval(Rect(centre.x - a, centre.y - b, centre.x + a, centre.y + b), TODAY_ROUND)
    }
}
