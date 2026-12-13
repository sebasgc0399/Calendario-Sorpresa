package com.calendariosorpresas.app.surprises

import com.calendariosorpresas.app.ui.StateAction
import com.calendariosorpresas.app.ui.StateKind
import com.calendariosorpresas.app.ui.theme.AppType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * The recipient's day in the UX audit batch (K1–K12, unit A4): the states it
 * centres, and the message's type.
 */
class AuditDayTest {
    private val unlockAt = Instant.parse("2026-12-10T05:00:00Z")

    @Test
    fun `a day not open yet is a centred lock with Volver al calendario`() {
        val block = recipientStateBlock(RecipientState.Locked(null), unlockAt, unlockAt.minusSeconds(1))
        assertEquals(
            DayStateBlock(StateKind.LOCKED, "Todavía no. Esta sorpresa aún está cerrada.", StateAction.BACK_TO_CALENDAR),
            block,
        )
    }

    @Test
    fun `an open day with nothing yet is a centred blank sheet with Volver al calendario`() {
        val block = recipientStateBlock(RecipientState.Locked(null), unlockAt, unlockAt.plusSeconds(3600))
        assertEquals(
            DayStateBlock(StateKind.EMPTY, "Aquí todavía no hay sorpresa. Vuelve más tarde.", StateAction.BACK_TO_CALENDAR),
            block,
        )
    }

    @Test
    fun `a surprise still being prepared is a centred state with Volver al calendario`() {
        val block = recipientStateBlock(RecipientState.Waiting, unlockAt, unlockAt.plusSeconds(3600))
        assertEquals(
            DayStateBlock(StateKind.EMPTY, "Tu sorpresa aún se está preparando. Vuelve más tarde.", StateAction.BACK_TO_CALENDAR),
            block,
        )
    }

    @Test
    fun `a day the server marked empty keeps its sheet, and a day with content or a read under way has no state block`() {
        val now = unlockAt.plusSeconds(3600)
        assertNull(recipientStateBlock(RecipientState.Locked(EmptyMark(grace = false)), unlockAt, now))
        assertNull(recipientStateBlock(RecipientState.Ready(Surprise(SurpriseType.MESSAGE, "", "Hola")), unlockAt, now))
        assertNull(recipientStateBlock(RecipientState.Loading, unlockAt, now))
        assertNull(recipientStateBlock(RecipientState.Error, unlockAt, now))
    }

    @Test
    fun `a day that opened before its calendar was made shows the empty sheet, never a line asking to come back`() {
        val now = unlockAt.plusSeconds(3600)
        val nothing = RecipientState.Locked(null)
        assertNull(recipientStateBlock(nothing, unlockAt, now, leftEmpty = true))
        assertTrue(recipientShowsEmptySheet(nothing, leftEmpty = true))
        // A surprise the read found still shows, whatever the grid thought of the day.
        val filled = RecipientState.Ready(Surprise(SurpriseType.MESSAGE, "", "Hola"))
        assertFalse(recipientShowsEmptySheet(filled, leftEmpty = true))
        // Any other day with nothing yet keeps its centred line.
        assertFalse(recipientShowsEmptySheet(nothing, leftEmpty = false))
        assertTrue(recipientShowsEmptySheet(RecipientState.Locked(EmptyMark(grace = true)), leftEmpty = false))
    }

    @Test
    fun `a message's body is the body style, and its skeleton's lines keep its line height`() {
        assertEquals(AppType.body.lineHeight, MessageBodyLineHeight)
    }
}
