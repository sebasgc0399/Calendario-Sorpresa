package com.calendariosorpresas.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The midnight notice's texts (front C's T8, board Cuenta-Avisos): the board keeps them word for word. */
class NoticeSoundTextTest {
    @Test
    fun `each choice has its name`() {
        assertEquals("Con sonido", noticeSoundLabel(on = true))
        assertEquals("En silencio", noticeSoundLabel(on = false))
    }

    @Test
    fun `the page keeps the dialog's words`() {
        assertEquals("Avisos en este celular", NOTICES_TITLE)
        assertEquals(
            "Cuando a las 12 de la noche se abre un día del calendario que recibes, el aviso llega:",
            NOTICES_PROMPT,
        )
        assertEquals("Solo cambia en este celular: tu pareja elige en el suyo.", NOTICES_FOOTNOTE)
    }
}
