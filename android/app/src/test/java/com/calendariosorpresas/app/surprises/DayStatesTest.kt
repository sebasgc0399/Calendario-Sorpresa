package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * The recipient's day with nothing to show (board Abrir-Estados): each state
 * line has its tile, and a closed day's tile follows the same clock rule as
 * its words ([closedDayText]).
 */
class DayStatesTest {
    private val unlockAt = Instant.parse("2026-12-10T05:00:00Z")

    @Test
    fun aDayNotOpenYetShowsTheLock() {
        assertEquals(StateTile.LOCKED, closedDayTile(unlockAt, unlockAt.minusSeconds(1)))
        assertEquals(
            "Todavía no. Esta sorpresa aún está cerrada.",
            closedDayText(unlockAt, unlockAt.minusSeconds(1), isEmpty = false),
        )
    }

    @Test
    fun anOpenDayWithNothingYetShowsABlankSheet() {
        assertEquals(StateTile.NOT_HERE_YET, closedDayTile(unlockAt, unlockAt))
        assertEquals(StateTile.NOT_HERE_YET, closedDayTile(unlockAt, unlockAt.plusSeconds(3600)))
        assertEquals(
            "Aquí todavía no hay sorpresa. Vuelve más tarde.",
            closedDayText(unlockAt, unlockAt, isEmpty = false),
        )
    }
}
