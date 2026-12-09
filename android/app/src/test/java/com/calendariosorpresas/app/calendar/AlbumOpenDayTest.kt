package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** The album's open day survives a restore (font, dark mode, locale): saved by id, found again among the loaded days. */
class AlbumOpenDayTest {
    private fun day(number: Int) = CalendarDay(
        id = "%02d".format(number),
        number = number,
        date = LocalDate.of(2026, 11, number),
        unlockAt = Instant.parse("2026-11-01T05:00:00Z").plusSeconds(86_400L * (number - 1)),
    )

    private val days = listOf(day(4), day(5), day(6))

    @Test
    fun theSavedIdOpensItsDayOnceTheDaysLoad() {
        assertEquals(day(5), albumOpenDay(days, "05"))
        assertFalse(albumDayGone(days, "05"))
    }

    @Test
    fun whileTheDaysLoadTheDayWaitsAndStaysOpen() {
        assertNull(albumOpenDay(null, "05"))
        assertFalse(albumDayGone(null, "05"))
    }

    @Test
    fun aDayGoneFromTheLoadedDaysClosesQuietly() {
        assertNull(albumOpenDay(days, "20"))
        assertTrue(albumDayGone(days, "20"))
    }

    @Test
    fun withNothingOpenNothingOpensOrCloses() {
        assertNull(albumOpenDay(days, null))
        assertFalse(albumDayGone(days, null))
    }
}
