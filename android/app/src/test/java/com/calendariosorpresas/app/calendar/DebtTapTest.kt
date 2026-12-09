package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * A tap on an unlocked day by a member who owes (answers 26, 45 and 46): the
 * debt notice shows only where the builder's editor or roulette, or a surprise
 * the recipient never opened, would show. A day already seen opens front B's
 * day view with its conversation; a day the midnight job left empty says so.
 */
class DebtTapTest {
    private val judged = Instant.parse("2026-12-05T05:01:00Z")

    @Test
    fun `without a debt no day is blocked`() {
        assertFalse(debtBlocksDay(owesDebt = false, seen = false, emptyAt = null))
        assertFalse(debtBlocksDay(owesDebt = false, seen = true, emptyAt = null))
    }

    @Test
    fun `a debtor opens a day already seen, with its conversation`() {
        assertFalse(debtBlocksDay(owesDebt = true, seen = true, emptyAt = null))
    }

    @Test
    fun `a debtor gets the notice where the editor, the roulette or an unseen surprise would open`() {
        assertTrue(debtBlocksDay(owesDebt = true, seen = false, emptyAt = null))
    }

    @Test
    fun `a debtor opens a day left empty, which only says so`() {
        assertFalse(debtBlocksDay(owesDebt = true, seen = false, emptyAt = judged))
    }

    @Test
    fun `a debtor builder opens a past day the partner has not seen, read-only`() {
        assertFalse(debtBlocksDay(owesDebt = true, seen = false, emptyAt = null, pastForBuilder = true))
    }
}
