package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The grace month (front A's S25): in a grace month the midnight job writes
 * `grace: true` on the day it leaves empty, beside `emptyAt`. Only the server
 * writes it; until it does, the field is absent, which reads as false. An
 * empty day of a grace month cost no X.
 */
class GraceDayTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val opens = LocalDate.of(2026, 12, 7).atStartOfDay(bogota).toInstant()
    private val judged = opens.plusSeconds(86_460)

    private val december = Calendar(
        id = "dec",
        title = "dec",
        occasion = "test",
        builderUid = "builder",
        recipientUid = "recipient",
        targetDate = LocalDate.of(2026, 12, 24).atStartOfDay(bogota).toInstant(),
        timeZone = bogota,
        palette = null,
    )

    @Test
    fun aDayMarkedGraceReadsAsGraceAndKeepsItsOtherFields() {
        assertEquals(
            StoredDay(id = "07", unlockAt = opens, emptyAt = judged, grace = true),
            storedDay(id = "07", unlockAt = opens, emptyAt = judged, grace = true),
        )
    }

    @Test
    fun aDayMarkedNotGraceReadsAsNotGrace() {
        assertFalse(storedDay(id = "07", unlockAt = opens, emptyAt = judged, grace = false).grace)
    }

    @Test
    fun aDayWithoutTheMarkReadsAsNotGrace() {
        assertFalse(storedDay(id = "07", unlockAt = opens, emptyAt = judged, grace = null).grace)
    }

    @Test
    fun aMarkThatIsNotABooleanReadsAsNotGrace() {
        assertFalse(storedDay(id = "07", unlockAt = opens, emptyAt = judged, grace = "true").grace)
        assertFalse(storedDay(id = "07", unlockAt = opens, emptyAt = judged, grace = 1L).grace)
    }

    @Test
    fun theMonthCarriesTheMarkToItsDays() {
        val stored = mapOf(
            7 to StoredDay(id = "07", unlockAt = opens, emptyAt = judged, grace = true),
            8 to StoredDay(id = "08", unlockAt = opens.plusSeconds(86_400), emptyAt = judged.plusSeconds(86_400)),
        )
        val days = monthDays(december, stored)
        assertTrue(days.single { it.number == 7 }.grace)
        assertFalse(days.single { it.number == 8 }.grace)
        // A day without a day document is not a grace day either.
        assertFalse(days.single { it.number == 9 }.grace)
    }

    @Test
    fun onlyAnEmptyDayOutsideAGraceMonthCostAnX() {
        val day = CalendarDay(id = "07", number = 7, date = LocalDate.of(2026, 12, 7), unlockAt = opens)
        assertTrue(day.copy(emptyAt = judged).costAnX)
        assertFalse(day.copy(emptyAt = judged, grace = true).costAnX)
        assertFalse(day.costAnX)
    }
}
