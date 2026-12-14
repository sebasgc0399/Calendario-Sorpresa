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
    fun theEmptyDaysGroupSitsCentredBetweenTheHeadersRuleAndNavPlus24() {
        // UX window 2, item 9: the room under the content's 20 dp top gap ends at nav + 24.
        val top = emptyDayTop(room = 560, ruleGap = 20, group = 300, minTop = 14)
        val aboveFromRule = 20 + top
        val below = 560 - (top + 300)
        assertEquals(140, aboveFromRule)
        assertEquals(aboveFromRule, below)
    }

    @Test
    fun anEmptyDaysGroupTallerThanItsRoomStartsWhereItDidBefore() {
        // 14 dp under the content's top, as before: the page scrolls instead.
        assertEquals(14, emptyDayTop(room = 400, ruleGap = 20, group = 420, minTop = 14))
        assertEquals(14, emptyDayTop(room = 400, ruleGap = 20, group = 380, minTop = 14))
    }

    @Test
    fun anEmptyDayWithNoRoomKeepsItsTopGap() {
        // The album's day gives no room: its sheet stays 14 dp under the top.
        assertEquals(14, emptyDayTop(room = 0, ruleGap = 0, group = 300, minTop = 14))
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
