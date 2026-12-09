package com.calendariosorpresas.app.surprises

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * A day the server left empty (doc L49, Q4): `days/{dayId}` carries
 * `emptyAt`, and `grace` in a grace month. The day view reads «Este día quedó
 * vacío.» ([closedDayText], [EmptyDayTest]) with a second line only once the
 * server marked it, and never names an X before that or in a grace month.
 */
class EmptyMarkTest {
    private val emptyAt = Timestamp(1_796_000_000, 0)

    @Test
    fun theDayReadsTheServersMarkBesideEmptyAt() {
        assertEquals(EmptyMark(grace = true), storedEmptyMark(mapOf("emptyAt" to emptyAt, "grace" to true)))
        assertEquals(EmptyMark(grace = false), storedEmptyMark(mapOf("emptyAt" to emptyAt, "grace" to false)))
        // Absent, or anything but true, reads false.
        assertEquals(EmptyMark(grace = false), storedEmptyMark(mapOf("emptyAt" to emptyAt)))
        assertEquals(EmptyMark(grace = false), storedEmptyMark(mapOf("emptyAt" to emptyAt, "grace" to "true")))
    }

    @Test
    fun noMarkBeforeTheServerWritesEmptyAt() {
        assertNull(storedEmptyMark(mapOf("number" to 7L, "unlockAt" to emptyAt)))
        assertNull(storedEmptyMark(mapOf("grace" to true)))
        assertNull(storedEmptyMark(mapOf("emptyAt" to "yesterday")))
        assertNull(storedEmptyMark(null))
    }

    @Test
    fun aGraceMonthsEmptyDaySaysItCostNoX() {
        assertEquals("Era el mes de gracia: no costó X.", emptyDayNote(EmptyMark(grace = true), isBuilder = false))
        assertEquals("Era el mes de gracia: no costó X.", emptyDayNote(EmptyMark(grace = true), isBuilder = true))
        assertFalse(emptySheetCrossed(EmptyMark(grace = true)))
    }

    @Test
    fun theRecipientReadsWhoseXItWas() {
        assertEquals("A tu pareja le costó una X.", emptyDayNote(EmptyMark(grace = false), isBuilder = false))
        assertTrue(emptySheetCrossed(EmptyMark(grace = false)))
    }

    /** The judge's Q1 (doc L63): the builder reads the X it cost, as the album tells it. */
    @Test
    fun theBuilderReadsTheXItCost() {
        assertEquals("Te costó una X.", emptyDayNote(EmptyMark(grace = false), isBuilder = true))
    }

    @Test
    fun beforeTheServersMarkOnlyTheHeadline() {
        assertNull(emptyDayNote(null, isBuilder = false))
        assertNull(emptyDayNote(null, isBuilder = true))
        assertFalse(emptySheetCrossed(null))
    }

    @Test
    fun theSheetShowsTheDaysDateFromItsUnlock() {
        // A local midnight in Bogotá, Madrid and Tokyo: the same day.
        assertEquals(LocalDate.parse("2026-12-07"), dayDateOf(Instant.parse("2026-12-07T05:00:00Z")))
        assertEquals(LocalDate.parse("2026-12-07"), dayDateOf(Instant.parse("2026-12-06T23:00:00Z")))
        assertEquals(LocalDate.parse("2026-12-07"), dayDateOf(Instant.parse("2026-12-06T15:00:00Z")))
        assertEquals("DICIEMBRE" to "LUNES", sheetCaps(LocalDate.parse("2026-12-07")))
        assertEquals("DICIEMBRE" to "MIÉRCOLES", sheetCaps(LocalDate.parse("2026-12-09")))
    }
}
