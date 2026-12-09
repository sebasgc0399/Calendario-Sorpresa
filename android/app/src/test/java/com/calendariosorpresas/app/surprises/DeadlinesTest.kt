package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    /** Answer 61: the local midnight after the month's last day, the instant the rules compute. */
    @Test
    fun aMonthEndsAtTheLocalMidnightAfterItsLastDay() {
        val endOfDecember = deadlineFor(LocalDate.of(2026, 12, 31), bogota)
        assertEquals(Instant.parse("2027-01-01T05:00:00Z"), endOfDecember)
        assertEquals(endOfDecember, monthEndOf(Instant.parse("2026-12-09T05:00:00Z")))
        assertEquals(endOfDecember, monthEndOf(Instant.parse("2026-12-31T05:00:00Z")))
        // A leap February.
        assertEquals(Instant.parse("2028-03-01T05:00:00Z"), monthEndOf(Instant.parse("2028-02-10T05:00:00Z")))
        // Madrid: a local midnight is 23:00Z of the day before.
        val madrid = ZoneId.of("Europe/Madrid")
        val november2 = LocalDate.of(2026, 11, 2).atStartOfDay(madrid).toInstant()
        assertEquals(deadlineFor(LocalDate.of(2026, 11, 30), madrid), monthEndOf(november2))
    }

    /** Answers 51 and 61: no proof after the deadline, nor after the month's end. */
    @Test
    fun theProofClosesAtItsDeadlineAndAtItsMonthsEnd() {
        val opens = Instant.parse("2026-12-23T05:00:00Z")
        val due = deadlineFor(LocalDate.of(2026, 12, 30), bogota)
        assertTrue(canSendProof(opens, due, due.minusSeconds(1)))
        assertFalse(canSendProof(opens, due, due))
        assertTrue(canSendProof(opens, null, Instant.parse("2027-01-01T04:59:59Z")))
        assertFalse(canSendProof(opens, null, Instant.parse("2027-01-01T05:00:00Z")))
    }

    /** Answer 61: a voucher not expired closes with its month; an expired one stays closed. */
    @Test
    fun aVoucherClosesWhenItExpiresOrItsMonthEnds() {
        val opens = Instant.parse("2026-12-22T05:00:00Z")
        val afterNextYear = Instant.parse("2028-01-01T05:00:00Z")
        assertTrue(canRedeem(opens, afterNextYear, Instant.parse("2026-12-31T12:00:00Z")))
        assertFalse(canRedeem(opens, afterNextYear, Instant.parse("2027-01-01T05:00:00Z")))
        val expires = deadlineFor(LocalDate.of(2026, 12, 23), bogota)
        assertTrue(canRedeem(opens, expires, expires.minusSeconds(1)))
        assertFalse(canRedeem(opens, expires, expires))
        assertTrue(canRedeem(opens, null, Instant.parse("2026-12-31T12:00:00Z")))
    }

    /** What the recipient reads once the proof is closed: the deadline first, then the month. */
    @Test
    fun theRecipientReadsWhyTheProofClosed() {
        val opens = Instant.parse("2026-12-23T05:00:00Z")
        val due = deadlineFor(LocalDate.of(2026, 12, 30), bogota)
        assertNull(proofClosedText(opens, due, due.minusSeconds(1)))
        assertEquals("El plazo ya pasó: la prueba ya no se puede enviar.", proofClosedText(opens, due, due))
        assertEquals(
            "Este mes ya se cerró: la prueba ya no se puede enviar.",
            proofClosedText(opens, null, Instant.parse("2027-01-01T05:00:00Z")),
        )
    }
}
