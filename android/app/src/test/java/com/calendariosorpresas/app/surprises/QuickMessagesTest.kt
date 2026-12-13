package com.calendariosorpresas.app.surprises

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.calendariosorpresas.app.surprises.ideas.CAP_LINE
import com.calendariosorpresas.app.surprises.ideas.QuickRepliesState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The conversation's quick replies in pencil (the judge's verdict on B4, from
 * otras-ideas SPEC.md:14-15): when the pencil list writes, erases or rests,
 * and where a chosen reply lands in the draft.
 */
class QuickMessagesTest {
    private val a = listOf("Gracias por el plan.", "Yo llevo las palomitas.")
    private val b = listOf("Ya quiero que sea de noche.")

    private fun pageAfter(vararg states: QuickRepliesState): QuickReplyPage =
        states.fold(QuickReplyPage()) { page, state -> page.next(state) }

    @Test
    fun aFirstRequestWritesOnABlankPage() {
        val waiting = pageAfter(QuickRepliesState.Hidden, QuickRepliesState.Loading)
        assertTrue(waiting.visible)
        assertTrue(waiting.writing)
        assertEquals(1, waiting.phase)
        assertFalse(waiting.erase)
        assertEquals(emptyList<String>(), waiting.lines)
        assertEquals(emptyList<String>(), waiting.paper)

        // The running phase writes them: same phase, no longer waiting.
        val written = waiting.next(QuickRepliesState.Ready(a))
        assertEquals(a, written.lines)
        assertFalse(written.writing)
        assertEquals(1, written.phase)
        assertNull(written.line)
    }

    @Test
    fun aNewPartnerMessageErasesTheRepliesOnThePageThenWritesItsOwn() {
        val shown = pageAfter(QuickRepliesState.Loading, QuickRepliesState.Ready(a))
        // My message hides the list; the partner's next one asks again.
        val hidden = shown.next(QuickRepliesState.Hidden)
        assertFalse(hidden.visible)
        val erasing = hidden.next(QuickRepliesState.Loading)
        assertTrue(erasing.visible)
        assertTrue(erasing.erase)
        assertEquals(2, erasing.phase)
        // The list comes back with the old replies on its paper, for the eraser to wipe.
        assertEquals(a, erasing.paper)
        assertEquals(emptyList<String>(), erasing.lines)

        val rewritten = erasing.next(QuickRepliesState.Ready(b))
        assertEquals(b, rewritten.lines)
        assertEquals(b, rewritten.paper)
        assertEquals(2, rewritten.phase)
    }

    @Test
    fun aNewPartnerMessageWithNoHiddenFrameKeepsTheListAndErasesItsReplies() {
        // The source starts the new message in Loading: the list never leaves.
        val shown = pageAfter(QuickRepliesState.Loading, QuickRepliesState.Ready(a))
        val erasing = shown.next(QuickRepliesState.Loading)
        assertTrue(erasing.visible)
        assertTrue(erasing.erase)
        assertEquals(a, erasing.erasing)
        assertEquals(2, erasing.phase)
        assertEquals(b, erasing.next(QuickRepliesState.Ready(b)).lines)
    }

    @Test
    fun repliesAlreadyKnownShowAtRestWithNoPhase() {
        val cached = pageAfter(QuickRepliesState.Ready(a))
        assertTrue(cached.visible)
        assertEquals(a, cached.lines)
        assertEquals(a, cached.paper)
        assertEquals(0, cached.phase)
        assertFalse(cached.writing)
    }

    @Test
    fun aListAlreadyShowingKeepsItsPhaseWhenOtherRepliesArriveAtRest() {
        // Changing the phase would cancel a phase still writing.
        val shown = pageAfter(QuickRepliesState.Loading, QuickRepliesState.Ready(a))
        val swapped = shown.next(QuickRepliesState.Ready(b))
        assertEquals(1, swapped.phase)
        assertEquals(b, swapped.lines)
        assertTrue(swapped.visible)
    }

    @Test
    fun nothingToAnswerOrNoAiHidesTheList() {
        val hidden = pageAfter(QuickRepliesState.Hidden)
        assertFalse(hidden.visible)
        assertEquals(0, hidden.phase)
        val missing = pageAfter(QuickRepliesState.Loading, QuickRepliesState.Hidden)
        assertFalse(missing.visible)
        assertFalse(missing.writing)
        assertNull(missing.line)
        // The eraser had begun: the next request has nothing to erase.
        assertFalse(missing.next(QuickRepliesState.Loading).erase)
    }

    @Test
    fun aFailureOnABlankPageShowsItsLineWithNoReplies() {
        val failed = pageAfter(QuickRepliesState.Loading, QuickRepliesState.Failed)
        assertTrue(failed.visible)
        assertFalse(failed.writing)
        assertEquals(emptyList<String>(), failed.lines)
        assertEquals("No llegaron ideas nuevas. Revisa tu conexión.", failed.line)
        // The running phase ends on its own: its number stays.
        assertEquals(1, failed.phase)
        assertEquals(CAP_LINE, pageAfter(QuickRepliesState.Loading, QuickRepliesState.Cap).line)
        // The next request takes the line away and has nothing to erase.
        val again = failed.next(QuickRepliesState.Hidden).next(QuickRepliesState.Loading)
        assertNull(again.line)
        assertFalse(again.erase)
    }

    @Test
    fun aFailureOrTheCapAfterTheEraserBringsTheWipedRepliesBack() {
        // "if (written < 5) showError(undoEraser = written == 0)" (otras-ideas SPEC.md:348): E3.
        val erased = pageAfter(QuickRepliesState.Loading, QuickRepliesState.Ready(a), QuickRepliesState.Hidden, QuickRepliesState.Loading)
        listOf(QuickRepliesState.Failed, QuickRepliesState.Cap).forEach { end ->
            val failed = erased.next(end)
            assertTrue(failed.visible)
            assertFalse(failed.writing)
            assertEquals(a, failed.lines)
            assertEquals(a, failed.paper)
            assertEquals(quickRepliesLineFor(end), failed.line)
            assertEquals(2, failed.phase)
            // They are on the paper again: the next request erases them.
            val again = failed.next(QuickRepliesState.Hidden).next(QuickRepliesState.Loading)
            assertNull(again.line)
            assertEquals(a, again.erasing)
        }
    }

    private fun quickRepliesLineFor(end: QuickRepliesState): String =
        if (end == QuickRepliesState.Cap) CAP_LINE else "No llegaron ideas nuevas. Revisa tu conexión."

    @Test
    fun eachRequestGetsANewPhase() {
        val third = pageAfter(
            QuickRepliesState.Loading, QuickRepliesState.Ready(a), QuickRepliesState.Hidden,
            QuickRepliesState.Loading, QuickRepliesState.Failed, QuickRepliesState.Hidden,
            QuickRepliesState.Loading,
        )
        assertEquals(3, third.phase)
    }

    /*
     * A chosen reply goes in at the cursor (answer 15, verbatim: "La idea se
     * inserta en el cursor; nunca reemplaza lo que ya está escrito"), with a
     * space where the neighbouring character is not one (answer 4), and the
     * cursor just after it. Nothing the person wrote is removed or cut.
     */

    private val reply = "Gracias por el plan."

    private fun draft(text: String, cursor: Int = text.length) = TextFieldValue(text, TextRange(cursor))

    /** Lands [reply] in [field], checking its copy flew to where it went in. */
    private fun landed(field: TextFieldValue): TextFieldValue {
        val next = withQuickMessage(field, reply)
        val at = quickMessageOffset(field, reply)
        assertEquals(reply, next.text.substring(at, at + reply.length))
        return next
    }

    @Test
    fun withTheCursorAtTheEndTheReplyGoesAfterTheDraft() {
        assertEquals(draft(reply), landed(draft("")))
        assertEquals(draft("Hola $reply"), landed(draft("Hola")))
        assertEquals(draft("Hola. $reply"), landed(draft("Hola. ")))
    }

    @Test
    fun theDraftsTrailingLineBreakAndSpacesStay() {
        // Appending trimmed the draft's end: "Mi amor:\n" lost its line break.
        assertEquals(draft("Mi amor:\n$reply"), landed(draft("Mi amor:\n")))
        assertEquals(draft("Hola  $reply"), landed(draft("Hola  ")))
        assertEquals(draft("   $reply"), landed(draft("   ")))
    }

    @Test
    fun withTheCursorInTheMiddleTheReplyGoesThereAndTheRestMovesAfterIt() {
        assertEquals(draft("Hola $reply amor", cursor = 5 + reply.length), landed(draft("Hola amor", cursor = 5)))
        assertEquals(draft("Hola $reply amor", cursor = 5 + reply.length), landed(draft("Holaamor", cursor = 4)))
        // A selected range stays: the reply goes after it.
        assertEquals("Hola $reply amor", withQuickMessage(TextFieldValue("Hola amor", TextRange(0, 4)), reply).text)
    }

    @Test
    fun aLongDraftIsNeverCutTheCountLineFlagsIt() {
        val long = "a".repeat(MESSAGE_MAX)
        assertEquals(draft("$long $reply"), landed(draft(long)))
    }
}
