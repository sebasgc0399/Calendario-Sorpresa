package com.calendariosorpresas.app.ui.picker

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.Offset
import com.calendariosorpresas.app.calendar.cellPressEnd
import com.calendariosorpresas.app.ui.almanac.Haptic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.MonthDay

/**
 * The picker's states and rules (U2.4, U2.5 and selector-cumple's SPEC): where
 * it starts, which buttons a result has per mode, the mark on a page, moving
 * the mark, the haptics per target, and what takes touches while it moves.
 */
class PickerModelTest {

    private val april7 = MonthDay.of(4, 7)
    private val december4 = MonthDay.of(12, 4)

    @Test
    fun `a birthday's result has «Cambiar» only, an anniversary's «Cambiar» and «Quitar»`() {
        assertEquals(listOf(ResultButton.CAMBIAR), resultButtons(PickerMode.BIRTHDAY))
        assertEquals(listOf(ResultButton.CAMBIAR, ResultButton.QUITAR), resultButtons(PickerMode.ANNIVERSARY))
    }

    @Test
    fun `the picker starts on the twelve sheets, or on a saved date's result when asked`() {
        assertEquals(PickerView.Grid, initialView(saved = null, startOnResult = false))
        // Nothing saved yet («Agregar aniversario», or P1): the grid even when asked for the result.
        assertEquals(PickerView.Grid, initialView(saved = null, startOnResult = true))
        assertEquals(PickerView.Grid, initialView(saved = april7, startOnResult = false))
        // «Tu cuenta» with a saved birthday or an anniversary's row: the result sheet, at rest.
        assertEquals(PickerView.Result(april7), initialView(saved = april7, startOnResult = true))
        assertEquals(PickerView.Result(december4), initialView(saved = december4, startOnResult = true))
    }

    @Test
    fun `a page marks the saved day only on the saved date's own month`() {
        // «Cambiar», or the saved month opened again from the grid: its day circled, still.
        assertEquals(7, pageMark(month = 4, saved = april7))
        assertNull(pageMark(month = 5, saved = april7))
        assertNull(pageMark(month = 4, saved = null))
        assertEquals(4, pageMark(month = 12, saved = december4))
    }

    @Test
    fun `a tap on the day whose circle is drawing or holding changes nothing (A12)`() {
        assertEquals(DayTap.KEEP, dayTap(tapped = 7, mark = 7, choosing = true))
    }

    @Test
    fun `a tap on another day before the flight moves the mark, and only the old circle fades`() {
        assertEquals(DayTap.CHOOSE, dayTap(tapped = 7, mark = 14, choosing = true))
        assertEquals(14, fadingMark(tapped = 7, mark = 14))
        // A first tap on a page: nothing to fade.
        assertEquals(DayTap.CHOOSE, dayTap(tapped = 7, mark = null, choosing = false))
        assertNull(fadingMark(tapped = 7, mark = null))
        // After «Cambiar» the saved circle is still: a tap on another day is a new choice, the saved one fades.
        assertEquals(DayTap.CHOOSE, dayTap(tapped = 9, mark = 7, choosing = false))
        assertEquals(7, fadingMark(tapped = 9, mark = 7))
        // A tap on the still, saved day itself chooses it again, and nothing fades.
        assertEquals(DayTap.CHOOSE, dayTap(tapped = 7, mark = 7, choosing = false))
        assertNull(fadingMark(tapped = 7, mark = 7))
    }

    @Test
    fun `sheets and days answer the touch-down and the lift, «Cambiar» and «Quitar» the touch-down only, the arrow nothing`() {
        val press = PressInteraction.Press(Offset.Zero)
        val lift = cellPressEnd(press, lifted = true)
        listOf(PressTarget.SHEET, PressTarget.DAY).forEach { target ->
            assertEquals(Haptic.PRESS, pickerPressHaptic(target, press))
            assertEquals(Haptic.RELEASE, pickerPressHaptic(target, lift))
        }
        listOf(PressTarget.CAMBIAR, PressTarget.RENAME, PressTarget.QUITAR).forEach { target ->
            assertEquals(Haptic.PRESS, pickerPressHaptic(target, press))
            assertNull(pickerPressHaptic(target, lift))
        }
        assertNull(pickerPressHaptic(PressTarget.ARROW, press))
        assertNull(pickerPressHaptic(PressTarget.ARROW, lift))
    }

    @Test
    fun `a cancelled press keeps only the touch-down's haptic, and other interactions give none`() {
        val press = PressInteraction.Press(Offset.Zero)
        val cancel = cellPressEnd(press, lifted = false)
        PressTarget.entries.forEach { target ->
            assertNull(pickerPressHaptic(target, cancel))
            assertNull(pickerPressHaptic(target, FocusInteraction.Focus()))
        }
    }

    @Test
    fun `at rest only the view shown takes touches`() {
        val page = PickerView.Page(4)
        val result = PickerView.Result(april7)
        assertTrue(takesTouches(PickerPart.GRID, PickerView.Grid, move = null))
        assertFalse(takesTouches(PickerPart.PAGE, PickerView.Grid, move = null))
        assertTrue(takesTouches(PickerPart.PAGE, page, move = null))
        assertFalse(takesTouches(PickerPart.GRID, page, move = null))
        assertTrue(takesTouches(PickerPart.CAMBIAR, result, move = null))
        assertTrue(takesTouches(PickerPart.QUITAR, result, move = null))
        assertFalse(takesTouches(PickerPart.CAMBIAR, page, move = null))
    }

    @Test
    fun `while the picker moves nothing takes touches, but «Cambiar» counts during the number's flight`() {
        val result = PickerView.Result(april7)
        // M2: the page takes touches from M2e, its rest; M3: the grid from its rest.
        assertFalse(takesTouches(PickerPart.PAGE, PickerView.Page(4), PickerMove.OpenMonth(4)))
        assertFalse(takesTouches(PickerPart.PAGE, PickerView.Page(4), PickerMove.Change(april7)))
        assertFalse(takesTouches(PickerPart.GRID, PickerView.Grid, PickerMove.Back(4)))
        // D3: a tap on «Cambiar» during its fade-in counts; «Quitar» waits for D4.
        assertTrue(takesTouches(PickerPart.CAMBIAR, result, PickerMove.Choose(april7)))
        assertFalse(takesTouches(PickerPart.QUITAR, result, PickerMove.Choose(april7)))
        // «Cambiar nombre» leaves the picker, as «Quitar» does: it too waits for the result at rest.
        assertFalse(takesTouches(PickerPart.RENAME, result, PickerMove.Choose(april7)))
        assertTrue(takesTouches(PickerPart.RENAME, result, move = null))
        assertFalse(takesTouches(PickerPart.PAGE, result, PickerMove.Choose(april7)))
    }

    @Test
    fun `each move ends on its view`() {
        assertEquals(PickerView.Page(4), PickerMove.OpenMonth(4).to)
        assertEquals(PickerView.Grid, PickerMove.Back(4).to)
        assertEquals(PickerView.Result(april7), PickerMove.Choose(april7).to)
        assertEquals(PickerView.Page(4), PickerMove.Change(april7).to)
    }

    @Test
    fun `the view shown is kept through a configuration change`() {
        listOf(PickerView.Grid, PickerView.Page(2), PickerView.Result(MonthDay.of(2, 29)), PickerView.Result(december4))
            .forEach { assertEquals(it, viewFromKey(viewKey(it))) }
        assertNull(viewFromKey(null))
        assertNull(viewFromKey("page:13"))
        assertNull(viewFromKey("result:--02-30"))
        assertNull(viewFromKey("anything"))
    }
}
