package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration

/** The builder's audio recorder (board Armar-Especial): its clock, its bar and its minimum. */
class RecordingPanelTest {
    private val max = Duration.ofMinutes(15)
    private val min = Duration.ofMinutes(5)

    @Test
    fun theClockSaysHowLongItHasRecordedOfTheMost() {
        // The board's «Grabando: 3:12 de 15:00», the existing words.
        assertEquals("Grabando: 3:12 de 15:00", recordingLabel(Duration.ofSeconds(192), max))
        assertEquals("Grabando: 0:00 de 15:00", recordingLabel(Duration.ZERO, max))
    }

    @Test
    fun theBarFillsWithTheRecordingUpToTheMost() {
        // The board's 21.3 % at 3:12 of 15:00.
        assertEquals(0.2133f, recordingFraction(Duration.ofSeconds(192), max), 0.0001f)
        // The mark at the minimum: a third of the way, the board's 33.3 %.
        assertEquals(1f / 3, recordingFraction(min, max), 0.0001f)
        // Never past either end.
        assertEquals(1f, recordingFraction(Duration.ofMinutes(16), max), 0f)
        assertEquals(0f, recordingFraction(Duration.ofSeconds(-1), max), 0f)
        assertEquals(0f, recordingFraction(Duration.ofSeconds(10), Duration.ZERO), 0f)
    }

    @Test
    fun theMinimumIsRecalledUntilItIsReached() {
        assertEquals("Debe durar al menos 5 minutos.", recordingMinimumHint(Duration.ofSeconds(192), min))
        assertEquals("Debe durar al menos 5 minutos.", recordingMinimumHint(Duration.ofSeconds(299), min))
        assertNull(recordingMinimumHint(min, min))
        assertNull(recordingMinimumHint(Duration.ofMinutes(6), min))
    }
}
