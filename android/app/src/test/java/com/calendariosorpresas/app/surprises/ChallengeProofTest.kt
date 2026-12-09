package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * A challenge as board Abrir-Reto shows it: the deadline's little page and
 * line, and the static stamp beside a proof's timing (answer 65, doc L47),
 * which keeps its words.
 */
class ChallengeProofTest {
    private val zone = ZoneId.of("America/Bogota")

    /** A deadline whose last valid day is [day], as the builder picks it. */
    private fun deadline(day: String) = deadlineFor(LocalDate.parse(day), zone)

    @Test
    fun aProofSentInTimeGetsTheOnTimeStamp() {
        val dueAt = deadline("2026-12-14")
        assertEquals(ProofStamp.ON_TIME, proofStamp(sentAt = dueAt.minusSeconds(1), dueAt = dueAt))
        assertEquals("A TIEMPO", ProofStamp.ON_TIME.label)
    }

    @Test
    fun aProofSentFromTheDeadlineOnGetsTheLateStamp() {
        val dueAt = deadline("2026-12-14")
        assertEquals(ProofStamp.LATE, proofStamp(sentAt = dueAt, dueAt = dueAt))
        assertEquals(ProofStamp.LATE, proofStamp(sentAt = dueAt.plusSeconds(3600), dueAt = dueAt))
        assertEquals("FUERA\nDE PLAZO", ProofStamp.LATE.label)
    }

    @Test
    fun noStampWithoutADeadlineOrASendTime() {
        val dueAt = deadline("2026-12-14")
        assertNull(proofStamp(sentAt = dueAt, dueAt = null))
        assertNull(proofStamp(sentAt = null, dueAt = dueAt))
    }

    @Test
    fun theTimingKeepsItsWordsBesideTheStamp() {
        assertEquals("Enviada a tiempo. Puedes cambiarla por otra.", proofTimingText(ProofStamp.ON_TIME, canChange = true))
        assertEquals("Enviada a tiempo.", proofTimingText(ProofStamp.ON_TIME, canChange = false))
        assertEquals("Enviada después del plazo.", proofTimingText(ProofStamp.LATE, canChange = false))
        // Without a deadline there is no timing, only the offer to change it while it can be.
        assertEquals("Puedes cambiarla por otra.", proofTimingText(null, canChange = true))
        assertNull(proofTimingText(null, canChange = false))
    }

    @Test
    fun theDeadlinePageShowsItsLastDay() {
        assertEquals(DeadlineTile(month = "DIC", day = "14"), deadlineTile(deadline("2026-12-14"), zone))
        assertEquals(DeadlineTile(month = "ENE", day = "31"), deadlineTile(deadline("2027-01-31"), zone))
        assertEquals(DeadlineTile(month = "SEP", day = "1"), deadlineTile(deadline("2026-09-01"), zone))
    }

    @Test
    fun theDeadlineLineKeepsItsWording() {
        val dueAt = deadline("2026-12-14")
        assertEquals("Plazo: hasta el 14 de diciembre.", deadlineLine(dueAt, now = dueAt.minusSeconds(1), zone = zone))
        assertEquals("El plazo era hasta el 14 de diciembre.", deadlineLine(dueAt, now = dueAt, zone = zone))
    }
}
