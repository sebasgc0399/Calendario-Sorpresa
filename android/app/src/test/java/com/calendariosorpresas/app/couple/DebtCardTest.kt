package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** The debtor's card (board Cal-Deuda) and the grace month's texts (S7, approved by the couple). */
class DebtCardTest {
    @Test
    fun `the debt card draws one pencil X per X, up to the third`() {
        assertEquals(0, debtCardMarks(0))
        assertEquals(2, debtCardMarks(2))
        assertEquals(3, debtCardMarks(3))
        assertEquals(3, debtCardMarks(7))
    }

    private fun xDay(day: Int, month: Int = 12) =
        LocalDate.of(2026, month, day) to Instant.parse("2026-%02d-%02dT05:00:00Z".format(month, day))

    @Test
    fun `the card's X are the three that opened the debt, oldest first`() {
        val days = listOf(xDay(8), xDay(5), xDay(7), xDay(6), xDay(20, month = 11))
        // The third X, on the 7th, opened the debt; the 8th came after it.
        val since = xDay(7).second
        assertEquals(
            listOf(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 7)),
            debtXDates(days, since, count = 3),
        )
    }

    @Test
    fun `X from another month count, and without the debt's date the latest X stand in`() {
        val days = listOf(xDay(29, month = 11), xDay(30, month = 11), xDay(1), xDay(2))
        assertEquals(
            listOf(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 1)),
            debtXDates(days, since = xDay(1).second, count = 3),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2)),
            debtXDates(days, since = null, count = 3),
        )
    }

    @Test
    fun `with fewer X found than the card shows, only those found are dated`() {
        assertEquals(listOf(LocalDate.of(2026, 12, 7)), debtXDates(listOf(xDay(7)), xDay(7).second, count = 3))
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
