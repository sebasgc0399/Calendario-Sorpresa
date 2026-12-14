package com.calendariosorpresas.app.calendar

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Window 2's items 11 and 12: the builder's legend keeps 16 dp between its
 * items (at 130 % the gaps fell to 5 dp), and a locked day's notice scrolls
 * into view clear of the navigation bar, by 24 dp.
 */
class LegendAndNoticeTest {
    private val density = Density(1f)

    @Test
    fun theLegendWrapsItsItemsSoNoneSitCloserThan16() {
        // A FlowRow breaks its lines by its arrangement's spacing.
        assertEquals(16.dp, LegendArrangement.spacing)
    }

    @Test
    fun itemsThatFitStillSpreadAcrossTheRowAsOnTheBoard() {
        val positions = IntArray(3)
        with(LegendArrangement) { density.arrange(300, intArrayOf(50, 50, 50), LayoutDirection.Ltr, positions) }
        assertArrayEquals(intArrayOf(0, 125, 250), positions)
    }

    @Test
    fun aLineWithOneItemStartsAtTheLeft() {
        val positions = IntArray(1)
        with(LegendArrangement) { density.arrange(300, intArrayOf(80), LayoutDirection.Ltr, positions) }
        assertArrayEquals(intArrayOf(0), positions)
    }

    @Test
    fun theNoticeIsBroughtIntoViewWithTheBarAnd24UnderIt() {
        // A 300 x 40 notice over a 48 px navigation bar: 48 + 24 more below it come into view.
        assertEquals(Rect(0f, 0f, 300f, 40f + 48f + 24f), noticeViewRect(width = 300f, height = 40f, below = 48f + 24f))
    }
}
