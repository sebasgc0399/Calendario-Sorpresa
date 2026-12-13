package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The mark before an [EditorStatus] line (UX answer on P2's waiting line):
 * the check only for a finished success, the circled «!» for a failure, and
 * none for a line that is still waiting.
 */
class StatusMarkTest {
    @Test
    fun `a finished success gets the check`() {
        assertEquals(StatusMark.Done, editorStatusMark(failed = false, waiting = false))
    }

    @Test
    fun `a failure gets the circled «!»`() {
        assertEquals(StatusMark.Problem, editorStatusMark(failed = true, waiting = false))
    }

    @Test
    fun `a line still waiting gets no mark`() {
        assertNull(editorStatusMark(failed = false, waiting = true))
    }
}
