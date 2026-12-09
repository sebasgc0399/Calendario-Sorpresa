package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Test

/** The debtor's card (board Cal-Deuda) and the grace month's texts (S7, approved by the couple). */
class DebtCardTest {
    @Test
    fun `the debt card draws one pencil X per X, up to the third`() {
        assertEquals(0, debtCardMarks(0))
        assertEquals(2, debtCardMarks(2))
        assertEquals(3, debtCardMarks(3))
        assertEquals(3, debtCardMarks(7))
    }

    @Test
    fun `the debt card says the grace month adds no X, in the approved words`() {
        assertEquals(
            "Mientras tanto, cada día que quede vacío te suma otra X (salvo en un mes de gracia), y cada tres X la deuda crece.",
            DEBT_WHILE_OWING,
        )
    }

    @Test
    fun `the settings explain the X, then the grace month, in the approved words`() {
        assertEquals(
            listOf(
                "Cada día que queda vacío suma una X a quien arma. A la tercera X debe el monto a su pareja, " +
                    "y cada tres X más se le suma otra vez, hasta que pague.",
                "Si el calendario se crea a menos de 15 días de su mes, o con el mes ya empezado, ese primer mes " +
                    "es de gracia: sus días vacíos no suman X.",
            ),
            LEDGER_RULES,
        )
    }
}
