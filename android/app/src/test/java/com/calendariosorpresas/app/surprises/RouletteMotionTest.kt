package com.calendariosorpresas.app.surprises

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RouletteMotionTest {

    @Test
    fun `the preview's release lands as in the spec's worked example`() {
        val landing = solveLanding(phiRel = 77f, omega = 900f, target = 4, jitter = 9f)

        assertNotNull(landing)
        landing!!
        assertEquals(1086f, landing.distance, 0.01f)
        assertEquals(3620, landing.durationMs)
        assertEquals(3f, landing.k, 0.001f)
        assertEquals(1161f, 77f + landing.rest, 0.01f)
        assertEquals(4, segmentAt(77f + landing.rest))
    }

    @Test
    fun `a candidate whose duration clamps to a start faster than the finger is rejected`() {
        // delta = 50: the 770 deg candidate is nearer D_nat (945) than 1130, but its
        // 2600 ms floor gives k = 3.03, so the wheel would start slower than the finger.
        val landing = solveLanding(phiRel = 280f, omega = 900f, target = 0, jitter = 0f)!!

        assertEquals(1132f, landing.distance, 0.01f)
        assertEquals(3773, landing.durationMs)
        assertTrue(landing.k in 2f..3f)
    }

    @Test
    fun `a counterclockwise release lands on its target turning the other way`() {
        val landing = solveLanding(phiRel = -77f, omega = -900f, target = 2, jitter = -5f)!!

        assertTrue(landing.distance < 0f)
        assertEquals(2, segmentAt(-77f + landing.rest))
    }

    @Test
    fun `every release from 420 to 2160 deg per s lands on its target within the spec's bounds`() {
        val speeds = (420..2160 step 7).map { it.toFloat() } + 2160f
        for (w in speeds) for (dir in listOf(1f, -1f)) for (target in 0..5) {
            for (jitter in listOf(-21f, -14f, -7f, 0f, 7f, 14f, 21f)) for (phi in listOf(0f, 77f, -130f, 3601f)) {
                val case = "w=$w dir=$dir target=$target jitter=$jitter phi=$phi"
                val landing = solveLanding(phi, dir * w, target, jitter)
                assertNotNull(case, landing)
                landing!!
                assertTrue(case, landing.k in 2f..3f)
                assertTrue(case, landing.durationMs in 2600..5200)
                assertTrue(case, abs(landing.rest) >= 720f)
                assertEquals(case, target, segmentAt(phi + landing.rest))
                // It leaves at the finger's speed: start slope k times D_tot over T.
                assertEquals(case, w, landing.k * abs(landing.distance) / landing.durationMs * 1000f, w * 0.01f)
                // It stops at least 9 deg from a peg, and the 2 deg overshoot does not reach one.
                val intoSegment = floorMod(phi + landing.rest, SEGMENT_DEG)
                assertTrue(case, intoSegment in 8.99f..51.01f)
            }
        }
    }

    @Test
    fun `below 420 deg per s no landing is solved and the kick runs first`() {
        assertNull(solveLanding(0f, 419f, 0, 0f))
        assertNotNull(weakReleaseKick(419f))
        assertNull(weakReleaseKick(420f))
    }

    @Test
    fun `a release at rest kicks 162 deg and ends at 1080 deg per s`() {
        val kick = weakReleaseKick(0f)!!

        assertEquals(162f, kick.distance, 0.001f)
        assertEquals(0f, startSpeed(kick), 0.5f)
        // A numeric slope in Float: 2 deg/s of rounding.
        assertEquals(1080f, endSpeed(kick), 2f)
    }

    @Test
    fun `a weak release kicks from the finger's speed up to 1080 deg per s`() {
        val kick = weakReleaseKick(-300f)!!

        assertEquals(207f, kick.distance, 0.001f)
        assertEquals(300f, startSpeed(kick), 0.5f)
        assertEquals(1080f, endSpeed(kick), 2f)
    }

    @Test
    fun `a release keeps its own direction, or the drag's last one at rest, else clockwise`() {
        assertEquals(-1f, releaseDirection(-500f, lastDir = 1f))
        assertEquals(-1f, releaseDirection(0f, lastDir = -1f))
        assertEquals(1f, releaseDirection(0f, lastDir = 1f))
    }

    @Test
    fun `a speed too small to read keeps the drag's last direction`() {
        assertEquals(1f, releaseDirection(-2f, lastDir = 1f))
        assertEquals(-1f, releaseDirection(3f, lastDir = -1f))
        assertEquals(1f, releaseDirection(15f, lastDir = -1f))
    }

    @Test
    fun `a finger held still before lifting releases at rest`() {
        // The tracker only samples moves, so after a hold it still reports the last moving speed.
        assertEquals(0f, releaseOmega(tracked = 900f, lastMoveMs = 1_000L, liftMs = 1_100L))
        assertEquals(900f, releaseOmega(tracked = 900f, lastMoveMs = 1_000L, liftMs = 1_030L))
        assertEquals(-640f, releaseOmega(tracked = -640f, lastMoveMs = 1_000L, liftMs = 1_000L))
    }

    @Test
    fun `an unreadable release speed counts as a release at rest`() {
        assertEquals(-1f, releaseDirection(Float.NaN, lastDir = -1f))
        assertNull(solveLanding(0f, Float.NaN, 0, 0f))
        assertEquals(162f, weakReleaseKick(Float.NaN)!!.distance, 0.001f)
    }

    @Test
    fun `the landing curve leaves at slope k, stops flat on its target and never turns back`() {
        for (k in listOf(2f, 2.5f, 3f)) {
            val h = 1e-3f
            assertEquals(0f, landingCurve(k, 0f), 1e-6f)
            assertEquals(1f, landingCurve(k, 1f), 1e-6f)
            assertEquals(k, landingCurve(k, h) / h, 0.01f)
            assertEquals(0f, (1f - landingCurve(k, 1f - h)) / h, 0.01f)
            var last = 0f
            for (step in 1..100) {
                val value = landingCurve(k, step / 100f)
                assertTrue("k=$k step=$step", value >= last)
                last = value
            }
        }
    }

    @Test
    fun `the segment under the pointer follows the wheel's angle`() {
        // At rest the board shows «Mensaje» under the pointer.
        assertEquals(0, segmentAt(REST_PHI))
        assertEquals(4, segmentAt(1161f))
        assertEquals(5, segmentAt(0.5f))
        assertEquals(0, segmentAt(-59.5f))
        assertEquals(1, segmentAt(-60.5f))
        assertEquals(SurpriseType.MESSAGE, SurpriseType.entries[segmentAt(REST_PHI)])
    }

    @Test
    fun `a crossing is a change of pitch`() {
        assertEquals(0, pitchOf(59.9f))
        assertEquals(1, pitchOf(60f))
        assertEquals(-1, pitchOf(-0.1f))
    }

    @Test
    fun `a crossing names the peg on the boundary it crossed, either way`() {
        // Clockwise from pitch 2 into 3 crosses the boundary at 180 deg; back from 3 into 2, the same one.
        assertEquals(3, crossedPeg(from = 2, to = 3))
        assertEquals(3, crossedPeg(from = 3, to = 2))
        assertEquals(0, crossedPeg(from = -1, to = 0))
        assertEquals(0, crossedPeg(from = 0, to = -1))
    }

    @Test
    fun `a dropped frame that skips two pegs names the last one crossed`() {
        assertEquals(4, crossedPeg(from = 2, to = 4))
        assertEquals(3, crossedPeg(from = 4, to = 2))
    }

    @Test
    fun `the pointer is pushed over the last 15 percent of each pitch`() {
        assertEquals(0f, flapperRotation(phi = 30f, dir = 1f, release = 0f), 1e-4f)
        assertEquals(0f, flapperRotation(phi = 51f, dir = 1f, release = 0f), 1e-4f)
        assertEquals(-4f, flapperRotation(phi = 55.5f, dir = 1f, release = 0f), 1e-3f)
        assertEquals(-16f, flapperRotation(phi = 59.999f, dir = 1f, release = 0f), 0.01f)
        // Counterclockwise mirrors it.
        assertEquals(4f, flapperRotation(phi = 4.5f, dir = -1f, release = 0f), 1e-3f)
        // After a crossing the release spring holds it until the next push is larger.
        assertEquals(-10f, flapperRotation(phi = 30f, dir = 1f, release = 10f), 1e-4f)
        assertEquals(0.5f, flapperRotation(phi = 30f, dir = 1f, release = -0.5f), 1e-4f)
    }

    @Test
    fun `angles around the centre start at 12 o'clock and turn clockwise`() {
        assertEquals(0f, angleOf(0f, -1f), 1e-4f)
        assertEquals(90f, angleOf(1f, 0f), 1e-4f)
        assertEquals(180f, abs(angleOf(0f, 1f)), 1e-4f)
        assertEquals(-90f, angleOf(-1f, 0f), 1e-4f)
        assertEquals(-10f, wrapDegrees(350f), 1e-4f)
        assertEquals(170f, wrapDegrees(-190f), 1e-4f)
    }

    @Test
    fun `the winner leaves its slot on the wheel and turns upright`() {
        assertOffset(Offset(0f, -10f), polar(0f, 10f))
        assertOffset(Offset(10f, 0f), polar(90f, 10f))
        assertEquals(360f, nearestUpright(339f))
        assertEquals(0f, nearestUpright(21f))
    }

    @Test
    fun `the dashed box fades out over the flight's last 60 ms`() {
        assertEquals(1f, dashedBoxAlpha(0f), 1e-4f)
        assertEquals(1f, dashedBoxAlpha(360f / 420f), 1e-4f)
        assertEquals(0.5f, dashedBoxAlpha(390f / 420f), 1e-4f)
        assertEquals(0f, dashedBoxAlpha(1f), 1e-4f)
    }

    private fun startSpeed(kick: Kick): Float {
        val h = 1e-4f
        return kickCurve(kick.startSlope, h) / h * kick.distance / (KICK_MS / 1000f)
    }

    private fun endSpeed(kick: Kick): Float {
        val h = 1e-4f
        return (1f - kickCurve(kick.startSlope, 1f - h)) / h * kick.distance / (KICK_MS / 1000f)
    }

    private fun assertOffset(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, 1e-4f)
        assertEquals(expected.y, actual.y, 1e-4f)
    }
}
