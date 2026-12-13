package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Test

/** The creditor's card (board Cuenta-Cobro) and the sheet's ledger entry (board Cuenta-Hoja) share one tally. */
class CreditCardTest {
    @Test
    fun `the tally names the person's X first, then the partner's`() {
        assertEquals("X: tú 0 · tu pareja 3", xTally(mine = 0, theirs = 3))
        assertEquals("X: tú 4 · tu pareja 1", xTally(mine = 4, theirs = 1))
    }
}
