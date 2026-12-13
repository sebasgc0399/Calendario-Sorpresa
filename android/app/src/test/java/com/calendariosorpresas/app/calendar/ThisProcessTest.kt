package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The server's confirmation of the ledger kept in saved state (L60, N1): it
 * survives a configuration change, in the same process, but not a process
 * death, after which the phone's cache may be stale again.
 */
class ThisProcessTest {
    @Test
    fun `the process's token is made once and stays the same while the process lives`() {
        assertEquals(ThisProcess.token, ThisProcess.token)
        assertTrue(ThisProcess.token.isNotBlank())
    }

    @Test
    fun `a token this process saved counts after a configuration change`() {
        assertTrue(savedInThisProcess(ThisProcess.token))
        assertTrue(savedInThisProcess("process-a", process = "process-a"))
    }

    @Test
    fun `a token restored from another process, after a process death, does not count`() {
        assertFalse(savedInThisProcess("process-a", process = "process-b"))
        assertFalse(savedInThisProcess("an earlier process"))
    }

    @Test
    fun `nothing saved does not count`() {
        assertFalse(savedInThisProcess(null))
        assertFalse(savedInThisProcess(null, process = "process-a"))
    }
}
