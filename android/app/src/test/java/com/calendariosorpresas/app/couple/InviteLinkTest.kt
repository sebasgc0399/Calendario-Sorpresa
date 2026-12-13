package com.calendariosorpresas.app.couple

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The invitation's link (U3.5): https on the Hosting default domain, path
 * /i/{code}; MainActivity reads the code from it, and the inbox keeps it
 * through sign-in.
 */
class InviteLinkTest {
    @Test
    fun `a code's link is https on the Hosting default domain, under i`() {
        assertEquals("https://calendario-sorpresa.web.app/i/K7P4QX2M", inviteLink("K7P4QX2M"))
    }

    @Test
    fun `a link gives back the code it was built for`() {
        assertEquals("K7P4QX2M", inviteCodeFromLink(inviteLink("K7P4QX2M")))
        assertEquals("0123ABCD", inviteCodeFromLink(inviteLink("0123ABCD")))
    }

    @Test
    fun `a link's code may be lowercase or end in a slash`() {
        assertEquals("K7P4QX2M", inviteCodeFromLink("https://calendario-sorpresa.web.app/i/k7p4qx2m"))
        assertEquals("K7P4QX2M", inviteCodeFromLink("https://calendario-sorpresa.web.app/i/K7P4QX2M/"))
        assertEquals("K7P4QX2M", inviteCodeFromLink("https://calendario-sorpresa.web.app/i/k7p4qx2m/"))
    }

    @Test
    fun `a link's code keeps the shared normaliser, so the separator is ignored`() {
        assertEquals("K7P4QX2M", inviteCodeFromLink("https://calendario-sorpresa.web.app/i/K7P4·QX2M"))
        assertEquals("K7P4QX2M", inviteCodeFromLink("https://calendario-sorpresa.web.app/i/K7P4%C2%B7QX2M"))
    }

    @Test
    fun `a link whose code is not 8 characters of the alphabet gives no code`() {
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/i/K7P4QX2"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/i/K7P4QX2MM"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/i/ILOU2345"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/i/"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/i"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/i/K7P4QX2M/more"))
    }

    @Test
    fun `only an https link to the invitation's path on its host gives a code`() {
        assertNull(inviteCodeFromLink("http://calendario-sorpresa.web.app/i/K7P4QX2M"))
        assertNull(inviteCodeFromLink("https://example.com/i/K7P4QX2M"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.firebaseapp.com/i/K7P4QX2M"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/x/K7P4QX2M"))
        assertNull(inviteCodeFromLink("https://calendario-sorpresa.web.app/K7P4QX2M"))
        assertNull(inviteCodeFromLink("K7P4QX2M"))
        assertNull(inviteCodeFromLink("not a link"))
        assertNull(inviteCodeFromLink(""))
        assertNull(inviteCodeFromLink(null))
    }

    @Test
    fun `a link's query and fragment do not change its code`() {
        assertEquals("K7P4QX2M", inviteCodeFromLink("https://calendario-sorpresa.web.app/i/K7P4QX2M?utm=x#top"))
    }

    @Test
    fun `a fresh start takes the link it was launched with`() {
        assertEquals("K7P4QX2M", startingInviteCode(restoring = false, saved = null, launchedWith = "K7P4QX2M"))
        assertNull(startingInviteCode(restoring = false, saved = null, launchedWith = null))
    }

    @Test
    fun `a restored activity keeps only the code it saved, not its launching link again`() {
        // After a process death during sign-in, the saved code comes back.
        assertEquals("K7P4QX2M", startingInviteCode(restoring = true, saved = "K7P4QX2M", launchedWith = "K7P4QX2M"))
        // A code the screens already took is not brought back by the intent the activity was launched with.
        assertNull(startingInviteCode(restoring = true, saved = null, launchedWith = "K7P4QX2M"))
    }

    @Test
    fun `the inbox keeps a code until the screens take it once`() {
        val inbox = InviteLinkInbox()
        assertNull(inbox.code)
        inbox.receive("K7P4QX2M")
        assertEquals("K7P4QX2M", inbox.code)
        assertEquals("K7P4QX2M", inbox.take())
        assertNull(inbox.code)
        assertNull(inbox.take())
    }

    @Test
    fun `a newer link replaces the code waiting in the inbox`() {
        val inbox = InviteLinkInbox("K7P4QX2M")
        inbox.receive("0123ABCD")
        assertEquals("0123ABCD", inbox.take())
    }
}
