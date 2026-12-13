package com.calendariosorpresas.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** StateBlock's choices (UX batch F4): each state's icon and its default action. */
class StateBlockTest {

    @Test
    fun `an error shows the alert icon and offers Reintentar`() {
        assertEquals(StateGlyph.ALERT, stateGlyph(StateKind.ERROR))
        assertEquals(StateAction.RETRY, stateAction(StateKind.ERROR))
        assertEquals("Reintentar", StateAction.RETRY.text)
    }

    @Test
    fun `a locked day shows the lock and offers Volver al calendario`() {
        assertEquals(StateGlyph.LOCK, stateGlyph(StateKind.LOCKED))
        assertEquals(StateAction.BACK_TO_CALENDAR, stateAction(StateKind.LOCKED))
        assertEquals("Volver al calendario", StateAction.BACK_TO_CALENDAR.text)
    }

    @Test
    fun `loading shows a progress indicator and offers nothing`() {
        assertEquals(StateGlyph.PROGRESS, stateGlyph(StateKind.LOADING))
        assertNull(stateAction(StateKind.LOADING))
    }

    @Test
    fun `empty shows a blank sheet and offers nothing by default`() {
        assertEquals(StateGlyph.SHEET, stateGlyph(StateKind.EMPTY))
        assertNull(stateAction(StateKind.EMPTY))
    }

    @Test
    fun `the actions' words are the shared texts`() {
        assertEquals("Reintentar", RETRY_TEXT)
        assertEquals("Volver al calendario", BACK_TO_CALENDAR_TEXT)
    }

    @Test
    fun `only loading gives its place to a caller's skeleton`() {
        assertTrue(showsSkeleton(StateKind.LOADING, hasSkeleton = true))
        assertFalse(showsSkeleton(StateKind.LOADING, hasSkeleton = false))
        StateKind.entries.filter { it != StateKind.LOADING }.forEach { kind ->
            assertFalse(kind.name, showsSkeleton(kind, hasSkeleton = true))
        }
    }
}
