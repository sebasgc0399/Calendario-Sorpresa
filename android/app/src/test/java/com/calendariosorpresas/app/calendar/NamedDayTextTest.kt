package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId

/**
 * A day that is one of the couple's own dates is spoken and titled by the name
 * the couple gave it (answer 102), on the grid and in the album; with no name
 * it is «Aniversario», and the other special days keep their occasion's title.
 */
class NamedDayTextTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val jul9 = MonthDay.of(7, 9)
    private val dec4 = MonthDay.of(12, 4)
    private val dates = CoupleDates(
        anniversaries = listOf(jul9, dec4),
        anniversaryNames = mapOf(jul9 to "El día que nos conocimos"),
    )

    private fun day(date: LocalDate) = CalendarDay(
        id = dayId(date.dayOfMonth),
        number = date.dayOfMonth,
        date = date,
        unlockAt = date.atStartOfDay(bogota).toInstant(),
    )

    private val metUs = day(LocalDate.of(2027, 7, 9))

    @Test
    fun `the grid speaks a named date by its name`() {
        assertEquals(
            "Día 9, El día que nos conocimos, cerrado",
            dayDescription(metUs, specialDayOn(metUs.date, dates), locked = true, look = DayLook(DayTone.ACCENT, outlined = true, lock = true)),
        )
        val unnamed = day(LocalDate.of(2026, 12, 4))
        assertEquals("Día 4, Aniversario", dayDescription(unnamed, specialDayOn(unnamed.date, dates), locked = false, look = DayLook(DayTone.ACCENT)))
    }

    @Test
    fun `the album speaks a named date by its name`() {
        assertEquals(
            "9 de julio, El día que nos conocimos, abierto: un mensaje",
            albumDayDescription(metUs, specialDayOn(metUs.date, dates), locked = false, type = SurpriseType.MESSAGE),
        )
    }

    @Test
    fun `the album's day is titled with its special day's name`() {
        assertEquals("Día 9 · El día que nos conocimos", albumDayTitle(metUs, specialDayOn(metUs.date, dates)))
        val unnamed = day(LocalDate.of(2026, 12, 4))
        assertEquals("Día 4 · Aniversario", albumDayTitle(unnamed, specialDayOn(unnamed.date, dates)))
        val christmas = day(LocalDate.of(2026, 12, 24))
        assertEquals("Día 24 · Navidad", albumDayTitle(christmas, specialDayOn(christmas.date, dates)))
        val plain = day(LocalDate.of(2026, 12, 7))
        assertEquals("Día 7", albumDayTitle(plain, specialDayOn(plain.date, dates)))
    }

    @Test
    fun `a title that wraps breaks after «·», so the name starts its own line whole (UX 1-1-0 item i)`() {
        val metUs = day(LocalDate.of(2026, 7, 9))
        assertEquals("Día 9 ·\nEl día que nos conocimos", albumDayTitle(metUs, specialDayOn(metUs.date, dates), breakAfterDot = true))
        // A day with no special day has no «·» to break after.
        val plain = day(LocalDate.of(2026, 12, 7))
        assertEquals("Día 7", albumDayTitle(plain, specialDayOn(plain.date, dates), breakAfterDot = true))
        // It breaks only when the one-line title takes more than one line.
        assertTrue(albumTitleBreaksAfterDot(oneLineCount = 2, hasName = true))
        assertFalse(albumTitleBreaksAfterDot(oneLineCount = 1, hasName = true))
        assertFalse(albumTitleBreaksAfterDot(oneLineCount = 2, hasName = false))
    }
}
