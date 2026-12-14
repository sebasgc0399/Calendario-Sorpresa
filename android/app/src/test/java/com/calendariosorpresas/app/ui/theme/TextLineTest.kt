package com.calendariosorpresas.app.ui.theme

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Android 14's 130 % font as the emulator drew it in window 2: small sizes
 * grow by 1.3, large ones less, so 24 sp drew 26.4 dp. Compose keeps a line's
 * ratio to its font under it, so a 24 sp line of 15 sp text drew 31.2 dp.
 */
internal class NonLinear130(override val density: Float) : Density {
    override val fontScale = 1.3f

    override fun TextUnit.toDp(): Dp = when (value) {
        15f -> 19.5.dp
        24f -> 26.4.dp
        28f -> 29.6.dp
        else -> (value * fontScale).dp
    }

    override fun Dp.toSp(): TextUnit = (value / fontScale).sp
}

/** A text line's height in px, as Compose lays it out (window 2, X2). */
class TextLineTest {

    @Test
    fun atTheDefaultFontSizeALineIsItsOwnSp() {
        val phone = Density(density = 3.75f, fontScale = 1f)
        assertEquals(90f, phone.textLinePx(AlmanacType.notebookLine), 0f)
    }

    @Test
    fun underTheNonlinearFontScaleALineKeepsItsRatioToTheFont() {
        // The emulator, 2.8125 px per dp: the notebook's text lines were 88 px apart, its 24 sp rules 74.25.
        val emulator = NonLinear130(density = 2.8125f)
        assertEquals(88f, emulator.textLinePx(AlmanacType.notebookLine), 0f)
    }

    @Test
    fun aLineTakesWholePixels() {
        // 24 sp on the emulator at the default size is 67.5 px; its lines were 68 apart.
        val emulator = Density(density = 2.8125f, fontScale = 1f)
        assertEquals(68f, emulator.textLinePx(AlmanacType.notebookLine), 0f)
    }
}
