package com.calendariosorpresas.app.ui.almanac

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionTest {

    @Test
    fun `a wait follows the animator duration scale`() {
        assertEquals(300L, scaledMillis(300, 1f))
        assertEquals(600L, scaledMillis(300, 2f))
        assertEquals(150L, scaledMillis(300, 0.5f))
    }

    @Test
    fun `with animations removed there is no wait`() {
        assertEquals(0L, scaledMillis(420, 0f))
    }
}
