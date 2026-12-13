package com.calendariosorpresas.app.calendar

import androidx.activity.BackEventCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Which stage takes a touch while the day's host moves (front D L119,
 * advisory 2, confirmed on the phone: a tap in the back's tail never reached
 * the grid). On a back the page takes every touch from the move's first frame
 * and the day going home passes them on, so the deferred tap and the reopen in
 * the tail (L81, L114) are reachable; an open, the sheet's hand-off and a swipe
 * that cancels keep what they did.
 */
class StageTouchTest {

    private val tenth = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = false)
    private val eighth = tenth.copy(dayId = "8")
    private val day = DayStage.Day(tenth, DaySource.GRID)

    /** What the page and [day] do with a touch, and whether the days' layer passes it on, the host asked for [to]. */
    private data class Touches(val page: StageTouch, val day: StageTouch, val daysPass: Boolean)

    private fun touchesFor(day: DayStage.Day, to: DayStage) =
        Touches(page = stageTouch(DayStage.Main, to), day = stageTouch(day, to), daysPass = daysPassTouches(to))

    /** A back: the page takes the touch, through the day going home. */
    private val back = Touches(page = StageTouch.TAKES, day = StageTouch.PASSES, daysPass = true)

    /** A day asked for: it takes the touch, and the page under it spends it. */
    private val dayAsked = Touches(page = StageTouch.SWALLOWS, day = StageTouch.TAKES, daysPass = false)

    @Test
    fun `on a back the page takes every touch and the day going home passes them on, wherever it was opened from`() {
        // The arrow, a 3-button or keyboard back and a committed swipe all close the day's key: the page is asked for.
        assertEquals(back, touchesFor(day, DayStage.Main))
        assertEquals(back, touchesFor(DayStage.Day(tenth, DaySource.SHEET), DayStage.Main))
        assertEquals(back, touchesFor(DayStage.Day(tenth, DaySource.RESTORED), DayStage.Main))
        // At rest on the page, nothing changes: it takes every touch.
        assertEquals(StageTouch.TAKES, stageTouch(DayStage.Main, DayStage.Main))
    }

    @Test
    fun `from the arrow's lift, before the host moves, a tap reaches the grid, where the day going home reopens and another waits`() {
        // The arrow's click closes the key; the host is still at rest on the day until its effect runs.
        val current: DayStage = day
        val target: DayStage = day
        assertEquals(back, touchesFor(day, DayStage.Main))
        // So the grid's rules decide the tap (L114): A reopens at once (L81), B opens once the back lands.
        assertEquals(CellTap.OPEN_NOW, cellTap(current, target, tenth))
        assertEquals(CellTap.AFTER_LANDING, cellTap(current, target, eighth))
    }

    @Test
    fun `an open, and a reopen in the back's tail, keep the leaving page spending every touch under the day`() {
        assertEquals(dayAsked, touchesFor(day, day))
        // Any other day still leaving spends it too: only the day asked for takes touches.
        assertEquals(StageTouch.SWALLOWS, stageTouch(DayStage.Day(eighth, DaySource.GRID), day))
    }

    @Test
    fun `the sheet's hand-off keeps the page, its scrim and its sheet spending every touch under the arriving day`() {
        val sheetDay = DayStage.Day(tenth, DaySource.SHEET)
        assertEquals(dayAsked, touchesFor(sheetDay, sheetDay))
    }

    /** A host the back seeks, as DayHost passes it on to its transition. */
    private class Seeker(override var currentState: DayStage) : StageSeeker {
        override var targetState: DayStage = currentState
        override var fraction = 0f
        override var gestureDay: OpenDayKey? = null

        override suspend fun seekTo(fraction: Float, stage: DayStage) {
            this.fraction = fraction
            targetState = stage
        }

        override suspend fun snapTo(stage: DayStage) {
            currentState = stage
            targetState = stage
            fraction = 0f
        }

        override suspend fun animateTo(stage: DayStage) {
            currentState = stage
            targetState = stage
            fraction = 0f
        }
    }

    private fun edge(progress: Float) =
        BackEventCompat(touchX = 0f, touchY = 400f, progress = progress, swipeEdge = BackEventCompat.EDGE_LEFT)

    @Test
    fun `a committed swipe hands the touches to the page at its commit, not while the finger drags`() {
        val seeker = Seeker(day)
        // The day's key, as CalendarScreen holds it: the commit closes it (closeDay).
        var to: DayStage = day
        val seen = mutableListOf<Touches>()
        runBlocking {
            followBack(
                seeker = seeker,
                day = day,
                progress = flow {
                    for (p in listOf(0.1f, 0.4f)) {
                        emit(edge(p))
                        // The host already heads for the page under the finger; the day is still the one asked for.
                        assertEquals(DayStage.Main, seeker.targetState)
                        seen += touchesFor(day, to)
                    }
                },
                follow = true,
                stillOpen = { to == day },
                onCommit = { to = DayStage.Main },
                onCancel = { fail("a committed swipe never comes back") },
            )
        }
        seen += touchesFor(day, to)
        assertEquals(listOf(dayAsked, dayAsked, back), seen)
    }

    @Test
    fun `a swipe that cancels never hands a touch to the page, so the day keeps them and the page spends them`() {
        val seeker = Seeker(day)
        var to: DayStage = day
        val seen = mutableListOf<Touches>()
        try {
            runBlocking {
                followBack(
                    seeker = seeker,
                    day = day,
                    progress = flow {
                        emit(edge(0.3f))
                        seen += touchesFor(day, to)
                        throw CancellationException("onBack cancelled")
                    },
                    follow = true,
                    stillOpen = { to == day },
                    onCommit = { to = DayStage.Main },
                    // The day comes back from where the finger left it; its key never closed.
                    onCancel = { seen += touchesFor(day, to) },
                )
            }
            fail("a cancelled back ends cancelled")
        } catch (expected: CancellationException) {
            // The handler's own job ends with the system's cancel.
        }
        seen += touchesFor(day, to)
        assertEquals(listOf(dayAsked, dayAsked, dayAsked), seen)
    }

    @Test
    fun `the days' layer shares each touch with the page's, the shield over the leaving day does not, and neither spends it`() {
        val layer = TouchThrough(shares = true)
        val shield = TouchThrough(shares = false)
        // sharePointerInputWithSiblings acts at the layout's level: the layer's lets the page's layer under it be hit too.
        assertTrue(layer.sharePointerInputWithSiblings())
        // The shield's keeps the leaving day's own controls, under it in the same stage, from being hit at all.
        assertFalse(shield.sharePointerInputWithSiblings())
        // A consumed change is the same change the page sees: neither may consume one, in any pass.
        for (node in listOf(layer, shield)) {
            val at = Offset(120f, 900f)
            val down = PointerInputChange(
                id = PointerId(0),
                uptimeMillis = 0L,
                position = at,
                pressed = true,
                previousUptimeMillis = 0L,
                previousPosition = at,
                previousPressed = false,
                isInitiallyConsumed = false,
            )
            for (pass in PointerEventPass.entries) node.onPointerEvent(PointerEvent(listOf(down)), pass, IntSize(1080, 2340))
            assertFalse(down.isConsumed)
        }
    }
}
