package com.calendariosorpresas.app.surprises.ideas

import androidx.compose.ui.unit.Density
import com.calendariosorpresas.app.ui.theme.NonLinear130
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * An idea's dash centres on the text's first line, like a bullet, however many
 * lines the reply takes (UX's eye review, A15): it sits in a slot one line tall.
 */
class IdeaDashTest {

    @Test
    fun atTheDefaultSizeTheDashSlotIsOneLineOfTheReply() {
        // 15 sp text on an 18 sp line, 2.8125 px per dp: 50.625 px, laid out as 51.
        val emulator = Density(density = 2.8125f, fontScale = 1f)
        assertEquals(51f, emulator.ideaFirstLinePx(), 0f)
    }

    @Test
    fun underTheNonlinearFontScaleTheSlotFollowsTheLine() {
        // 15 sp draws 19.5 dp at 130 %; the 18 sp line keeps its 1.2 ratio: 65.8 px, laid out as 66.
        val emulator = NonLinear130(density = 2.8125f)
        assertEquals(66f, emulator.ideaFirstLinePx(), 0f)
    }
}
