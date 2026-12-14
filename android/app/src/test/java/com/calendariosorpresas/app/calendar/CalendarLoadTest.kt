package com.calendariosorpresas.app.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first load (T8): a snapshot from the phone's cache may miss calendars,
 * so it shows only as provisional, never as "no calendars", and it never
 * decides which calendars to create.
 */
class CalendarLoadTest {
    @Test
    fun aCachedSnapshotWithCalendarsShowsAsProvisional() {
        // The cold start: only the calendar the user builds was in the cache.
        assertEquals(LoadVerdict.PROVISIONAL, loadVerdict(calendarsFound = true, fromCache = true))
    }

    @Test
    fun anEmptyCachedSnapshotKeepsLoading() {
        // "Todavía no hay ningún calendario" and pairing only on the server's word.
        assertEquals(LoadVerdict.KEEP_LOADING, loadVerdict(calendarsFound = false, fromCache = true))
    }

    @Test
    fun theServersSnapshotIsComplete() {
        assertEquals(LoadVerdict.COMPLETE, loadVerdict(calendarsFound = true, fromCache = false))
        assertEquals(LoadVerdict.COMPLETE, loadVerdict(calendarsFound = false, fromCache = false))
    }

    @Test
    fun onlyTheServersSnapshotMayCreateOrRepair() {
        assertFalse(LoadVerdict.PROVISIONAL.mayWrite)
        assertFalse(LoadVerdict.KEEP_LOADING.mayWrite)
        assertTrue(LoadVerdict.COMPLETE.mayWrite)
    }

    @Test
    fun aCalendarTheServerHasNotConfirmedReadsItsDaysFromTheCache() {
        // The phone's own creation is still pending: the rules would refuse its days
        // (they read the calendar on the server), so the first load would fail.
        assertFalse(readsServerDays(LoadVerdict.COMPLETE, "c-2026-12", unconfirmed = setOf("c-2026-12")))
    }

    @Test
    fun aConfirmedCalendarStillReadsItsDaysFromTheServer() {
        assertTrue(readsServerDays(LoadVerdict.COMPLETE, "c-2026-12", unconfirmed = emptySet()))
        // Another calendar's pending write does not hold this one back.
        assertTrue(readsServerDays(LoadVerdict.COMPLETE, "c-2026-12", unconfirmed = setOf("c-2027-01")))
        assertFalse(readsServerDays(LoadVerdict.PROVISIONAL, "c-2026-12", unconfirmed = emptySet()))
    }
}
