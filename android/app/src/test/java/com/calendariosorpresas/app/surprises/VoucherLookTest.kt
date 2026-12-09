package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A voucher's ticket and state lines: the builder's ticket holds the state as
 * it always read (board Armar-Visto); the recipient's splits it into the
 * ticket's date and a status line, with a hint while it can be redeemed
 * (board Abrir-Vale). Stamps mark a redeemed or an expired one.
 */
class VoucherLookTest {
    @Test
    fun theBuilderKeepsTheFourStateTextsOnTheTicket() {
        assertEquals(
            VoucherLook(ticketLine = "Vale canjeado el 20 de diciembre.", status = null, stamp = VoucherStamp.REDEEMED, hint = null),
            voucherLook(redeemedOn = "20 de diciembre", validUntil = "31 de enero", expired = false, isRecipient = false, redeemable = true),
        )
        assertEquals(
            VoucherLook(ticketLine = "Este vale todavía no se ha canjeado.", status = null, stamp = null, hint = null),
            voucherLook(redeemedOn = null, validUntil = null, expired = false, isRecipient = false, redeemable = true),
        )
        assertEquals(
            VoucherLook(
                ticketLine = "Vencido: valía hasta el 31 de enero. Ya no se puede canjear.",
                status = null,
                stamp = VoucherStamp.EXPIRED,
                hint = null,
            ),
            voucherLook(redeemedOn = null, validUntil = "31 de enero", expired = true, isRecipient = false, redeemable = false),
        )
        assertEquals(
            VoucherLook(ticketLine = "Vale hasta el 31 de enero. Todavía no se ha canjeado.", status = null, stamp = null, hint = null),
            voucherLook(redeemedOn = null, validUntil = "31 de enero", expired = false, isRecipient = false, redeemable = true),
        )
    }

    @Test
    fun theRecipientReadsTheDateOnTheTicketAndTheStateUnderIt() {
        assertEquals(
            VoucherLook(
                ticketLine = "Vale hasta el 31 de enero.",
                status = "Todavía no se ha canjeado.",
                stamp = null,
                hint = "Quien lo armó lo marca como canjeado cuando lo cumpla.",
            ),
            voucherLook(redeemedOn = null, validUntil = "31 de enero", expired = false, isRecipient = true, redeemable = true),
        )
    }

    @Test
    fun theRecipientReadsARedeemedOrExpiredVoucherUnderItsStamp() {
        assertEquals(
            VoucherLook(ticketLine = null, status = "Vale canjeado el 20 de diciembre.", stamp = VoucherStamp.REDEEMED, hint = null),
            voucherLook(redeemedOn = "20 de diciembre", validUntil = "31 de enero", expired = false, isRecipient = true, redeemable = true),
        )
        assertEquals(
            VoucherLook(
                ticketLine = null,
                status = "Vencido: valía hasta el 31 de enero. Ya no se puede canjear.",
                stamp = VoucherStamp.EXPIRED,
                hint = null,
            ),
            voucherLook(redeemedOn = null, validUntil = "31 de enero", expired = true, isRecipient = true, redeemable = false),
        )
        assertEquals("CANJEADO", VoucherStamp.REDEEMED.label)
        assertEquals("VENCIDO", VoucherStamp.EXPIRED.label)
    }

    @Test
    fun theHintOnlyWhileTheBuilderCanStillRedeemIt() {
        // A voucher with no expiry keeps its sentence; its month closed, nobody can redeem it any more.
        val noExpiry = voucherLook(redeemedOn = null, validUntil = null, expired = false, isRecipient = true, redeemable = true)
        assertEquals("Este vale todavía no se ha canjeado.", noExpiry.status)
        assertNull(noExpiry.ticketLine)
        assertEquals("Quien lo armó lo marca como canjeado cuando lo cumpla.", noExpiry.hint)
        val monthClosed = voucherLook(redeemedOn = null, validUntil = "31 de enero", expired = false, isRecipient = true, redeemable = false)
        assertNull(monthClosed.hint)
        assertEquals("Todavía no se ha canjeado.", monthClosed.status)
    }
}
