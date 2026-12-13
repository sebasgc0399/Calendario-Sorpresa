package com.calendariosorpresas.app.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** S6's type scale on Material's roles, with the roles outside it pointed at their nearest style. */
class TypeScaleTest {

    private val type = AlmanacTypography

    private fun assertStyle(name: String, family: FontFamily, weight: FontWeight, size: Int, line: Int, style: TextStyle) {
        assertEquals("$name's font", family, style.fontFamily)
        assertEquals("$name's weight", weight, style.fontWeight)
        assertEquals("$name's size", size.sp, style.fontSize)
        assertEquals("$name's line", line.sp, style.lineHeight)
    }

    @Test
    fun `display is Alfa 36 on 40, as displaySmall`() {
        assertStyle("display", AlfaSlabOne, FontWeight.Normal, 36, 40, type.displaySmall)
    }

    @Test
    fun `title is Alfa 24 on 28, as headlineSmall`() {
        assertStyle("title", AlfaSlabOne, FontWeight.Normal, 24, 28, type.headlineSmall)
    }

    @Test
    fun `button is Alfa 18 on 22, as titleMedium`() {
        assertStyle("button", AlfaSlabOne, FontWeight.Normal, 18, 22, type.titleMedium)
    }

    @Test
    fun `body is Roboto 15 on 22, as bodyLarge`() {
        assertStyle("body", Roboto, FontWeight.Normal, 15, 22, type.bodyLarge)
    }

    @Test
    fun `bodyStrong is Roboto Medium 15 on 20, as labelLarge and titleSmall`() {
        assertStyle("bodyStrong", Roboto, FontWeight.Medium, 15, 20, type.labelLarge)
        assertEquals(type.labelLarge, type.titleSmall)
    }

    @Test
    fun `small is Roboto 13 on 18, as bodySmall`() {
        assertStyle("small", Roboto, FontWeight.Normal, 13, 18, type.bodySmall)
    }

    @Test
    fun `overline is Roboto Medium 11 tracked a quarter em, as labelSmall`() {
        val overline = type.labelSmall
        assertEquals(Roboto, overline.fontFamily)
        assertEquals(FontWeight.Medium, overline.fontWeight)
        assertEquals(11.sp, overline.fontSize)
        assertEquals(0.25.em, overline.letterSpacing)
    }

    @Test
    fun `the roles outside the scale point at their nearest style`() {
        assertEquals("displayMedium", type.displaySmall, type.displayMedium)
        assertEquals("headlineLarge (32)", type.displaySmall, type.headlineLarge)
        assertEquals("headlineMedium (28)", type.headlineSmall, type.headlineMedium)
        assertEquals("titleLarge (21)", type.headlineSmall, type.titleLarge)
        assertEquals("bodyMedium (14)", type.bodyLarge, type.bodyMedium)
        assertEquals("labelMedium (12)", type.bodySmall, type.labelMedium)
    }

    @Test
    fun `displayLarge stays the drawings' Alfa number, the countdown's 84`() {
        val number = type.displayLarge
        assertEquals(AlfaSlabOne, number.fontFamily)
        assertEquals(84.sp, number.fontSize)
        assertEquals((84 * 0.92f).sp, number.lineHeight)
    }

    @Test
    fun `the display shrinks to 24, its line shrinking with it`() {
        assertEquals(24.sp, DisplayMinSize)
        assertEquals((40f / 36f).em, AppType.display.lineInEm().lineHeight)
    }

    @Test
    fun `the notebook's lines carry body on a 24 line`() {
        val line = AlmanacType.notebookLine
        assertSame(Roboto, line.fontFamily)
        assertEquals(15.sp, line.fontSize)
        assertEquals(24.sp, line.lineHeight)
    }
}
