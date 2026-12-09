package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A voucher's expiry and a challenge's deadline (answers 35 and 51): the date picked is the last valid day. */
class DeadlinesTest {
    private val bogota = ZoneId.of("America/Bogota")

    @Test
    fun theDatePickedIsTheLastValidDay() {
        val deadline = deadlineFor(LocalDate.of(2026, 12, 10), bogota)
        assertEquals(Instant.parse("2026-12-11T05:00:00Z"), deadline)
        assertEquals(LocalDate.of(2026, 12, 10), lastDayOf(deadline, bogota))
        assertFalse(hasPassed(deadline, Instant.parse("2026-12-11T04:59:59Z")))
        assertTrue(hasPassed(deadline, deadline))
        assertFalse(hasPassed(null, deadline))
    }

    @Test
    fun aProofAfterTheDeadlineIsLate() {
        val deadline = deadlineFor(LocalDate.of(2026, 12, 30), bogota)
        assertFalse(isLate(deadline.minusSeconds(1), deadline))
        assertTrue(isLate(deadline, deadline))
        assertFalse(isLate(deadline, null))
        assertFalse(isLate(null, deadline))
    }
}
