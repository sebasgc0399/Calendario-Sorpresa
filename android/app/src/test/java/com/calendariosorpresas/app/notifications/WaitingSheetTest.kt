package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.dayId
import com.calendariosorpresas.app.calendar.opensAt
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The waiting sheet in the calendar's window (board Abrir-Aviso, sorpresa SPEC): when it is up, and how it goes away. */
class WaitingSheetTest {
    private val date = LocalDate.of(2026, 12, 9)
    private val waiting = WaitingSurprise(
        CalendarDay(dayId(9), 9, date, opensAt(date, ZoneId.of("America/Bogota"))),
        Surprise(type = SurpriseType.MESSAGE, title = "", body = "Te quiero"),
    )

    @Test
    fun `the sheet is up once found, after the ritual, while no day covers the page and until it is put away`() {
        assertEquals(waiting, waitingSheetDue(waiting, dismissed = false, ritualEnded = true, dayCovers = false))
        // Nothing found yet, or nothing waiting.
        assertNull(waitingSheetDue(null, dismissed = false, ritualEnded = true, dayCovers = false))
        // «Más tarde», the scrim, back, a drag, or the day opened from it.
        assertNull(waitingSheetDue(waiting, dismissed = true, ritualEnded = true, dayCovers = false))
        // Decision 1, variant A: it waits for the daily ritual, even when the search ends first.
        assertNull(waitingSheetDue(waiting, dismissed = false, ritualEnded = false, dayCovers = false))
        // A day over the page (a restored one, or opening and leaving): the sheet would draw over it.
        assertNull(waitingSheetDue(waiting, dismissed = false, ritualEnded = true, dayCovers = true))
    }

    @Test
    fun `the pad says the weekday in capitals, as the board does`() {
        assertEquals("MIÉRCOLES", padWeekday(date))
        assertEquals("SÁBADO", padWeekday(LocalDate.of(2026, 12, 12)))
    }

    @Test
    fun `the sentence names the day and the calendar, or «tu calendario» without a title`() {
        assertEquals("El día 9 de «Navidad 2026» ya se abrió y te está esperando.", waitingSentence(9, "Navidad 2026"))
        assertEquals("El día 9 de «tu calendario» ya se abrió y te está esperando.", waitingSentence(9, "  "))
    }
}
