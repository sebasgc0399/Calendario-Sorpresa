package com.calendariosorpresas.app.ui.almanac

import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.unit.Density
import com.calendariosorpresas.app.ui.theme.NonLinear130
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules of a notebook page (boards "Main" and Cuenta-Monto): each one 2
 * under its line's baseline, as on a real notebook, at any font size. Window 2:
 * at 100 % the rules crossed the lowercase letters and read as a strikethrough;
 * at 130 % they ran through the text.
 */
class NotebookCardRulesTest {
    // The user's phone draws 3.75 px per dp; its 24 sp line is 90 px.
    private val phone = Density(density = 3.75f, fontScale = 1f)

    @Test
    fun atTheDefaultFontSizeEachRuleSitsTwoUnderItsLinesBaseline() {
        val baseline = 109
        val rules = phone.notebookCardRules(height = 600f, firstBaseline = baseline)
        // 2 dp is 7,5 px, rounded to 8; line N's baseline is N - 1 lines under the first's.
        assertEquals(baseline + 8f, rules[0], 0f)
        val last = rules.lastIndex
        assertEquals(baseline + last * 90f + 8f, rules[last], 0f)
        assertTrue(last >= 4)
    }

    @Test
    fun underTheNonlinearFontScaleEachRuleStaysTwoUnderItsLinesBaseline() {
        // The emulator at 130 %: its lines are 88 px; 2 dp is 5,625 px, rounded to 6.
        val emulator = NonLinear130(density = 2.8125f)
        val baseline = 81
        val rules = emulator.notebookCardRules(height = 1200f, firstBaseline = baseline)
        assertEquals(baseline + 6f, rules[0], 0f)
        val last = rules.lastIndex
        assertEquals(baseline + last * 88f + 6f, rules[last], 0f)
        assertTrue(last >= 4)
    }

    @Test
    fun theRulesUnderTheTextKeepTheirPitchToThePagesEnd() {
        val rules = phone.notebookCardRules(height = 600f, firstBaseline = 109)
        rules.zipWithNext { above, below -> assertEquals(90f, below - above, 0f) }
        assertTrue(rules.last() < 600f)
        assertTrue(rules.last() + 90f >= 600f)
    }

    @Test
    fun aPageWithoutTextHasNoRules() {
        assertTrue(phone.notebookCardRules(height = 600f, firstBaseline = AlignmentLine.Unspecified).isEmpty())
    }
}
