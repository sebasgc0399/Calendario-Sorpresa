package com.calendariosorpresas.app.ui.almanac

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.theme.AlmanacType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules of a notebook page (boards "Main" and Cuenta-Monto): one per line
 * of its 24-high text, so the text keeps its place on them at any font size
 * (window 2, X2: at 130 % the rules ran through the letters).
 */
class NotebookCardRulesTest {
    // The user's phone draws 3.75 px per dp.
    private val phone = Density(density = 3.75f, fontScale = 1f)

    @Test
    fun atTheDefaultFontSizeTheRulesSitWhereTheyDid() {
        val rules = phone.notebookCardRules(height = 600f)
        assertEquals(23 * 3.75f, rules[0], 0.01f)
        rules.zipWithNext { above, below -> assertEquals(24 * 3.75f, below - above, 0.01f) }
        assertTrue(rules.last() < 600f)
        assertTrue(rules.last() + 24 * 3.75f >= 600f)
    }

    @Test
    fun withALargerFontEachRuleStaysOneTextLineBelowTheLast() {
        val large = Density(density = 3.75f, fontScale = 1.3f)
        val rules = large.notebookCardRules(height = 1200f)
        val line = with(large) { AlmanacType.notebookLine.lineHeight.toPx() }
        assertTrue(rules.size > 2)
        rules.zipWithNext { above, below -> assertEquals(line, below - above, 0.01f) }
        // The first rule moves down with the first line's text, under the page's 12 of padding.
        assertEquals(with(large) { 12.dp.toPx() + 11.sp.toPx() }, rules[0], 0.01f)
    }
}
