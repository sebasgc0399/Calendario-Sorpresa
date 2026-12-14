package com.calendariosorpresas.app.ui

import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.surprises.StatusPlacement
import com.calendariosorpresas.app.surprises.statusGapAbove
import com.calendariosorpresas.app.surprises.statusGapBelow
import com.calendariosorpresas.app.ui.theme.Palettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The spacing tokens (UX batch F7), the pinned block's band (UX window 2, item 5) and the status line's place (F5). */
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
    fun `a pinned block's band starts 16 dp above its first button`() {
        assertEquals(16.dp, Spacing.PinnedBandTop)
    }

    @Test
    fun `the band is the page colour at full strength, in every palette`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            listOf(false, true).forEach { contentUnder ->
                val band = pinnedBandLook(scheme, contentUnder).band
                assertEquals(palette.id, scheme.background, band)
                assertEquals(palette.id, 1f, band.alpha, 0f)
            }
        }
    }

    @Test
    fun `the band's 1 dp outlineVariant rule shows only while content sits under it`() {
        assertEquals(1.dp, PinnedBandRule)
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            assertEquals(palette.id, scheme.outlineVariant, pinnedBandLook(scheme, contentUnder = true).rule)
            assertNull(palette.id, pinnedBandLook(scheme, contentUnder = false).rule)
        }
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
