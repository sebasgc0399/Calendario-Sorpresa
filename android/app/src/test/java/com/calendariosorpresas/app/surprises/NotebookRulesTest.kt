package com.calendariosorpresas.app.surprises

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.almanac.NotebookBlock
import com.calendariosorpresas.app.ui.theme.AppType
import com.calendariosorpresas.app.ui.theme.NonLinear130
import com.calendariosorpresas.app.ui.theme.textLinePx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules of the message field's notebook (board Armar-Mensaje): each one 2
 * under its line's baseline, as on the notebook page ([NotebookCardRulesTest]).
 */
class NotebookRulesTest {
    // The user's phone draws 3.75 px per dp.
    private val phone = Density(density = 3.75f, fontScale = 1f)

    @Test
    fun atTheDefaultFontSizeEachRuleSitsTwoUnderItsLinesBaseline() {
        // The phone's 28 sp line is 105 px; 2 dp is 7,5 px, rounded to 8.
        val baseline = 117
        val rules = phone.notebookRules(paperHeight = 900f, text = NotebookBlock(baseline, baseline))
        assertEquals(baseline + 8f, rules[0], 0f)
        val last = rules.lastIndex
        assertEquals(baseline + last * 105f + 8f, rules[last], 0f)
        assertTrue(last >= 4)
    }

    @Test
    fun aMessageOfSeveralLinesHasARuleUnderEachLineThenEmptyRulesBelow() {
        val rules = phone.notebookRules(paperHeight = 900f, text = NotebookBlock(117, 117 + 2 * 105))
        assertEquals(listOf(125f, 230f, 335f, 440f, 545f, 650f, 755f, 860f), rules)
    }

    @Test
    fun withALargerFontEachRuleStaysOneTextLineBelowTheLast() {
        val large = Density(density = 3.75f, fontScale = 1.3f)
        val rules = large.notebookRules(paperHeight = 1200f, text = NotebookBlock(140, 140))
        val line = large.textLinePx(AppType.body.copy(lineHeight = NotebookLine))
        assertTrue(rules.size > 2)
        rules.zipWithNext { above, below -> assertEquals(line, below - above, 0f) }
        assertEquals(148f, rules[0], 0f)
    }

    @Test
    fun underTheNonlinearFontScaleEachRuleStaysTwoUnderItsLinesBaseline() {
        // On the emulator at 130 %, 15 sp text draws 19,5 dp: its 28 sp lines keep their ratio, 102,4 px laid out as 103.
        // 2 dp is 5,625 px, rounded to 6.
        val emulator = NonLinear130(density = 2.8125f)
        val baseline = 95
        val rules = emulator.notebookRules(paperHeight = 1200f, text = NotebookBlock(baseline, baseline))
        assertEquals(baseline + 6f, rules[0], 0f)
        val last = rules.lastIndex
        assertEquals(baseline + last * 103f + 6f, rules[last], 0f)
        assertTrue(last >= 4)
    }

    @Test
    fun aFieldNotLaidOutYetHasNoRules() {
        assertTrue(phone.notebookRules(paperHeight = 600f, text = null).isEmpty())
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
        val rules = phone.notebookRules(paperHeight = 600f, text = NotebookBlock(117, 117))
        val end = 600f - 4 * 3.75f
        assertTrue(rules.last() < end)
        assertTrue(rules.last() + 105f >= end)
    }
}
