package com.calendariosorpresas.app.auth

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** The login screen's tear-off page prints today's date (the user, front D L12: «la fecha de hoy»). */
class LoginPageTest {
    @Test
    fun thePagePrintsTheBoardsDateInCapitals() {
        assertEquals(PageDate("DICIEMBRE", "24", "JUEVES"), pageDate(LocalDate.of(2026, 12, 24)))
    }

    @Test
    fun thePageKeepsTheAccentsOfItsMonthAndWeekday() {
        assertEquals(PageDate("DICIEMBRE", "9", "MIÉRCOLES"), pageDate(LocalDate.of(2026, 12, 9)))
        assertEquals(PageDate("FEBRERO", "6", "SÁBADO"), pageDate(LocalDate.of(2027, 2, 6)))
    }
}
