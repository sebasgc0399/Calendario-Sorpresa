package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * Which text the pairing screens show in which state: answers 78-81 A
 * (S7), the existing texts they keep, and the lines no answer covers yet.
 */
class PairingTextTest {
    private val made = Instant.parse("2026-12-12T10:00:00Z")
    private val invite = StoredInvite("K7P4QX2M", "couple-1", "dev", "Andrés", made)

    @Test
    fun `the shared message carries the link and the code as shown (78 A, B's message)`() {
        assertEquals(
            "¿Armamos calendarios de sorpresas? Únete aquí: https://calendario-sorpresa.web.app/i/K7P4QX2M (código K7P4·QX2M)",
            inviteShareMessage("K7P4QX2M"),
        )
    }

    @Test
    fun `the copied code is the code as shown`() {
        assertEquals("K7P4·QX2M", copiedCode("K7P4QX2M"))
    }

    @Test
    fun `the screens' fixed texts are answers 78-81 A, word for word`() {
        assertEquals("Para empezar", START_TITLE)
        assertEquals("¿Cuál es tu cumpleaños?", BIRTHDAY_QUESTION)
        assertEquals("Invitar", INVITE)
        assertEquals("Tu invitación", INVITATION_TITLE)
        assertEquals("Compártela con tu pareja o muéstrale el código.", INVITATION_LINE)
        assertEquals("Compartir enlace", SHARE_LINK)
        assertEquals("Copiar código", COPY_CODE)
        assertEquals("Crear otra invitación", NEW_INVITATION)
        assertEquals("Tengo una invitación", HAVE_INVITATION)
        assertEquals("Escribe el código", TYPE_THE_CODE)
        assertEquals("Unirme", JOIN)
        assertEquals("¡Ya están juntos!", TOGETHER)
        assertEquals("Reintentar", RETRY)
    }

    @Test
    fun `P2's status line follows its state`() {
        assertNull(invitationLine(InvitationState.Creating))
        assertEquals("Esperando a tu pareja…", invitationLine(invitationWritten("K7P4QX2M", made)))
        assertEquals("Esta invitación ya no sirve.", invitationLine(InvitationState.Expired))
        assertEquals("No se pudo enviar la invitación. Inténtalo de nuevo.", invitationLine(InvitationState.Failed(InvitationRequest.CREATE)))
        assertEquals("No se pudo enviar la invitación. Inténtalo de nuevo.", invitationLine(InvitationState.Failed(InvitationRequest.RENEW)))
        assertNull(invitationLine(InvitationState.Joined))
    }

    @Test
    fun `P3's line follows its state (79 A)`() {
        assertNull(codeEntryLine(CodeEntryState.Typing))
        assertNull(codeEntryLine(CodeEntryState.Checking("K7P4QX2M")))
        assertEquals("Ese código no sirve. Pídele a tu pareja uno nuevo.", codeEntryLine(CodeEntryState.Unusable))
        assertEquals("Esa invitación es tuya. Compártela con tu pareja.", codeEntryLine(CodeEntryState.Own))
        assertEquals("Ya tienes pareja en la app.", codeEntryLine(CodeEntryState.AlreadyPaired))
        assertEquals(
            "No se pudo comprobar el código. Revisa tu conexión e inténtalo de nuevo.",
            codeEntryLine(CodeEntryState.Failed),
        )
        assertNull(codeEntryLine(CodeEntryState.Valid(invite)))
    }

    @Test
    fun `P4's title names the inviter, and its line follows its state (80 A)`() {
        assertEquals("Andrés te invitó a armar calendarios juntos.", invitationTitle(invite.inviterName))
        assertNull(joinLine(JoinState.Choosing))
        assertNull(joinLine(JoinState.Joining))
        assertEquals("No se pudo aceptar la invitación. Inténtalo de nuevo.", joinLine(JoinState.Failed))
        assertEquals("Esa invitación es tuya. Compártela con tu pareja.", joinLine(JoinState.Own))
        assertEquals("Ya tienes pareja en la app.", joinLine(JoinState.AlreadyPaired))
        assertNull(joinLine(JoinState.Joined))
    }

    @Test
    fun `only a failed write or check offers «Reintentar»`() {
        assertEquals(true, invitationRetries(InvitationState.Failed(InvitationRequest.CREATE)))
        assertEquals(false, invitationRetries(InvitationState.Expired))
        assertEquals(true, codeEntryRetries(CodeEntryState.Failed))
        assertEquals(false, codeEntryRetries(CodeEntryState.Unusable))
        assertEquals(true, joinRetries(JoinState.Failed))
        assertEquals(false, joinRetries(JoinState.Own))
    }

    @Test
    fun `answers 87-90 are word for word`() {
        assertEquals("Esta invitación ya no sirve.", EXPIRED_INVITATION)
        assertEquals("Ya tienes pareja en la app.", ALREADY_PAIRED)
        assertEquals("No se pudo comprobar el código. Revisa tu conexión e inténtalo de nuevo.", CODE_CHECK_FAILED)
        assertEquals("Entra para aceptar la invitación.", LOGIN_INVITATION_LINE)
    }
}
