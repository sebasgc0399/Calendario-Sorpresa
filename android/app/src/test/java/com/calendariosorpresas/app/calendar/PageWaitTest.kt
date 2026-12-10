package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page's wait for its data (MOTION_WAIT_MS). The page runs it each time it
 * is composed, so its motion never starts before its data after a
 * configuration change (P2-B1). Its end is also kept in saved state as this
 * process's token (L70, Q1), only for a debt the phone's cache gives: it does
 * not wait again after a configuration change, and waits again after a process
 * death, when the cache may be stale.
 */
class PageWaitTest {
    @Test
    fun `a cached debt waits until the page's wait ends`() {
        assertFalse(debtWaited(waited = false, waitedBy = null, process = "process-a"))
    }

    @Test
    fun `once this page's wait ends the cached debt is trusted`() {
        assertTrue(debtWaited(waited = true, waitedBy = null, process = "process-a"))
        assertTrue(debtWaited(waited = true, waitedBy = "process-b", process = "process-a"))
    }

    @Test
    fun `after a configuration change a cached debt does not wait again, while the page's own wait runs again`() {
        assertTrue(debtWaited(waited = false, waitedBy = "process-a", process = "process-a"))
        assertTrue(debtWaited(waited = false, waitedBy = ThisProcess.token))
    }

    @Test
    fun `after a process death a cached debt waits again`() {
        assertFalse(debtWaited(waited = false, waitedBy = "process-b", process = "process-a"))
        assertFalse(debtWaited(waited = false, waitedBy = "an earlier process"))
    }
}
