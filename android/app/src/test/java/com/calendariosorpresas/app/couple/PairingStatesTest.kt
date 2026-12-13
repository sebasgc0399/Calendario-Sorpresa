package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.calendar.CoupleDates
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.MonthDay

/** The pairing screens' states and their moves (U3.4, P1-P5), without Compose or Firestore. */
class PairingStatesTest {
    private val made = Instant.parse("2026-12-12T10:00:00Z")
    private val april7 = MonthDay.of(4, 7)
    private val november3 = MonthDay.of(11, 3)
    private val invite = StoredInvite("K7P4QX2M", "couple-1", "dev", "Andrés", made)

    // P1 «Para empezar»

    @Test
    fun `P1's «Invitar» waits for a complete birthday`() {
        assertFalse(inviteEnabled(null))
        assertTrue(inviteEnabled(april7))
    }

    @Test
    fun `the unpaired home is P1 with no couple, P2 while waiting, and nothing once paired`() {
        assertEquals(HomePage.Start, homeOf(CoupleStatus.Single, invite = null, now = made))
        val waiting = Couple("couple-1", listOf("dev"), "dev", inviteCode = "K7P4QX2M")
        assertEquals(
            HomePage.Invitation(waiting, InvitationState.Ready("K7P4QX2M", made.plus(Duration.ofDays(7)))),
            homeOf(CoupleStatus.Waiting(waiting), invite, now = made.plusSeconds(60)),
        )
        assertNull(homeOf(CoupleStatus.Paired(waiting.copy(memberUids = listOf("dev", "partner"))), invite = null, now = made))
    }

    // P2 «Tu invitación»

    @Test
    fun `a stored invitation is ready until 7 days after it was made, then expired`() {
        assertEquals(InvitationState.Ready("K7P4QX2M", made.plus(Duration.ofDays(7))), invitationOf(invite, made))
        assertEquals(InvitationState.Expired, invitationOf(invite, made.plus(Duration.ofDays(7))))
    }

    @Test
    fun `a couple with no code or no invite has no invitation that works`() {
        assertEquals(InvitationState.Expired, invitationOf(null, made))
    }

    @Test
    fun `a code just written is ready for 7 days from now`() {
        assertEquals(InvitationState.Ready("0123ABCD", made.plus(Duration.ofDays(7))), invitationWritten("0123ABCD", made))
    }

    @Test
    fun `a ready invitation expires when its time comes, and nothing else moves with the clock`() {
        val ready = invitationWritten("K7P4QX2M", made)
        assertEquals(ready, invitationAt(ready, made.plus(Duration.ofDays(7)).minusMillis(1)))
        assertEquals(InvitationState.Expired, invitationAt(ready, made.plus(Duration.ofDays(7))))
        for (state in listOf(InvitationState.Creating, InvitationState.Expired, InvitationState.Joined, InvitationState.Failed(InvitationRequest.RENEW))) {
            assertEquals(state, invitationAt(state, made.plus(Duration.ofDays(30))))
        }
    }

    @Test
    fun `only a ready invitation is shared or copied, and only a settled one is replaced`() {
        val ready = invitationWritten("K7P4QX2M", made)
        assertTrue(canShare(ready))
        assertTrue(canRenew(ready))
        assertTrue(canRenew(InvitationState.Expired))
        assertFalse(canShare(InvitationState.Expired))
        for (state in listOf(InvitationState.Creating, InvitationState.Joined, InvitationState.Failed(InvitationRequest.CREATE))) {
            assertFalse(canShare(state))
            assertFalse(canRenew(state))
        }
    }

    @Test
    fun `only the inviter's own invitation is listened to, until the partner joins`() {
        val couple = Couple("couple-1", listOf("dev"), "dev", inviteCode = "K7P4QX2M")
        assertEquals("couple-1", listenedCouple(HomePage.Invitation(couple, invitationWritten("K7P4QX2M", made))))
        assertEquals("couple-1", listenedCouple(HomePage.Invitation(couple, InvitationState.Expired)))
        assertEquals("couple-1", listenedCouple(HomePage.Invitation(couple, InvitationState.Failed(InvitationRequest.RENEW))))
        assertNull(listenedCouple(HomePage.Invitation(couple, InvitationState.Joined)))
        assertNull(listenedCouple(HomePage.Invitation(null, InvitationState.Creating)))
        assertNull(listenedCouple(HomePage.Start))
    }

    // P3, the code

    @Test
    fun `the code field uppercases, drops the separator and spaces, and holds 8 characters`() {
        assertEquals("K7P", codeFieldText("k7p"))
        assertEquals("K7P4QX2M", codeFieldText("k7p4·qx2m"))
        assertEquals("K7P4QX2M", codeFieldText(" K7P4 QX2M "))
        assertEquals("K7P4QX2M", codeFieldText("K7P4QX2M9"))
    }

    @Test
    fun `pasting the invitation's link fills in its code`() {
        assertEquals("K7P4QX2M", codeFieldText("https://calendario-sorpresa.web.app/i/k7p4qx2m"))
        assertEquals("K7P4QX2M", codeFieldText(" https://calendario-sorpresa.web.app/i/K7P4QX2M/ "))
    }

    // B1: P3 refused the message «Compartir enlace» sends.
    @Test
    fun `pasting the whole shared message fills in its code`() {
        assertEquals("K7P4QX2M", codeFieldText(inviteShareMessage("K7P4QX2M")))
    }

    @Test
    fun `a hyphen splits a code's halves as the separator does`() {
        assertEquals("K7P4QX2M", codeFieldText("K7P4-QX2M"))
        assertEquals("K7P4QX2M", codeFieldText("k7p4 - qx2m"))
    }

    @Test
    fun `a pasted text's link is found anywhere in it, and else the code after «código»`() {
        assertEquals("K7P4QX2M", codeFieldText("mira esto: https://calendario-sorpresa.web.app/i/K7P4QX2M, ¿vale?"))
        assertEquals("K7P4QX2M", codeFieldText("Únete con el código K7P4·QX2M porfa"))
        assertEquals("K7P4QX2M", codeFieldText("(codigo k7p4-qx2m)"))
    }

    @Test
    fun `a text with neither a link nor «código» goes through the normaliser as before`() {
        assertEquals("HOLAQUET", codeFieldText("hola que tal"))
    }

    @Test
    fun `the code checks itself once it has 8 characters`() {
        assertEquals(CodeEntryState.Typing, codeEntryFor(""))
        assertEquals(CodeEntryState.Typing, codeEntryFor("K7P4QX2"))
        assertEquals(CodeEntryState.Checking("K7P4QX2M"), codeEntryFor("K7P4QX2M"))
    }

    @Test
    fun `each lookup leads to its own state`() {
        assertEquals(CodeEntryState.Unusable, codeEntryOf(InviteLookup.Invalid))
        assertEquals(CodeEntryState.Unusable, codeEntryOf(InviteLookup.Missing))
        assertEquals(CodeEntryState.Unusable, codeEntryOf(InviteLookup.Expired))
        assertEquals(CodeEntryState.Own, codeEntryOf(InviteLookup.Own))
        assertEquals(CodeEntryState.AlreadyPaired, codeEntryOf(InviteLookup.AlreadyPaired))
        assertEquals(CodeEntryState.Valid(invite), codeEntryOf(InviteLookup.Valid(invite)))
    }

    @Test
    fun `the field shows a code in its two halves once it passes the first`() {
        assertNull(separatorAt(0))
        assertNull(separatorAt(3))
        assertNull(separatorAt(4))
        assertEquals(4, separatorAt(5))
        assertEquals(4, separatorAt(8))
    }

    // P4, joining

    @Test
    fun `P4's «Unirme» waits for a birthday and is not pressed twice`() {
        assertFalse(joinEnabled(null, JoinState.Choosing))
        assertTrue(joinEnabled(april7, JoinState.Choosing))
        for (state in listOf(JoinState.Joining, JoinState.Failed, JoinState.Own, JoinState.AlreadyPaired, JoinState.Joined)) {
            assertFalse(joinEnabled(april7, state))
        }
    }

    @Test
    fun `each join result leads to its own state`() {
        assertEquals(JoinState.Joined, joinStateOf(JoinResult.Joined))
        assertEquals(JoinState.Own, joinStateOf(JoinResult.Own))
        assertEquals(JoinState.AlreadyPaired, joinStateOf(JoinResult.AlreadyPaired))
    }

    // Advisory 1: back or a new link while «Unirme» runs would cancel the join's writes mid-flight.
    @Test
    fun `back from P3 or P4 waits while «Unirme» runs`() {
        assertTrue(backLeavesEntry(joining = false))
        assertFalse(backLeavesEntry(joining = true))
    }

    @Test
    fun `a link's code waits while «Unirme» runs, and opens P3 once the join settles`() {
        assertFalse(linkOpensCode(HomePage.Start, together = false, joining = true))
        assertTrue(linkOpensCode(HomePage.Start, together = false, joining = false))
    }

    @Test
    fun `a link's code opens P3 only over an unpaired home, and never over P5`() {
        val waiting = HomePage.Invitation(null, InvitationState.Creating)
        assertTrue(linkOpensCode(waiting, together = false, joining = false))
        assertFalse(linkOpensCode(null, together = false, joining = false))
        assertFalse(linkOpensCode(waiting.copy(state = InvitationState.Joined), together = false, joining = false))
        assertFalse(linkOpensCode(HomePage.Start, together = true, joining = false))
    }

    // Advisory 6: a rotation on P3 or P4 kept neither the page nor a link's code.
    @Test
    fun `P3 with its link's code and P4 with its invite survive a rotation`() {
        listOf(EntryPage.Code(null), EntryPage.Code("K7P4QX2M"), EntryPage.Join(invite)).forEach { entry ->
            assertEquals(entry, restoredEntry(savedEntry(entry)))
        }
    }

    @Test
    fun `P5 is not kept through a rotation, nor is the home`() {
        assertNull(savedEntry(EntryPage.Together(listOf(april7, november3), TogetherArrival.JOINER, "couple-1")))
        assertNull(savedEntry(null))
        assertNull(restoredEntry(null))
    }

    // Advisory 7: offline, P2 showed from the cache at 0cc10a4.
    // Firestore's own exception cannot be built on the JVM (its codes need Android), so a stand-in plays it.
    private class Offline : Exception("offline")

    private suspend fun pending(fromServer: suspend (String) -> StoredInvite?, fromCache: suspend (String) -> StoredInvite?) =
        pendingInviteFor("K7P4QX2M", fromServer, fromCache, serverFailed = { it is Offline })

    @Test
    fun `P2's invite comes from the server, and from the cache when the server can't be read`() = runBlocking {
        val cached = invite.copy(inviterName = "cached")
        assertEquals(invite, pending(fromServer = { invite }, fromCache = { cached }))
        assertEquals(cached, pending(fromServer = { throw Offline() }, fromCache = { cached }))
    }

    @Test
    fun `P2's invite fails only when neither the server nor the cache has it`() = runBlocking {
        val failed = runCatching { pending(fromServer = { throw Offline() }, fromCache = { throw Offline() }) }
        assertTrue(failed.exceptionOrNull() is Offline)
    }

    @Test
    fun `any other failure of the server's read is not hidden by the cache`() = runBlocking {
        val failed = runCatching { pending(fromServer = { throw IllegalStateException("bug") }, fromCache = { invite }) }
        assertTrue(failed.exceptionOrNull() is IllegalStateException)
    }

    // P5, together

    @Test
    fun `the joiner's sheet on P5 is the date they picked on P4, on the right after the inviter's`() {
        val couple = Couple("couple-1", listOf("dev", "partner"), "dev", CoupleDates(mapOf("dev" to november3, "partner" to april7)))
        assertEquals(listOf(november3, april7), joinerPages(couple, april7))
        // A couple read before the joiner's date landed still fills the joiner's own sheet.
        val early = couple.copy(dates = CoupleDates(mapOf("dev" to november3)))
        assertEquals(listOf(november3, april7), joinerPages(early, april7))
    }

    @Test
    fun `without the couple, the joiner's sheet is still theirs, after an empty page`() {
        assertEquals(listOf(null, april7), joinerPages(null, april7))
    }
}
