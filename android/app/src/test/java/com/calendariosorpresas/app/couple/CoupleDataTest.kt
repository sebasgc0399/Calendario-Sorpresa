package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.calendar.CoupleDates
import com.calendariosorpresas.app.calendar.PersonalDay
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
                "anniversaryNames" to emptyMap<String, String>(),
            ),
            coupleSettingsWrite(
                "ana",
                account = "Nequi 3000000000",
                birthday = apr7,
                anniversaries = Anniversaries(listOf(jul9, dec4), emptyMap()),
            ),
        )
        assertEquals(mapOf("birthdays.ana" to "--02-29"), coupleSettingsWrite("ana", birthday = MonthDay.of(2, 29)))
        assertEquals(
            mapOf("anniversaries" to listOf("--12-04"), "anniversaryNames" to emptyMap<String, String>()),
            coupleSettingsWrite("ana", anniversaries = Anniversaries(listOf(dec4), emptyMap())),
        )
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
        assertEquals(
            mapOf("anniversaries" to emptyList<String>(), "anniversaryNames" to emptyMap<String, String>()),
            coupleSettingsWrite("ana", anniversaries = Anniversaries(emptyList(), emptyMap())),
        )
    }

    @Test
    fun `anniversaries are written distinct and ascending`() {
        assertEquals(
            mapOf("anniversaries" to listOf("--07-09", "--12-04"), "anniversaryNames" to emptyMap<String, String>()),
            coupleSettingsWrite("ana", anniversaries = Anniversaries(listOf(dec4, jul9, dec4), emptyMap())),
        )
    }

    @Test
    fun `a third anniversary is refused before writing`() {
        assertThrows(IllegalArgumentException::class.java) {
            coupleSettingsWrite("ana", anniversaries = Anniversaries(listOf(jul9, dec4, MonthDay.of(1, 5)), emptyMap()))
        }
    }

    // ── The dates' names (special-day-names S3, answers 102 and 104) ──

    @Test
    fun `a couple reads its dates' names`() {
        val stored = mapOf(
            "memberUids" to listOf("dev", "partner"),
            "anniversaries" to listOf("--07-09", "--12-04"),
            "anniversaryNames" to mapOf("--07-09" to "El día que nos conocimos"),
        )
        val dates = CoupleDates(anniversaries = listOf(jul9, dec4), anniversaryNames = mapOf(jul9 to "El día que nos conocimos"))
        assertEquals(dates, coupleFrom("couple-1", stored)?.dates)
        assertEquals(dates, ledgerFrom("couple-1", stored)?.dates)
    }

    @Test
    fun `a name is read only for one of the dates, and only as the rules store it`() {
        val names = coupleDatesFrom(
            birthdays = null,
            anniversaries = listOf("--07-09", "--12-04"),
            anniversaryNames = mapOf(
                "--07-09" to "Nos conocimos",
                "--12-04" to "   ",
                "--01-05" to "Not one of them",
                "--02-30" to "Not a day",
            ),
        ).anniversaryNames
        assertEquals(mapOf(jul9 to "Nos conocimos"), names)
        listOf("Dos\nlíneas", "Dos\rlíneas", "x".repeat(31), 7).forEach { name ->
            assertEquals(
                emptyMap<MonthDay, String>(),
                coupleDatesFrom(null, listOf("--07-09"), mapOf("--07-09" to name)).anniversaryNames,
            )
        }
        assertEquals(emptyMap<MonthDay, String>(), coupleDatesFrom(null, listOf("--07-09"), "--07-09").anniversaryNames)
    }

    @Test
    fun `a date with no name is named Aniversario`() {
        val dates = CoupleDates(anniversaries = listOf(jul9, dec4), anniversaryNames = mapOf(jul9 to "Nos conocimos"))
        assertEquals("Nos conocimos", dates.anniversaryName(jul9))
        assertEquals("Aniversario", dates.anniversaryName(dec4))
    }

    @Test
    fun `the dates are written with their names in the same write, as one whole map`() {
        assertEquals(
            mapOf(
                "anniversaries" to listOf("--07-09", "--12-04"),
                "anniversaryNames" to mapOf("--07-09" to "El día que nos conocimos", "--12-04" to "Boda"),
            ),
            coupleSettingsWrite(
                "ana",
                anniversaries = Anniversaries(listOf(dec4, jul9), mapOf(dec4 to "Boda", jul9 to "El día que nos conocimos")),
            ),
        )
    }

    @Test
    fun `a name for a date not written is left out`() {
        // Removing a date removes its name in the same write, or the rules refuse it.
        assertEquals(
            mapOf("anniversaries" to listOf("--12-04"), "anniversaryNames" to emptyMap<String, String>()),
            coupleSettingsWrite("ana", anniversaries = Anniversaries(listOf(dec4), mapOf(jul9 to "Nos conocimos"))),
        )
    }

    @Test
    fun `a name counts characters, not UTF-16 units`() {
        // 30 emoji are 30 characters and 60 UTF-16 units: the rules take them.
        val thirty = "🎂".repeat(30)
        assertEquals(
            mapOf("--12-04" to thirty),
            coupleSettingsWrite("ana", anniversaries = Anniversaries(listOf(dec4), mapOf(dec4 to thirty)))["anniversaryNames"],
        )
        assertEquals(30, MAX_ANNIVERSARY_NAME)
    }

    @Test
    fun `a name the rules refuse is refused before writing`() {
        listOf("x".repeat(31), "🎂".repeat(31), "Dos\nlíneas", " Boda", "").forEach { name ->
            assertThrows(IllegalArgumentException::class.java) {
                coupleSettingsWrite("ana", anniversaries = Anniversaries(listOf(dec4), mapOf(dec4 to name)))
            }
        }
    }

    @Test
    fun `a typed name is stored on one line, its spaces collapsed and its ends trimmed`() {
        assertEquals("El día que nos conocimos", anniversaryNameOf("  El día   que\nnos\r\nconocimos "))
        assertEquals("Boda", anniversaryNameOf("Boda"))
    }

    @Test
    fun `every Unicode line break reads as a space`() {
        assertEquals(
            "Nos conocimos ya hoy y siempre",
            anniversaryNameOf("Nos\u000Bconocimos\u000Cya\u0085hoy y siempre"),
        )
    }

    @Test
    fun `runs of Unicode separators collapse to one space, and a name of only separators is no entry`() {
        assertEquals("Nos conocimos", anniversaryNameOf(" Nos   conocimos　"))
        listOf(" ", "  ", " ", "\u0085 　").forEach { raw -> assertNull(raw, anniversaryNameOf(raw)) }
    }

    @Test
    fun `a stored name with a Unicode line break, or only separators, is not read`() {
        listOf("Nos conocimos", "Nos\u0085conocimos", "Nos\u000Bconocimos", "  ").forEach { name ->
            assertEquals(
                name,
                emptyMap<MonthDay, String>(),
                coupleDatesFrom(null, listOf("--07-09"), mapOf("--07-09" to name)).anniversaryNames,
            )
        }
        // A non-breaking space between words is still a name.
        assertEquals(
            mapOf(jul9 to "Nos conocimos"),
            coupleDatesFrom(null, listOf("--07-09"), mapOf("--07-09" to "Nos conocimos")).anniversaryNames,
        )
    }

    @Test
    fun `a name with a Unicode line break, or only separators, is refused before writing`() {
        listOf("Dos líneas", "Dos\u0085líneas", " ").forEach { name ->
            assertThrows(name, IllegalArgumentException::class.java) {
                coupleSettingsWrite("ana", anniversaries = Anniversaries(listOf(dec4), mapOf(dec4 to name)))
            }
        }
    }

    @Test
    fun `an empty name, or Aniversario in any case, is no entry`() {
        listOf("", "   ", "\n", "Aniversario", "aniversario", " ANIVERSARIO ").forEach { raw ->
            assertNull(raw, anniversaryNameOf(raw))
        }
        assertEquals("Aniversario de novios", anniversaryNameOf("Aniversario de novios"))
    }

    // ── Personal days (special-day-names S9) ──

    @Test
    fun `a couple reads each member's personal days`() {
        val stored = mapOf(
            "memberUids" to listOf("dev", "partner"),
            "personalDays" to mapOf(
                "dev" to listOf("engineers-day-co", "womens-day"),
                "partner" to listOf("mothers-day-mx"),
            ),
        )
        val dates = CoupleDates(
            personalDays = mapOf(
                "dev" to listOf(PersonalDay.WOMENS_DAY, PersonalDay.ENGINEERS_DAY_CO),
                "partner" to listOf(PersonalDay.MOTHERS_DAY_MX),
            ),
        )
        assertEquals(dates, coupleFrom("couple-1", stored)?.dates)
        assertEquals(dates, ledgerFrom("couple-1", stored)?.dates)
    }

    @Test
    fun `unknown ids and repeats are dropped, and anything but a list is ignored`() {
        assertEquals(
            mapOf("a" to listOf(PersonalDay.WOMENS_DAY, PersonalDay.MOTHERS_DAY_CO)),
            coupleDatesFrom(
                birthdays = null,
                anniversaries = null,
                personalDays = mapOf(
                    "a" to listOf("mothers-day-co", "teachers-day", "womens-day", "mothers-day-co", 7),
                    "b" to "womens-day",
                    "c" to mapOf("0" to "womens-day"),
                    "d" to listOf("teachers-day"),
                    "e" to emptyList<String>(),
                    3 to listOf("womens-day"),
                ),
            ).personalDays,
        )
        listOf("womens-day", listOf("womens-day"), 7).forEach { raw ->
            assertEquals(emptyMap<String, List<PersonalDay>>(), coupleDatesFrom(null, null, null, raw).personalDays)
        }
    }

    @Test
    fun `a couple with no personal days reads as before`() {
        val stored = mapOf("memberUids" to listOf("dev", "partner"), "birthdays" to mapOf("dev" to "--11-03"))
        assertEquals(CoupleDates(mapOf("dev" to nov3)), coupleFrom("couple-1", stored)?.dates)
        assertEquals(CoupleDates(mapOf("dev" to nov3)), ledgerFrom("couple-1", stored)?.dates)
    }

    @Test
    fun `a member writes their own whole list of personal days, distinct and in a stable order`() {
        assertEquals(
            mapOf("personalDays.ana" to listOf("womens-day", "mothers-day-co")),
            coupleSettingsWrite(
                "ana",
                personalDays = listOf(PersonalDay.MOTHERS_DAY_CO, PersonalDay.WOMENS_DAY, PersonalDay.MOTHERS_DAY_CO),
            ),
        )
        assertEquals(
            mapOf("birthdays.ana" to "--04-07", "personalDays.ana" to listOf("engineers-day-mx")),
            coupleSettingsWrite("ana", birthday = apr7, personalDays = listOf(PersonalDay.ENGINEERS_DAY_MX)),
        )
    }

    @Test
    fun `an empty list clears the member's personal days, and none leaves them as they are`() {
        assertEquals(mapOf("personalDays.ana" to emptyList<String>()), coupleSettingsWrite("ana", personalDays = emptyList()))
        assertEquals(mapOf("birthdays.ana" to "--04-07"), coupleSettingsWrite("ana", birthday = apr7, personalDays = null))
    }
}
