package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OpenedDaysTest {

    private val day = LocalDate.of(2026, 12, 9)

    @Test
    fun `the flags' ids name the flag, the calendar and the date`() {
        assertEquals("abierto/cal-1/2026-12-09", OpenedDayIds.opened("cal-1", day))
        assertEquals("aviso/cal-1/2026-12-09", OpenedDayIds.aviso("cal-1", day))
    }

    @Test
    fun `a day's first open is news once, so its CONFIRM fires once`() {
        val days = OpenedDays(MemoryPreferences())
        assertFalse(days.isOpened("ana", "cal-1", day))
        assertTrue(days.markOpened("ana", "cal-1", day))
        assertTrue(days.isOpened("ana", "cal-1", day))
        assertFalse(days.markOpened("ana", "cal-1", day))
    }

    @Test
    fun `a day opened by one person is still new for the other`() {
        val days = OpenedDays(MemoryPreferences())
        days.markOpened("ana", "cal-1", day)
        assertFalse(days.isOpened("luis", "cal-1", day))
        assertTrue(days.markOpened("luis", "cal-1", day))
    }

    @Test
    fun `the two calendars of a month share dates but not their flags`() {
        val days = OpenedDays(MemoryPreferences())
        days.markOpened("ana", "cal-1", day)
        days.markAvisoSeen("ana", "cal-1", day)
        assertFalse(days.isOpened("ana", "cal-2", day))
        assertFalse(days.isAvisoSeen("ana", "cal-2", day))
    }

    @Test
    fun `the sheet's seen flag is set once and is not the day's first open`() {
        val days = OpenedDays(MemoryPreferences())
        assertFalse(days.isAvisoSeen("ana", "cal-1", day))
        assertTrue(days.markAvisoSeen("ana", "cal-1", day))
        assertFalse(days.markAvisoSeen("ana", "cal-1", day))
        assertTrue(days.isAvisoSeen("ana", "cal-1", day))
        // The peel was seen; the day was not opened yet, so its first landing still confirms.
        assertFalse(days.isOpened("ana", "cal-1", day))
        days.markOpened("ana", "cal-1", day.minusDays(1))
        assertFalse(days.isAvisoSeen("ana", "cal-1", day.minusDays(1)))
    }

    @Test
    fun `marking leaves the set the preferences handed out untouched`() {
        val preferences = MemoryPreferences()
        val days = OpenedDays(preferences)
        days.markOpened("ana", "cal-1", day)
        val stored = preferences.getStringSet("opened_days_ana", null)!!
        days.markAvisoSeen("ana", "cal-1", day)
        assertEquals(setOf("abierto/cal-1/2026-12-09"), stored)
    }

    @Test
    fun `pruning the pencil marks never reaches the opened days`() {
        // Even sharing one preferences file, the pencil store's pruning keeps to its own key.
        val preferences = MemoryPreferences()
        val days = OpenedDays(preferences)
        val pencil = PencilSeen(preferences)
        days.markOpened("ana", "cal-1", day)
        days.markAvisoSeen("ana", "cal-1", day)
        pencil.markSeen("ana", MarkIds.debt(day))
        pencil.prune("ana") { false }
        assertTrue(days.isOpened("ana", "cal-1", day))
        assertTrue(days.isAvisoSeen("ana", "cal-1", day))
    }

    @Test
    fun `the flags live in their own preferences file, not the pencil store's`() {
        assertEquals("opened_days", OpenedDays.FILE)
    }
}
