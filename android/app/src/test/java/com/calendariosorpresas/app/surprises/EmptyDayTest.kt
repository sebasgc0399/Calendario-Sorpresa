package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** A day the recipient cannot read: not open yet, open but not ready, or empty for good (emptyAt). */
class EmptyDayTest {
    private val unlockAt = Instant.parse("2026-12-10T05:00:00Z")

    @Test
    fun aDayMarkedEmptyReadsAsEmptyForGood() {
        assertEquals("Este día quedó vacío.", closedDayText(unlockAt, unlockAt.plusSeconds(3600), isEmpty = true))
        // emptyAt comes from the server: it wins over a phone clock running late.
        assertEquals("Este día quedó vacío.", closedDayText(unlockAt, unlockAt.minusSeconds(3600), isEmpty = true))
    }

    @Test
    fun aDayNotMarkedKeepsTheLockWording() {
        assertEquals(
            "Todavía no. Esta sorpresa aún está cerrada.",
            closedDayText(unlockAt, unlockAt.minusSeconds(1), isEmpty = false),
        )
        assertEquals(
            "Aquí todavía no hay sorpresa. Vuelve más tarde.",
            closedDayText(unlockAt, unlockAt, isEmpty = false),
        )
    }
}
