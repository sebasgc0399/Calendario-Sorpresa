package com.calendariosorpresas.app.calendar

import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The day as a destination in the calendar's window (abrir-dia; T5 unit C1):
 * which stage the host goes to, how it gets there, when the day covers the
 * page, and when a day has landed, so a move a later one overtook never does.
 */
class DayDestinationTest {

    private val tenth = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = false)
    private val eleventh = tenth.copy(dayId = "11")

    @Test
    fun `the day is the stage while its key is open, and the page once it closes`() {
        assertEquals(DayStage.Main, dayStageFor(null, DaySource.GRID))
        assertEquals(DayStage.Day(tenth, DaySource.GRID), dayStageFor(tenth, DaySource.GRID))
        assertEquals(DayStage.Day(tenth, DaySource.SHEET), dayStageFor(tenth, DaySource.SHEET))
        assertEquals(DayStage.Day(tenth, DaySource.RESTORED), dayStageFor(tenth, DaySource.RESTORED))
    }

    @Test
    fun `an open or a back animates, a restored day snaps, and without animations everything snaps`() {
        val grid = DayStage.Day(tenth, DaySource.GRID)
        val restored = DayStage.Day(tenth, DaySource.RESTORED)
        // Already there: nothing moves.
        assertEquals(DayMove.STAY, dayMove(DayStage.Main, DayStage.Main, DayStage.Main, animate = true))
        assertEquals(DayMove.STAY, dayMove(grid, grid, grid, animate = true))
        // Opening from the grid, coming back, and a back that overtakes the open.
        assertEquals(DayMove.ANIMATE, dayMove(DayStage.Main, DayStage.Main, grid, animate = true))
        assertEquals(DayMove.ANIMATE, dayMove(grid, grid, DayStage.Main, animate = true))
        assertEquals(DayMove.ANIMATE, dayMove(DayStage.Main, grid, DayStage.Main, animate = true))
        // A configuration change brings the day back with no flight.
        assertEquals(DayMove.SNAP, dayMove(DayStage.Main, DayStage.Main, restored, animate = true))
        // «Quitar animaciones»: cut both ways.
        assertEquals(DayMove.SNAP, dayMove(DayStage.Main, DayStage.Main, grid, animate = false))
        assertEquals(DayMove.SNAP, dayMove(grid, grid, DayStage.Main, animate = false))
    }

    @Test
    fun `the day covers the page from the open's first frame until the back has landed`() {
        val day = DayStage.Day(tenth, DaySource.GRID)
        assertFalse(dayCoversPage(current = DayStage.Main, target = DayStage.Main))
        // Opening, open, and closing: the pencil queue holds and the grid is hidden from TalkBack.
        assertTrue(dayCoversPage(current = DayStage.Main, target = day))
        assertTrue(dayCoversPage(current = day, target = day))
        assertTrue(dayCoversPage(current = day, target = DayStage.Main))
    }

    @Test
    fun `only the stage the host is going to takes touches`() {
        val day = DayStage.Day(tenth, DaySource.GRID)
        // Opening: the page that leaves takes no second tap; the day does.
        assertFalse(takesTouches(DayStage.Main, target = day))
        assertTrue(takesTouches(day, target = day))
        // Closing: the day that leaves takes no second tap on its arrow; the page does, so a day can reopen.
        assertFalse(takesTouches(day, target = DayStage.Main))
        assertTrue(takesTouches(DayStage.Main, target = DayStage.Main))
        // The same day, whatever it was opened from, is the same stage.
        assertTrue(takesTouches(DayStage.Day(tenth, DaySource.RESTORED), target = day))
        assertFalse(takesTouches(DayStage.Day(eleventh, DaySource.GRID), target = day))
    }

    /** A transition that moves only when the test lets it ([finish]), as a SeekableTransitionState would. */
    private class HeldMover : StageMover {
        override var currentState: DayStage = DayStage.Main
        override var targetState: DayStage = DayStage.Main
        val moves = mutableListOf<String>()
        private var running: CompletableDeferred<Unit>? = null

        override suspend fun snapTo(stage: DayStage) {
            moves += "snap"
            currentState = stage
            targetState = stage
        }

        override suspend fun animateTo(stage: DayStage) {
            moves += "animate"
            // As SeekableTransitionState: an interrupted move's target becomes the current state.
            if (targetState != currentState) currentState = targetState
            targetState = stage
            val done = CompletableDeferred<Unit>().also { running = it }
            done.await()
            currentState = stage
        }

        fun finish() {
            running?.complete(Unit)
        }
    }

    @Test
    fun `a day lands once its open has run, and the page never lands`() = runBlocking {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val day = DayStage.Day(tenth, DaySource.GRID)
        val open = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, day, animate = true) { landed += it } }
        // In flight: not landed yet, so a first open's CONFIRM waits for the landing (abrir-dia O6).
        assertEquals(emptyList<DayStage.Day>(), landed)
        mover.finish()
        open.join()
        assertEquals(listOf(day), landed)

        launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, DayStage.Main, animate = true) { landed += it } }
        mover.finish()
        yield()
        assertEquals(listOf(day), landed)
        assertEquals(listOf("animate", "animate"), mover.moves)
    }

    @Test
    fun `a back during the open's flight overtakes it, so the day never lands`() = runBlocking {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val day = DayStage.Day(tenth, DaySource.GRID)
        // The host's effect is keyed on the target: a new target cancels the move in flight.
        val open = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, day, animate = true) { landed += it } }
        open.cancel()
        val back = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, DayStage.Main, animate = true) { landed += it } }
        mover.finish()
        back.join()
        assertEquals(emptyList<DayStage.Day>(), landed)
        assertEquals(DayStage.Main, mover.currentState)
    }

    @Test
    fun `a day reopened during the back's tail lands, and only once`() = runBlocking {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val day = DayStage.Day(tenth, DaySource.GRID)
        launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, day, animate = true) { landed += it } }
        mover.finish()
        yield()
        val back = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, DayStage.Main, animate = true) { landed += it } }
        // The grid is coming back; a tap on the same day opens it again.
        back.cancel()
        val reopen = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, day, animate = true) { landed += it } }
        mover.finish()
        reopen.join()
        assertEquals(listOf(day, day), landed)
        assertEquals(day, mover.currentState)
    }

    /** The screen's animator scale at a hundredth: H6's 462 ms wait takes about 5. */
    private val quick = object : MotionDurationScale {
        override val scaleFactor = 0.01f
    }

    @Test
    fun `the sheet's day lands at R + 462 while its move still runs, and only once`() = runBlocking(quick) {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val day = DayStage.Day(tenth, DaySource.SHEET)
        val open = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, day, animate = true) { landed += it } }
        assertEquals(emptyList<DayStage.Day>(), landed)
        // H6: the flight's 0.1 % point, before H5's content has finished rising (R + 500).
        withTimeout(2_000) { while (landed.isEmpty()) delay(1) }
        assertEquals(DayStage.Main, mover.currentState)
        mover.finish()
        open.join()
        assertEquals(listOf(day), landed)
        assertEquals(listOf("animate"), mover.moves)
    }

    @Test
    fun `a back during the hand-off overtakes it, so the sheet's day never lands`() = runBlocking(quick) {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val open = launch(start = CoroutineStart.UNDISPATCHED) {
            driveStage(mover, DayStage.Day(tenth, DaySource.SHEET), animate = true) { landed += it }
        }
        open.cancel()
        open.join()
        // Well past the landing's scaled 5 ms.
        delay(50)
        assertEquals(emptyList<DayStage.Day>(), landed)
    }

    @Test
    fun `with «Quitar animaciones» the sheet's day snaps in and lands at once`() = runBlocking {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val day = DayStage.Day(tenth, DaySource.SHEET)
        driveStage(mover, day, animate = false) { landed += it }
        assertEquals(listOf(day), landed)
        assertEquals(listOf("snap"), mover.moves)
    }

    @Test
    fun `a day opened from the grid still lands only once its move has run, at any animator scale`() = runBlocking(quick) {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val day = DayStage.Day(tenth, DaySource.GRID)
        val open = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, day, animate = true) { landed += it } }
        delay(50)
        assertEquals(emptyList<DayStage.Day>(), landed)
        mover.finish()
        open.join()
        assertEquals(listOf(day), landed)
    }

    @Test
    fun `a restored day lands at once, with no animation`() = runBlocking {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val restored = DayStage.Day(tenth, DaySource.RESTORED)
        driveStage(mover, restored, animate = true) { landed += it }
        assertEquals(listOf(restored), landed)
        assertEquals(listOf("snap"), mover.moves)
        // Composed again on the same day (the album closed, say): it stays, and says it has landed.
        driveStage(mover, restored, animate = true) { landed += it }
        assertEquals(listOf(restored, restored), landed)
        assertEquals(listOf("snap"), mover.moves)
    }

    @Test
    fun `a seek that interrupts the hand-off's move never lets the sheet's day land`() = runBlocking(quick) {
        // The verifier's probe (L116): a back gesture's seekTo cancels the running animateTo.
        val landed = mutableListOf<DayStage.Day>()
        val mover = object : StageMover {
            override var currentState: DayStage = DayStage.Main
            override var targetState: DayStage = DayStage.Main
            override suspend fun snapTo(stage: DayStage) {}
            override suspend fun animateTo(stage: DayStage) {
                delay(1)
                throw CancellationException("seek")
            }
        }
        val move = runCatching { driveStage(mover, DayStage.Day(tenth, DaySource.SHEET), true) { landed += it } }
        assertTrue(move.exceptionOrNull() is CancellationException)
        delay(50)
        assertTrue(landed.isEmpty())
    }

    @Test
    fun `at rest a tap opens at once, and while a day goes home only that day does`() {
        val a = DayStage.Day(tenth, DaySource.GRID)
        // The page at rest (abrir-dia O2).
        assertEquals(CellTap.OPEN_NOW, cellTap(DayStage.Main, DayStage.Main, tapped = eleventh))
        // A's back (abrir-dia, "A tap on another day while the back lands"): A reopens at once, B waits.
        assertEquals(CellTap.OPEN_NOW, cellTap(a, DayStage.Main, tapped = tenth))
        assertEquals(CellTap.AFTER_LANDING, cellTap(a, DayStage.Main, tapped = eleventh))
        // The back's first frame, before its move has started: the same.
        assertEquals(CellTap.OPEN_NOW, cellTap(a, a, tapped = tenth))
        assertEquals(CellTap.AFTER_LANDING, cellTap(a, a, tapped = eleventh))
        // A back that overtook A's open in flight: A's number is still going home.
        assertEquals(CellTap.OPEN_NOW, cellTap(DayStage.Main, a, tapped = tenth))
        assertEquals(CellTap.AFTER_LANDING, cellTap(DayStage.Main, a, tapped = eleventh))
        // Whatever A was opened from: the sheet's day going home reopens from its cell too.
        assertEquals(CellTap.OPEN_NOW, cellTap(DayStage.Day(tenth, DaySource.SHEET), DayStage.Main, tapped = tenth))
    }

    @Test
    fun `a waiting open is released only once the page is at rest`() {
        val a = DayStage.Day(tenth, DaySource.GRID)
        assertEquals(eleventh, releasedOpen(eleventh, DayStage.Main, DayStage.Main))
        assertNull(releasedOpen(eleventh, a, DayStage.Main))
        assertNull(releasedOpen(eleventh, DayStage.Main, a))
        assertNull(releasedOpen(eleventh, a, a))
        assertNull(releasedOpen(null, DayStage.Main, DayStage.Main))
    }

    @Test
    fun `one tap waits, the latest wins, and a tap on the day going home or a clear empties it`() {
        val a = DayStage.Day(tenth, DaySource.GRID)
        val twelfth = tenth.copy(dayId = "12")
        val queue = QueuedOpen()
        // At rest: it opens now and nothing waits.
        assertEquals(eleventh, queue.tap(DayStage.Main, DayStage.Main, eleventh))
        assertNull(queue.day)
        // During A's back: B waits, then C replaces it.
        assertNull(queue.tap(a, DayStage.Main, eleventh))
        assertEquals(eleventh, queue.day)
        assertNull(queue.tap(a, DayStage.Main, twelfth))
        assertEquals(twelfth, queue.day)
        // Not released in flight.
        assertNull(queue.release(a, DayStage.Main))
        assertEquals(twelfth, queue.day)
        // A tap on A reopens it at once and clears the wait.
        assertEquals(tenth, queue.tap(a, DayStage.Main, tenth))
        assertNull(queue.day)
        // A back, a cancelled tap, a locked or blocked day: cleared.
        assertNull(queue.tap(a, DayStage.Main, eleventh))
        queue.clear()
        assertNull(queue.day)
        assertNull(queue.release(DayStage.Main, DayStage.Main))
        // Released once, at rest.
        assertNull(queue.tap(a, DayStage.Main, eleventh))
        assertEquals(eleventh, queue.release(DayStage.Main, DayStage.Main))
        assertNull(queue.day)
        assertNull(queue.release(DayStage.Main, DayStage.Main))
    }

    @Test
    fun `a day tapped during the back starts its open from the page only after the back has landed`() = runBlocking {
        val mover = HeldMover()
        val landed = mutableListOf<DayStage.Day>()
        val a = DayStage.Day(tenth, DaySource.GRID)
        launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, a, animate = true) { landed += it } }
        mover.finish()
        yield()
        val queue = QueuedOpen()
        val back = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, DayStage.Main, animate = true) { landed += it } }
        // A goes home; the page's cell of B takes a tap, which waits.
        assertNull(queue.tap(mover.currentState, mover.targetState, eleventh))
        assertNull(queue.release(mover.currentState, mover.targetState))
        assertTrue(back.isActive)
        mover.finish()
        back.join()
        // The back has landed: A's number is home, and B's open starts from the page at rest.
        assertEquals(DayStage.Main, mover.currentState)
        val opened = queue.release(mover.currentState, mover.targetState)
        assertEquals(eleventh, opened)
        val b = DayStage.Day(eleventh, DaySource.GRID)
        val open = launch(start = CoroutineStart.UNDISPATCHED) { driveStage(mover, b, animate = true) { landed += it } }
        assertEquals(DayStage.Main, mover.currentState)
        assertEquals(b, mover.targetState)
        mover.finish()
        open.join()
        assertEquals(listOf(a, b), landed)
        assertEquals(listOf("animate", "animate", "animate"), mover.moves)
    }
}
