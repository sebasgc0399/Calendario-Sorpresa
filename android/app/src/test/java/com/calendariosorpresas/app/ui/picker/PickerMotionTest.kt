package com.calendariosorpresas.app.ui.picker

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.calendariosorpresas.app.ui.almanac.AccelerateEasing
import com.calendariosorpresas.app.ui.almanac.DecelerateEasing
import com.calendariosorpresas.app.ui.almanac.NumberFlight
import com.calendariosorpresas.app.ui.almanac.PencilDraw
import com.calendariosorpresas.app.ui.almanac.PencilEasing
import com.calendariosorpresas.app.ui.almanac.StandardEasing
import com.calendariosorpresas.app.ui.almanac.Timing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.MonthDay

/**
 * The picker's timing table and layout (selector-cumple SPEC.md, §1-§5 and
 * "Layout"): every row's numbers, the moves' lengths, and the region's
 * geometry the scene draws from.
 */
class PickerMotionTest {

    private val design = PickerGeometry(width = PickerSize.DESIGN_WIDTH)

    private fun assertTiming(durationMs: Int, delayMs: Int, easing: Any, timing: Timing) {
        assertEquals(durationMs, timing.durationMs)
        assertEquals(delayMs, timing.delayMs)
        assertEquals(easing, timing.easing)
    }

    private fun assertRect(expected: Rect, actual: Rect, delta: Float = 0.01f) {
        assertEquals(expected.left, actual.left, delta)
        assertEquals(expected.top, actual.top, delta)
        assertEquals(expected.right, actual.right, delta)
        assertEquals(expected.bottom, actual.bottom, delta)
    }

    @Test
    fun `M2 and M3 open a sheet into its page in 400 ms on STD and bring it back in 300 on DEC`() {
        assertTiming(400, 0, StandardEasing, PickerTiming.sheetGrow)
        assertTiming(90, 0, AccelerateEasing, PickerTiming.gridLeave)
        assertTiming(300, 100, StandardEasing, PickerTiming.pageEnter)
        assertEquals(24f, PickerTiming.RISE_DP)
        assertTiming(90, 0, AccelerateEasing, PickerTiming.pageLeave)
        assertTiming(300, 0, DecelerateEasing, PickerTiming.sheetShrink)
        assertTiming(210, 90, DecelerateEasing, PickerTiming.gridReturn)
    }

    @Test
    fun `D1 to D3 draw the circle in 450 ms, hold 200 and fly 400, at rest 1050 ms after the lift`() {
        // D1: the batch's draw-on, the same mark and curve as today's circle.
        assertTiming(450, 0, PencilEasing, PickerTiming.circle)
        assertEquals(PencilDraw.CIRCLE.durationMs, PickerTiming.circle.durationMs.toLong())
        assertEquals(200L, PickerTiming.HOLD_MS)
        assertTiming(90, 0, AccelerateEasing, PickerTiming.markFade)
        assertEquals(NumberFlight.Arc(400, StandardEasing), PickerTiming.flight)
        assertTiming(400, 0, StandardEasing, PickerTiming.sheetToResult)
        assertTiming(90, 0, AccelerateEasing, PickerTiming.pageFade)
        assertTiming(300, 100, StandardEasing, PickerTiming.resultEnter)
        assertTiming(400, 0, StandardEasing, PickerTiming.region)
        assertEquals(
            PickerTiming.CHOICE_AT_REST_MS,
            PickerTiming.circle.durationMs + PickerTiming.HOLD_MS + moveDurationMs(PickerMove.Choose(MonthDay.of(4, 7))),
        )
        assertEquals(1050L, PickerTiming.CHOICE_AT_REST_MS)
    }

    @Test
    fun `«Cambiar» and the caps leave in 90 ms (C3)`() {
        assertTiming(90, 0, AccelerateEasing, PickerTiming.resultLeave)
    }

    @Test
    fun `the hero page's action block leaves on «Cambiar» on M2's own O4 row, in 90 ms`() {
        assertSame(PickerTiming.gridLeave, PickerTiming.actionsLeave)
        assertTiming(90, 0, AccelerateEasing, PickerTiming.actionsLeave)
    }

    @Test
    fun `the hero page's action block enters on D3 on O5's tween, 300 ms STD from D3's start + 100, as inline «Cambiar»`() {
        assertSame(PickerTiming.resultEnter, PickerTiming.actionsEnter)
        // O5: the page's content entering on M2d is the same tween.
        assertEquals(PickerTiming.pageEnter, PickerTiming.actionsEnter)
        assertTiming(300, 100, StandardEasing, PickerTiming.actionsEnter)
    }

    @Test
    fun `the step caption crossfades in 150 ms on STD from its step's own trigger (M2s, M3s, D3s, C1s)`() {
        assertTiming(150, 0, StandardEasing, PickerTiming.captionFade)
    }

    @Test
    fun `each move is at rest when its longest row ends`() {
        val april7 = MonthDay.of(4, 7)
        assertEquals(400, moveDurationMs(PickerMove.OpenMonth(4))) // M2e
        assertEquals(300, moveDurationMs(PickerMove.Back(4))) // M3e
        assertEquals(400, moveDurationMs(PickerMove.Choose(april7))) // D4, R + 650 + 400
        assertEquals(400, moveDurationMs(PickerMove.Change(april7))) // C6
    }

    @Test
    fun `a row's eased fraction waits for its delay and stops at its end`() {
        val enter = PickerTiming.pageEnter
        assertEquals(0f, enter.fractionAt(0f), 0f)
        assertEquals(0f, enter.fractionAt(100f), 0f)
        assertEquals(StandardEasing.transform(0.5f), enter.fractionAt(250f), 0.0001f)
        assertEquals(1f, enter.fractionAt(400f), 0f)
        assertEquals(1f, enter.fractionAt(5000f), 0f)
    }

    @Test
    fun `the predictive back seeks M3 by the finger's progress`() {
        assertEquals(0f, seekMs(PickerMove.Back(4), 0f), 0f)
        assertEquals(150f, seekMs(PickerMove.Back(4), 0.5f), 0.001f)
        assertEquals(300f, seekMs(PickerMove.Back(4), 1f), 0.001f)
        assertEquals(300f, seekMs(PickerMove.Back(4), 1.4f), 0.001f)
    }

    @Test
    fun `the grid is 3 columns by 4 rows of 96 by 107_2 dp sheets, 464_8 dp tall`() {
        assertRect(Rect(0f, 0f, 96f, 107.2f), design.sheet(1))
        assertRect(Rect(138f, 0f, 234f, 107.2f), design.sheet(2))
        assertRect(Rect(276f, 0f, 372f, 107.2f), design.sheet(3))
        // ABR, the storyboard's sheet.
        assertRect(Rect(0f, 119.2f, 96f, 226.4f), design.sheet(4))
        assertRect(Rect(138f, 238.4f, 234f, 345.6f), design.sheet(8))
        assertRect(Rect(276f, 357.6f, 372f, 464.8f), design.sheet(12))
        assertEquals(PickerSize.GRID_HEIGHT, design.sheet(12).bottom, 0.001f)
        assertEquals(14.4f, PickerSize.SHEET_BAND)
    }

    @Test
    fun `the page is the whole region, its days in 7 columns of 53_14 dp across it and rows of 72 from y 88`() {
        assertRect(Rect(0f, 0f, 372f, 464.8f), design.page)
        assertEquals(372f / 7f, design.columnWidth, 0.001f)
        // The 7 in the last column (UX batch K7: no side margin of the page's own), its 44 x 50 circle around it.
        assertEquals(Offset(345.43f, 124.5f).x, design.dayCentre(7).x, 0.01f)
        assertEquals(124.5f, design.dayCentre(7).y, 0.01f)
        assertRect(Rect(323.43f, 99.5f, 367.43f, 149.5f), design.dayRing(7))
        // Day 1 in the first column, no weekdays; the 31st on the fifth row still inside the page.
        assertRect(Rect(0f, 88f, 372f / 7f, 160f), design.dayCell(1))
        assertRect(Rect(0f, 376f, 372f / 7f, 448f), design.dayCell(29))
        assertTrue(design.dayCell(31).bottom <= PickerSize.GRID_HEIGHT)
        assertRect(Rect(4f, 32f, 52f, 80f), PickerSize.BACK)
        assertEquals(28f, PickerSize.PAGE_BAND)
    }

    @Test
    fun `the result is a 178 by 118 sheet with its number at (89, 72) and «Cambiar» beside it, centred on its height`() {
        assertRect(Rect(0f, 0f, 178f, 118f), PickerSize.RESULT)
        assertEquals(14f, PickerSize.RESULT_BAND)
        assertRect(Rect(60f, 43f, 118f, 101f), design.resultNumber)
        assertRect(Rect(43f, 33f, 135f, 111f), design.resultRing(day = 7))
        // A: the button column stays at BUTTONS_X; «Cambiar» is 48 dp tall, centred on the 118 dp sheet.
        assertEquals(194f, PickerSize.BUTTONS_X)
        assertRect(Rect(194f, 35f, 372f, 83f), design.button(ResultButton.CAMBIAR))
        assertEquals(126f, PickerSize.RESULT_HEIGHT)
    }

    @Test
    fun `beside the sheet «Cambiar» is the compact Secondary, 44 drawn in a 48 touch box, 14 dp each side of its words`() {
        assertEquals(14f, design.buttonPadding)
        assertEquals(48f, design.buttonHeight)
        assertEquals(44f, design.buttonFace)
    }

    @Test
    fun `an anniversary's «Quitar» sits 12 dp under «Cambiar», the pair centred on the sheet`() {
        val anniversary = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY)
        assertEquals(12f, PickerSize.BUTTON_GAP)
        assertRect(Rect(194f, 5f, 372f, 53f), anniversary.button(ResultButton.CAMBIAR))
        assertRect(Rect(194f, 65f, 372f, 113f), anniversary.button(ResultButton.QUITAR))
        assertTrue(anniversary.button(ResultButton.QUITAR).bottom <= PickerSize.RESULT_HEIGHT)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a birthday's result has no «Quitar» to place`() {
        design.button(ResultButton.QUITAR)
    }

    @Test
    fun `inline, P1 and P4 keep the 178 by 118 result in its 126 dp region and the 464_8 dp picking states`() {
        val result = design.result
        assertEquals(ResultLayout.INLINE, design.layout)
        assertRect(PickerSize.RESULT, result.bounds)
        assertEquals(14f, result.band, 0f)
        assertEquals(58f, result.number, 0f)
        assertRect(Rect(43f, 33f, 135f, 111f), result.ring)
        assertEquals(10f, result.caps, 0f)
        // The caps hang from a baseline 7 above the circle's ink, which starts 7,8 % into its 78 (UX window 2, item 7).
        assertEquals(33f + 0.078f * 78f - 7f, (result.capsPlace as CapsPlace.Baseline).y, 0.001f)
        assertEquals(2.4f, result.capsSpacing, 0f)
        assertEquals(126f, design.resultHeight, 0f)
        assertEquals(464.8f, design.pickingHeight, 0.001f)
    }

    @Test
    fun `account mode's hero is the result sheet x 1_38, its number the day screen's 80 sp header number`() {
        val hero = PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = ResultLayout.HERO).result
        assertEquals(1.38f, PickerSize.HERO_SCALE)
        assertEquals(246f, hero.bounds.width, 0f)
        assertEquals(163f, hero.bounds.height, 0f)
        assertEquals(19f, hero.band, 0f)
        assertEquals(80f, hero.number, 0f)
        assertEquals(127f, hero.ring.width, 0.001f)
        assertEquals(108f, hero.ring.height, 0.001f)
        // The rest of the sheet scales with it: the caps and the number's place on the face. The caps
        // hang from a baseline clear of the circle instead (UX window 2, item 7: PickerHeroCapsTest).
        assertEquals(10f * 1.38f, hero.caps, 0.001f)
        assertEquals(2.4f * 1.38f, hero.capsSpacing, 0.001f)
        assertEquals(hero.bounds.center.x, hero.numberCentre.x, 0.001f)
        assertEquals(hero.bounds.top + 72f * 1.38f, hero.numberCentre.y, 0.001f)
        assertRect(Rect(hero.numberCentre, 40f), hero.numberBox)
        assertEquals(hero.numberCentre.x, hero.ring.center.x, 0.001f)
        assertEquals(hero.numberCentre.y, hero.ring.center.y, 0.001f)
    }

    @Test
    fun `the hero is centred across the region and between the page's title and the action block`() {
        val birthday = PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = ResultLayout.HERO)
        val hero = birthday.result.bounds
        assertEquals(63f, hero.left, 0.001f)
        assertEquals(309f, hero.right, 0.001f)
        // The title ends 36 dp over the region (the caption's block, empty on the result); the block starts at 488.8.
        assertEquals(488.8f, birthday.actionsTop, 0.001f)
        assertEquals((-PickerSize.REGION_TOP + birthday.actionsTop) / 2f, hero.center.y, 0.001f)
        assertRect(Rect(63f, 144.9f, 309f, 307.9f), hero)
        // An anniversary's taller block starts at the same place, so its hero sits where the birthday's does.
        val anniversary = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY, layout = ResultLayout.HERO)
        assertRect(hero, anniversary.result.bounds)
        // A narrower region keeps it centred.
        assertEquals(37f, PickerGeometry(width = 320f, layout = ResultLayout.HERO).result.bounds.left, 0.001f)
    }

    @Test
    fun `the hero page keeps one height in every view, the picking states' 464_8, 24 dp and the action block`() {
        val birthday = PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = ResultLayout.HERO)
        assertEquals(24f, PickerSize.ACTIONS_GAP)
        assertEquals(464.8f + 24f + 52f, birthday.pickingHeight, 0.001f)
        assertEquals(birthday.pickingHeight, birthday.resultHeight, 0f)
        val anniversary = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY, layout = ResultLayout.HERO)
        // Its block is three buttons (answer 105).
        assertEquals(464.8f + 24f + 52f + 12f + 52f + 12f + 52f, anniversary.pickingHeight, 0.001f)
        assertEquals(anniversary.pickingHeight, anniversary.resultHeight, 0f)
        // The picking states are drawn as before: the grid and the page start at the region's top.
        assertRect(design.sheet(4), birthday.sheet(4))
        assertRect(design.page, birthday.page)
    }

    @Test
    fun `a birthday's action block is «Cambiar» across the region, 52 dp, ending the region`() {
        val birthday = PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = ResultLayout.HERO)
        assertRect(Rect(0f, 488.8f, 372f, 540.8f), birthday.button(ResultButton.CAMBIAR))
        assertEquals(birthday.resultHeight, birthday.button(ResultButton.CAMBIAR).bottom, 0.001f)
    }

    @Test
    fun `an anniversary's action block is «Quitar», «Cambiar nombre», then «Cambiar fecha» nearest the thumb, 12 dp apart`() {
        val anniversary = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY, layout = ResultLayout.HERO)
        assertRect(Rect(0f, 488.8f, 372f, 540.8f), anniversary.button(ResultButton.QUITAR))
        assertRect(Rect(0f, 552.8f, 372f, 604.8f), anniversary.button(ResultButton.RENAME))
        assertRect(Rect(0f, 616.8f, 372f, 668.8f), anniversary.button(ResultButton.CAMBIAR))
        assertEquals(anniversary.resultHeight, anniversary.button(ResultButton.CAMBIAR).bottom, 0.001f)
        // «Quitar»'s leading cross: the set's 18 dp icon, 8 dp before its word.
        assertEquals(18f, PickerSize.QUITAR_ICON)
        assertEquals(8f, PickerSize.QUITAR_ICON_GAP)
    }

    @Test
    fun `the step caption keeps its 20 dp line in every view, so the region starts 36 dp under the question line (A20)`() {
        assertEquals(4f, PickerSize.CAPTION_TOP)
        assertEquals(20f, PickerSize.CAPTION_LINE)
        assertEquals(12f, PickerSize.CAPTION_GAP)
        assertEquals(36f, PickerSize.REGION_TOP, 0.001f)
        // On P1 the question line ends at 197.4 dp: the region 233.4-698.2 under the grid, 233.4-359.4 under the result,
        // and «Invitar», 26 dp under the region, at 724.2 and at 385.4 (338.8 dp of travel in D3f and C5).
        val questionEnd = 197.4f
        assertEquals(233.4f, questionEnd + PickerSize.REGION_TOP, 0.001f)
        assertEquals(724.2f, questionEnd + pickerHeight(PickerSize.GRID_HEIGHT) + 26f, 0.001f)
        assertEquals(385.4f, questionEnd + pickerHeight(PickerSize.RESULT_HEIGHT) + 26f, 0.001f)
        assertEquals(338.8f, pickerHeight(PickerSize.GRID_HEIGHT) - pickerHeight(PickerSize.RESULT_HEIGHT), 0.001f)
    }

    @Test
    fun `every sheet, day, arrow and button is a target of 48 dp or more`() {
        (1..12).map(design::sheet).forEach { assertTrue(it.width >= 48f && it.height >= 48f) }
        (1..31).map(design::dayCell).forEach { assertTrue(it.width >= 48f && it.height >= 48f) }
        assertTrue(PickerSize.BACK.width >= 48f && PickerSize.BACK.height >= 48f)
        val anniversary = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY)
        resultButtons(anniversary.mode, anniversary.layout).map(anniversary::button).forEach { assertTrue(it.height >= 48f) }
        val hero = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY, layout = ResultLayout.HERO)
        resultButtons(hero.mode, hero.layout).map(hero::button).forEach { assertTrue(it.height >= 48f) }
    }

    @Test
    fun `a narrower region keeps the outer columns at its edges`() {
        val narrow = PickerGeometry(width = 320f)
        assertRect(Rect(112f, 0f, 208f, 107.2f), narrow.sheet(2))
        assertRect(Rect(224f, 0f, 320f, 107.2f), narrow.sheet(3))
        assertEquals(320f / 7f, narrow.columnWidth, 0.001f)
        assertRect(Rect(0f, 0f, 320f, 464.8f), narrow.page)
    }
}
