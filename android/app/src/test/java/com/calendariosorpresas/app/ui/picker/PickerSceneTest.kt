package com.calendariosorpresas.app.ui.picker

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import com.calendariosorpresas.app.ui.almanac.StandardEasing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.MonthDay

/**
 * The picker's frames (selector-cumple §1-§5): what each move draws at a
 * time after its lift R, as the SPEC's rows give it, and the views at rest.
 * The composable only paints these frames.
 */
class PickerSceneTest {

    private val g = PickerGeometry(width = PickerSize.DESIGN_WIDTH)
    private val april7 = MonthDay.of(4, 7)

    private fun assertRect(expected: Rect, actual: Rect, delta: Float = 0.01f) {
        assertEquals(expected.left, actual.left, delta)
        assertEquals(expected.top, actual.top, delta)
        assertEquals(expected.right, actual.right, delta)
        assertEquals(expected.bottom, actual.bottom, delta)
    }

    private fun frame(move: PickerMove, ms: Float) = pickerFrame(move.to, move, ms, g)

    /** How far [point] lies above the straight line from [from] to [to], in dp (y grows downward). */
    private fun aboveChord(point: Offset, from: Offset, to: Offset): Float {
        val share = (point.x - from.x) / (to.x - from.x)
        return from.y + share * (to.y - from.y) - point.y
    }

    @Test
    fun `at rest the grid shows its twelve sheets, nothing moving`() {
        val grid = pickerFrame(PickerView.Grid, null, 0f, g)
        assertEquals(464.8f, grid.regionHeight, 0.001f)
        assertEquals(1f, grid.grid, 0f)
        assertNull(grid.gridHides)
        assertNull(grid.sheet)
        assertNull(grid.number)
    }

    @Test
    fun `at rest a page is the whole region, its content and band name shown`() {
        val page = pickerFrame(PickerView.Page(4), null, 0f, g)
        assertEquals(464.8f, page.regionHeight, 0.001f)
        assertEquals(0f, page.grid, 0f)
        val sheet = page.sheet!!
        assertEquals(4, sheet.month)
        assertRect(g.page, sheet.bounds)
        assertEquals(28f, sheet.band, 0.001f)
        assertEquals(1f, sheet.page, 0f)
        assertEquals(1f, sheet.label, 0f)
        assertEquals(0f, sheet.face, 0f)
        assertEquals(0f, sheet.result, 0f)
        // The marked day's number and circle are the page's own at rest.
        assertNull(page.number)
    }

    @Test
    fun `at rest the result is the 126 dp region with «7 _ ABRIL» and its buttons`() {
        val result = pickerFrame(PickerView.Result(april7), null, 0f, g)
        assertEquals(126f, result.regionHeight, 0.001f)
        assertEquals(0f, result.grid, 0f)
        val sheet = result.sheet!!
        assertRect(PickerSize.RESULT, sheet.bounds)
        assertEquals(14f, sheet.band, 0.001f)
        assertEquals(1f, sheet.result, 0f)
        assertEquals(0f, sheet.page, 0f)
        val number = result.number!!
        assertEquals(april7, number.date)
        assertRect(g.resultNumber, number.number)
        assertRect(g.resultRing(april7.dayOfMonth), number.ring)
        assertEquals(1f, number.primary, 0f)
    }

    @Test
    fun `M2 grows ABR into the page as its band widens, the grid leaves in 90 ms and the page enters at R + 100`() {
        val open = PickerMove.OpenMonth(4)
        val start = frame(open, 0f)
        assertEquals(4, start.gridHides)
        assertRect(g.sheet(4), start.sheet!!.bounds)
        assertEquals(14.4f, start.sheet!!.band, 0.001f)
        assertEquals(1f, start.grid, 0f)
        assertEquals(1f, start.sheet!!.face, 0f)
        assertEquals(0f, start.sheet!!.page, 0f)
        assertEquals(24f, start.sheet!!.pageRise, 0.001f)

        // M2c: gone by R + 90.
        assertEquals(0f, frame(open, 90f).grid, 0f)
        assertEquals(0f, frame(open, 90f).sheet!!.face, 0f)
        // M2d: nothing of the page before R + 100, then the fade and the 24 dp rise on STD.
        assertEquals(0f, frame(open, 100f).sheet!!.page, 0f)
        val mid = frame(open, 250f).sheet!!
        assertEquals(StandardEasing.transform(0.5f), mid.page, 0.0001f)
        assertEquals(mid.page, mid.label, 0f)
        assertEquals(24f * (1f - mid.page), mid.pageRise, 0.001f)
        // M2b rides M2a: the band and the bounds at the same share of their way.
        val share = (mid.bounds.width - 96f) / (372f - 96f)
        assertEquals(StandardEasing.transform(250f / 400f), share, 0.0001f)
        assertEquals(14.4f + share * (28f - 14.4f), mid.band, 0.001f)

        val end = frame(open, 400f)
        assertRect(g.page, end.sheet!!.bounds)
        assertEquals(28f, end.sheet!!.band, 0.001f)
        assertEquals(1f, end.sheet!!.page, 0f)
        assertEquals(0f, end.sheet!!.pageRise, 0f)
        assertEquals(pickerFrame(PickerView.Page(4), null, 0f, g), end.copy(gridHides = null))
    }

    @Test
    fun `M3 fades the page in 90 ms, shrinks it into ABR in 300 on DEC and brings the grid back from R + 90`() {
        val back = PickerMove.Back(4)
        val start = frame(back, 0f)
        assertRect(g.page, start.sheet!!.bounds)
        assertEquals(1f, start.sheet!!.page, 0f)
        assertEquals(0f, start.grid, 0f)
        assertEquals(4, start.gridHides)
        assertEquals(0f, frame(back, 90f).sheet!!.page, 0f)
        assertEquals(0f, frame(back, 90f).sheet!!.label, 0f)
        assertEquals(0f, frame(back, 90f).grid, 0f)
        assertEquals(0f, frame(back, 150f).sheet!!.pageRise, 0f)

        val end = frame(back, 300f)
        // The sheet lands where the grid draws ABR, band, face and all.
        assertRect(g.sheet(4), end.sheet!!.bounds)
        assertEquals(14.4f, end.sheet!!.band, 0.001f)
        assertEquals(1f, end.sheet!!.face, 0f)
        assertEquals(1f, end.grid, 0f)
        assertEquals(464.8f, end.regionHeight, 0.001f)
    }

    @Test
    fun `D3 flies the 7 to the sheet on an arc above its chord as the page shrinks and the region falls to 126`() {
        val choose = PickerMove.Choose(april7)
        val start = frame(choose, 0f)
        assertRect(g.page, start.sheet!!.bounds)
        assertEquals(28f, start.sheet!!.band, 0.001f)
        assertEquals(1f, start.sheet!!.page, 0f)
        assertEquals(0f, start.sheet!!.result, 0f)
        assertEquals(464.8f, start.regionHeight, 0.001f)
        val leaving = start.number!!
        assertRect(g.dayNumber(7), leaving.number)
        assertRect(g.dayRing(7), leaving.ring)
        assertEquals(0f, leaving.primary, 0f)

        // D3d: the other days, the arrow and the band's name gone by R + 90 (from D3's start).
        assertEquals(0f, frame(choose, 90f).sheet!!.page, 0f)
        assertEquals(0f, frame(choose, 90f).sheet!!.label, 0f)
        // D3e: «Cambiar» and the caps from + 100 over 300.
        assertEquals(0f, frame(choose, 100f).sheet!!.result, 0f)
        assertEquals(StandardEasing.transform(0.5f), frame(choose, 250f).sheet!!.result, 0.0001f)

        val mid = frame(choose, 200f)
        val from = g.dayNumber(7).center
        val to = g.resultNumber.center
        assertTrue(aboveChord(mid.number!!.number.center, from, to) > 5f)
        assertEquals(StandardEasing.transform(0.5f), mid.number!!.primary, 0.0001f)
        // D3f: the region on the same 400 ms STD as the sheet.
        assertEquals(464.8f + StandardEasing.transform(0.5f) * (126f - 464.8f), mid.regionHeight, 0.01f)

        val end = frame(choose, 400f)
        assertEquals(pickerFrame(PickerView.Result(april7), null, 0f, g), end)
    }

    @Test
    fun `«Cambiar» grows the result into April's page as the 7 goes home, the circle drawn and still`() {
        val change = PickerMove.Change(april7)
        val start = frame(change, 0f)
        val atRest = pickerFrame(PickerView.Result(april7), null, 0f, g)
        // It starts from the result at rest: no jump.
        assertEquals(atRest.regionHeight, start.regionHeight, 0f)
        assertEquals(atRest.number, start.number)
        assertRect(PickerSize.RESULT, start.sheet!!.bounds)
        assertEquals(14f, start.sheet!!.band, 0.001f)
        assertEquals(1f, start.sheet!!.result, 0f)
        assertEquals(0f, start.sheet!!.page, 0f)
        // C3: «Cambiar» and the caps gone by R + 90; C4: the page from R + 100, rising.
        assertEquals(0f, frame(change, 90f).sheet!!.result, 0f)
        assertEquals(0f, frame(change, 100f).sheet!!.page, 0f)
        assertEquals(24f, frame(change, 100f).sheet!!.pageRise, 0.001f)

        val mid = frame(change, 200f)
        assertTrue(aboveChord(mid.number!!.number.center, g.resultNumber.center, g.dayNumber(7).center) > 5f)
        assertEquals(126f + StandardEasing.transform(0.5f) * (464.8f - 126f), mid.regionHeight, 0.01f)

        val end = frame(change, 400f)
        assertRect(g.page, end.sheet!!.bounds)
        assertEquals(28f, end.sheet!!.band, 0.001f)
        assertEquals(1f, end.sheet!!.page, 0f)
        assertEquals(0f, end.sheet!!.pageRise, 0f)
        assertRect(g.dayNumber(7), end.number!!.number)
        assertRect(g.dayRing(7), end.number!!.ring)
        assertEquals(0f, end.number!!.primary, 0f)
        assertEquals(464.8f, end.regionHeight, 0.001f)
    }

    // B: «Tu cuenta»'s hero page.

    private val hero = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY, layout = ResultLayout.HERO)

    private fun heroFrame(move: PickerMove, ms: Float) = pickerFrame(move.to, move, ms, hero)

    @Test
    fun `at rest the hero page shows the hero sheet, its 80 dp number and the action block`() {
        val result = pickerFrame(PickerView.Result(april7), null, 0f, hero)
        assertEquals(hero.resultHeight, result.regionHeight, 0f)
        val sheet = result.sheet!!
        assertRect(hero.result.bounds, sheet.bounds)
        assertEquals(19f, sheet.band, 0f)
        assertEquals(1f, sheet.result, 0f)
        assertRect(hero.result.numberBox, result.number!!.number)
        assertEquals(80f, result.number!!.number.height, 0.001f)
        assertRect(hero.result.ring, result.number!!.ring)
        assertEquals(1f, result.actions, 0f)
    }

    @Test
    fun `the hero page's picking states are the grid and the page as inline, in the same region, the action block gone`() {
        val grid = pickerFrame(PickerView.Grid, null, 0f, hero)
        assertEquals(hero.pickingHeight, grid.regionHeight, 0f)
        assertEquals(1f, grid.grid, 0f)
        assertEquals(0f, grid.actions, 0f)
        val page = pickerFrame(PickerView.Page(4), null, 0f, hero)
        assertRect(g.page, page.sheet!!.bounds)
        assertEquals(0f, page.actions, 0f)
        assertEquals(pickerFrame(PickerView.Page(4), null, 0f, g).sheet, page.sheet)
    }

    @Test
    fun `D3 on the hero page flies the 7 onto the hero's number as the page shrinks into it, the block entering from + 100`() {
        val choose = PickerMove.Choose(april7)
        val start = heroFrame(choose, 0f)
        assertRect(hero.page, start.sheet!!.bounds)
        assertRect(hero.dayNumber(7), start.number!!.number)
        assertEquals(0f, start.actions, 0f)
        // The region keeps its height: nothing rides it on this page.
        assertEquals(hero.pickingHeight, start.regionHeight, 0f)
        assertEquals(hero.pickingHeight, heroFrame(choose, 200f).regionHeight, 0f)
        // The action block: nothing before D3's start + 100, then O5's tween.
        assertEquals(0f, heroFrame(choose, 100f).actions, 0f)
        assertEquals(PickerTiming.pageEnter.fractionAt(250f), heroFrame(choose, 250f).actions, 0f)
        assertEquals(StandardEasing.transform(0.5f), heroFrame(choose, 250f).actions, 0.0001f)
        val mid = heroFrame(choose, 200f)
        assertTrue(aboveChord(mid.number!!.number.center, hero.dayNumber(7).center, hero.resultNumber.center) > 5f)

        val end = heroFrame(choose, 400f)
        assertRect(hero.result.bounds, end.sheet!!.bounds)
        assertEquals(19f, end.sheet!!.band, 0.001f)
        assertRect(hero.result.numberBox, end.number!!.number)
        assertEquals(pickerFrame(PickerView.Result(april7), null, 0f, hero), end)
    }

    @Test
    fun `«Cambiar» on the hero page grows the hero into April's page as the action block leaves in 90 ms`() {
        val change = PickerMove.Change(april7)
        val start = heroFrame(change, 0f)
        assertEquals(pickerFrame(PickerView.Result(april7), null, 0f, hero).copy(sheet = start.sheet), start)
        assertRect(hero.result.bounds, start.sheet!!.bounds)
        assertEquals(19f, start.sheet!!.band, 0.001f)
        assertEquals(1f, start.actions, 0f)
        // O4: the block out on M2's own row.
        assertEquals(1f - PickerTiming.gridLeave.fractionAt(45f), heroFrame(change, 45f).actions, 0f)
        assertTrue(heroFrame(change, 45f).actions in 0.01f..0.99f)
        assertEquals(0f, heroFrame(change, 90f).actions, 0f)
        // M2 from the hero's bounds, the band 19 → 28 riding it.
        val mid = heroFrame(change, 200f).sheet!!
        val share = StandardEasing.transform(0.5f)
        assertRect(lerp(hero.result.bounds, hero.page, share), mid.bounds)
        assertEquals(19f + share * (28f - 19f), mid.band, 0.001f)
        assertEquals(hero.pickingHeight, heroFrame(change, 200f).regionHeight, 0f)

        val end = heroFrame(change, 400f)
        assertRect(hero.page, end.sheet!!.bounds)
        assertRect(hero.dayNumber(7), end.number!!.number)
        assertEquals(0f, end.actions, 0f)
    }

    @Test
    fun `inline frames give the action block's opacity too, though the buttons ride the caps there`() {
        assertEquals(1f, pickerFrame(PickerView.Result(april7), null, 0f, g).actions, 0f)
        assertEquals(0f, pickerFrame(PickerView.Grid, null, 0f, g).actions, 0f)
    }
}
