package com.calendariosorpresas.app.ui.almanac

import android.view.HapticFeedbackConstants.CLOCK_TICK
import android.view.HapticFeedbackConstants.CONFIRM
import android.view.HapticFeedbackConstants.CONTEXT_CLICK
import android.view.HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
import android.view.HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
import android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
import android.view.HapticFeedbackConstants.SEGMENT_TICK
import android.view.HapticFeedbackConstants.VIRTUAL_KEY
import android.view.HapticFeedbackConstants.VIRTUAL_KEY_RELEASE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HapticsTest {

    @Test
    fun `a press is the virtual key on every level`() {
        assertEquals(VIRTUAL_KEY, hapticConstant(Haptic.PRESS, 26))
        assertEquals(VIRTUAL_KEY, hapticConstant(Haptic.PRESS, 36))
    }

    @Test
    fun `a release is nothing on API 26 and the key release from 27`() {
        assertNull(hapticConstant(Haptic.RELEASE, 26))
        assertEquals(VIRTUAL_KEY_RELEASE, hapticConstant(Haptic.RELEASE, 27))
    }

    @Test
    fun `a confirm falls back to the virtual key below API 30`() {
        assertEquals(VIRTUAL_KEY, hapticConstant(Haptic.CONFIRM, 29))
        assertEquals(CONFIRM, hapticConstant(Haptic.CONFIRM, 30))
    }

    @Test
    fun `the drag threshold falls back to a context click and a clock tick below API 34`() {
        assertEquals(CONTEXT_CLICK, hapticConstant(Haptic.THRESHOLD_ON, 33))
        assertEquals(CLOCK_TICK, hapticConstant(Haptic.THRESHOLD_OFF, 33))
        assertEquals(GESTURE_THRESHOLD_ACTIVATE, hapticConstant(Haptic.THRESHOLD_ON, 34))
        assertEquals(GESTURE_THRESHOLD_DEACTIVATE, hapticConstant(Haptic.THRESHOLD_OFF, 34))
    }

    @Test
    fun `from API 34 a crossing within 50 ms of the last is a frequent tick`() {
        val ticker = SegmentTicker(sdk = 34)
        assertEquals(SEGMENT_TICK, ticker.onCrossing(1_000))
        assertEquals(SEGMENT_FREQUENT_TICK, ticker.onCrossing(1_030))
        assertEquals(SEGMENT_FREQUENT_TICK, ticker.onCrossing(1_070))
        assertEquals(SEGMENT_TICK, ticker.onCrossing(1_120))
    }

    @Test
    fun `below API 34 ticks are clock ticks at least 50 ms apart`() {
        val ticker = SegmentTicker(sdk = 33)
        assertEquals(CLOCK_TICK, ticker.onCrossing(1_000))
        assertNull(ticker.onCrossing(1_030))
        assertEquals(CLOCK_TICK, ticker.onCrossing(1_050))
        assertNull(ticker.onCrossing(1_090))
        assertEquals(CLOCK_TICK, ticker.onCrossing(1_100))
    }
}
