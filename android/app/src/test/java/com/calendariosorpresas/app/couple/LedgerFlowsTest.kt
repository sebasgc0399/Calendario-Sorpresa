package com.calendariosorpresas.app.couple

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ledger's two flows as they were before the restyle (boards Cuenta-Monto,
 * Cuenta-Cobro and Cuenta-YaPago): what «Guardar» does with the account typed,
 * and «Ya me pagó»'s question, its states and its texts.
 */
class LedgerFlowsTest {
    @Test
    fun `erasing a saved account asks to write it or cancel, and saves nothing`() {
        assertEquals(
            SettingsStep.Problem("Escribe tu cuenta, o cancela para dejarla como está."),
            settingsStep(typed = "   ", saved = "Nequi 3000000000"),
        )
    }

    @Test
    fun `an account left blank, or as it was, closes without writing`() {
        assertEquals(SettingsStep.Close, settingsStep(typed = "", saved = ""))
        assertEquals(SettingsStep.Close, settingsStep(typed = "Nequi 3000000000", saved = "Nequi 3000000000"))
        // The spaces around it do not make it a new account.
        assertEquals(SettingsStep.Close, settingsStep(typed = "  Nequi 3000000000 ", saved = "Nequi 3000000000"))
    }

    @Test
    fun `a new account is written trimmed`() {
        assertEquals(SettingsStep.Write("Nequi 3000000000"), settingsStep(typed = " Nequi 3000000000 ", saved = ""))
        assertEquals(SettingsStep.Write("Bancolombia 123"), settingsStep(typed = "Bancolombia 123", saved = "Nequi 3000000000"))
    }

    @Test
    fun `the creditor's card says what the partner owes, or that the amount is the third X's`() {
        assertEquals("Tu pareja te debe $50.000.", owedToYouText(50_000))
        assertEquals("Tu pareja te debe el monto de la tercera X.", owedToYouText(null))
    }

    @Test
    fun `«Ya me pagó» asks first, with the amount when there is one`() {
        assertEquals("¿Tu pareja ya te pagó?", PAID_TITLE)
        assertEquals(
            "Confirma solo si ya recibiste $50.000. Sus X vuelven a cero y puede volver a armar y abrir días.",
            paidQuestionText(50_000),
        )
        assertEquals(
            "Confirma solo si ya recibiste el monto. Sus X vuelven a cero y puede volver a armar y abrir días.",
            paidQuestionText(null),
        )
    }

    @Test
    fun `asking opens the question and cancelling closes it, with nothing written`() {
        val paid = PaidFlow()
        assertFalse(paid.confirming)
        paid.ask()
        assertTrue(paid.confirming)
        paid.cancel()
        assertFalse(paid.confirming)
        assertFalse(paid.clearing)
        assertNull(paid.failure)
    }

    @Test
    fun `confirming closes the question at once and holds the button until the write ends`() = runBlocking {
        val paid = PaidFlow()
        paid.ask()
        var heldWhileWriting = false
        val job = paid.confirm(this) {
            heldWhileWriting = paid.clearing && !paid.canAsk
            true
        }
        // Before the write runs: the question is closed, and a second tap cannot ask again.
        assertFalse(paid.confirming)
        assertTrue(paid.clearing)
        assertFalse(paid.canAsk)
        job.join()
        assertTrue(heldWhileWriting)
        assertFalse(paid.clearing)
        assertTrue(paid.canAsk)
        assertNull(paid.failure)
    }

    @Test
    fun `a failed write says so, and the next try clears it`() = runBlocking {
        val paid = PaidFlow()
        paid.confirm(this) { false }.join()
        assertEquals("No se pudo guardar. Revisa tu conexión e inténtalo de nuevo.", paid.failure)
        assertFalse(paid.clearing)
        val retry = paid.confirm(this) { true }
        assertNull(paid.failure)
        retry.join()
        assertNull(paid.failure)
    }
}
