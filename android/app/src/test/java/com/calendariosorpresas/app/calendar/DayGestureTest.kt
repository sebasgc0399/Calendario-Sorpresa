package com.calendariosorpresas.app.calendar

import androidx.activity.BackEventCompat
import androidx.compose.runtime.MonotonicFrameClock
import com.calendariosorpresas.app.ui.almanac.DayPath
import com.calendariosorpresas.app.ui.almanac.GestureBack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The predictive back, day → grid (abrir-dia §2; T5 unit C2): the finger
 * seeks the host toward the page, the lift commits or cancels, and a back that
 * is not an edge swipe keeps the arrow's path (§3).
 */
class DayGestureTest {

    private val tenth = OpenDayKey(calendarId = "christmas-2026", dayId = "10", isBuilder = false)
    private val eleventh = tenth.copy(dayId = "11")
    private val day = DayStage.Day(tenth, DaySource.GRID)

    private fun edge(progress: Float, swipeEdge: Int = BackEventCompat.EDGE_LEFT) =
        BackEventCompat(touchX = 0f, touchY = 400f, progress = progress, swipeEdge = swipeEdge)

    /** A host that records what the back asks of it, as [DayHost] would pass it on to its transition. */
    private class RecordingSeeker(override var currentState: DayStage, override var targetState: DayStage = currentState) : StageSeeker {
        override var fraction = 0f
        override var gestureDay: OpenDayKey? = null
        val seeks = mutableListOf<Pair<Float, DayStage>>()
        val moves = mutableListOf<String>()

        override suspend fun seekTo(fraction: Float, stage: DayStage) {
            seeks += fraction to stage
            this.fraction = fraction
            targetState = stage
        }

        override suspend fun snapTo(stage: DayStage) {
            moves += "snap"
            currentState = stage
            targetState = stage
            fraction = 0f
        }

        override suspend fun animateTo(stage: DayStage) {
            moves += "animate"
            currentState = stage
            targetState = stage
            fraction = 0f
        }
    }

    /** What one back did: how many times it closed the day, and the fractions it came back from. */
    private class Outcome {
        var commits = 0
        val cancels = mutableListOf<Float>()
    }

    private fun follow(
        seeker: RecordingSeeker,
        progress: Flow<BackEventCompat>,
        animate: Boolean = true,
        open: Boolean = true,
    ): Outcome {
        val outcome = Outcome()
        runBlocking {
            followBack(
                seeker = seeker,
                day = day,
                progress = progress,
                follow = animate,
                stillOpen = { open },
                onCommit = { outcome.commits++ },
                onCancel = { outcome.cancels += it },
            )
        }
        return outcome
    }

    /** The system cancels the gesture at the lift after [events]: the progress flow ends with a cancellation. */
    private fun cancelledAfter(vararg events: BackEventCompat): Flow<BackEventCompat> = flow {
        events.forEach { emit(it) }
        throw CancellationException("onBack cancelled")
    }

    private fun followCancelled(seeker: RecordingSeeker, progress: Flow<BackEventCompat>, animate: Boolean = true): Outcome {
        val outcome = Outcome()
        try {
            runBlocking {
                followBack(seeker, day, progress, animate, { true }, { outcome.commits++ }, { outcome.cancels += it })
            }
            fail("a cancelled back ends cancelled")
        } catch (expected: CancellationException) {
            // The handler's own job ends with the system's cancel.
        }
        return outcome
    }

    @Test
    fun `the finger seeks the day toward the page, and the lift commits it once`() {
        // B0: seekTo(p), the finger is the curve; B5: the system commits at the lift.
        val seeker = RecordingSeeker(day)
        val outcome = follow(seeker, flowOf(edge(0.1f), edge(0.3f), edge(0.6f)))
        assertEquals(listOf(0.1f to DayStage.Main, 0.3f to DayStage.Main, 0.6f to DayStage.Main), seeker.seeks)
        // It stays the gesture's back until the page lands, so the commit keeps the gesture's timings.
        assertEquals(tenth, seeker.gestureDay)
        assertEquals(1, outcome.commits)
        assertEquals(emptyList<Float>(), outcome.cancels)
        // The commit itself is driveStage's move (the day's key closes): the back moves nothing more.
        assertEquals(emptyList<String>(), seeker.moves)
    }

    @Test
    fun `a 3-button or keyboard back has no progress, so it closes once on the arrow's path`() {
        val seeker = RecordingSeeker(day)
        val outcome = follow(seeker, emptyFlow())
        assertEquals(emptyList<Pair<Float, DayStage>>(), seeker.seeks)
        assertNull(seeker.gestureDay)
        assertEquals(1, outcome.commits)
    }

    @Test
    fun `a back that is not an edge swipe keeps the arrow's path, as the album's does`() {
        // Android 16's long press on the 3-button back sends progress with no edge (BackEventCompat.EDGE_NONE).
        val seeker = RecordingSeeker(day)
        val outcome = follow(seeker, flowOf(edge(0.2f, BackEventCompat.EDGE_NONE), edge(0.5f, BackEventCompat.EDGE_NONE)))
        assertEquals(emptyList<Pair<Float, DayStage>>(), seeker.seeks)
        assertNull(seeker.gestureDay)
        assertEquals(1, outcome.commits)
        // Either edge is a gesture.
        val right = RecordingSeeker(day)
        follow(right, flowOf(edge(0.2f, BackEventCompat.EDGE_RIGHT)))
        assertEquals(listOf(0.2f to DayStage.Main), right.seeks)
    }

    @Test
    fun `a cancelled gesture never closes the day, and comes back from where the finger left it`() {
        // B5x: the cancel at p 0.3 goes back from 0.3.
        val seeker = RecordingSeeker(day)
        val outcome = followCancelled(seeker, cancelledAfter(edge(0.1f), edge(0.3f)))
        assertEquals(0, outcome.commits)
        assertEquals(listOf(0.3f), outcome.cancels)
    }

    @Test
    fun `a back cancelled before any edge progress moves nothing`() {
        val seeker = RecordingSeeker(day)
        val outcome = followCancelled(seeker, cancelledAfter())
        assertEquals(0, outcome.commits)
        assertEquals(emptyList<Float>(), outcome.cancels)
        assertEquals(emptyList<Pair<Float, DayStage>>(), seeker.seeks)
    }

    /** The day partway home, where a cancel's way back stood when a new back stopped it. */
    private fun partway() = RecordingSeeker(currentState = day, targetState = DayStage.Main).apply {
        fraction = 0.2f
        gestureDay = tenth
    }

    @Test
    fun `a back cancelled while the day is partway home brings it back, edge progress or not`() {
        // The verifier's A1: a back during a cancel's way back stops it; an EDGE_NONE long press, or a swipe cancelled
        // before its first progress, then left the day half-receded until the next back.
        listOf(cancelledAfter(edge(0.3f, BackEventCompat.EDGE_NONE)), cancelledAfter()).forEach { progress ->
            val seeker = partway()
            val outcome = followCancelled(seeker, progress)
            assertEquals(listOf(0.2f), outcome.cancels)
            assertEquals(0, outcome.commits)
            assertEquals(emptyList<Pair<Float, DayStage>>(), seeker.seeks)
            // Still the gesture's day until it is back at rest: its corners, edge and flight keys stay.
            assertEquals(tenth, seeker.gestureDay)
        }
    }

    @Test
    fun `a back with no edge progress that commits from partway home finishes as the gesture it continues`() {
        val seeker = partway()
        val outcome = follow(seeker, emptyFlow())
        assertEquals(1, outcome.commits)
        assertEquals(tenth, seeker.gestureDay)
    }

    @Test
    fun `a back cancelled during the open's flight leaves the open alone`() {
        // The host heads for the day: no back moved it toward the page, so there is nothing to bring back.
        val seeker = RecordingSeeker(currentState = DayStage.Main, targetState = day).apply { fraction = 0.4f }
        val outcome = followCancelled(seeker, cancelledAfter(edge(0.3f, BackEventCompat.EDGE_NONE)))
        assertEquals(emptyList<Float>(), outcome.cancels)
        assertEquals(emptyList<Pair<Float, DayStage>>(), seeker.seeks)
        assertNull(seeker.gestureDay)
    }

    @Test
    fun `without animations the day stays still under the finger, the lift cuts and a cancel moves nothing`() {
        // abrir-dia, "Quitar animaciones": a seek is not an animation, so there is none.
        val committed = RecordingSeeker(day)
        val cut = follow(committed, flowOf(edge(0.3f), edge(0.6f)), animate = false)
        assertEquals(emptyList<Pair<Float, DayStage>>(), committed.seeks)
        assertNull(committed.gestureDay)
        assertEquals(1, cut.commits)

        val cancelled = RecordingSeeker(day)
        val still = followCancelled(cancelled, cancelledAfter(edge(0.3f)), animate = false)
        assertEquals(emptyList<Pair<Float, DayStage>>(), cancelled.seeks)
        assertEquals(0, still.commits)
        assertEquals(emptyList<Float>(), still.cancels)
    }

    @Test
    fun `a day another back already closed is not closed again, nor sought`() {
        // closeDay and the fill reading run once per real close.
        val seeker = RecordingSeeker(day)
        val outcome = follow(seeker, flowOf(edge(0.3f)), open = false)
        assertEquals(0, outcome.commits)
        assertEquals(emptyList<Pair<Float, DayStage>>(), seeker.seeks)
    }

    @Test
    fun `the gesture's back recedes the day over the still page, and its number takes the gesture's arc`() {
        // B1 scale to 0.7 on STD, B3 the fade at tau 450, B4 the page with no enter, B2 the landing arc.
        assertEquals(
            StageMotion(
                enter = null,
                exit = GestureBack.dayExit,
                riseDp = 0f,
                path = DayPath.GESTURE,
                recede = GestureBack.recede,
                recedeScale = GestureBack.DAY_SCALE,
            ),
            stageMotion(DayStage.Main, gesture = true),
        )
        // The arrow, the 3-button and the keyboard back keep section 3.
        assertEquals(DayPath.ARROW, stageMotion(DayStage.Main, gesture = false).path)
        assertNull(stageMotion(DayStage.Main).recede)
        // A gesture only goes back: an open or a reopen in the back's tail is the open.
        assertEquals(stageMotion(day), stageMotion(day, gesture = true))
    }

    @Test
    fun `a gesture flies the number home from the drag's first frame, wherever the day was opened from`() {
        val sheet = DayStage.Day(tenth, DaySource.SHEET)
        val restored = DayStage.Day(tenth, DaySource.RESTORED)
        listOf(day, sheet, restored).forEach { open ->
            // While the finger drags, the day's key is still open, but the host heads for the page.
            assertEquals(DayStage.Main, backHeading(to = open, gestureDay = tenth))
            assertEquals(tenth, cellFlightDay(target = backHeading(open, tenth), current = open))
        }
        // No gesture: as C1 had it (a day from the sheet or restored gives its cell no key on the way in).
        assertEquals(sheet, backHeading(to = sheet, gestureDay = null))
        assertNull(cellFlightDay(target = backHeading(sheet, null), current = sheet))
        // The page once the lift committed, and another day reopened in the back's tail (L85's A1) keeps its own key.
        assertEquals(DayStage.Main, backHeading(to = DayStage.Main, gestureDay = tenth))
        val other = DayStage.Day(eleventh, DaySource.GRID)
        assertEquals(other, backHeading(to = other, gestureDay = tenth))
        // The sheet's pad still holds the keys while it is up with that day.
        assertNull(cellFlightDay(target = backHeading(sheet, tenth), current = sheet, sheetDay = tenth))
    }

    /** Frames 16 ms apart, as a 60 Hz display gives them. */
    private class StepClock : MonotonicFrameClock {
        var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            yield()
            nanos += 16_000_000L
            return onFrame(nanos)
        }
    }

    @Test
    fun `a cancelled gesture seeks back to the day on FastOutSlowIn in p x 750, then the day is at rest and lands`() {
        val seeker = RecordingSeeker(currentState = day, targetState = DayStage.Main).apply {
            fraction = 0.3f
            gestureDay = tenth
        }
        val landed = mutableListOf<DayStage.Day>()
        val clock = StepClock()
        runBlocking(clock) { comeBack(seeker, day, from = 0.3f) { landed += it } }
        val fractions = seeker.seeks.map { it.first }
        assertTrue("every seek heads for the page's side of the transition", seeker.seeks.all { it.second == DayStage.Main })
        assertTrue(fractions.first() <= 0.3f)
        assertTrue("it only goes back: $fractions", fractions.zipWithNext().all { (a, b) -> b <= a })
        assertEquals(0f, fractions.last())
        // p 0.3 is back in 225 ms (SPEC.md:193, 202).
        assertTrue(clock.nanos >= 225_000_000L)
        assertTrue(clock.nanos < 225_000_000L + 3 * 16_000_000L)
        // Then the day snaps to rest, no longer a gesture, and lands as a day at rest does (driveStage).
        assertEquals(listOf("snap"), seeker.moves)
        assertEquals(day, seeker.currentState)
        assertEquals(day, seeker.targetState)
        assertNull(seeker.gestureDay)
        assertEquals(listOf(day), landed)
    }
}
