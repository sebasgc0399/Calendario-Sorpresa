package com.calendariosorpresas.app.ui.almanac

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.hypot

class DayFlightTest {

    private val day = LocalDate.of(2026, 12, 9)

    // abrir-dia's layout (SPEC.md:63-66): the cell's 25 dp number centred at (152.9, 484.0) and the header's
    // 80 dp number (a 68.8 dp line box) centred at (47.7, 130.3). The widths stand in for the "9"'s advance.
    private val cell = Rect(145.4f, 471.5f, 160.4f, 496.5f)
    private val header = Rect(23.7f, 95.9f, 71.7f, 164.7f)

    // sorpresa's layout (SPEC.md:48-51): the pad's 72 dp number box at (146, 495.3), the header's at (20, 96).
    private val pad = Rect(146f, 495.3f, 189.2f, 557.2f)
    private val padHeader = Rect(20f, 96f, 68f, 164.8f)

    private fun NumberFlight.at(ms: Double, initial: Rect, target: Rect): Rect =
        TargetBasedAnimation(spec(initial, target), Rect.VectorConverter, initial, target)
            .getValueFromNanos((ms * 1_000_000).toLong())

    private fun assertRect(expected: Rect, actual: Rect, delta: Float = 0.01f) {
        assertEquals(expected.left, actual.left, delta)
        assertEquals(expected.top, actual.top, delta)
        assertEquals(expected.right, actual.right, delta)
        assertEquals(expected.bottom, actual.bottom, delta)
    }

    /** How far [point] lies to the right of the line from [from] to [to], seen going from [from] to [to]. */
    private fun rightOf(point: Offset, from: Offset, to: Offset): Float =
        ((to.x - from.x) * (point.y - from.y) - (to.y - from.y) * (point.x - from.x)) / hypot(to.x - from.x, to.y - from.y)

    @Test
    fun `a flying element's key carries the calendar, so the two calendars of a month never share one`() {
        assertEquals(DayFlightKey.number("cal-1", day), DayFlightKey.number("cal-1", day))
        assertEquals(DayFlightKey.glyph("cal-1", day), DayFlightKey.glyph("cal-1", day))
        assertNotEquals(DayFlightKey.number("cal-1", day), DayFlightKey.number("cal-2", day))
        assertNotEquals(DayFlightKey.glyph("cal-1", day), DayFlightKey.glyph("cal-2", day))
        assertNotEquals(DayFlightKey.number("cal-1", day), DayFlightKey.glyph("cal-1", day))
        assertNotEquals(DayFlightKey.number("cal-1", day), DayFlightKey.number("cal-1", day.plusDays(1)))
    }

    @Test
    fun `the easing tokens are abrir-dia's, the curves the ritual already holds`() {
        assertEquals(CubicBezierEasing(0.2f, 0f, 0f, 1f), StandardEasing)
        assertEquals(CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f), DecelerateEasing)
        assertEquals(CubicBezierEasing(0.3f, 0f, 1f, 1f), AccelerateEasing)
        assertSame(FillEasing, StandardEasing)
        assertSame(LiftEasing, DecelerateEasing)
        assertSame(FallEasing, AccelerateEasing)
    }

    @Test
    fun `LAND follows the finger to 75 % of the path at tau 450, then brakes to rest at 750`() {
        // abrir-dia SPEC.md:262-269, s by tau.
        val table = listOf(400 to 0.667f, 449 to 0.748f, 450 to 0.750f, 465 to 0.774f, 525 to 0.859f, 600 to 0.938f, 675 to 0.984f, 750 to 1f)
        table.forEach { (tau, s) -> assertEquals("tau $tau", s, Land.transform(tau / 750f), 0.0006f) }
        assertEquals(0f, Land.transform(0f))
        assertEquals(0.375f, Land.transform(0.3f), 1e-6f)
    }

    @Test
    fun `LAND's joint is smooth and its tail is the spec's bezier, written out`() {
        val h = 1e-3f
        assertEquals(1.25f, (Land.transform(0.6f) - Land.transform(0.6f - h)) / h, 0.01f)
        assertEquals(1.25f, (Land.transform(0.6f + h) - Land.transform(0.6f)) / h, 0.01f)
        assertEquals(0f, (Land.transform(1f) - Land.transform(1f - h)) / h, 0.01f)
        // SPEC.md:239-241: 0.75 + 0.25 x CubicBezierEasing(1/3, 2/3, 2/3, 1) on u = (f - 0.6) / 0.4.
        val tail = CubicBezierEasing(1f / 3f, 2f / 3f, 2f / 3f, 1f)
        for (i in 0..20) {
            val f = 0.6f + 0.4f * i / 20f
            assertEquals("f $f", 0.75f + 0.25f * tail.transform((f - 0.6f) / 0.4f), Land.transform(f), 1e-4f)
        }
    }

    @Test
    fun `the gentler tail runs at 1,125 p to f 2-3 and brakes from tau 500 with no jump in deceleration`() {
        // abrir-dia SPEC.md:701-704.
        assertEquals(0.5625f, GentlerTail.transform(0.5f), 1e-5f)
        assertEquals(0.75f, GentlerTail.transform(2f / 3f), 1e-4f)
        assertEquals(1f, GentlerTail.transform(1f), 1e-6f)
        val h = 1e-3f
        val joint = 2f / 3f
        assertEquals(1.125f, (GentlerTail.transform(joint) - GentlerTail.transform(joint - h)) / h, 0.01f)
        assertEquals(1.125f, (GentlerTail.transform(joint + h) - GentlerTail.transform(joint)) / h, 0.01f)
        // CubicBezierEasing(1/3, 0.5, 2/3, 1) is y = 1.5u - 0.5u^3 (its x controls at 1/3 and 2/3 make x = u):
        // the deceleration starts at 0 at the joint, where LAND's jumps to a constant.
        for (i in 0..20) {
            val u = i / 20f
            val f = joint + u / 3f
            assertEquals("u $u", 0.75f + 0.25f * (1.5f * u - 0.5f * u * u * u), GentlerTail.transform(f), 1e-4f)
        }
        // Slower than LAND while the finger drives, faster near the cell: it holds its speed longer and stops
        // more firmly.
        assertTrue(GentlerTail.transform(0.6f) < Land.transform(0.6f))
        val speed = { easing: androidx.compose.animation.core.Easing -> (easing.transform(0.95f + h) - easing.transform(0.95f)) / h }
        assertTrue(speed(GentlerTail) > speed(Land))
    }

    @Test
    fun `one switch picks the gesture's landing, and it starts on LAND until the phone check`() {
        assertEquals(BackLandingCurve.LAND, BACK_LANDING_CURVE)
        assertSame(Land, BackLanding)
        assertSame(Land, backLandingFor(BackLandingCurve.LAND))
        assertSame(GentlerTail, backLandingFor(BackLandingCurve.GENTLER_TAIL))
        assertSame(BackLanding, (DayPath.GESTURE.numberFlight as NumberFlight.Arc).easing)
    }

    @Test
    fun `each path flies the number and the glyph as its spec says`() {
        assertEquals(NumberFlight.Arc(400, StandardEasing), DayPath.OPEN.numberFlight) // abrir-dia O3
        assertEquals(NumberFlight.Arc(750, BackLanding), DayPath.GESTURE.numberFlight) // B2
        assertEquals(NumberFlight.Arc(300, DecelerateEasing), DayPath.ARROW.numberFlight) // A3
        assertEquals(NumberFlight.Spring(SpringMotion(1f, 400f)), DayPath.SHEET.numberFlight) // sorpresa H4
        assertSame(GridOpen.number, DayPath.OPEN.numberFlight)
        assertSame(GestureBack.number, DayPath.GESTURE.numberFlight)
        assertSame(ArrowBack.number, DayPath.ARROW.numberFlight)
        assertSame(SheetHandOff.number, DayPath.SHEET.numberFlight)
    }

    @Test
    fun `every leg starts at its source and lands on its target`() {
        DayPath.entries.forEach { path ->
            val flight = path.numberFlight
            assertRect(cell, flight.at(0.0, cell, header))
            val end = if (flight is NumberFlight.Arc) flight.durationMs.toDouble() else 2_000.0
            assertRect(header, flight.at(end, cell, header), if (flight is NumberFlight.Arc) 0.01f else 0.05f)
        }
    }

    @Test
    fun `the open leaves its cell straight up, along a quarter ellipse, not the chord`() {
        val chord = abs(header.left - cell.left) / abs(header.top - cell.top)
        val early = DayPath.OPEN.numberFlight.at(40.0, cell, header)
        val moved = early.topLeft - cell.topLeft
        assertTrue(moved.y < -20f)
        assertTrue("dx/dy ${abs(moved.x / moved.y)} against the chord's $chord", abs(moved.x / moved.y) < chord / 2)
    }

    @Test
    fun `every arc bulges up and right of the chord, the same curve both ways`() {
        val bulge = { path: DayPath, from: Rect, to: Rect, ms: Double ->
            val mid = path.numberFlight.at(ms, from, to)
            // Going up-left (open) the bulge is on the right of travel; coming home it is on the left.
            val side = rightOf(mid.topLeft, from.topLeft, to.topLeft)
            if (to.top < from.top) side else -side
        }
        assertTrue(bulge(DayPath.OPEN, cell, header, 60.0) > 20f)
        assertTrue(bulge(DayPath.ARROW, header, cell, 15.0) > 20f)
        assertTrue(bulge(DayPath.GESTURE, header, cell, 300.0) > 20f)
    }

    @Test
    fun `the gesture's number follows the finger at 1,25 p along its arc up to tau 450`() {
        // Keyframes play in whole ms, so compare where both times are whole: tau 240 and 448 against a linear
        // leg's 300 and 560 (s 0.4 and 0.7467, just short of the joint's 0.75).
        val linear = NumberFlight.Arc(750, LinearEasing)
        assertRect(linear.at(300.0, header, cell), DayPath.GESTURE.numberFlight.at(240.0, header, cell))
        assertRect(linear.at(560.0, header, cell), DayPath.GESTURE.numberFlight.at(448.0, header, cell))
    }

    @Test
    fun `the sheet's hand-off settles within 1 % at 332 ms and 0,1 % at 462, where it lands`() {
        // sorpresa SPEC.md:159, 164.
        val total = hypot(padHeader.left - pad.left, padHeader.top - pad.top)
        val left = { ms: Double ->
            val r = DayPath.SHEET.numberFlight.at(ms, pad, padHeader)
            hypot(padHeader.left - r.left, padHeader.top - r.top) / total
        }
        assertTrue(left(300.0) > 0.01f)
        assertTrue(left(332.0) <= 0.01f)
        assertTrue(left(461.0) > 0.001f * 0.9f)
        assertTrue(left(462.0) <= 0.001f)
        assertEquals(462L, SheetHandOff.LANDED_MS)
    }

    @Test
    fun `the open's press, exit, entry and landing follow abrir-dia's section 1`() {
        assertEquals(0.95f, GridOpen.PRESS_SCALE)
        assertEquals(Timing(100, 0, StandardEasing), GridOpen.press) // O1
        assertEquals(SpringMotion(1f, 400f), GridOpen.pressCancel) // O1c
        assertEquals(SpringMotion(0.7f, 400f), GridOpen.pressRelease) // O2
        assertEquals(Timing(90, 0, AccelerateEasing), GridOpen.mainExit) // O4
        assertEquals(Timing(300, 100, StandardEasing), GridOpen.dayEnter) // O5
        assertEquals(24f, GridOpen.RISE_DP)
        assertEquals(400L, GridOpen.LANDED_MS) // O6
    }

    @Test
    fun `the gesture's day recedes, rounds and leaves as section 2 says`() {
        assertEquals(750, GestureBack.TOTAL_MS)
        assertEquals(Timing(750, 0, StandardEasing), GestureBack.recede) // B1
        assertEquals(0.7f, GestureBack.DAY_SCALE)
        assertEquals(28f, GestureBack.CORNER_DP)
        assertEquals(1.5f, GestureBack.EDGE_DP)
        assertEquals(0.05f, GestureBack.EDGE_IN_FRACTION)
        assertEquals(Timing(90, 450, AccelerateEasing), GestureBack.dayExit) // B3
    }

    private fun Timing.at(ms: Int, from: Float, to: Float): Float =
        TargetBasedAnimation(tween<Float>(), Float.VectorConverter, from, to).getValueFromNanos(ms * 1_000_000L)

    @Test
    fun `the gesture's day is at 0,95, 0,79 and 0,72 at p 0,1, 0,3 and 0,6, and leaves over tau 450 to 540`() {
        // abrir-dia SPEC.md:197, 211: STD in tau, so the grid's outer columns show from about p 0.3.
        assertEquals(0.95f, GestureBack.recede.at(75, 1f, GestureBack.DAY_SCALE), 0.005f)
        assertEquals(0.79f, GestureBack.recede.at(225, 1f, GestureBack.DAY_SCALE), 0.005f)
        assertEquals(0.72f, GestureBack.recede.at(450, 1f, GestureBack.DAY_SCALE), 0.005f)
        assertEquals(0.7f, GestureBack.recede.at(750, 1f, GestureBack.DAY_SCALE), 1e-4f)
        // The corners on the same curve: 28 dp at tau 750.
        assertEquals(28f, GestureBack.recede.at(750, 0f, GestureBack.CORNER_DP), 1e-4f)
        // B3: whole until tau 450, gone at 540 (SPEC.md:190, 199).
        assertEquals(1f, GestureBack.dayExit.at(450, 1f, 0f), 1e-6f)
        assertTrue(GestureBack.dayExit.at(495, 1f, 0f) in 0.01f..0.99f)
        assertEquals(0f, GestureBack.dayExit.at(540, 1f, 0f), 1e-6f)
    }

    @Test
    fun `the receding day's edge comes in over the first 5 percent and its edge and shadow are the preview's`() {
        // SPEC.md:188: "edge in over the first 5 %" of 750 ms; the preview's grey ring and soft shadow
        // (abrir-dia/assets/anim.js:311, 403): 0 0 0 1.5px rgba(128, 128, 128, 0.9), 0 10px 28px rgba(0, 0, 0, 0.14).
        assertEquals(Timing(38, 0, LinearEasing), GestureBack.edgeIn)
        assertEquals(1f, GestureBack.edgeIn.at(38, 0f, 1f), 1e-6f)
        assertEquals(Color(0xFF808080), GestureBack.EDGE_GREY)
        assertEquals(0.9f, GestureBack.EDGE_ALPHA)
        assertEquals(Color.Black, GestureBack.SHADOW_COLOR)
        assertEquals(0.14f, GestureBack.SHADOW_ALPHA)
        assertEquals(10f, GestureBack.SHADOW_OFFSET_DP)
        assertEquals(28f, GestureBack.SHADOW_BLUR_DP)
    }

    @Test
    fun `a cancelled gesture goes back on FastOutSlowIn in p x 750`() {
        // abrir-dia B5x, SPEC.md:193: p 0.3 is back on the day in 225 ms.
        val cancel = GestureBack.cancel(0.3f)
        assertEquals(225, cancel.durationMillis)
        assertEquals(0, cancel.delay)
        assertSame(FastOutSlowInEasing, cancel.easing)
        assertEquals(0, GestureBack.cancel(0f).durationMillis)
        assertEquals(750, GestureBack.cancel(1f).durationMillis)
    }

    @Test
    fun `the arrow and the 3-button back are a 300 ms fade-through`() {
        assertEquals(Timing(90, 0, AccelerateEasing), ArrowBack.dayExit) // A2
        assertEquals(Timing(210, 90, DecelerateEasing), ArrowBack.mainEnter) // A4
        assertEquals(300L, ArrowBack.HOME_MS) // A5
    }

    @Test
    fun `the sheet's hand-off covers, tints and raises the content as sorpresa section 2 says`() {
        assertEquals(0.96f, SheetHandOff.PRESS_SCALE) // H1
        assertEquals(Timing(100, 0, StandardEasing), SheetHandOff.press)
        assertEquals(SpringMotion(0.7f, 400f), SheetHandOff.pressRelease) // H2
        assertEquals(Timing(200, 0, AccelerateEasing), SheetHandOff.cover) // H3
        assertEquals(Timing(250, 0, StandardEasing), SheetHandOff.tint) // H4 colours
        assertEquals(Timing(300, 200, StandardEasing), SheetHandOff.content) // H5
        assertEquals(24f, SheetHandOff.RISE_DP)
    }

    @Test
    fun `a timing and a spring become the specs they name`() {
        val tween = Timing(300, 100, StandardEasing).tween<Float>()
        assertEquals(300, tween.durationMillis)
        assertEquals(100, tween.delay)
        assertSame(StandardEasing, tween.easing)
        val spring = SpringMotion(0.7f, 400f).spring<Float>()
        assertEquals(0.7f, spring.dampingRatio)
        assertEquals(400f, spring.stiffness)
    }
}
