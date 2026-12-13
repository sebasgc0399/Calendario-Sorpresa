package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.ui.almanac.ArrowBack
import com.calendariosorpresas.app.ui.almanac.DayPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The back, day → grid, by the top bar's arrow or a 3-button or keyboard back
 * (abrir-dia §3; T5 unit C1): the arrow's numbers, and the number going home
 * to its cell, also when the back overtakes the open in flight.
 */
class DayBackTest {

    private val tenth = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = false)
    private val grid = DayStage.Day(tenth, DaySource.GRID)

    @Test
    fun `the back takes the arrow's numbers`() {
        // A2: the day fades out in 90 ms; A4: Main fades in from 90 ms over 210; A3: the number goes home in 300 ms.
        assertEquals(
            StageMotion(enter = ArrowBack.mainEnter, exit = ArrowBack.dayExit, riseDp = 0f, path = DayPath.ARROW),
            stageMotion(DayStage.Main),
        )
    }

    @Test
    fun `the back flies the number home to its cell, whatever the day was opened from`() {
        assertEquals(tenth, cellFlightDay(target = DayStage.Main, current = grid))
        assertEquals(tenth, cellFlightDay(target = DayStage.Main, current = DayStage.Day(tenth, DaySource.SHEET)))
        assertEquals(tenth, cellFlightDay(target = DayStage.Main, current = DayStage.Day(tenth, DaySource.RESTORED)))
        // While the sheet is up with that day, its pad holds the keys.
        assertNull(cellFlightDay(target = DayStage.Main, current = grid, sheetDay = tenth))
    }

    @Test
    fun `a back during the open's flight flies home from where the number is`() {
        // The host is still on Main, heading for the day: the day is on screen.
        assertEquals(grid, dayOnScreen(current = DayStage.Main, target = grid))
        assertEquals(tenth, cellFlightDay(target = DayStage.Main, current = dayOnScreen(current = DayStage.Main, target = grid)))
        // Open, closing, and at rest on the page.
        assertEquals(grid, dayOnScreen(current = grid, target = grid))
        assertEquals(grid, dayOnScreen(current = grid, target = DayStage.Main))
        assertEquals(DayStage.Main, dayOnScreen(current = DayStage.Main, target = DayStage.Main))
    }

    @Test
    fun `a notice scrolls into view once, and not again when the page comes back to it`() {
        val locked = "El día 12 se abre el 12 de diciembre."
        assertTrue(noticeBringsIntoView(locked, brought = null))
        // The page comes back from a day with the same notice under the grid: its scroll stays.
        assertFalse(noticeBringsIntoView(locked, brought = locked))
        // A new message is a new notice.
        assertTrue(noticeBringsIntoView("Debes \$50.000.", brought = locked))
    }
}
