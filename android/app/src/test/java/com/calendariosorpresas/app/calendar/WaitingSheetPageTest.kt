package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.notifications.WaitingSurprise
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The calendar page with the waiting sheet in its own window (T5 D1). */
class WaitingSheetPageTest {
    @Test
    fun `the waiting sheet covers the page, so the pencil queue holds under it`() {
        // In its own window the sheet took the window's focus; in the page's window it must say so itself.
        assertTrue(pageCovered(album = false, day = false, sheet = true, windowFocused = true))
        assertTrue(pageCovered(album = true, day = false, sheet = false, windowFocused = true))
        assertTrue(pageCovered(album = false, day = true, sheet = false, windowFocused = true))
        // Another window over the page (the notification shade, a dialog) still holds it.
        assertTrue(pageCovered(album = false, day = false, sheet = false, windowFocused = false))
        assertFalse(pageCovered(album = false, day = false, sheet = false, windowFocused = true))
    }

    private val date = LocalDate.of(2026, 12, 9)
    private val waiting = WaitingSurprise(
        CalendarDay(dayId(9), 9, date, opensAt(date, ZoneId.of("America/Bogota"))),
        Surprise(type = SurpriseType.AUDIO, title = "", body = ""),
    )

    @Test
    fun `the found day open, from anywhere, puts the sheet away, and no other day does`() {
        // The grid, the sheet or a restore: the open day's key is the source of truth.
        val key = OpenDayKey("cal", dayId(9), isBuilder = false)
        assertTrue(opensFoundDay(key, sheetCalendarId = "cal", found = waiting))
        // No day open, another day, the builder's day, another calendar, or nothing found.
        assertFalse(opensFoundDay(null, sheetCalendarId = "cal", found = waiting))
        assertFalse(opensFoundDay(key.copy(dayId = dayId(8)), sheetCalendarId = "cal", found = waiting))
        assertFalse(opensFoundDay(key.copy(isBuilder = true), sheetCalendarId = "cal", found = waiting))
        assertFalse(opensFoundDay(key, sheetCalendarId = "other", found = waiting))
        assertFalse(opensFoundDay(key, sheetCalendarId = null, found = waiting))
        assertFalse(opensFoundDay(key, sheetCalendarId = "cal", found = null))
    }

    @Test
    fun `a day opened from the sheet knows its type from the sheet, before its own read`() {
        val key = OpenDayKey("cal", dayId(9), isBuilder = false)
        assertEquals(SurpriseType.AUDIO, sheetDayType(key, DaySource.SHEET, sheetCalendarId = "cal", found = waiting))
        // The found day opened from the grid, or brought back by a restore: the pad was not its open.
        assertNull(sheetDayType(key, DaySource.GRID, sheetCalendarId = "cal", found = waiting))
        assertNull(sheetDayType(key, DaySource.RESTORED, sheetCalendarId = "cal", found = waiting))
        // Another day, another calendar, or the builder's day: the sheet knows nothing of them.
        assertNull(sheetDayType(key.copy(dayId = dayId(8)), DaySource.SHEET, sheetCalendarId = "cal", found = waiting))
        assertNull(sheetDayType(key, DaySource.SHEET, sheetCalendarId = "other", found = waiting))
        assertNull(sheetDayType(key.copy(isBuilder = true), DaySource.SHEET, sheetCalendarId = "cal", found = waiting))
        assertNull(sheetDayType(key, DaySource.SHEET, sheetCalendarId = null, found = waiting))
        assertNull(sheetDayType(key, DaySource.SHEET, sheetCalendarId = "cal", found = null))
    }
}
