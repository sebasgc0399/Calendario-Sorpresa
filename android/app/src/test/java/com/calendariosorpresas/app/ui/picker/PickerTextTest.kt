package com.calendariosorpresas.app.ui.picker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.MonthDay

/**
 * What the picker prints and says (U2.4 and selector-cumple's layout; S7,
 * answers 80 and 86): the sheets' abbreviations, the page's band, the result
 * «7 / ABRIL», the buttons, the step caption, and every sheet and day
 * described like «7 de abril».
 */
class PickerTextTest {

    @Test
    fun `a grid sheet prints its month's abbreviation, ENE to DIC`() {
        assertEquals(
            listOf("ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC"),
            (1..12).map(::monthAbbreviation),
        )
    }

    @Test
    fun `a grid sheet is described by its month's name`() {
        assertEquals(
            listOf(
                "enero", "febrero", "marzo", "abril", "mayo", "junio",
                "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
            ),
            (1..12).map(::monthDescription),
        )
    }

    @Test
    fun `a day is described as its day and month`() {
        assertEquals("7 de abril", dayDescription(MonthDay.of(4, 7)))
        assertEquals("29 de febrero", dayDescription(MonthDay.of(2, 29)))
        assertEquals("1 de enero", dayDescription(MonthDay.of(1, 1)))
        assertEquals("31 de diciembre", dayDescription(MonthDay.of(12, 31)))
    }

    @Test
    fun `the page's band prints its month's name in capitals`() {
        assertEquals("ABRIL", pageBandLabel(4))
        assertEquals("SEPTIEMBRE", pageBandLabel(9))
        assertEquals("DICIEMBRE", pageBandLabel(12))
    }

    @Test
    fun `the result prints the day over its month in capitals, and says it as a date`() {
        val april7 = resultText(MonthDay.of(4, 7))
        assertEquals("7", april7.number)
        assertEquals("ABRIL", april7.month)
        assertEquals("7 / ABRIL", april7.printed)
        assertEquals("7 de abril", april7.spoken)

        val december4 = resultText(MonthDay.of(12, 4))
        assertEquals("4 / DICIEMBRE", december4.printed)
        assertEquals("4 de diciembre", december4.spoken)

        assertEquals("29 / FEBRERO", resultText(MonthDay.of(2, 29)).printed)
    }

    @Test
    fun `the result's buttons read as answers 80, 86 and 105 give them`() {
        assertEquals("Cambiar", buttonLabel(ResultButton.CAMBIAR, PickerMode.BIRTHDAY))
        // An anniversary's page names what each one changes (answer 105).
        assertEquals("Cambiar fecha", buttonLabel(ResultButton.CAMBIAR, PickerMode.ANNIVERSARY))
        assertEquals("Cambiar nombre", buttonLabel(ResultButton.RENAME, PickerMode.ANNIVERSARY))
        assertEquals("Quitar", buttonLabel(ResultButton.QUITAR, PickerMode.ANNIVERSARY))
    }

    @Test
    fun `the step caption asks for the month on the grid, for the day on a page, and nothing on the result (80 A)`() {
        assertEquals("¿En qué mes?", stepCaption(PickerView.Grid))
        (1..12).forEach { assertEquals("¿Qué día?", stepCaption(PickerView.Page(it))) }
        assertNull(stepCaption(PickerView.Result(MonthDay.of(4, 7))))
    }
}
