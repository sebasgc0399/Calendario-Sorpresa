package com.calendariosorpresas.app.surprises.ideas

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** The pencil ideas list's rows in the UX audit batch (unit A4): a 48 dp target, each over its rule. */
class AuditDayIdeasTest {

    @Test
    fun `an idea row is 48 tall with its rule just under it`() {
        assertEquals(48.dp, IdeaRowHeight)
        assertEquals(IdeaRowHeight + 1.dp, IdeaRulePitch)
    }

    @Test
    fun `with no idea line on the paper nothing sits under the heading row`() {
        assertEquals(0.dp, ideasRowsGap(slots = 0))
        assertEquals(6.dp, ideasRowsGap(slots = 1))
        assertEquals(6.dp, ideasRowsGap(slots = IDEAS_PER_LIST))
    }
}
