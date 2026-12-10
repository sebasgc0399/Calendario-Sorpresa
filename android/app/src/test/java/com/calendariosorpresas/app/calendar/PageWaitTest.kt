package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page's wait for its data (MOTION_WAIT_MS), kept in saved state as this
 * process's token (L70, Q1): it runs once a calendar shows, not again after a
 * configuration change in the same process, and again after a process death,
 * when the phone's cache may be stale.
 */
class PageWaitTest {
    @Test
    fun `a page with a calendar that has not waited yet waits`() {
        assertTrue(pageWaits(hasCalendar = true, waitedBy = null, process = "process-a"))
    }

    @Test
    fun `a page with no calendar does not wait`() {
        assertFalse(pageWaits(hasCalendar = false, waitedBy = null, process = "process-a"))
        assertFalse(pageWaits(hasCalendar = false, waitedBy = "process-b", process = "process-a"))
    }

    @Test
    fun `after a configuration change the page that waited in this process does not wait again`() {
        assertFalse(pageWaits(hasCalendar = true, waitedBy = "process-a", process = "process-a"))
        assertFalse(pageWaits(hasCalendar = true, waitedBy = ThisProcess.token))
    }

    @Test
    fun `after a process death the page waits again`() {
        assertTrue(pageWaits(hasCalendar = true, waitedBy = "process-b", process = "process-a"))
        assertTrue(pageWaits(hasCalendar = true, waitedBy = "an earlier process"))
    }
}
