package com.calendariosorpresas.app.account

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
    fun `the partner is the couple's other email, whoever invited`() {
        assertEquals("valen.r@gmail.com", partnerEmailOf("andres.p@gmail.com", "andres.p@gmail.com", "valen.r@gmail.com"))
        // The invited email is stored in lowercase; the signed-in one may not be.
        assertEquals("andres.p@gmail.com", partnerEmailOf("Valen.R@gmail.com", "andres.p@gmail.com", "valen.r@gmail.com"))
        assertNull(partnerEmailOf("otra@gmail.com", "andres.p@gmail.com", "valen.r@gmail.com"))
        assertNull(partnerEmailOf(null, "andres.p@gmail.com", "valen.r@gmail.com"))
        assertNull(partnerEmailOf("andres.p@gmail.com", "andres.p@gmail.com", null))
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
    fun `the colors page names the calendar it colors`() {
        assertEquals("Navidad 2026 · Tú lo armas", colorsContext("Navidad 2026"))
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
            accountEntries(builds = true, albumMonth = YearMonth.of(2026, 12), albumOpens = false),
        )
    }

    @Test
    fun `colors show only for the calendar the person builds`() {
        assertEquals(
            listOf(AccountEntry.NOTICES, AccountEntry.ALBUM),
            accountEntries(builds = false, albumMonth = YearMonth.of(2026, 12), albumOpens = true),
        )
    }

    @Test
    fun `the album shows once a month is known or kept`() {
        assertEquals(
            listOf(AccountEntry.NOTICES, AccountEntry.ALBUM),
            accountEntries(builds = false, albumMonth = null, albumOpens = true),
        )
        // Before pairing there is no calendar: only this phone's notices (and signing out).
        assertEquals(listOf(AccountEntry.NOTICES), accountEntries(builds = false, albumMonth = null, albumOpens = false))
    }
}
