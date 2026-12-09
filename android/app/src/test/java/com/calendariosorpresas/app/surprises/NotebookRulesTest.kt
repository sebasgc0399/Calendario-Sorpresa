package com.calendariosorpresas.app.surprises

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules of the message field's notebook (board Armar-Mensaje): one under each line of text. */
class NotebookRulesTest {
    // The user's phone draws 3.75 px per dp.
    private val phone = Density(density = 3.75f, fontScale = 1f)

    @Test
    fun atTheDefaultFontSizeTheRulesSitWhereTheBoardPutsThem() {
        val rules = phone.notebookRules(paperHeight = 600f)
        assertEquals(33 * 3.75f, rules[0], 0.01f)
        rules.zipWithNext { above, below -> assertEquals(28 * 3.75f, below - above, 0.01f) }
    }

    @Test
    fun withALargerFontEachRuleStaysOneTextLineBelowTheLast() {
        val large = Density(density = 3.75f, fontScale = 1.3f)
        val rules = large.notebookRules(paperHeight = 1200f)
        val line = with(large) { NotebookLine.toPx() }
        assertTrue(rules.size > 2)
        rules.zipWithNext { above, below -> assertEquals(line, below - above, 0.01f) }
        // The first rule moves down with the first line's text, under the field's 12 of padding.
        assertEquals(with(large) { 12.dp.toPx() + 21.sp.toPx() }, rules[0], 0.01f)
    }

    @Test
    fun noRuleFallsInThePapersLastFour() {
        val rules = phone.notebookRules(paperHeight = 600f)
        val end = 600f - 4 * 3.75f
        assertTrue(rules.last() < end)
        assertTrue(rules.last() + 28 * 3.75f >= end)
    }
}
