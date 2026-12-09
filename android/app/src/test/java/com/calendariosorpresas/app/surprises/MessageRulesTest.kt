package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The day's conversation: the 60% text rule (30), the first reply's length (47) and the day's window (48). */
class MessageRulesTest {
    private val unlockAt = Instant.parse("2026-12-08T05:00:00Z")

    @Test
    fun moreThanSixtyPercentMustBeText() {
        assertTrue(hasEnoughText("Hola 😍"))
        assertTrue(hasEnoughText("jajaja 😂😂😂"))
        assertTrue(hasEnoughText("¡¿Qué?! 100 % 👏"))
        // Exactly 60% is not more than 60%.
        assertFalse(hasEnoughText("abc 😂😂"))
        assertFalse(hasEnoughText("jaja 😂😂😂"))
        assertFalse(hasEnoughText("😍😍😍"))
        assertFalse(hasEnoughText("❤️"))
        assertFalse(hasEnoughText("   "))
    }

    @Test
    fun joinersAndSkinTonesDoNotCount() {
        // Thumbs up with a skin tone is one emoji; a family emoji is one per person.
        assertTrue(hasEnoughText("vale 👍🏽"))
        assertFalse(hasEnoughText("sí 👨‍👩‍👧‍👦"))
        assertTrue(hasEnoughText("Somos nosotros 👨‍👩‍👧‍👦"))
    }

    @Test
    fun onlyTheFirstReplyNeedsOneHundredCharacters() {
        val ninetyNine = "a".repeat(99)
        assertEquals(MessageProblem.TOO_SHORT, messageProblem(ninetyNine, isFirstReply = true))
        assertNull(messageProblem("a".repeat(100), isFirstReply = true))
        assertNull(messageProblem("a".repeat(200), isFirstReply = true))
        assertEquals(MessageProblem.TOO_LONG, messageProblem("a".repeat(201), isFirstReply = true))
        assertNull(messageProblem(ninetyNine, isFirstReply = false))
        assertNull(messageProblem("Sí", isFirstReply = false))
        assertEquals(MessageProblem.TOO_LONG, messageProblem("a".repeat(1001), isFirstReply = false))
        assertEquals(MessageProblem.EMPTY, messageProblem("", isFirstReply = false))
        assertEquals(MessageProblem.NOT_ENOUGH_TEXT, messageProblem("😍😍", isFirstReply = false))
    }

    @Test
    fun everyQuickMessageCanBeSent() {
        assertEquals(5, QUICK_MESSAGES.size)
        QUICK_MESSAGES.forEach { assertNull(it, messageProblem(it, isFirstReply = false)) }
        assertEquals("Hola. ${QUICK_MESSAGES[0]}", withQuickMessage("Hola. ", QUICK_MESSAGES[0]))
    }

    @Test
    fun theConversationIsOpenOnlyThatDay() {
        assertFalse(isConversationOpen(unlockAt, unlockAt.minusSeconds(1)))
        assertTrue(isConversationOpen(unlockAt, unlockAt))
        assertTrue(isConversationOpen(unlockAt, unlockAt.plusSeconds(24 * 3600 - 1)))
        assertFalse(isConversationOpen(unlockAt, unlockAt.plusSeconds(24 * 3600)))
    }
}
