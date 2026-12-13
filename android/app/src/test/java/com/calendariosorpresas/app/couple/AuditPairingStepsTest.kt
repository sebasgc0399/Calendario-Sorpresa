package com.calendariosorpresas.app.couple

import com.calendariosorpresas.app.ui.StateKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.MonthDay

/**
 * The pairing steps' part of the UX audit batch: P2's buttons per state
 * (K5), the question before a working code is replaced (K4), the
 * unfinished states (K10), and texts 91-95.
 */
class AuditPairingStepsTest {
    private val made = Instant.parse("2026-12-12T10:00:00Z")
    private val ready = invitationWritten("K7P4QX2M", made)
    private val invite = StoredInvite("K7P4QX2M", "couple-1", "dev", "Andrés", made)
    private val birthday = MonthDay.of(4, 7)

    @Test
    fun `texts 91 to 95 are word for word`() {
        assertEquals("Código", CODE_LABEL)
        assertEquals("Comprobando…", CHECKING_CODE)
        assertEquals("Uniéndome…", JOINING)
        assertEquals("Código copiado", CODE_COPIED)
        assertEquals("¿Crear otra invitación?", RENEW_QUESTION)
        assertEquals("El código que compartiste deja de servir.", RENEW_WARNING)
        assertEquals("Crear otra", RENEW_CONFIRM)
    }

    @Test
    fun `waiting, P2's Primary is «Compartir enlace», then «Copiar código» and «Crear otra invitación»`() {
        val actions = invitationActions(ready)
        assertEquals(InvitationButton.SHARE, actions.primary)
        assertEquals(InvitationButton.COPY, actions.secondaries[0])
        assertEquals(InvitationButton.RENEW, actions.secondaries[1])
        assertFalse(actions.busy)
        assertEquals("Compartir enlace", invitationButtonText(InvitationButton.SHARE))
        assertEquals("Copiar código", invitationButtonText(InvitationButton.COPY))
        assertEquals("Crear otra invitación", invitationButtonText(InvitationButton.RENEW))
    }

    @Test
    fun `expired, «Crear otra invitación» is the Primary, with no share and no copy`() {
        val actions = invitationActions(InvitationState.Expired)
        assertEquals(InvitationButton.RENEW, actions.primary)
        val all = listOf(actions.primary) + actions.secondaries
        assertFalse(InvitationButton.SHARE in all)
        assertFalse(InvitationButton.COPY in all)
        assertTrue(invitationButtonEnabled(InvitationButton.RENEW, InvitationState.Expired))
    }

    @Test
    fun `failed, «Reintentar» is the Primary`() {
        listOf(InvitationRequest.CREATE, InvitationRequest.RENEW).forEach { request ->
            val failed = InvitationState.Failed(request)
            val actions = invitationActions(failed)
            assertEquals(InvitationButton.RETRY, actions.primary)
            assertFalse(InvitationButton.SHARE in actions.secondaries)
            assertTrue(invitationButtonEnabled(InvitationButton.RETRY, failed))
            assertEquals("Reintentar", invitationButtonText(InvitationButton.RETRY))
        }
    }

    @Test
    fun `while a code is written the Primary is busy, «Invitando…», and nothing else of the code is offered`() {
        val actions = invitationActions(InvitationState.Creating)
        assertEquals(InvitationButton.SHARE, actions.primary)
        assertTrue(actions.busy)
        assertEquals("Invitando…", INVITING)
        assertFalse(invitationButtonEnabled(InvitationButton.COPY, InvitationState.Creating))
        assertFalse(invitationButtonEnabled(InvitationButton.RENEW, InvitationState.Creating))
    }

    @Test
    fun `«Tengo una invitación» leaves the pinned block in every state, for the content under the waiting line`() {
        listOf(ready, InvitationState.Expired, InvitationState.Failed(InvitationRequest.CREATE), InvitationState.Creating).forEach {
            val actions = invitationActions(it)
            assertFalse(InvitationButton.HAVE_INVITATION in listOf(actions.primary) + actions.secondaries)
            assertTrue(invitationButtonEnabled(InvitationButton.HAVE_INVITATION, it))
        }
        assertEquals(listOf(InvitationButton.COPY, InvitationButton.RENEW), invitationActions(ready).secondaries)
        assertEquals(emptyList<InvitationButton>(), invitationActions(InvitationState.Expired).secondaries)
        assertEquals("Tengo una invitación", invitationButtonText(InvitationButton.HAVE_INVITATION))
    }

    @Test
    fun `only the line of a code that still works is a waiting line, with no mark`() {
        assertTrue(invitationLineWaits(ready))
        assertFalse(invitationLineWaits(InvitationState.Expired))
    }

    @Test
    fun `share and copy still need a code that works, and «Crear otra invitación» a settled one`() {
        assertTrue(invitationButtonEnabled(InvitationButton.SHARE, ready))
        assertTrue(invitationButtonEnabled(InvitationButton.COPY, ready))
        assertTrue(invitationButtonEnabled(InvitationButton.RENEW, ready))
        assertFalse(invitationButtonEnabled(InvitationButton.SHARE, InvitationState.Joined))
        assertFalse(invitationButtonEnabled(InvitationButton.RENEW, InvitationState.Joined))
    }

    @Test
    fun `only a code that still works asks before «Crear otra invitación» replaces it`() {
        assertTrue(renewAsks(ready))
        assertFalse(renewAsks(InvitationState.Expired))
        assertFalse(renewAsks(InvitationState.Creating))
        assertFalse(renewAsks(InvitationState.Failed(InvitationRequest.RENEW)))
    }

    @Test
    fun `«Código copiado» shows only on Android 12 and older, which confirm nothing themselves`() {
        assertTrue(confirmsCopy(sdkInt = 32))
        assertTrue(confirmsCopy(sdkInt = 26))
        assertFalse(confirmsCopy(sdkInt = 33))
        assertFalse(confirmsCopy(sdkInt = 36))
    }

    @Test
    fun `the sheet is a skeleton only while a code is written, never for good`() {
        assertEquals(InviteSheet.CODE, inviteSheet(ready, coupleCode = "K7P4QX2M"))
        assertEquals(InviteSheet.SKELETON, inviteSheet(InvitationState.Creating, coupleCode = null))
        assertEquals(InviteSheet.STRUCK_CODE, inviteSheet(InvitationState.Expired, coupleCode = "K7P4QX2M"))
        assertNull(inviteSheet(InvitationState.Expired, coupleCode = null))
        assertEquals(InviteSheet.FAILURE, inviteSheet(InvitationState.Failed(InvitationRequest.CREATE), coupleCode = null))
        assertEquals(InviteSheet.FAILURE, inviteSheet(InvitationState.Failed(InvitationRequest.RENEW), coupleCode = "K7P4QX2M"))
    }

    @Test
    fun `while P3 checks a code it says «Comprobando…» and takes no typing, and not otherwise`() {
        assertTrue(codeChecks(CodeEntryState.Checking("K7P4QX2M")))
        assertFalse(codeChecks(CodeEntryState.Typing))
        assertFalse(codeChecks(CodeEntryState.Failed))
        assertFalse(codeChecks(CodeEntryState.Unusable))
        assertFalse(codeChecks(CodeEntryState.Valid(invite)))
    }

    @Test
    fun `P4's «Unirme» waits for a birthday, then works as «Uniéndome…»`() {
        assertEquals(JoinButton(JOIN, enabled = false, busy = false), joinButton(null, JoinState.Choosing))
        assertEquals(JoinButton(JOIN, enabled = true, busy = false), joinButton(birthday, JoinState.Choosing))
        assertEquals(JoinButton(JOIN, enabled = true, busy = true), joinButton(birthday, JoinState.Joining))
        assertEquals(JoinButton(JOIN, enabled = true, busy = true), joinButton(birthday, JoinState.Joined))
        assertEquals("Uniéndome…", JOINING)
    }

    @Test
    fun `after a failed join, P4's Primary is «Reintentar», and a refusal leaves «Unirme» off`() {
        assertEquals(JoinButton(RETRY, enabled = true, busy = false), joinButton(birthday, JoinState.Failed))
        assertEquals(JoinButton(JOIN, enabled = false, busy = false), joinButton(birthday, JoinState.Own))
        assertEquals(JoinButton(JOIN, enabled = false, busy = false), joinButton(birthday, JoinState.AlreadyPaired))
    }

    @Test
    fun `the pairing screen loads with a centred progress, and its failures are state blocks`() {
        assertEquals(SetupBlock(StateKind.LOADING, "Cargando…"), setupBlock(SetupState.Loading, home = null, entry = null))
        assertEquals(
            SetupBlock(StateKind.ERROR, "No se pudo comprobar si ya tienes pareja."),
            setupBlock(SetupState.Error, home = null, entry = null),
        )
        assertEquals(
            SetupBlock(StateKind.ERROR, "Ya están unidos, pero no se pudieron crear los calendarios."),
            setupBlock(SetupState.Ready, home = null, entry = null),
        )
    }

    @Test
    fun `a step on screen needs no state block`() {
        assertNull(setupBlock(SetupState.Ready, home = HomePage.Start, entry = null))
        assertNull(setupBlock(SetupState.Ready, home = HomePage.Invitation(null, ready), entry = null))
        assertNull(setupBlock(SetupState.Ready, home = null, entry = EntryPage.Code(null)))
    }
}
