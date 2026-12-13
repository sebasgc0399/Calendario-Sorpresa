package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.calendar.CoupleDates
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.MonthDay

/**
 * The couple's own dates on `couples/{id}` (U2.1, U2.6 and the contract,
 * odd/tasks/ux-block.md S2, S3 and S5): each member's birthday under their
 * uid as "--MM-DD", and 0 to 2 shared anniversaries, distinct and ascending;
 * how the app reads them, and the «Tu cuenta» settings write.
 */
class CoupleDataTest {
    private val nov3 = MonthDay.of(11, 3)
    private val apr7 = MonthDay.of(4, 7)
    private val jul9 = MonthDay.of(7, 9)
    private val dec4 = MonthDay.of(12, 4)

    @Test
    fun `a couple reads each member's birthday and the anniversaries`() {
        assertEquals(
            Couple(
                id = "couple-1",
                memberUids = listOf("dev", "partner"),
                createdBy = "dev",
                dates = CoupleDates(mapOf("dev" to nov3, "partner" to apr7), listOf(jul9, dec4)),
                inviteCode = null,
            ),
            coupleFrom(
                "couple-1",
                mapOf(
                    "memberUids" to listOf("dev", "partner"),
                    "createdBy" to "dev",
                    "birthdays" to mapOf("dev" to "--11-03", "partner" to "--04-07"),
                    "anniversaries" to listOf("--07-09", "--12-04"),
                ),
            ),
        )
    }

    @Test
    fun `a couple waiting for its partner has only the inviter's birthday and its code`() {
        assertEquals(
            Couple(
                id = "couple-1",
                memberUids = listOf("dev"),
                createdBy = "dev",
                dates = CoupleDates(mapOf("dev" to nov3)),
                inviteCode = "K7P4QX2M",
            ),
            coupleFrom(
                "couple-1",
                mapOf(
                    "memberUids" to listOf("dev"),
                    "createdBy" to "dev",
                    "birthdays" to mapOf("dev" to "--11-03"),
                    "inviteCode" to "K7P4QX2M",
                ),
            ),
        )
    }

    @Test
    fun `29 February is a birthday like any other`() {
        assertEquals(
            CoupleDates(mapOf("a" to MonthDay.of(2, 29))),
            coupleDatesFrom(birthdays = mapOf("a" to "--02-29"), anniversaries = null),
        )
    }

    @Test
    fun `an impossible or unreadable date is left out`() {
        assertEquals(
            CoupleDates(mapOf("c" to apr7), listOf(dec4)),
            coupleDatesFrom(
                birthdays = mapOf("a" to "--02-30", "b" to 7, "c" to "--04-07", 3 to "--05-01"),
                anniversaries = listOf("--04-31", "--12-04", 3, "4 de julio"),
            ),
        )
        assertEquals(CoupleDates.NONE, coupleDatesFrom(birthdays = "--04-07", anniversaries = "--12-04"))
    }

    @Test
    fun `anniversaries read distinct and ascending, at most two`() {
        assertEquals(
            listOf(jul9, dec4),
            coupleDatesFrom(null, listOf("--12-04", "--07-09", "--12-04")).anniversaries,
        )
        assertEquals(
            listOf(MonthDay.of(1, 5), jul9),
            coupleDatesFrom(null, listOf("--12-04", "--07-09", "--01-05")).anniversaries,
        )
    }

    @Test
    fun `the email invitation's fields are no longer read`() {
        // Answer 75 A and U2.1: a couple stored before keeps them; nothing reads them.
        assertEquals(
            Couple(id = "couple-1", memberUids = listOf("dev", "partner"), createdBy = "dev"),
            coupleFrom(
                "couple-1",
                mapOf(
                    "memberUids" to listOf("dev", "partner"),
                    "createdBy" to "dev",
                    "inviterEmail" to "andres.p@gmail.com",
                    "invitedEmail" to "valen.r@gmail.com",
                    "inviterBirthday" to "--11-03",
                ),
            ),
        )
    }

    @Test
    fun `a couple reads each member's own email, and only text entries`() {
        assertEquals(
            mapOf("dev" to "andres.p@gmail.com", "partner" to "valen.r@gmail.com"),
            coupleFrom(
                "couple-1",
                mapOf(
                    "memberUids" to listOf("dev", "partner"),
                    "createdBy" to "dev",
                    "memberEmails" to mapOf("dev" to "andres.p@gmail.com", "partner" to "valen.r@gmail.com", "x" to 3),
                ),
            )?.memberEmails,
        )
        assertEquals(emptyMap<String, String>(), coupleFrom("couple-1", mapOf("memberUids" to listOf("dev")))?.memberEmails)
    }

    @Test
    fun `a document without members is no couple`() {
        assertNull(coupleFrom("couple-1", mapOf("createdBy" to "dev")))
    }

    @Test
    fun `the ledger's listener carries the couple's dates`() {
        val since = Timestamp(1_797_000_000, 0)
        assertEquals(
            Ledger(
                coupleId = "couple-1",
                memberUids = listOf("dev", "partner"),
                payAccounts = mapOf("dev" to "Nequi 3000000000"),
                debtAmount = 50_000,
                xCounts = mapOf("partner" to 3L),
                debts = mapOf("partner" to Debt(amount = 50_000, since = Instant.ofEpochSecond(1_797_000_000))),
                dates = CoupleDates(mapOf("dev" to nov3, "partner" to apr7), listOf(jul9, dec4)),
            ),
            ledgerFrom(
                "couple-1",
                mapOf(
                    "memberUids" to listOf("dev", "partner"),
                    "payAccounts" to mapOf("dev" to "Nequi 3000000000"),
                    "debtAmount" to 50_000L,
                    "xCounts" to mapOf("partner" to 3L),
                    "debts" to mapOf("partner" to mapOf("amount" to 50_000L, "since" to since)),
                    "birthdays" to mapOf("dev" to "--11-03", "partner" to "--04-07"),
                    "anniversaries" to listOf("--07-09", "--12-04"),
                ),
            ),
        )
    }

    @Test
    fun `the ledger reads as before when the couple has no dates`() {
        assertEquals(
            Ledger(
                coupleId = "couple-1",
                memberUids = listOf("dev", "partner"),
                payAccounts = emptyMap(),
                debtAmount = null,
                xCounts = emptyMap(),
                debts = emptyMap(),
            ),
            ledgerFrom("couple-1", mapOf("memberUids" to listOf("dev", "partner"))),
        )
        assertNull(ledgerFrom("couple-1", mapOf("payAccounts" to emptyMap<String, String>())))
    }

    @Test
    fun `the settings write any mix of the user's own account, own birthday and the anniversaries`() {
        assertEquals(
            mapOf(
                "payAccounts.ana" to "Nequi 3000000000",
                "birthdays.ana" to "--04-07",
                "anniversaries" to listOf("--07-09", "--12-04"),
            ),
            coupleSettingsWrite("ana", account = "Nequi 3000000000", birthday = apr7, anniversaries = listOf(jul9, dec4)),
        )
        assertEquals(mapOf("birthdays.ana" to "--02-29"), coupleSettingsWrite("ana", birthday = MonthDay.of(2, 29)))
        assertEquals(mapOf("anniversaries" to listOf("--12-04")), coupleSettingsWrite("ana", anniversaries = listOf(dec4)))
        assertEquals(emptyMap<String, Any>(), coupleSettingsWrite("ana"))
    }

    @Test
    fun `the account alone is the ledger's own settings write`() {
        assertEquals(
            ledgerSettingsWrite(uid = "ana", account = "Nequi 3000000000"),
            coupleSettingsWrite("ana", account = "Nequi 3000000000"),
        )
    }

    @Test
    fun `an empty list clears the anniversaries`() {
        assertEquals(mapOf("anniversaries" to emptyList<String>()), coupleSettingsWrite("ana", anniversaries = emptyList()))
    }

    @Test
    fun `anniversaries are written distinct and ascending`() {
        assertEquals(
            mapOf("anniversaries" to listOf("--07-09", "--12-04")),
            coupleSettingsWrite("ana", anniversaries = listOf(dec4, jul9, dec4)),
        )
    }

    @Test
    fun `a third anniversary is refused before writing`() {
        assertThrows(IllegalArgumentException::class.java) {
            coupleSettingsWrite("ana", anniversaries = listOf(jul9, dec4, MonthDay.of(1, 5)))
        }
    }
}
