package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.MonthDay

/**
 * The pairing screens' texts and pages (boards Entrar-Invitar, Entrar-Espera
 * and Entrar-Invitacion): the boards split two of the old messages into a
 * title and a line, with the same words.
 */
class CoupleSetupTextTest {
    private val april7 = MonthDay.of(4, 7)
    private val november3 = MonthDay.of(11, 3)

    @Test
    fun `a birthday reads as its day and month`() {
        assertEquals("3 de noviembre", birthdayLabel(november3))
        assertEquals("7 de abril", birthdayLabel(april7))
    }

    @Test
    fun `a page prints its month in capitals`() {
        assertEquals("NOVIEMBRE", pageMonth(november3))
        assertEquals("ABRIL", pageMonth(april7))
    }

    @Test
    fun `the waiting title and the line under it keep the old message`() {
        assertEquals(
            "Invitaste a valen.r@gmail.com. Cuando entre en la app con esa cuenta de Google y acepte, " +
                "se crearán los calendarios de los dos.",
            "${waitingTitle("valen.r@gmail.com")} $WAITING_NEXT",
        )
    }

    @Test
    fun `the invitation names who sent it`() {
        assertEquals(
            "andres.p@gmail.com te invitó a armar calendarios juntos.",
            invitationTitle("andres.p@gmail.com"),
        )
    }

    @Test
    fun `the inviter's birthday comes first`() {
        assertEquals(listOf(april7, november3), pairingPages(april7, listOf(november3, april7)))
        assertEquals(listOf(november3, april7), pairingPages(november3, listOf(april7, november3)))
    }

    @Test
    fun `a missing or unknown inviter birthday keeps the birthdays' order`() {
        assertEquals(listOf(november3, april7), pairingPages(null, listOf(november3, april7)))
        assertEquals(listOf(november3, april7), pairingPages(MonthDay.of(1, 1), listOf(november3, april7)))
    }
}
