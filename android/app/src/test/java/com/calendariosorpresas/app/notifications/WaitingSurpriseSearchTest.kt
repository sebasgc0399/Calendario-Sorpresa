package com.calendariosorpresas.app.notifications

import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.dayId
import com.calendariosorpresas.app.calendar.opensAt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Which days the waiting-surprise search reads: only opened days that may still
 * hold a surprise. A day left empty never does, and the rules refuse the
 * recipient's read of a surprise that does not exist, so reading it only spent a
 * denied read each time the calendar reloaded.
 */
class WaitingSurpriseSearchTest {
    private val zone = ZoneId.of("America/Bogota")

    private fun day(number: Int, emptyAt: Boolean = false, beforeCalendar: Boolean = false): CalendarDay {
        val date = LocalDate.of(2026, 12, number)
        val opens = opensAt(date, zone)
        return CalendarDay(
            dayId(number),
            number,
            date,
            opens,
            emptyAt = if (emptyAt) opens.plusSeconds(3600) else null,
            beforeCalendar = beforeCalendar,
        )
    }

    private val now = opensAt(LocalDate.of(2026, 12, 14), zone).plusSeconds(60)

    @Test
    fun `an opened day that may hold a surprise is searched`() {
        val days = listOf(day(12), day(13), day(14))
        assertEquals(listOf(dayId(12), dayId(13), dayId(14)), waitingCandidates(days, now).map { it.id })
    }

    @Test
    fun `a day left empty is never read`() {
        // Days before the calendar existed (a calendar created mid-month) and days the server judged empty.
        val days = listOf(day(10, beforeCalendar = true), day(11, emptyAt = true), day(13))
        assertEquals(listOf(dayId(13)), waitingCandidates(days, now).map { it.id })
    }

    @Test
    fun `a day not open yet is never read`() {
        val days = listOf(day(14), day(15))
        assertEquals(listOf(dayId(14)), waitingCandidates(days, now).map { it.id })
    }
}
