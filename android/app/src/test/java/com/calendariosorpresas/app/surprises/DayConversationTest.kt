package com.calendariosorpresas.app.surprises

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * The day's conversation as boards Abrir-Mensaje and Abrir-Audio draw it: the
 * counter beside «Enviar» («98 / 200 (mínimo 100)», its number in ink), and
 * what goes under the messages: «Cerrada» and the closing line once the day is
 * over, or the box to write, with the first reply's 100 to 200 characters (47).
 */
class DayConversationTest {
    private fun message(id: String, author: String) = DayMessage(id, author, "Hola", Instant.EPOCH)

    private fun hint(draft: String, isFirstReply: Boolean): ComposerHint {
        val message = draft.trim()
        val max = if (isFirstReply) FIRST_REPLY_MAX else MESSAGE_MAX
        return composerHint(message, messageProblem(message, isFirstReply), isFirstReply, max)
    }

    @Test
    fun theFirstReplyCountsTowardItsMinimumWithTheNumberApart() {
        val short = hint("a".repeat(98), isFirstReply = true)
        assertEquals("98 / 200 (mínimo 100)", short.text)
        assertEquals(98, short.count)
        assertFalse(short.isError)
        assertEquals("0 / 200 (mínimo 100)", hint("", isFirstReply = true).text)
        assertEquals("150 / 200 (mínimo 100)", hint("a".repeat(150), isFirstReply = true).text)
    }

    @Test
    fun aLaterMessageCountsTowardItsMaximumOnly() {
        val later = hint("Hola", isFirstReply = false)
        assertEquals("4 / 1000", later.text)
        assertEquals(4, later.count)
        assertFalse(later.isError)
    }

    @Test
    fun aMessageOverItsMaximumKeepsItsCountInTheErrorColor() {
        val long = hint("a".repeat(201), isFirstReply = true)
        assertEquals("201 / 200 (mínimo 100)", long.text)
        assertEquals(201, long.count)
        assertTrue(long.isError)
    }

    @Test
    fun whatKeepsTheMessageFromGoingTakesTheCountsPlace() {
        val emoji = hint("😍😍", isFirstReply = false)
        assertEquals("Más del 60 % tiene que ser texto: no se puede responder solo con emoji.", emoji.text)
        assertNull(emoji.count)
        assertTrue(emoji.isError)
        // 200 letters short of the limit in code points, over it in UTF-16 units: each 😍 takes two.
        val units = hint("a".repeat(195) + " 😍😍😍😍", isFirstReply = true)
        assertEquals("Demasiado largo: algunos emoji ocupan más de un carácter.", units.text)
        assertNull(units.count)
        assertTrue(units.isError)
    }

    @Test
    fun aShortFirstReplyIsNotAnErrorYet() {
        // Too short is not shown as an error: the count says how far it is.
        assertFalse(hint("a".repeat(99), isFirstReply = true).isError)
        assertFalse(hint("", isFirstReply = false).isError)
    }

    @Test
    fun aClosedDayShowsCerradaWhateverIsLoaded() {
        assertEquals(ConversationFooter.Closed, conversationFooter(isOpen = false, messages = null, myUid = "ana", isRecipient = true))
        assertEquals(ConversationFooter.Closed, conversationFooter(isOpen = false, messages = emptyList(), myUid = null, isRecipient = false))
        assertTrue(conversationFooter(isOpen = false, messages = emptyList(), myUid = "ana", isRecipient = true).isClosed)
    }

    @Test
    fun theBoxWaitsForTheMessagesAndTheSignedInPerson() {
        assertEquals(ConversationFooter.None, conversationFooter(isOpen = true, messages = null, myUid = "ana", isRecipient = true))
        assertEquals(ConversationFooter.None, conversationFooter(isOpen = true, messages = emptyList(), myUid = null, isRecipient = true))
        assertFalse(conversationFooter(isOpen = true, messages = null, myUid = "ana", isRecipient = true).isClosed)
    }

    @Test
    fun enviarWaitsForAReplyInFlightToLand() {
        assertTrue(canSend(problem = null, sending = false, flying = false))
        // The chosen reply is not in the draft until its ink lands.
        assertFalse(canSend(problem = null, sending = false, flying = true))
        assertFalse(canSend(problem = null, sending = true, flying = false))
        assertFalse(canSend(problem = MessageProblem.TOO_SHORT, sending = false, flying = false))
    }

    @Test
    fun onlyTheRecipientsFirstReplyHasItsLengthRule() {
        val none = emptyList<DayMessage>()
        assertEquals(ConversationFooter.Write("ana", none, isFirstReply = true), conversationFooter(true, none, "ana", isRecipient = true))
        assertEquals(ConversationFooter.Write("beto", none, isFirstReply = false), conversationFooter(true, none, "beto", isRecipient = false))
        val replied = listOf(message(FIRST_REPLY_ID, "ana"), message("b1", "beto"))
        assertEquals(ConversationFooter.Write("ana", replied, isFirstReply = false), conversationFooter(true, replied, "ana", isRecipient = true))
    }

    @Test
    fun typingWhileASendRunsLeavesTheBoxAsSentAndTheSendRunning() {
        val sent = TextFieldValue("Hola", TextRange(4))
        val typed = TextFieldValue("Hola!", TextRange(5))
        // «Enviar» stays off, so the same message can't go twice.
        assertEquals(sent to SendStatus.Sending, editedDraft(sent, typed, SendStatus.Sending))
    }

    @Test
    fun aMovedCursorWhileASendRunsGoesThrough() {
        val sent = TextFieldValue("Hola", TextRange(4))
        val moved = TextFieldValue("Hola", TextRange(1))
        assertEquals(moved to SendStatus.Sending, editedDraft(sent, moved, SendStatus.Sending))
    }

    @Test
    fun onlyNewTextClearsAFailedSend() {
        val failed = TextFieldValue("Hola", TextRange(4))
        val typed = TextFieldValue("Hola!", TextRange(5))
        val moved = TextFieldValue("Hola", TextRange(1))
        assertEquals(typed to SendStatus.Idle, editedDraft(failed, typed, SendStatus.Failed))
        assertEquals(moved to SendStatus.Failed, editedDraft(failed, moved, SendStatus.Failed))
    }

    @Test
    fun typingWithNoSendRunningIsAnEdit() {
        val draft = TextFieldValue("Hol", TextRange(3))
        val typed = TextFieldValue("Hola", TextRange(4))
        assertEquals(typed to SendStatus.Idle, editedDraft(draft, typed, SendStatus.Idle))
    }

    @Test
    fun aPickedReplyClearsOnlyAFailedSend() {
        assertEquals(SendStatus.Idle, SendStatus.Failed.withNewText())
        assertEquals(SendStatus.Sending, SendStatus.Sending.withNewText())
        assertEquals(SendStatus.Idle, SendStatus.Idle.withNewText())
    }
}
