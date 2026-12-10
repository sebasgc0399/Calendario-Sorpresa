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
    fun atTheDefaultFontSizeTheTextStartsWhereItDid() {
        // labelMedium's 18 sp line on the phone: 67.5 px, laid out as 68.
        assertEquals(34, labelHalf(68))
        // A ruled field: 12 under the paper's top; one line: 14, where 52 centered its 24.
        assertEquals(with(phone) { 12.dp.roundToPx() }, phone.notebookTextTop(labelHeight = 68, ruled = true))
        assertEquals(53, phone.notebookTextTop(labelHeight = 68, ruled = false))
    }

    @Test
    fun withALargerFontTheTextStartsBelowTheLabelsLowerHalf() {
        // At 200 % the label's line is about twice as tall: its lower half reaches further into the paper.
        val tall = 135
        val half = labelHalf(tall)
        assertEquals(68, half)
        val ruledGap = phone.notebookTextTop(labelHeight = tall, ruled = true) - half
        val lineGap = phone.notebookTextTop(labelHeight = tall, ruled = false) - half
        // The same gap under the label as at 100 %.
        assertEquals(phone.notebookTextTop(68, ruled = true) - labelHalf(68), ruledGap)
        assertEquals(phone.notebookTextTop(68, ruled = false) - labelHalf(68), lineGap)
        assertTrue(ruledGap > 0 && lineGap > 0)
    }

    @Test
    fun noRuleFallsInThePapersLastFour() {
        val rules = phone.notebookRules(paperHeight = 600f)
        val end = 600f - 4 * 3.75f
        assertTrue(rules.last() < end)
        assertTrue(rules.last() + 28 * 3.75f >= end)
    }
}
