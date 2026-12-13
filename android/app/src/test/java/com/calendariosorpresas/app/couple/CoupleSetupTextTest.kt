package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.calendar.CoupleDates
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
    fun `the invitation names who sent it`() {
        assertEquals(
            "andres.p@gmail.com te invitó a armar calendarios juntos.",
            invitationTitle("andres.p@gmail.com"),
        )
        // Answer 80 A: the inviter's Google display name.
        assertEquals("Andrés te invitó a armar calendarios juntos.", invitationTitle("Andrés"))
    }

    private fun couple(members: List<String>, birthdays: Map<String, MonthDay>) = Couple(
        id = "couple-1",
        memberUids = members,
        createdBy = "dev",
        dates = CoupleDates(birthdays),
    )

    @Test
    fun `the pages show the inviter's stored birthday first, then the partner's`() {
        assertEquals(
            listOf(november3, april7),
            pairingPages(couple(listOf("dev", "partner"), mapOf("partner" to april7, "dev" to november3))),
        )
        assertEquals(
            listOf(april7, november3),
            pairingPages(couple(listOf("partner", "dev"), mapOf("dev" to april7, "partner" to november3))),
        )
    }

    @Test
    fun `the partner's page has no date until they join`() {
        assertEquals(listOf(november3, null), pairingPages(couple(listOf("dev"), mapOf("dev" to november3))))
    }

    @Test
    fun `both pages may show the same day`() {
        assertEquals(
            listOf(april7, april7),
            pairingPages(couple(listOf("dev", "partner"), mapOf("dev" to april7, "partner" to april7))),
        )
    }

    @Test
    fun `a birthday nobody stored shows no date`() {
        assertEquals(listOf(null, april7), pairingPages(couple(listOf("dev", "partner"), mapOf("partner" to april7))))
    }
}
