package com.calendariosorpresas.app.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Signing out (front C's T1): one sign-out, and the button says it is under way. */
class SignOutTest {
    @Test
    fun `the button reads Salir, then Saliendo while it signs out`() {
        assertEquals("Salir", signOutLabel(signingOut = false))
        assertEquals("Saliendo…", signOutLabel(signingOut = true))
    }

    @Test
    fun `a second tap before the button is drawn disabled signs out only once`() {
        var runs = 0
        val signOut = SignOut { runs++ }
        assertFalse(signOut.signingOut)

        signOut.start()
        signOut.start()

        assertEquals(1, runs)
        assertTrue(signOut.signingOut)
    }
}
