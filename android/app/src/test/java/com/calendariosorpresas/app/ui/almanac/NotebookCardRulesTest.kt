package com.calendariosorpresas.app.ui.almanac

import androidx.compose.ui.unit.Density
import com.calendariosorpresas.app.ui.theme.NonLinear130
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules of a notebook page (boards "Main", Cuenta-Monto and «Las X»): each
 * one 2 under its own line's baseline, as on a real notebook, at any font size.
 * Window 2: at 100 % the rules crossed the lowercase letters and read as a
 * strikethrough; at 130 % they ran through the text; on «Las X», whose rows mix
 * styles, one rule placed by a fixed pitch crossed «Tu pareja 0».
 */
class NotebookCardRulesTest {
    // The user's phone draws 3.75 px per dp; its 24 sp line is 90 px, and 2 dp is 7,5 px, rounded to 8.
    private val phone = Density(density = 3.75f, fontScale = 1f)

    @Test
    fun atTheDefaultFontSizeEachRuleSitsTwoUnderItsLinesBaseline() {
        // One block of five lines, as the ledger page's paragraph.
        val first = 109
        val rules = phone.notebookCardRules(height = 600f, blocks = listOf(NotebookBlock(first, first + 4 * 90)))
        (0..4).forEach { line -> assertEquals(first + line * 90f + 8f, rules[line], 0f) }
    }

    @Test
    fun underTheNonlinearFontScaleEachRuleStaysTwoUnderItsLinesBaseline() {
        // The emulator at 130 %: its lines are 88 px; 2 dp is 5,625 px, rounded to 6.
        val emulator = NonLinear130(density = 2.8125f)
        val first = 81
        val rules = emulator.notebookCardRules(height = 1200f, blocks = listOf(NotebookBlock(first, first + 5 * 88)))
        (0..5).forEach { line -> assertEquals(first + line * 88f + 6f, rules[line], 0f) }
    }

    @Test
    fun rowsTallerThanALineStillHaveTheirRuleUnderTheirOwnBaseline() {
        // «Las X»: the label, two count rows a little taller than a line (their texts align by baseline), the rule.
        val baselines = listOf(60, 152, 246, 336)
        val rules = phone.notebookCardRules(height = 380f, blocks = baselines.map { NotebookBlock(it, it) })
        assertEquals(baselines.map { it + 8f }, rules)
    }

    @Test
    fun aRowWhoseTextsSitOnDifferentBaselinesGetsItsRuleUnderTheLowest() {
        val rules = phone.notebookCardRules(height = 200f, blocks = listOf(NotebookBlock(150, 153)))
        assertEquals(161f, rules[0], 0f)
    }

    @Test
    fun aGapBetweenBlocksAndThePageUnderTheTextKeepTheirRulesOneLineApart() {
        val rules = phone.notebookCardRules(height = 600f, blocks = listOf(NotebookBlock(100, 100), NotebookBlock(370, 370)))
        assertEquals(listOf(108f, 198f, 288f, 378f, 468f, 558f), rules)
    }

    @Test
    fun aPageWithoutTextHasNoRules() {
        assertTrue(phone.notebookCardRules(height = 600f, blocks = emptyList()).isEmpty())
    }
}
