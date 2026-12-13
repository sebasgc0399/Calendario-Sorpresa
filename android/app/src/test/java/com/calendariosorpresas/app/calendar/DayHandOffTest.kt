package com.calendariosorpresas.app.calendar

import com.calendariosorpresas.app.ui.almanac.DayPath
import com.calendariosorpresas.app.ui.almanac.MemoryPreferences
import com.calendariosorpresas.app.ui.almanac.OpenedDays
import com.calendariosorpresas.app.ui.almanac.SheetHandOff
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The hand-off, sheet → day (sorpresa §2, H3-H6; T5 unit D2): how the sheet's
 * day covers the page, which stage hands off, when the sheet stays drawn under
 * the day, and the first open's `CONFIRM` at its landing.
 */
class DayHandOffTest {

    private val tenth = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = false)
    private val tenthDate = LocalDate.of(2026, 12, 10)
    private val sheetDay = DayStage.Day(tenth, DaySource.SHEET)
    private val gridDay = DayStage.Day(tenth, DaySource.GRID)

    @Test
    fun `the sheet's day covers the page in 200 ms with no rise, and the page and its sheet stay as they are underneath`() {
        // H3: the day fades in on ACC; Main exits with KeepUntilTransitionsFinished; H4 flies on the sheet's spring.
        assertEquals(
            StageMotion(enter = SheetHandOff.cover, exit = null, riseDp = 0f, path = DayPath.SHEET, holdsPage = true),
            stageMotion(sheetDay),
        )
        // Every other move keeps its own exit.
        assertFalse(stageMotion(gridDay).holdsPage)
        assertFalse(stageMotion(DayStage.Day(tenth, DaySource.RESTORED)).holdsPage)
        assertFalse(stageMotion(DayStage.Main).holdsPage)
        assertFalse(stageMotion(DayStage.Main, gesture = true).holdsPage)
    }

    @Test
    fun `only the sheet's day hands off, so only its content rises after the cover`() {
        assertTrue(handsOff(sheetDay))
        assertFalse(handsOff(gridDay))
        assertFalse(handsOff(DayStage.Day(tenth, DaySource.RESTORED)))
        assertFalse(handsOff(DayStage.Main))
    }

    @Test
    fun `the sheet's day brings its top bar, header and content in after the cover, and no other open does`() {
        // H5: fade and a 24 dp rise from R + 200 to R + 500, for every part that does not fly (the number and the
        // glyph fly on H4's shared bounds, drawn above the day while they do).
        assertEquals(SheetHandOff.content, dayEntrance(sheetDay))
        // The grid's open and a restored day come in with the day itself (abrir-dia O5), as before.
        assertNull(dayEntrance(gridDay))
        assertNull(dayEntrance(DayStage.Day(tenth, DaySource.RESTORED)))
        assertNull(dayEntrance(DayStage.Main))
    }

    @Test
    fun `the sheet stays drawn under the day while the host hands off to it, and never on the way home`() {
        assertTrue(sheetHandingOff(to = sheetDay, gestureDay = null))
        // A back gesture taking the sheet's day home: the page comes back without the sheet.
        assertFalse(sheetHandingOff(to = sheetDay, gestureDay = tenth))
        assertFalse(sheetHandingOff(to = DayStage.Main, gestureDay = null))
        assertFalse(sheetHandingOff(to = gridDay, gestureDay = null))
    }

    @Test
    fun `the hand-off lands after the cover and before the content has risen`() {
        // H3 is opaque at R + 200; H5 runs R + 200 to R + 500; H6 lands at R + 462, 38 ms before H5 ends.
        val coverEnd = SheetHandOff.cover.delayMs + SheetHandOff.cover.durationMs
        val contentEnd = SheetHandOff.content.delayMs + SheetHandOff.content.durationMs
        assertEquals(coverEnd, SheetHandOff.content.delayMs)
        assertEquals(500, contentEnd)
        assertEquals(38L, contentEnd - SheetHandOff.LANDED_MS)
    }

    @Test
    fun `the sheet's first open confirms at its landing through the grid's flag, so the other path then gives none`() {
        val fromSheet = OpenedDays(MemoryPreferences())
        assertTrue(landingConfirms(sheetDay, tenthDate, person = "ana", opened = fromSheet))
        assertFalse(landingConfirms(gridDay, tenthDate, person = "ana", opened = fromSheet))
        assertFalse(landingConfirms(sheetDay, tenthDate, person = "ana", opened = fromSheet))
        // A day first opened from the grid: the sheet's hand-off to it lands with no haptic.
        val fromGrid = OpenedDays(MemoryPreferences())
        assertTrue(landingConfirms(gridDay, tenthDate, person = "ana", opened = fromGrid))
        assertFalse(landingConfirms(sheetDay, tenthDate, person = "ana", opened = fromGrid))
    }
}
