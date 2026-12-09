package com.calendariosorpresas.app.surprises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/**
 * The audio day's cassette (board Abrir-Audio; motion index, "The cassette
 * reels"): the clock under the slider, and the reels as pure functions of the
 * playback position, so pausing stops them and seeking jumps them.
 */
class CassetteTest {
    private val sixForty = 400_000L

    @Test
    fun theClockReadsMinutesAndSeconds() {
        // The board's «0:42» and «6:40».
        assertEquals("0:42", playerTime(42_000))
        assertEquals("6:40", playerTime(sixForty))
        // A second not yet complete does not count.
        assertEquals("0:59", playerTime(59_999))
        assertEquals("15:00", playerTime(900_000))
        // An unknown or negative time (Media3's TIME_UNSET is negative) reads as zero.
        assertEquals("0:00", playerTime(-9_223_372_036_854_775_807L))
        assertEquals("0:00", playerTime(0))
    }

    @Test
    fun theSliderSaysWhereThePlaybackIs() {
        // The board's aria-valuetext.
        assertEquals("0:42 de 6:40", playerPositionText(42_000, sixForty))
        // Before the file says how long it is, only the position.
        assertEquals("0:00", playerPositionText(0, -1))
    }

    @Test
    fun theFractionPlayedStaysBetweenZeroAndOne() {
        assertEquals(0.105f, playbackFraction(42_000, sixForty), 1e-6f)
        assertEquals(0f, playbackFraction(42_000, 0))
        assertEquals(0f, playbackFraction(42_000, -9_223_372_036_854_775_807L))
        assertEquals(0f, playbackFraction(-5, sixForty))
        assertEquals(1f, playbackFraction(sixForty + 300, sixForty))
    }

    @Test
    fun theTapeMovesFromTheLeftReelToTheRightKeepingItsArea() {
        // At the start the left reel holds all the tape and the right one is a bare 13 dp hub.
        assertEquals(23.24f, supplyRadius(0f), 0.01f)
        assertEquals(REEL_HUB_DP, takeUpRadius(0f), 1e-4f)
        // The board's frame at 0:42 of 6:40: left 22.4 dp, right 14.4 dp.
        val p = playbackFraction(42_000, sixForty)
        assertEquals(22.4f, supplyRadius(p), 0.05f)
        assertEquals(14.4f, takeUpRadius(p), 0.05f)
        // At the end they have swapped.
        assertEquals(REEL_HUB_DP, supplyRadius(1f), 1e-4f)
        assertEquals(23.24f, takeUpRadius(1f), 0.01f)
        // The tape's area is the same at every point.
        for (step in 0..10) {
            val at = step / 10f
            val area = supplyRadius(at) * supplyRadius(at) + takeUpRadius(at) * takeUpRadius(at)
            assertEquals(2 * 169f + 371f, area, 0.01f)
        }
    }

    @Test
    fun theSpokesTurnClockwiseAndTheFullerReelTurnsSlower() {
        val seconds = 400.0
        assertEquals(0.0, takeUpTurn(0f, seconds), 1e-9)
        assertEquals(0.0, supplyTurn(0f, seconds), 1e-9)
        // One second in: the bare hub turns at 40 / 13 rad/s, about half a turn.
        val oneSecond = 1f / 400f
        assertEquals(40.0 / 13.0, takeUpTurn(oneSecond, seconds), 0.01)
        assertTrue(takeUpTurn(oneSecond, seconds) > supplyTurn(oneSecond, seconds))
        assertTrue(supplyTurn(oneSecond, seconds) > 0.0)
        // Later in the tape both keep turning the same way.
        var lastTakeUp = 0.0
        var lastSupply = 0.0
        for (step in 1..20) {
            val at = step / 20f
            assertTrue(takeUpTurn(at, seconds) > lastTakeUp)
            assertTrue(supplyTurn(at, seconds) > lastSupply)
            lastTakeUp = takeUpTurn(at, seconds)
            lastSupply = supplyTurn(at, seconds)
        }
    }

    @Test
    fun theReelsFollowThePositionSoAPauseHoldsThemAndASeekJumpsThem() {
        val paused = reelPose(42_000, sixForty, spin = true)
        // Paused: the position does not move, and neither do the reels.
        assertEquals(paused, reelPose(42_000, sixForty, spin = true))
        // A seek lands where a straight play would have.
        val expected = (takeUpTurn(playbackFraction(200_000, sixForty), 400.0) * 180 / PI % 360).toFloat()
        assertEquals(expected, reelPose(200_000, sixForty, spin = true).takeUpDegrees, 0.01f)
        assertEquals(supplyRadius(0.5f), reelPose(200_000, sixForty, spin = true).supplyRadius, 1e-4f)
    }

    @Test
    fun withAnimationsOffTheSpokesHoldStillButThePacksShowTheProgress() {
        for (position in listOf(0L, 42_000L, 200_000L, sixForty)) {
            val still = reelPose(position, sixForty, spin = false)
            assertEquals(0f, still.supplyDegrees)
            assertEquals(0f, still.takeUpDegrees)
            assertEquals(reelPose(position, sixForty, spin = true).takeUpRadius, still.takeUpRadius)
            assertEquals(reelPose(position, sixForty, spin = true).supplyRadius, still.supplyRadius)
        }
    }

    @Test
    fun nothingTurnsBeforeTheFileSaysHowLongItIs() {
        val unknown = reelPose(5_000, -9_223_372_036_854_775_807L, spin = true)
        assertEquals(ReelPose(supplyRadius(0f), REEL_HUB_DP, 0f, 0f), unknown)
    }
}
