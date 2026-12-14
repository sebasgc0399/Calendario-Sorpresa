package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CountdownSheetTest {

    private val christmas = LocalDate.of(2026, 12, 24)

    @Test
    fun `days ahead split into the lead, the number and the rest, as on the board`() {
        assertEquals(
            CountdownSheet(
                lead = "Faltan",
                number = 15,
                rest = "días para\nNavidad",
                date = "Jueves 24 de diciembre",
                year = 2026,
                spoken = "Faltan 15 días para Navidad, jueves 24 de diciembre",
            ),
            countdownSheet(LocalDate.of(2026, 12, 9), christmas, "Navidad"),
        )
    }

    @Test
    fun `one day ahead is singular`() {
        val sheet = countdownSheet(LocalDate.of(2026, 12, 23), christmas, "Navidad")!!
        assertEquals("Falta", sheet.lead)
        assertEquals(1L, sheet.number)
        assertEquals("día para\nNavidad", sheet.rest)
        assertEquals("Falta 1 día para Navidad, jueves 24 de diciembre", sheet.spoken)
    }

    @Test
    fun `the day itself has no number`() {
        assertEquals(
            CountdownSheet(
                lead = null,
                number = null,
                rest = "¡Hoy es Navidad!",
                date = "Jueves 24 de diciembre",
                year = 2026,
                spoken = "¡Hoy es Navidad!, jueves 24 de diciembre",
            ),
            countdownSheet(christmas, christmas, "Navidad"),
        )
    }

    @Test
    fun `a passed date has no sheet`() {
        assertNull(countdownSheet(LocalDate.of(2026, 12, 25), christmas, "Navidad"))
    }

    private val christmasCalendar = Calendar(
        id = "cal-1",
        title = "Navidad",
        occasion = "christmas",
        builderUid = "luis",
        recipientUid = "ana",
        targetDate = Instant.parse("2026-12-24T05:00:00Z"),
        timeZone = ZoneId.of("America/Bogota"),
        palette = null,
    )

    @Test
    fun `the days left count whole days in the calendar's zone`() {
        // 23:30 on the 8th in Bogotá, already the 9th in UTC.
        assertEquals(16L, daysLeft(christmasCalendar, Instant.parse("2026-12-09T04:30:00Z")))
        assertEquals(15L, daysLeft(christmasCalendar, Instant.parse("2026-12-09T15:00:00Z")))
    }

    @Test
    fun `the sheet the ritual tears off reads the count it had`() {
        val torn = countdownSheetAt(christmasCalendar, daysLeft = 16, CoupleDates.NONE)!!
        assertEquals(16L, torn.number)
        assertEquals("Faltan", torn.lead)
        assertEquals("días para\nNavidad", torn.rest)
        assertEquals("Jueves 24 de diciembre", torn.date)
        assertEquals(
            countdownSheet(christmasCalendar, Instant.parse("2026-12-09T15:00:00Z"), CoupleDates.NONE),
            countdownSheetAt(christmasCalendar, daysLeft = 15, CoupleDates.NONE),
        )
    }

    @Test
    fun `the band's year is the target's year`() {
        val valentines = LocalDate.of(2027, 2, 14)
        val sheet = countdownSheet(LocalDate.of(2026, 12, 31), valentines, "San Valentín")!!
        assertEquals(2027, sheet.year)
        assertEquals("días para\nSan Valentín", sheet.rest)
        assertEquals("Domingo 14 de febrero", sheet.date)
    }
}
