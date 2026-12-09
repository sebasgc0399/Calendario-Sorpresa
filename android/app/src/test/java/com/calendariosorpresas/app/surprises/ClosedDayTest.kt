package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * A day without content that the builder can no longer fill: firestore.rules
 * refuse a fill from its midnight on (mayFillDay), so the builder sees the day
 * closed instead of an editor whose saves would fail.
 */
class ClosedDayTest {
    private val unlockAt = Instant.parse("2026-12-10T05:00:00Z")

    @Test
    fun aDayBeforeItsMidnightCanStillBeFilled() {
        assertFalse(isClosedForFilling(unlockAt, unlockAt.minusSeconds(1), isEmpty = false))
    }

    @Test
    fun aDayIsClosedFromItsMidnightOn() {
        assertTrue(isClosedForFilling(unlockAt, unlockAt, isEmpty = false))
        assertTrue(isClosedForFilling(unlockAt, unlockAt.plusSeconds(3600), isEmpty = false))
    }

    @Test
    fun aDayTheServerMarkedEmptyIsClosedWhateverThePhoneClock() {
        // emptyAt comes from the server: it wins over a phone clock running late.
        assertTrue(isClosedForFilling(unlockAt, unlockAt.minusSeconds(3600), isEmpty = true))
    }
}
