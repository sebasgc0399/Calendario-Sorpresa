package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The mark of a day in the grid (boards Main, Cal-Armo and Cal-Deuda): a
 * number in ink once opened, in primary with the pencil circle today, muted
 * under the pencil X when left empty, outlined with a lock while closed.
 */
class DayLookTest {
    private val zone = ZoneId.of("America/Bogota")
    private val today = LocalDate.of(2026, 12, 9)

    // 10:00 in Bogotá on the 9th: days 1 to 9 are open.
    private val now = Instant.parse("2026-12-09T15:00:00Z")
    private val emptied = Instant.parse("2026-12-08T05:00:00Z")

    private fun day(number: Int, emptyAt: Instant? = null, grace: Boolean = false): CalendarDay {
        val date = LocalDate.of(2026, 12, number)
        return CalendarDay(dayId(number), number, date, opensAt(date, zone), emptyAt, grace)
    }

    // A grace month's mark rides on the day itself (CalendarDay.grace), as the grid reads it.
    private fun look(
        number: Int,
        isBuilder: Boolean = false,
        special: Boolean = false,
        blocked: Boolean = false,
        grace: Boolean = false,
        emptyAt: Instant? = null,
    ) = dayLook(day(number, emptyAt, grace), isBuilder, now, today, special, blocked)

    @Test
    fun `a day not open yet is an outlined number with a lock, gold on a special day`() {
        assertEquals(DayLook(DayTone.MUTED, outlined = true, lock = true), look(24))
        assertEquals(DayLook(DayTone.ACCENT, outlined = true, lock = true), look(24, special = true))
    }

    @Test
    fun `the builder's days are never locked - before their fills are read they wait faint, without a lock`() {
        (1..31).forEach { number -> assertFalse("day $number", look(number, isBuilder = true).lock) }
        assertEquals(DayLook(DayTone.FAINT), look(24, isBuilder = true))
        assertEquals(DayLook(DayTone.FAINT_ACCENT), look(24, isBuilder = true, special = true))
    }

    @Test
    fun `an opened day is its number in ink, gold on a special day`() {
        assertEquals(DayLook(DayTone.INK), look(4))
        assertEquals(DayLook(DayTone.ACCENT), look(4, special = true))
        // The builder's opened days take their look from their fills (CalendarFillTest).
        assertEquals(DayLook(DayTone.FAINT), look(4, isBuilder = true))
    }

    @Test
    fun `today is its number in primary with the pencil circle, which the builder's grid keeps while its fill loads`() {
        val circled = DayLook(DayTone.PRIMARY, overlay = DayOverlay.TODAY_CIRCLE)
        assertEquals(circled, look(9))
        assertEquals(circled, look(9, special = true))
        assertEquals(DayLook(DayTone.FAINT, overlay = DayOverlay.TODAY_CIRCLE), look(9, isBuilder = true))
    }

    @Test
    fun `an empty day is a muted number under the pencil X, today included`() {
        val crossed = DayLook(DayTone.MUTED, overlay = DayOverlay.X, empty = true)
        assertEquals(crossed, look(7, emptyAt = emptied))
        assertEquals(crossed, look(9, emptyAt = emptied))
        assertEquals(crossed, look(7, isBuilder = true, emptyAt = emptied))
    }

    @Test
    fun `an empty day of a grace month keeps its muted number and gets no X`() {
        assertEquals(DayLook(DayTone.MUTED, empty = true), look(7, emptyAt = emptied, grace = true))
        assertEquals(DayLook(DayTone.MUTED, empty = true), look(7, isBuilder = true, emptyAt = emptied, grace = true))
    }

    @Test
    fun `grace alone changes nothing on a day that is not empty`() {
        assertEquals(look(4), look(4, grace = true))
        assertEquals(look(9), look(9, grace = true))
        assertEquals(look(24), look(24, grace = true))
    }

    @Test
    fun `a day the debt blocks is its number in primary with a lock, on a tint`() {
        val blocked = DayLook(DayTone.PRIMARY, lock = true, tinted = true)
        assertEquals(blocked, look(9, blocked = true))
        assertEquals(blocked, look(8, blocked = true))
    }

    @Test
    fun `a special day loses its gold once left empty or blocked by the debt`() {
        assertEquals(DayLook(DayTone.MUTED, overlay = DayOverlay.X, empty = true), look(4, special = true, emptyAt = emptied))
        assertEquals(DayLook(DayTone.PRIMARY, lock = true, tinted = true), look(4, special = true, blocked = true))
    }

    @Test
    fun `a closed day stays closed under a debt, and the builder's grid shows no debt tint`() {
        assertEquals(look(24), look(24, blocked = true))
        assertEquals(look(9, isBuilder = true), look(9, isBuilder = true, blocked = true))
    }

    @Test
    fun `the lock shows exactly on the days a tap calls closed`() {
        (1..31).forEach { number ->
            val tapLocked = day(number).unlockAt.isAfter(now)
            assertEquals("day $number", tapLocked, look(number).lock)
        }
    }

    @Test
    fun `a day number keeps 25 sp at the normal font size, even on a 360 dp phone`() {
        assertEquals(25f, dayNumberSp(cellWidthDp = 320f / 7, fontScale = 1f), 0.001f)
    }

    @Test
    fun `at a large font size the day number shrinks until its two widest digits fit the cell`() {
        val cell = 320f / 7
        val sp = dayNumberSp(cellWidthDp = cell, fontScale = 2f)
        // "20", the widest pair in Alfa Slab One: 0.649 + 0.732 em.
        assertTrue("$sp sp", sp * 2f * (0.649f + 0.732f) <= cell)
        assertTrue("$sp sp", sp < 25f)
    }

    @Test
    fun `a day number never grows past 25 sp`() {
        assertEquals(25f, dayNumberSp(cellWidthDp = 120f, fontScale = 1f), 0.001f)
        assertEquals(25f, dayNumberSp(cellWidthDp = 120f, fontScale = 0.85f), 0.001f)
    }

    @Test
    fun `today's numeral is found where the cell's column puts it (UX 1_1_0, item g)`() {
        // A 25 dp line, its digits' ink 3 to 24 dp down it and 1 to 31 across.
        val text = androidx.compose.ui.geometry.Size(32f, 25f)
        val ink = androidx.compose.ui.geometry.Rect(1f, 3f, 31f, 24f)
        // The builder's grid: 4 dp, then the 12 dp glyph row; the column of 41 dp centred in the 56 dp row.
        assertEquals(androidx.compose.ui.geometry.Rect(9.5f, 10.5f, 39.5f, 31.5f), numeralInCell(49f, text, ink, under = 12f))
        assertEquals(36.5f, underTop(text, under = 12f), 0.001f)
        // Nothing under the number: the line alone, centred; below it, the next row's rule.
        assertEquals(androidx.compose.ui.geometry.Rect(9.5f, 18.5f, 39.5f, 39.5f), numeralInCell(49f, text, ink, under = 0f))
        assertEquals(56f, underTop(text, under = 0f), 0.001f)
    }
}
