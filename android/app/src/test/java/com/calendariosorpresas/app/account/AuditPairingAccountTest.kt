package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.picker.PickerMode
import com.calendariosorpresas.app.ui.picker.ResultButton
import com.calendariosorpresas.app.ui.picker.buttonLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Tu cuenta»'s part of the UX audit batch: the question before an anniversary leaves (K4, text 96). */
class AuditPairingAccountTest {

    @Test
    fun `the question before removing a date is text 106, word for word`() {
        // Answer 106 replaces 96 («¿Quitar este aniversario?»): not every special date is an anniversary.
        assertEquals("¿Quitar esta fecha especial?", REMOVE_ANNIVERSARY_TITLE)
        assertEquals("Tu pareja también deja de verla.", REMOVE_ANNIVERSARY_TEXT)
        assertEquals("Quitar", REMOVE_ANNIVERSARY_CONFIRM)
        assertEquals("Cancelar", CANCEL_TEXT)
    }

    @Test
    fun `its confirming button says what the picker's «Quitar» said`() {
        assertEquals(buttonLabel(ResultButton.QUITAR, PickerMode.ANNIVERSARY), REMOVE_ANNIVERSARY_CONFIRM)
    }

    @Test
    fun `«Quitar» only asks, and nothing is removed while the question shows`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        assertTrue(question.asking)
        assertEquals(0, removed)
    }

    @Test
    fun `confirming hides the question first and removes only once the dialog is gone`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        question.confirm()
        assertFalse(question.asking)
        assertEquals(0, removed)
        question.dialogGone(question.round)
        assertEquals(1, removed)
        question.dialogGone(question.round)
        assertEquals(1, removed)
    }

    @Test
    fun `a «Quitar» asked again inside the cancelled dialog's fade still removes once when confirmed`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        val first = question.round
        question.cancel()
        // «Quitar» again before the first dialog's 150 ms fade ends.
        question.ask { removed++ }
        val second = question.round
        // The first dialog's late onGone lands while the second question shows.
        question.dialogGone(first)
        question.confirm()
        question.dialogGone(second)
        assertEquals(1, removed)
    }

    @Test
    fun `a «Quitar» asked and confirmed inside the cancelled dialog's fade removes once, never twice`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        val first = question.round
        question.cancel()
        question.ask { removed++ }
        val second = question.round
        question.confirm()
        question.dialogGone(first)
        question.dialogGone(second)
        assertEquals(1, removed)
    }

    @Test
    fun `«Cancelar» hides the question and the date stays`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        question.cancel()
        assertFalse(question.asking)
        question.dialogGone(question.round)
        assertEquals(0, removed)
    }

    @Test
    fun `after «Quitar» the date waits out the dialog's 150 ms exit fade, and not at all with animations off`() {
        assertEquals(150L, removalDelayMs(animate = true))
        assertEquals(0L, removalDelayMs(animate = false))
    }

    @Test
    fun `a removal already confirmed is not asked again while the dialog fades`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        question.confirm()
        question.ask { removed += 10 }
        assertFalse(question.asking)
        question.dialogGone(question.round)
        assertEquals(1, removed)
    }

    @Test
    fun `a dialog that leaves without an answer removes nothing`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        question.dialogGone(question.round)
        assertEquals(0, removed)
        question.confirm()
        question.dialogGone(question.round)
        assertEquals(0, removed)
    }

    @Test
    fun `a removal confirmed before the page leaves still goes, once, without the page's own close`() {
        val question = RemoveQuestion()
        var closed = 0
        question.ask { closed++ }
        question.confirm()
        // The page leaves inside the dialog's fade: the date must still go, but the page is already closing.
        assertTrue(question.pageLeft())
        question.dialogGone(question.round)
        assertEquals(0, closed)
        assertFalse(question.pageLeft())
    }

    @Test
    fun `a page that leaves with the question unanswered or cancelled removes nothing`() {
        val asked = RemoveQuestion()
        asked.ask {}
        assertFalse(asked.pageLeft())
        val cancelled = RemoveQuestion()
        cancelled.ask {}
        cancelled.cancel()
        assertFalse(cancelled.pageLeft())
    }
}
