package com.calendariosorpresas.app.notifications

import androidx.compose.ui.graphics.Color
import com.calendariosorpresas.app.calendar.CalendarDay
import com.calendariosorpresas.app.calendar.dayId
import com.calendariosorpresas.app.calendar.opensAt
import com.calendariosorpresas.app.surprises.Surprise
import com.calendariosorpresas.app.surprises.SurpriseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The waiting sheet in the calendar's window (board Abrir-Aviso, sorpresa SPEC): when it is up, and how it goes away. */
class WaitingSheetTest {
    private val date = LocalDate.of(2026, 12, 9)
    private val waiting = WaitingSurprise(
        CalendarDay(dayId(9), 9, date, opensAt(date, ZoneId.of("America/Bogota"))),
        Surprise(type = SurpriseType.MESSAGE, title = "", body = "Te quiero"),
    )

    @Test
    fun `the sheet is up once found, after the ritual, while no day covers the page and until it is put away`() {
        val none = emptySet<String>()
        assertEquals(waiting, waitingSheetDue(waiting, dismissed = false, ritualEnded = true, dayCovers = false, openedDayIds = none))
        // The opened days not read yet, or other days opened: the sheet still comes.
        assertEquals(waiting, waitingSheetDue(waiting, dismissed = false, ritualEnded = true, dayCovers = false, openedDayIds = null))
        assertEquals(
            waiting,
            waitingSheetDue(waiting, dismissed = false, ritualEnded = true, dayCovers = false, openedDayIds = setOf(dayId(8))),
        )
        // Nothing found yet, or nothing waiting.
        assertNull(waitingSheetDue(null, dismissed = false, ritualEnded = true, dayCovers = false, openedDayIds = none))
        // «Más tarde», the scrim, back, a drag, or the day opened from it.
        assertNull(waitingSheetDue(waiting, dismissed = true, ritualEnded = true, dayCovers = false, openedDayIds = none))
        // Decision 1, variant A: it waits for the daily ritual, even when the search ends first.
        assertNull(waitingSheetDue(waiting, dismissed = false, ritualEnded = false, dayCovers = false, openedDayIds = none))
        // A day over the page (a restored one, or opening and leaving): the sheet would draw over it.
        assertNull(waitingSheetDue(waiting, dismissed = false, ritualEnded = true, dayCovers = true, openedDayIds = none))
    }

    @Test
    fun `a found day already opened, as the back reads them again, raises no sheet`() {
        // A search that went out before a grid open and ends after the back: the day was just read.
        assertNull(waitingSheetDue(waiting, dismissed = false, ritualEnded = true, dayCovers = false, openedDayIds = setOf(dayId(9))))
    }

    @Test
    fun `the scrim is the palette's ink on a light palette and black on a dark one, at the board's alpha`() {
        val ink = Color(0xFF1A1A1A)
        assertEquals(ink.copy(alpha = 0.52f), sheetScrim(isDark = false, ink = ink))
        // On Negro, Verde, Gris or Rojo the ink is near white: it would lighten the page.
        assertEquals(Color.Black.copy(alpha = 0.52f), sheetScrim(isDark = true, ink = Color(0xFFF2F0EC)))
    }

    @Test
    fun `back sends the risen sheet away, and while it leaves the sheet keeps the back and does nothing`() {
        assertEquals(SheetBack.LEAVE, sheetBack(risen = true, leaving = false, handedOff = false))
        // During its exit a quick second back stays in the app.
        assertEquals(SheetBack.HOLD, sheetBack(risen = true, leaving = true, handedOff = false))
        assertEquals(SheetBack.HOLD, sheetBack(risen = false, leaving = true, handedOff = false))
        // Before it rises (E0), the back is not the sheet's.
        assertEquals(SheetBack.PASS, sheetBack(risen = false, leaving = false, handedOff = false))
    }

    @Test
    fun `once «Abrir la sorpresa» hands the sheet off, the back is the day's`() {
        // The day covers the sheet (H3): its back, or its gesture's, takes the day home.
        assertEquals(SheetBack.PASS, sheetBack(risen = true, leaving = false, handedOff = true))
    }

    @Test
    fun `a drag closes the sheet on a fling down, or past 56 dp without a fling up (M3's thresholds)`() {
        // Faster than 125 dp/s down: it closes wherever it is.
        assertTrue(dragCloses(offsetDp = 10f, velocityDpPerS = 126f))
        // Faster than 125 dp/s up: it stays, even past the threshold.
        assertFalse(dragCloses(offsetDp = 200f, velocityDpPerS = -126f))
        // Slower: the position decides.
        assertTrue(dragCloses(offsetDp = 57f, velocityDpPerS = 125f))
        assertTrue(dragCloses(offsetDp = 57f, velocityDpPerS = -125f))
        assertFalse(dragCloses(offsetDp = 56f, velocityDpPerS = 0f))
        assertFalse(dragCloses(offsetDp = 0f, velocityDpPerS = 125f))
    }

    @Test
    fun `the drag crosses the 56 dp threshold down and back up, and only at the crossing`() {
        assertEquals(SheetCrossing.DOWN, sheetCrossing(fromDp = 50f, toDp = 60f))
        assertEquals(SheetCrossing.DOWN, sheetCrossing(fromDp = 56f, toDp = 56.5f))
        assertEquals(SheetCrossing.UP, sheetCrossing(fromDp = 60f, toDp = 56f))
        assertNull(sheetCrossing(fromDp = 60f, toDp = 90f))
        assertNull(sheetCrossing(fromDp = 0f, toDp = 30f))
        assertNull(sheetCrossing(fromDp = 56f, toDp = 0f))
    }

    @Test
    fun `the pad says the weekday in capitals, as the board does`() {
        assertEquals("MIÉRCOLES", padWeekday(date))
        assertEquals("SÁBADO", padWeekday(LocalDate.of(2026, 12, 12)))
    }

    @Test
    fun `the sentence names the day and the calendar, or «tu calendario» without a title`() {
        assertEquals("El día 9 de «Navidad 2026» ya se abrió y te está esperando.", waitingSentence(9, "Navidad 2026"))
        assertEquals("El día 9 de «tu calendario» ya se abrió y te está esperando.", waitingSentence(9, "  "))
    }
}
