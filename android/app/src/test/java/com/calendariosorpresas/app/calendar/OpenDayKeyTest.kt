package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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

    private val christmas = Calendar(
        id = "christmas-2026",
        title = "Navidad",
        occasion = "navidad",
        builderUid = "ana",
        recipientUid = "beto",
        targetDate = Instant.parse("2026-12-24T05:00:00Z"),
        timeZone = ZoneId.of("America/Bogota"),
        palette = null,
    )

    @Test
    fun `a passing error keeps the open day it showed, and loading finds nowhere to look`() {
        val key = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = true)
        val shown = listOf(LoadedCalendar(christmas, listOf(tenth)))

        // Loaded: the day is found among the shown calendars, as before.
        assertEquals(tenth, openDayCalendars(ready = shown, beforeError = null)?.let { findOpenDay(key, it) })
        // An error after that: the calendars shown before it still hold the day, so the dialog stays.
        assertEquals(tenth, openDayCalendars(ready = null, beforeError = shown)?.let { findOpenDay(key, it) })
        // What is loaded wins over what an error kept.
        assertNull(openDayCalendars(ready = emptyList(), beforeError = shown)?.let { findOpenDay(key, it) })
        // Loading, or an error with nothing shown before it: nowhere to look yet.
        assertNull(openDayCalendars(ready = null, beforeError = null))
    }

    @Test
    fun `a day that is gone, or a calendar that is not shown, finds nothing`() {
        val key = OpenDayKey(calendarId = "christmas-2026", dayId = "11", isBuilder = false)

        assertNull(findOpenDay(key, mapOf("christmas-2026" to listOf(tenth))))
        assertNull(findOpenDay(key.copy(calendarId = "other", dayId = "10"), mapOf("christmas-2026" to listOf(tenth))))
    }
}
