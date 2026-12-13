package com.calendariosorpresas.app.auth

import androidx.compose.ui.graphics.compositeOver
import com.calendariosorpresas.app.ui.theme.Palettes
import com.calendariosorpresas.app.ui.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The login's part of the UX audit batch: Google's button while it signs in (K11, S4). */
class AuditPairingLoginTest {

    @Test
    fun `while signing in, «Entrando…» keeps the ink at full strength on every palette`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            val colors = googleButtonColors(scheme, palette.almanac.notebook)
            assertEquals(palette.id, scheme.onSurface, colors.disabledContentColor)
            val busyFill = colors.disabledContainerColor.compositeOver(scheme.background)
            val ratio = contrast(colors.disabledContentColor, busyFill)
            assertTrue("${palette.id}: $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun `at rest the button keeps the notebook's paper and the ink, as before`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            val colors = googleButtonColors(scheme, palette.almanac.notebook)
            assertEquals(palette.id, palette.almanac.notebook, colors.containerColor)
            assertEquals(palette.id, scheme.onSurface, colors.contentColor)
        }
    }

    @Test
    fun `Google's button is at least 52 dp tall`() {
        assertEquals(52f, GoogleButtonMinHeight.value, 0f)
    }
}
