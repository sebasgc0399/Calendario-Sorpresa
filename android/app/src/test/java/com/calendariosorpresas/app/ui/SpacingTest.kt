package com.calendariosorpresas.app.ui

import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.surprises.statusGapAbove
import com.calendariosorpresas.app.surprises.statusGapBelow
import org.junit.Assert.assertEquals
import org.junit.Test

/** The spacing tokens (UX batch F7) and the status line's place (F5). */
class SpacingTest {

    @Test
    fun `the side margin is 20 dp`() {
        assertEquals(20.dp, Spacing.Side)
    }

    @Test
    fun `the gaps are 8, 16, 8, 12 and 24`() {
        assertEquals(8.dp, Spacing.TitleToText)
        assertEquals(16.dp, Spacing.TextToControl)
        assertEquals(8.dp, Spacing.ControlToStatus)
        assertEquals(12.dp, Spacing.StackedButtons)
        assertEquals(24.dp, Spacing.Section)
    }

    @Test
    fun `the bottom action block sits 24 dp over the navigation bar`() {
        assertEquals(24.dp, Spacing.ActionBlockBottom)
    }

    @Test
    fun `a status line sits 8 dp under its control`() {
        assertEquals(8.dp, statusGapAbove(StatusPlacement.UNDER_CONTROL))
        assertEquals(0.dp, statusGapBelow(StatusPlacement.UNDER_CONTROL))
    }

    @Test
    fun `a status line for the pinned block sits directly above it`() {
        assertEquals(0.dp, statusGapAbove(StatusPlacement.ABOVE_ACTIONS))
        assertEquals(8.dp, statusGapBelow(StatusPlacement.ABOVE_ACTIONS))
    }

    @Test
    fun `a status line with no placement brings no gap, as before`() {
        assertEquals(0.dp, statusGapAbove(null))
        assertEquals(0.dp, statusGapBelow(null))
    }
}
