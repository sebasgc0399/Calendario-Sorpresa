package com.calendariosorpresas.app.surprises

import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.PrimaryState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The day's controls in the UX audit batch (K1–K12, unit A4): «¡Girar!» while
 * the wheel turns, and the deadline picker's rows.
 */
class AuditDayControlsTest {
    @Test
    fun `Girar is a Primary that reads Girando while the wheel turns`() {
        assertEquals(PrimaryState.READY, spinButtonState(ready = true))
        assertEquals("¡Girar!", spinLabel(ready = true))
        assertEquals(PrimaryState.BUSY, spinButtonState(ready = false))
        assertEquals("Girando…", spinLabel(ready = false))
    }

    @Test
    fun `the deadline picker's day rows are 48 tall`() {
        assertEquals(48.dp, DeadlineDayRow)
    }
}
