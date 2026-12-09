package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** The calendar page around the grid: its tabs, the countdown while owing, and the debt's tint. */
class CalendarPageTest {
    private val zone = ZoneId.of("America/Bogota")
    private val emptied = Instant.parse("2026-12-08T05:00:00Z")

    private fun day(number: Int, emptyAt: Instant? = null): CalendarDay {
        val date = LocalDate.of(2026, 12, number)
        return CalendarDay(dayId(number), number, date, opensAt(date, zone), emptyAt)
    }

    private val sheet = countdownSheet(LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 24), "Navidad")!!

    @Test
    fun `the tabs follow the boards, «El que abro» first`() {
        assertEquals(listOf(Role.RECIPIENT to "El que abro", Role.BUILDER to "El que armo"), roleLabels)
    }

    @Test
    fun `while the person owes, only the countdown's sheet goes`() {
        val hint = "Tú lo armas: ves todos los días"
        assertEquals(InfoContent(sheet, null), calendarInfo(sheet, isBuilder = false, owesDebt = false))
        assertEquals(InfoContent(null, null), calendarInfo(sheet, isBuilder = false, owesDebt = true))
        assertEquals(InfoContent(sheet, hint), calendarInfo(sheet, isBuilder = true, owesDebt = false))
        assertEquals(InfoContent(null, hint), calendarInfo(sheet, isBuilder = true, owesDebt = true))
        assertEquals(InfoContent(null, null), calendarInfo(null, isBuilder = false, owesDebt = false))
    }

    @Test
    fun `no day reads as blocked until the seen days are in`() {
        assertFalse(gridBlocked(owesDebt = true, seen = null, day = day(8)))
        assertTrue(gridBlocked(owesDebt = true, seen = emptySet(), day = day(8)))
    }

    @Test
    fun `a seen day, an empty day and a day with no debt are never blocked`() {
        assertFalse(gridBlocked(owesDebt = true, seen = setOf("08"), day = day(8)))
        assertFalse(gridBlocked(owesDebt = true, seen = emptySet(), day = day(7, emptyAt = emptied)))
        assertFalse(gridBlocked(owesDebt = false, seen = emptySet(), day = day(8)))
    }

    @Test
    fun `after a role switch the other calendar's seen days read as not loaded`() {
        val loaded = SeenDays("cal-a", setOf("08"))
        assertEquals(setOf("08"), seenDaysFor(loaded, "cal-a"))
        assertNull(seenDaysFor(loaded, "cal-b"))
        assertNull(seenDaysFor(null, "cal-a"))
        assertNull(seenDaysFor(loaded, null))
    }

    @Test
    fun `today's week in the grid, Monday first`() {
        // December 2026 starts on a Tuesday.
        val december = YearMonth.of(2026, 12)
        assertEquals(1, todayRow(december, LocalDate.of(2026, 12, 1)))
        assertEquals(1, todayRow(december, LocalDate.of(2026, 12, 6)))
        assertEquals(2, todayRow(december, LocalDate.of(2026, 12, 9)))
        assertEquals(5, todayRow(december, LocalDate.of(2026, 12, 31)))
        assertNull(todayRow(december, LocalDate.of(2027, 1, 1)))
    }
}
