package com.calendariosorpresas.app.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The boards' second button (PlainButton), whose look the picker's result
 * buttons share: the same outline, line and words wherever it is drawn.
 */
class PlainButtonLookTest {

    @Test
    fun `the second button has 6 dp corners, is 48 dp tall and has its words at 15 sp`() {
        assertEquals(RoundedCornerShape(6.dp), PlainButtonLook.shape)
        assertEquals(48.dp, PlainButtonLook.height)
        assertEquals(15.sp, PlainButtonLook.textSize)
    }

    @Test
    fun `its line is 1 dp of the given colour at full strength, for a 3 to 1 edge`() {
        val muted = Color(0xFF6A5B5E)
        assertEquals(BorderStroke(1.dp, muted), plainButtonBorder(muted))
        assertEquals(1f, (plainButtonBorder(muted).brush as SolidColor).value.alpha, 0f)
    }
}
