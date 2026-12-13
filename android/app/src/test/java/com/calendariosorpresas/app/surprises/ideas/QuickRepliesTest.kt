package com.calendariosorpresas.app.surprises.ideas

import com.calendariosorpresas.app.surprises.DayMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * The conversation's quick replies (CLAUDE.md, AI point 4): which text they
 * answer, and what the row shows when there are none ("no suggestions", L20).
 */
class QuickRepliesTest {
    private fun message(id: String, author: String) = DayMessage(id, author, "Hola", Instant.EPOCH)

    @Test
    fun theRecipientAnswersTheSurpriseUntilTheBuilderWrites() {
        assertEquals(ReplyTarget.Surprise, replyTarget(emptyList(), myUid = "ana", isRecipient = true))
        assertNull(replyTarget(emptyList(), myUid = "beto", isRecipient = false))
    }

    @Test
    fun theLastMessageIsAnsweredWhenThePartnerWroteIt() {
        val messages = listOf(message("a1", "ana"), message("b1", "beto"))
        assertEquals(ReplyTarget.Message("b1"), replyTarget(messages, myUid = "ana", isRecipient = true))
        assertNull(replyTarget(messages, myUid = "beto", isRecipient = false))
        assertNull(replyTarget(messages, myUid = null, isRecipient = true))
    }

    @Test
    fun noRepliesAMissingServiceOrAnExplicitMessageShowNothing() {
        assertEquals(QuickRepliesState.Ready(listOf("Gracias")), quickRepliesState(listOf("Gracias"), failure = null))
        assertEquals(QuickRepliesState.Hidden, quickRepliesState(emptyList(), failure = null))
        assertEquals(QuickRepliesState.Hidden, quickRepliesState(null, IdeasFailure.MISSING))
        assertEquals(QuickRepliesState.Cap, quickRepliesState(null, IdeasFailure.CAP))
        assertEquals(QuickRepliesState.Failed, quickRepliesState(null, IdeasFailure.FAILED))
    }

    @Test
    fun onlyRepliesTheConversationCanSendAreShown() {
        val tooLong = "a".repeat(1001)
        assertEquals(
            QuickRepliesState.Ready(listOf("Gracias, Ana.")),
            quickRepliesState(listOf("😍😍😍", "Gracias, Ana.", tooLong), failure = null),
        )
        assertEquals(QuickRepliesState.Hidden, quickRepliesState(listOf("😍😍"), failure = null))
    }

    @Test
    fun theRowExplainsLoadingAFailureAndTheCapWithTheApprovedLines() {
        assertEquals("Escribiendo…", quickRepliesLine(QuickRepliesState.Loading))
        assertEquals("No llegaron ideas nuevas. Revisa tu conexión.", quickRepliesLine(QuickRepliesState.Failed))
        assertEquals("Por hoy no hay más ideas nuevas. Mañana vuelven.", quickRepliesLine(QuickRepliesState.Cap))
        assertNull(quickRepliesLine(QuickRepliesState.Hidden))
    }

    @Test
    fun aNewMessageToAnswerStartsLoadingWhenItsRequestWillRunWithNoHiddenFrame() {
        // A hidden first frame would take the whole list away (L80, A1).
        assertEquals(QuickRepliesState.Loading, quickRepliesStart(hasTarget = true, known = null, missing = false))
        // Replies already known for that message show as they are, with no request.
        assertEquals(QuickRepliesState.Ready(listOf("Gracias por el plan.")), quickRepliesStart(true, listOf("Gracias por el plan."), missing = false))
        assertEquals(QuickRepliesState.Ready(listOf("Gracias por el plan.")), quickRepliesStart(true, listOf("Gracias por el plan."), missing = true))
    }

    @Test
    fun aFunctionKnownMissingOrNothingToAnswerStartsHidden() {
        // fcbaf27: no «Escribiendo…» on every open once the function was found missing.
        assertEquals(QuickRepliesState.Hidden, quickRepliesStart(hasTarget = true, known = null, missing = true))
        assertEquals(QuickRepliesState.Hidden, quickRepliesStart(hasTarget = false, known = null, missing = false))
    }
}
