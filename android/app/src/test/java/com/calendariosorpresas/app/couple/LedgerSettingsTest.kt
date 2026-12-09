package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * "Cuenta y monto" saves only the user's own account: the amount is set by the
 * developer from the console ("no lo pondré yo", answer 43), and the rules
 * refuse a client write that changes it.
 */
class LedgerSettingsTest {
    @Test
    fun `saving the settings writes only the user's own account`() {
        assertEquals(
            mapOf("payAccounts.uid-1" to "Nequi 3000000000"),
            ledgerSettingsWrite(uid = "uid-1", account = "Nequi 3000000000"),
        )
    }
}
