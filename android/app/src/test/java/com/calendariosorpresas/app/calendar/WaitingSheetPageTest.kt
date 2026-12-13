package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The calendar page with the waiting sheet in its own window (T5 D1). */
class WaitingSheetPageTest {
    @Test
    fun `the waiting sheet covers the page, so the pencil queue holds under it`() {
        // In its own window the sheet took the window's focus; in the page's window it must say so itself.
        assertTrue(pageCovered(album = false, day = false, sheet = true, windowFocused = true))
        assertTrue(pageCovered(album = true, day = false, sheet = false, windowFocused = true))
        assertTrue(pageCovered(album = false, day = true, sheet = false, windowFocused = true))
        // Another window over the page (the notification shade, a dialog) still holds it.
        assertTrue(pageCovered(album = false, day = false, sheet = false, windowFocused = false))
        assertFalse(pageCovered(album = false, day = false, sheet = false, windowFocused = true))
    }
}
