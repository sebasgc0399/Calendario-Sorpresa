package com.calendariosorpresas.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Choosing the calendar's colors (front C's T2): shown at once, undone only if the save fails. */
class PaletteActionTest {
    @Test
    fun `a failed save brings back the last saved palette`() {
        assertEquals("classic", paletteAfterFailedSave(shown = "blue", failed = "blue", saved = "classic"))
    }

    @Test
    fun `a failed save leaves a newer choice on screen`() {
        assertNull(paletteAfterFailedSave(shown = "sky", failed = "blue", saved = "classic"))
    }

    @Test
    fun `the colors keep their words`() {
        assertEquals("Colores del calendario", COLORS_TITLE)
        assertEquals("Quien abre el calendario lo verá con estos colores.", COLORS_HINT)
        assertEquals("No se pudieron guardar los colores. Inténtalo de nuevo.", PALETTE_SAVE_FAILED)
    }
}
