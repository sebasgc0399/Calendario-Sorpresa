package com.calendariosorpresas.app.couple

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.time.MonthDay
import java.util.Random

/**
 * Pairing by code (U3 and the contract, odd/tasks/ux-block.md S4 and S5):
 * the code itself, the invitation's states, and each batch exactly as the
 * rules accept it (engram odd/ux-block/contract-rules, with 30432b6).
 */
class InvitesTest {
    private val apr7 = MonthDay.of(4, 7)
    private val made = Instant.parse("2026-12-12T15:00:00Z")

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    // The code: 8 characters of Crockford's base32, 40 bits from SecureRandom.

    @Test
    fun `a code spells its 40 bits five at a time, in Crockford's alphabet`() {
        assertEquals("00000000", inviteCodeOf(bytes(0, 0, 0, 0, 0)))
        assertEquals("ZZZZZZZZ", inviteCodeOf(bytes(0xFF, 0xFF, 0xFF, 0xFF, 0xFF)))
        assertEquals("11111111", inviteCodeOf(bytes(0x08, 0x42, 0x10, 0x84, 0x21)))
        assertEquals("K7P4QX2M", inviteCodeOf(bytes(0x99, 0xEC, 0x4B, 0xF4, 0x54)))
    }

    @Test
    fun `a new code takes 40 bits from its random source`() {
        val drawn = ByteArray(5).also(Random(42)::nextBytes)
        assertEquals(inviteCodeOf(drawn), newInviteCode(Random(42)))
    }

    @Test
    fun `every new code is 8 uppercase characters of the alphabet`() {
        val random = SecureRandom()
        repeat(2_000) {
            val code = newInviteCode(random)
            assertTrue(code, code.matches(Regex("^[0-9A-HJKMNP-TV-Z]{8}$")))
        }
        assertTrue(newInviteCode().matches(Regex("^[0-9A-HJKMNP-TV-Z]{8}$")))
    }

    @Test
    fun `a code shows in two halves`() {
        assertEquals("K7P4·QX2M", displayCode("K7P4QX2M"))
    }

    @Test
    fun `typing a code uppercases it and drops the separator and spaces`() {
        assertEquals("K7P4", codeInput("k7p4·"))
        assertEquals("K7P4QX2M", codeInput(" k7p4 · qx2m\n"))
        assertEquals("K7P4QX2M", parseInviteCode("k7p4qx2m"))
        assertEquals("K7P4QX2M", parseInviteCode("K7P4·QX2M"))
        // A pasted code, with the spaces a message may add around it.
        assertEquals("K7P4QX2M", parseInviteCode("  K7P4 QX2M  "))
    }

    @Test
    fun `text that is not a code is refused`() {
        assertNull(parseInviteCode(""))
        assertNull(parseInviteCode("K7P4QX2"))
        assertNull(parseInviteCode("K7P4QX2MM"))
        // I, L, O and U are not in the alphabet.
        assertNull(parseInviteCode("ILOU2345"))
        assertNull(parseInviteCode("K7P4-QX2M"))
    }

    @Test
    fun `an invitation expires 7 days after it was made, to the instant`() {
        assertFalse(isInviteExpired(made, made))
        assertFalse(isInviteExpired(made, made + Duration.ofDays(7) - Duration.ofMillis(1)))
        assertTrue(isInviteExpired(made, made + Duration.ofDays(7)))
        assertTrue(isInviteExpired(made, made + Duration.ofDays(30)))
    }

    // Reading an invitation and what it leads to (P3).

    private val invite = StoredInvite(
        code = "K7P4QX2M",
        coupleId = "couple-1",
        inviterUid = "ana",
        inviterName = "Ana Pérez",
        createdAt = made,
    )

    @Test
    fun `an invite reads its four fields`() {
        assertEquals(
            invite,
            inviteFrom(
                "K7P4QX2M",
                mapOf(
                    "coupleId" to "couple-1",
                    "inviterUid" to "ana",
                    "inviterName" to "Ana Pérez",
                    "createdAt" to Timestamp(made.epochSecond, 0),
                ),
            ),
        )
    }

    @Test
    fun `an invite missing a field is unreadable`() {
        val complete = mapOf(
            "coupleId" to "couple-1",
            "inviterUid" to "ana",
            "inviterName" to "Ana Pérez",
            "createdAt" to Timestamp(made.epochSecond, 0),
        )
        for (key in complete.keys) assertNull(key, inviteFrom("K7P4QX2M", complete - key))
    }

    @Test
    fun `a missing invitation was used, revoked or never made`() {
        assertEquals(InviteLookup.Missing, inviteVerdict(null, "beto", made))
    }

    @Test
    fun `an expired invitation is refused`() {
        assertEquals(InviteLookup.Expired, inviteVerdict(invite, "beto", made + Duration.ofDays(7)))
        // Even the inviter's own: the code no longer works for anyone.
        assertEquals(InviteLookup.Expired, inviteVerdict(invite, "ana", made + Duration.ofDays(7)))
    }

    @Test
    fun `the inviter's own code is told apart`() {
        assertEquals(InviteLookup.Own, inviteVerdict(invite, "ana", made + Duration.ofDays(1)))
    }

    @Test
    fun `a live invitation from someone else is valid, with the inviter's name`() {
        val verdict = inviteVerdict(invite, "beto", made + Duration.ofDays(7) - Duration.ofSeconds(1))
        assertEquals(InviteLookup.Valid(invite), verdict)
        assertEquals("Ana Pérez", (verdict as InviteLookup.Valid).invite.inviterName)
    }

    @Test
    fun `the inviter's name is the Google display name, else the email`() {
        assertEquals("Ana Pérez", inviterName("Ana Pérez", "ana@gmail.com"))
        assertEquals("ana@gmail.com", inviterName(null, "ana@gmail.com"))
        assertNull(inviterName(null, null))
    }

    @Test
    fun `the inviter's name is read from the token's claims as the rules read them`() {
        // The rules compare inviterName with token.get('name', token.email): a
        // name claim that is not text is no name, and an empty one is kept.
        assertEquals("ana@gmail.com", inviterName(tokenName = 42, tokenEmail = "ana@gmail.com"))
        assertEquals("", inviterName(tokenName = "", tokenEmail = "ana@gmail.com"))
        assertNull(inviterName(tokenName = null, tokenEmail = 7))
    }

    @Test
    fun `the token is refreshed only when the name on it is not the one on the phone`() {
        assertFalse(tokenNeedsRefresh(tokenName = "Ana Pérez", displayName = "Ana Pérez"))
        assertFalse(tokenNeedsRefresh(tokenName = null, displayName = null))
        assertTrue(tokenNeedsRefresh(tokenName = "Ana", displayName = "Ana Pérez"))
        assertTrue(tokenNeedsRefresh(tokenName = null, displayName = "Ana Pérez"))
    }

    // The batches, key by key.

    @Test
    fun `inviting creates the couple with only the inviter, and its invite, in one batch`() {
        assertEquals(
            listOf(
                BatchWrite.Set(
                    "couples/couple-1",
                    mapOf(
                        "memberUids" to listOf("ana"),
                        "createdBy" to "ana",
                        "createdAt" to FieldOp.ServerTime,
                        "birthdays" to mapOf("ana" to "--04-07"),
                        "inviteCode" to "K7P4QX2M",
                        // 3ca0f7a: the creator's own entry, their token's email (U3.9).
                        "memberEmails" to mapOf("ana" to "ana@gmail.com"),
                    ),
                ),
                BatchWrite.Set(
                    "invites/K7P4QX2M",
                    mapOf(
                        "coupleId" to "couple-1",
                        "inviterUid" to "ana",
                        "inviterName" to "Ana Pérez",
                        "createdAt" to FieldOp.ServerTime,
                    ),
                ),
            ),
            inviteBatch(
                coupleId = "couple-1",
                uid = "ana",
                email = "ana@gmail.com",
                birthday = apr7,
                code = "K7P4QX2M",
                inviterName = "Ana Pérez",
            ),
        )
    }

    private val newInvite = BatchWrite.Set(
        "invites/ZZZZ0000",
        mapOf("coupleId" to "couple-1", "inviterUid" to "ana", "inviterName" to "Ana Pérez", "createdAt" to FieldOp.ServerTime),
    )

    @Test
    fun `a new invitation deletes the old invite it read, makes the new one and names it on the couple`() {
        assertEquals(
            listOf(
                BatchWrite.Delete("invites/K7P4QX2M"),
                newInvite,
                BatchWrite.Update("couples/couple-1", mapOf("inviteCode" to "ZZZZ0000")),
            ),
            newInvitationBatch("couple-1", "ana", old = invite, code = "ZZZZ0000", inviterName = "Ana Pérez"),
        )
    }

    @Test
    fun `an old invite not read, or now another couple's, is left alone`() {
        val expected = listOf(newInvite, BatchWrite.Update("couples/couple-1", mapOf("inviteCode" to "ZZZZ0000")))
        assertEquals(expected, newInvitationBatch("couple-1", "ana", old = null, code = "ZZZZ0000", inviterName = "Ana Pérez"))
        val remade = invite.copy(coupleId = "couple-2", inviterUid = "carla")
        assertEquals(expected, newInvitationBatch("couple-1", "ana", old = remade, code = "ZZZZ0000", inviterName = "Ana Pérez"))
    }

    @Test
    fun `revoking deletes the old invite it read and removes the couple's code`() {
        assertEquals(
            listOf(
                BatchWrite.Delete("invites/K7P4QX2M"),
                BatchWrite.Update("couples/couple-1", mapOf("inviteCode" to FieldOp.Remove)),
            ),
            revokeBatch("couple-1", old = invite),
        )
        assertEquals(
            listOf(BatchWrite.Update("couples/couple-1", mapOf("inviteCode" to FieldOp.Remove))),
            revokeBatch("couple-1", old = invite.copy(coupleId = "couple-2")),
        )
    }

    @Test
    fun `withdrawing an invitation deletes its invite it read and the one-member couple`() {
        assertEquals(
            listOf(BatchWrite.Delete("invites/K7P4QX2M"), BatchWrite.Delete("couples/couple-1")),
            withdrawBatch("couple-1", old = invite),
        )
        assertEquals(listOf(BatchWrite.Delete("couples/couple-1")), withdrawBatch("couple-1", old = null))
    }

    @Test
    fun `joining adds only the joiner, their birthday and email and removes the code, and deletes the invite`() {
        assertEquals(
            listOf(
                BatchWrite.Update(
                    "couples/couple-1",
                    mapOf(
                        "memberUids" to FieldOp.AddToList("beto"),
                        "birthdays.beto" to "--04-07",
                        "inviteCode" to FieldOp.Remove,
                        // 3ca0f7a: nobody joins unseen (U3.9).
                        "memberEmails.beto" to "beto@gmail.com",
                    ),
                ),
                BatchWrite.Delete("invites/K7P4QX2M"),
            ),
            joinBatch(invite, uid = "beto", email = "beto@gmail.com", birthday = apr7),
        )
    }

    private fun couple(id: String, members: List<String>, createdBy: String = members.first()) =
        Couple(id = id, memberUids = members, createdBy = createdBy)

    @Test
    fun `a joiner already in a couple of two is refused before any write`() {
        assertEquals(
            JoinResult.AlreadyPaired,
            joinRefusal("beto", invite, myCouples = listOf(couple("couple-9", listOf("beto", "dora")))),
        )
    }

    @Test
    fun `joining one's own invitation is refused before any write`() {
        assertEquals(JoinResult.Own, joinRefusal("ana", invite, myCouples = listOf(couple("couple-1", listOf("ana")))))
    }

    @Test
    fun `a joiner with only their own pending invitation may join`() {
        assertNull(joinRefusal("beto", invite, myCouples = listOf(couple("couple-5", listOf("beto")))))
        assertNull(joinRefusal("beto", invite, myCouples = emptyList()))
    }

    @Test
    fun `the joiner's own pending invitations are the ones withdrawn`() {
        val mine = listOf(
            couple("couple-5", listOf("beto")),
            couple("couple-6", listOf("beto")),
        )
        assertEquals(listOf("couple-5", "couple-6"), ownPendingCouples("beto", mine).map { it.id })
        assertEquals(emptyList<Couple>(), ownPendingCouples("beto", listOf(couple("couple-9", listOf("beto", "dora")))))
    }

    @Test
    fun `the batch's values become Firestore's own sentinels`() {
        assertSame(FieldValue.serverTimestamp(), firestoreValue(FieldOp.ServerTime))
        assertSame(FieldValue.delete(), firestoreValue(FieldOp.Remove))
        assertEquals("--04-07", firestoreValue("--04-07"))
        assertEquals(listOf("ana"), firestoreValue(listOf("ana")))
        assertTrue(firestoreValue(FieldOp.AddToList("beto")) is FieldValue)
    }
}
