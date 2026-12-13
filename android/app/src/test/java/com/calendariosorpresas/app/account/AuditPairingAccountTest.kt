package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.ui.CANCEL_TEXT
import com.calendariosorpresas.app.ui.picker.ResultButton
import com.calendariosorpresas.app.ui.picker.buttonLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Tu cuenta»'s part of the UX audit batch: the question before an anniversary leaves (K4, text 96). */
class AuditPairingAccountTest {

    @Test
    fun `the question before removing an anniversary is text 96, word for word`() {
        assertEquals("¿Quitar este aniversario?", REMOVE_ANNIVERSARY_TITLE)
        assertEquals("Tu pareja también deja de verlo.", REMOVE_ANNIVERSARY_TEXT)
        assertEquals("Quitar", REMOVE_ANNIVERSARY_CONFIRM)
        assertEquals("Cancelar", CANCEL_TEXT)
    }

    @Test
    fun `its confirming button says what the picker's «Quitar» said`() {
        assertEquals(buttonLabel(ResultButton.QUITAR), REMOVE_ANNIVERSARY_CONFIRM)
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
        question.dialogGone()
        assertEquals(1, removed)
        question.dialogGone()
        assertEquals(1, removed)
    }

    @Test
    fun `«Cancelar» hides the question and the date stays`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        question.cancel()
        assertFalse(question.asking)
        question.dialogGone()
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
        question.dialogGone()
        assertEquals(1, removed)
    }

    @Test
    fun `a dialog that leaves without an answer removes nothing`() {
        val question = RemoveQuestion()
        var removed = 0
        question.ask { removed++ }
        question.dialogGone()
        assertEquals(0, removed)
        question.confirm()
        question.dialogGone()
        assertEquals(0, removed)
    }
}
