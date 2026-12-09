package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * The deadline picker (board Armar-Vale) offers only the dates from the
 * surprise's day to its month's last day: the month closes everything
 * (answer 61).
 */
class DeadlineFieldTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val dec11 = LocalDate.of(2026, 12, 11)

    @Test
    fun theFirstSelectableDateIsTheDayAndTheLastIsItsMonthsLastDay() {
        val days = deadlineDays(dec11)
        assertEquals(dec11, days.start)
        assertEquals(LocalDate.of(2026, 12, 31), days.endInclusive)
        assertEquals(LocalDate.of(2028, 2, 29), deadlineDays(LocalDate.of(2028, 2, 3)).endInclusive)
    }

    @Test
    fun theDayBeforeAndTheNextMonthAreNotOffered() {
        val days = deadlineDays(dec11)
        assertFalse(LocalDate.of(2026, 12, 10) in days)
        assertFalse(LocalDate.of(2027, 1, 1) in days)
        assertTrue(LocalDate.of(2026, 12, 20) in days)
    }

    @Test
    fun theMonthGridStartsOnMondayWithBlanksBeforeTheFirst() {
        // December 2026 starts on a Tuesday.
        val cells = deadlineMonthCells(dec11)
        assertEquals(1 + 31, cells.size)
        assertNull(cells[0])
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertEquals(LocalDate.of(2026, 12, 31), cells.last())
        // February 2027 starts on a Monday: no blank.
        assertEquals(LocalDate.of(2027, 2, 1), deadlineMonthCells(LocalDate.of(2027, 2, 14)).first())
    }

    @Test
    fun thePickerOpensOnTheSavedDateOnlyWhenItIsOffered() {
        val saved = deadlineFor(LocalDate.of(2026, 12, 20), bogota)
        assertEquals(LocalDate.of(2026, 12, 20), initialDeadlineDay(saved, dec11, bogota))
        assertNull(initialDeadlineDay(deadlineFor(LocalDate.of(2027, 1, 31), bogota), dec11, bogota))
        assertNull(initialDeadlineDay(null, dec11, bogota))
    }

    @Test
    fun aDayOfThePickerIsSpokenWithItsWeekday() {
        assertEquals("domingo 20 de diciembre", deadlineDayName(LocalDate.of(2026, 12, 20)))
        assertEquals("viernes 11 de diciembre", deadlineDayName(dec11))
    }
}
