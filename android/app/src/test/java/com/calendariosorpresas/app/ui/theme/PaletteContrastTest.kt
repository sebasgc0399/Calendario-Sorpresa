package com.calendariosorpresas.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.calendariosorpresas.app.ui.busyPrimary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * F1's four contrast checks over every palette the picker offers: the
 * outline against the background, the text colours against the background,
 * the words on a busy Primary, and the disabled words on surfaceVariant.
 */
class PaletteContrastTest {

    private fun assertAtLeast(palette: Palette, name: String, minimum: Double, a: Color, b: Color) {
        val ratio = contrast(a, b)
        assertTrue("${palette.id}: $name is %.2f:1, under %.1f:1".format(ratio, minimum), ratio >= minimum)
    }

    @Test
    fun `every palette's outline is its muted at full strength`() {
        Palettes.forEach { palette ->
            assertEquals(palette.id, palette.muted, palette.colorScheme.outline)
            assertEquals(palette.id, 1f, palette.colorScheme.outline.alpha, 0f)
        }
    }

    @Test
    fun `every palette's outline reaches 3 to 1 on the background`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            assertAtLeast(palette, "the outline", 3.0, scheme.outline, scheme.background)
        }
    }

    @Test
    fun `every palette's text colours reach 4,5 to 1 on the background`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            val texts = mapOf(
                "onBackground" to scheme.onBackground,
                "onSurface" to scheme.onSurface,
                "onSurfaceVariant" to scheme.onSurfaceVariant,
                "primary" to scheme.primary,
                "secondary" to scheme.secondary,
                "error" to scheme.error,
            )
            texts.forEach { (name, text) -> assertAtLeast(palette, name, 4.5, text, scheme.background) }
        }
    }

    @Test
    fun `every palette's busy primary at 85 percent keeps its words at 4,5 to 1`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            val busy = busyPrimary(scheme)
            assertEquals(palette.id, scheme.primary.copy(alpha = 0.85f).compositeOver(scheme.background), busy)
            assertAtLeast(palette, "onPrimary on the busy primary", 4.5, scheme.onPrimary, busy)
        }
    }

    @Test
    fun `every palette's toast is its ink with paper words at 4,5 to 1`() {
        // «Actualizando…» is a dark toast over the grid (window 2, UX's ruling): the ink, with the paper's words.
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            assertEquals(palette.id, scheme.onSurface, scheme.inverseSurface)
            assertEquals(palette.id, scheme.background, scheme.inverseOnSurface)
            assertAtLeast(palette, "inverseOnSurface on inverseSurface", 4.5, scheme.inverseOnSurface, scheme.inverseSurface)
        }
    }

    @Test
    fun `every palette's disabled words reach 4,5 to 1 on surfaceVariant`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            assertAtLeast(palette, "onSurfaceVariant on surfaceVariant", 4.5, scheme.onSurfaceVariant, scheme.surfaceVariant)
        }
    }
}
