package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** The open day survives a configuration change as its ids, and is found again among the loaded days. */
class OpenDayKeyTest {

    private val tenth = CalendarDay(
        id = "10",
        number = 10,
        date = LocalDate.of(2026, 12, 10),
        unlockAt = Instant.parse("2026-12-10T05:00:00Z"),
    )

    @Test
    fun `a key survives its saved form`() {
        val builder = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = true)
        val recipient = builder.copy(isBuilder = false)

        assertEquals(builder, decodeOpenDay(encodeOpenDay(builder)))
        assertEquals(recipient, decodeOpenDay(encodeOpenDay(recipient)))
    }

    @Test
    fun `a malformed saved form reads as no open day`() {
        assertNull(decodeOpenDay(""))
        assertNull(decodeOpenDay("christmas-2026/10"))
        assertNull(decodeOpenDay("christmas-2026/10/X"))
    }

    @Test
    fun `the day is found by its calendar and its id`() {
        val key = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = false)

        assertEquals(tenth, findOpenDay(key, mapOf("christmas-2026" to listOf(tenth))))
    }

    @Test
    fun `a day that is gone, or a calendar that is not shown, finds nothing`() {
        val key = OpenDayKey(calendarId = "christmas-2026", dayId = "11", isBuilder = false)

        assertNull(findOpenDay(key, mapOf("christmas-2026" to listOf(tenth))))
        assertNull(findOpenDay(key.copy(calendarId = "other", dayId = "10"), mapOf("christmas-2026" to listOf(tenth))))
    }
}
