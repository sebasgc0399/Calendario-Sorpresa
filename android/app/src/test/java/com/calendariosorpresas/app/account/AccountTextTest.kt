package com.calendariosorpresas.app.account

import com.calendariosorpresas.app.couple.Ledger
import com.calendariosorpresas.app.ui.theme.paletteById
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

/** The account sheet's texts and entries (board Cuenta-Hoja). */
class AccountTextTest {
    @Test
    fun `the avatar shows the email's first letter in capitals`() {
        assertEquals("A", accountInitial("andres.p@gmail.com"))
        assertEquals("Ñ", accountInitial("ñandu@example.com"))
        assertNull(accountInitial(null))
        assertNull(accountInitial("  "))
    }

    @Test
    fun `the partner is the other member's own email entry`() {
        // L8: memberEmails replaces inviterEmail and invitedEmail (answer 75 A, U3.9).
        val emails = mapOf("dev" to "andres.p@gmail.com", "partner" to "valen.r@gmail.com")
        assertEquals("valen.r@gmail.com", partnerEmailOf(emails, myUid = "dev"))
        assertEquals("andres.p@gmail.com", partnerEmailOf(emails, myUid = "partner"))
        // Before the partner joins, there is no line to show.
        assertNull(partnerEmailOf(mapOf("dev" to "andres.p@gmail.com"), myUid = "dev"))
        assertNull(partnerEmailOf(emptyMap(), myUid = "dev"))
        assertNull(partnerEmailOf(mapOf("dev" to "andres.p@gmail.com", "partner" to " "), myUid = "dev"))
    }

    @Test
    fun `the partner's line names their email`() {
        assertEquals("Tu pareja: valen.r@gmail.com", partnerLine("valen.r@gmail.com"))
    }

    @Test
    fun `the colors entry names the built calendar's palette`() {
        assertEquals("El que armas: Clásico", colorsSummary(paletteById("classic")))
        assertEquals("El que armas: Negro", colorsSummary(paletteById("black")))
        // A removed or unknown palette shows the classic one.
        assertEquals("El que armas: Clásico", colorsSummary(paletteById("rose")))
    }

    @Test
    fun `«Salir de la cuenta» names itself, and says «Saliendo…» while it signs out`() {
        // UX window 2, item 3: a Secondary that signs out at once, with no question first.
        assertEquals("Salir de la cuenta", signOutEntryLabel(signingOut = false))
        assertEquals("Saliendo…", signOutEntryLabel(signingOut = true))
    }

    @Test
    fun `the colors page names the calendar it colors`() {
        // UX window 2, item 13: non-breaking spaces (U+00A0) before «·» and inside «Tú lo armas», so
        // the line breaks after «·» rather than inside the phrase.
        assertEquals("Navidad 2026 · Tú lo armas", colorsContext("Navidad 2026"))
    }

    @Test
    fun `the album entry says which month it keeps next`() {
        assertEquals("Diciembre se guarda aquí cuando termine.", albumSummary(YearMonth.of(2026, 12)))
        assertEquals("Febrero se guarda aquí cuando termine.", albumSummary(YearMonth.of(2027, 2)))
        assertEquals("Los calendarios cuyo mes ya terminó, con lo que guardó cada día.", albumSummary(null))
    }

    @Test
    fun `a builder sees notices, colors and the album, in the board's order`() {
        assertEquals(
            listOf(AccountEntry.NOTICES, AccountEntry.COLORS, AccountEntry.ALBUM),
            accountEntries(builds = true, paired = false, albumMonth = YearMonth.of(2026, 12), albumOpens = false),
        )
    }

    @Test
    fun `colors show only for the calendar the person builds`() {
        assertEquals(
            listOf(AccountEntry.NOTICES, AccountEntry.ALBUM),
            accountEntries(builds = false, paired = false, albumMonth = YearMonth.of(2026, 12), albumOpens = true),
        )
    }

    @Test
    fun `the album shows once a month is known or kept`() {
        assertEquals(
            listOf(AccountEntry.NOTICES, AccountEntry.ALBUM),
            accountEntries(builds = false, paired = false, albumMonth = null, albumOpens = true),
        )
        // Before pairing there is no calendar: only this phone's notices (and signing out).
        assertEquals(
            listOf(AccountEntry.NOTICES),
            accountEntries(builds = false, paired = false, albumMonth = null, albumOpens = false),
        )
    }

    @Test
    fun `once paired, «Cuenta y monto» sits between the colors and the album, as on the board`() {
        assertEquals(
            listOf(AccountEntry.NOTICES, AccountEntry.COLORS, AccountEntry.LEDGER, AccountEntry.ALBUM),
            accountEntries(builds = true, paired = true, albumMonth = YearMonth.of(2026, 12), albumOpens = false),
        )
        assertEquals(
            listOf(AccountEntry.NOTICES, AccountEntry.LEDGER),
            accountEntries(builds = false, paired = true, albumMonth = null, albumOpens = false),
        )
        assertEquals("Cuenta y monto", LEDGER_ENTRY)
    }

    private fun ledger(members: List<String>, xCounts: Map<String, Long>) = Ledger(
        coupleId = "c1",
        memberUids = members,
        payAccounts = emptyMap(),
        debtAmount = 50_000,
        xCounts = xCounts,
        debts = emptyMap(),
    )

    @Test
    fun `the ledger entry counts the person's X, then the partner's`() {
        val couple = ledger(listOf("ana", "luis"), mapOf("luis" to 1))
        assertEquals("X: tú 0 · tu pareja 1", ledgerSummary(couple, "ana"))
        assertEquals("X: tú 1 · tu pareja 0", ledgerSummary(couple, "luis"))
        // Without a partner there is no ledger to show.
        assertNull(ledgerSummary(ledger(listOf("ana"), emptyMap()), "ana"))
        assertNull(ledgerSummary(null, "ana"))
    }
}
