package com.calendariosorpresas.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

class AlmanacTonesTest {

    /** WCAG 2 relative luminance of an opaque sRGB color. */
    private fun luminance(color: Color): Double {
        fun linear(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun assertReadable(palette: Palette, name: String, text: Color, background: Color) {
        val ratio = contrast(text, background)
        assertTrue("${palette.id}: $name is %.2f:1".format(ratio), ratio >= 4.5)
    }

    /** Within [tolerance] of [expected] on every channel, in 0-255 steps. */
    private fun assertNear(name: String, expected: Color, actual: Color, tolerance: Int = 3) {
        fun steps(channel: Float) = (channel * 255).roundToInt()
        val off = listOf(
            steps(expected.red) - steps(actual.red),
            steps(expected.green) - steps(actual.green),
            steps(expected.blue) - steps(actual.blue),
        ).maxOf { abs(it) }
        assertTrue("$name is $actual, $off steps from $expected", off <= tolerance)
    }

    @Test
    fun `every palette's almanac text reaches 4,5 to 1`() {
        Palettes.forEach { palette ->
            val tones = palette.almanac
            val ink = palette.colorScheme.onSurface
            val primary = palette.colorScheme.primary
            assertReadable(palette, "ink on the sheet", ink, tones.sheet)
            assertReadable(palette, "muted on the sheet", palette.muted, tones.sheet)
            assertReadable(palette, "primary on the sheet", primary, tones.sheet)
            assertReadable(palette, "the band's label", tones.onBand, tones.band)
            assertReadable(palette, "ink on the notebook", ink, tones.notebook)
            assertReadable(palette, "muted on the notebook", palette.muted, tones.notebook)
            assertReadable(palette, "primary on the notebook", primary, tones.notebook)
        }
    }

    @Test
    fun `the classic palette keeps the board's tones`() {
        val tones = DefaultPalette.almanac
        assertEquals(BrandDark, tones.band)
        assertNear("the band's label", Color(0xFFF4E3DD), tones.onBand)
        assertNear("the rings", Color(0xFFE9DCD6), tones.rings)
        assertNear("the torn edge", Color(0xFFF1E2DB), tones.sheetEdge)
        assertNear("the sheet", Color(0xFFF6E9E2), tones.sheet)
        assertNear("the page under the sheet", Color(0xFFEDDDD6), tones.pageFar)
        assertNear("the notebook", Color(0xFFFFFDF8), tones.notebook)
    }

    @Test
    fun `the dark palettes keep a dark sheet`() {
        Palettes.filter { it.isDark }.forEach { palette ->
            val sheet = palette.almanac.sheet
            assertTrue("${palette.id}: the sheet is not dark", luminance(sheet) < 0.1)
            assertTrue(
                "${palette.id}: the band does not stand out from the sheet",
                contrast(palette.almanac.band, sheet) >= 1.5,
            )
        }
    }
}
