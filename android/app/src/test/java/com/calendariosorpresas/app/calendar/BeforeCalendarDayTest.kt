package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * A calendar made in the middle of its month (phone pass 1): its days that
 * opened before it was made could never hold a surprise (the rules' mayFillDay)
 * and the midnight job never judges them (emptyDays' isDue). They read as days
 * left empty, with no X and no line saying anything is on its way.
 */
class BeforeCalendarDayTest {
    private val bogota = ZoneId.of("America/Bogota")

    // Made on the 8th at 15:00 in Bogotá: days 1 to 8 opened before it.
    private val made = LocalDate.of(2026, 12, 8).atTime(15, 0).atZone(bogota).toInstant()

    // 10:00 on the 13th: days 1 to 13 are open.
    private val now = LocalDate.of(2026, 12, 13).atTime(10, 0).atZone(bogota).toInstant()
    private val today = LocalDate.of(2026, 12, 13)

    private fun december(createdAt: Instant?) = Calendar(
        id = "dec",
        title = "dec",
        occasion = "test",
        builderUid = "builder",
        recipientUid = "recipient",
        targetDate = LocalDate.of(2026, 12, 24).atStartOfDay(bogota).toInstant(),
        timeZone = bogota,
        palette = null,
        createdAt = createdAt,
    )

    private val days = monthDays(december(made), emptyMap())

    private fun day(number: Int) = days[number - 1]

    @Test
    fun `a day that opened before its calendar was made is left empty and cost no X`() {
        assertEquals((1..8).toList(), days.filter { it.beforeCalendar }.map { it.number })
        assertTrue(day(8).leftEmpty)
        assertFalse(day(8).costAnX)
        assertFalse(day(9).leftEmpty)
    }

    @Test
    fun `without its creation time no day reads as before the calendar`() {
        assertTrue(monthDays(december(null), emptyMap()).none { it.beforeCalendar || it.leftEmpty })
    }

    @Test
    fun `a day the midnight job judged keeps its own mark and its X`() {
        val opens = opensAt(LocalDate.of(2026, 12, 8), bogota)
        val judged = opens.plusSeconds(86_460)
        val stored = mapOf(8 to StoredDay(id = "08", unlockAt = opens, emptyAt = judged))
        val eighth = monthDays(december(made), stored)[7]
        assertFalse(eighth.beforeCalendar)
        assertTrue(eighth.leftEmpty)
        assertTrue(eighth.costAnX)
    }

    @Test
    fun `on either grid it is a muted number with no X, spoken as left empty`() {
        val empty = DayLook(DayTone.MUTED, overlay = null, empty = true)
        assertEquals(empty, dayLook(day(5), isBuilder = false, now = now, today = today, special = false))
        assertEquals(empty, dayLook(day(5), isBuilder = true, now = now, today = today, special = false))
        assertEquals("Día 5, quedó vacío", dayDescription(day(5), occasion = null, locked = false, look = empty))
        // The first day after it was made is an opened day as before.
        assertEquals(DayLook(DayTone.INK), dayLook(day(9), isBuilder = false, now = now, today = today, special = false))
    }

    @Test
    fun `a debt never blocks it, since nothing there waits to be opened`() {
        assertFalse(gridBlocked(owesDebt = true, seen = emptySet(), day = day(5)))
        assertTrue(gridBlocked(owesDebt = true, seen = emptySet(), day = day(9)))
        assertFalse(debtBlocksDay(owesDebt = true, seen = false, leftEmpty = true))
        assertTrue(debtBlocksDay(owesDebt = true, seen = false, leftEmpty = false))
    }

    @Test
    fun `its fill is never read`() {
        val loaded = LoadedCalendar(december(made), days)
        val opened = setOf("05", "09")
        assertEquals(listOf("09"), fillDayIds(loaded, isBuilder = false, now = now, opened = opened))
        assertFalse("05" in fillDayIds(loaded, isBuilder = true, now = now, opened = null))
    }

    @Test
    fun `the album shows its uncrossed sheet without reading it, and says it was left empty`() {
        assertEquals(AlbumDayShows.Empty(mark = null), albumEmptyDay(day(5)))
        assertNull(albumEmptyDay(day(9)))
        assertEquals("5 de diciembre: quedó vacío", albumDayDescription(day(5), special = null, locked = false))
    }
}
