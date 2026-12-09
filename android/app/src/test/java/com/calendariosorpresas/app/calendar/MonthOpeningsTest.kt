package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * The `unlockAt` a new calendar stores for each day, which the lock in
 * `firestore.rules` compares with the server clock: local midnight of each date
 * in the calendar's zone, for every day of the month.
 */
class MonthOpeningsTest {
    private val madrid = ZoneId.of("Europe/Madrid")
    private val lima = ZoneId.of("America/Lima")

    @Test
    fun coversEveryDayOfTheMonth() {
        assertEquals(31, monthOpenings(YearMonth.of(2026, 12), madrid).size)
        assertEquals(30, monthOpenings(YearMonth.of(2027, 11), madrid).size)
        assertEquals(28, monthOpenings(YearMonth.of(2027, 2), madrid).size)
        assertEquals(
            (1..31).map { LocalDate.of(2026, 12, it) },
            monthOpenings(YearMonth.of(2026, 12), madrid).map { it.first },
        )
    }

    @Test
    fun leapFebruaryEndsOnThe29th() {
        val february = monthOpenings(YearMonth.of(2028, 2), madrid)
        assertEquals(29, february.size)
        assertEquals(LocalDate.of(2028, 2, 29) to Instant.parse("2028-02-28T23:00:00Z"), february.last())
    }

    @Test
    fun eachDayOpensAtMidnightInTheCalendarZone() {
        val inMadrid = monthOpenings(YearMonth.of(2026, 12), madrid)
        assertEquals(Instant.parse("2026-11-30T23:00:00Z"), inMadrid[0].second)
        assertEquals(Instant.parse("2026-12-23T23:00:00Z"), inMadrid[23].second)

        val inLima = monthOpenings(YearMonth.of(2026, 12), lima)
        assertEquals(Instant.parse("2026-12-01T05:00:00Z"), inLima[0].second)
        assertEquals(Instant.parse("2026-12-24T05:00:00Z"), inLima[23].second)
    }

    @Test
    fun followsTheSwitchToSummerTime() {
        // Madrid moves its clocks forward on 29 March 2026, so the 30th opens 23 hours after the 29th.
        val march = monthOpenings(YearMonth.of(2026, 3), madrid)
        assertEquals(Instant.parse("2026-03-28T23:00:00Z"), march[28].second)
        assertEquals(Instant.parse("2026-03-29T22:00:00Z"), march[29].second)
    }
}
