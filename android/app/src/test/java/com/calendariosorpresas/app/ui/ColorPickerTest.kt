package com.calendariosorpresas.app.ui

import com.calendariosorpresas.app.ui.theme.Palettes
import org.junit.Assert.assertEquals
import org.junit.Test

/** The palettes as board Cuenta-Colores groups them (answers 39 and 64). */
class ColorPickerTest {
    @Test
    fun `the light palettes come first, then the dark ones, each in the picker's order`() {
        val groups = paletteGroups()

        assertEquals(listOf("CLAROS", "OSCUROS"), groups.map { it.title })
        assertEquals(listOf("Clásico", "Azul", "Celeste", "Lavanda"), groups[0].palettes.map { it.label })
        assertEquals(listOf("Negro", "Verde", "Gris", "Rojo"), groups[1].palettes.map { it.label })
    }

    @Test
    fun `every palette is offered once`() {
        assertEquals(Palettes, paletteGroups().flatMap { it.palettes })
    }
}
