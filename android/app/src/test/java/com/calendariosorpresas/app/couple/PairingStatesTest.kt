package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.calendar.CoupleDates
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

    // P5, together

    @Test
    fun `P5 fills the partner's sheet, confirms when it is full, then holds before the calendars`() {
        assertEquals(300L, TogetherTiming.FILL_START_MS)
        assertEquals(400, TogetherTiming.FILL_MS)
        assertEquals(700L, togetherFilledAtMs(animate = true))
        assertEquals(2700L, togetherDoneAtMs(animate = true))
    }

    @Test
    fun `with «Quitar animaciones» the sheet is full at once and the hold stays`() {
        assertEquals(0L, togetherFilledAtMs(animate = false))
        assertEquals(2000L, togetherDoneAtMs(animate = false))
    }

    @Test
    fun `the joiner's pages are the couple's, else their own birthday after an empty page`() {
        val couple = Couple("couple-1", listOf("dev", "partner"), "dev", CoupleDates(mapOf("dev" to november3, "partner" to april7)))
        assertEquals(listOf(november3, april7), joinerPages(couple, april7))
        assertEquals(listOf(null, april7), joinerPages(null, april7))
    }
}
