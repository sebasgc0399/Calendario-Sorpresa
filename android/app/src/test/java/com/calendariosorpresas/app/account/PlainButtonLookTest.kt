package com.calendariosorpresas.app.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.buttonLine
import com.calendariosorpresas.app.ui.secondaryLook
import com.calendariosorpresas.app.ui.theme.AlmanacTypography
import com.calendariosorpresas.app.ui.theme.AppShapes
import com.calendariosorpresas.app.ui.theme.Palettes
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The boards' second button (PlainButton), now the set's Secondary, and the
 * picker's «Cambiar» and «Quitar», drawn with the same tokens: the same
 * corners, line and words wherever it is drawn (T10, folded into F2).
 */
class PlainButtonLookTest {

    @Test
    fun `the second button keeps 6 dp corners and its words at 15 sp`() {
        assertEquals(RoundedCornerShape(6.dp), AppShapes.small)
        assertEquals(15.sp, AlmanacTypography.labelLarge.fontSize)
    }

    @Test
    fun `a PlainButton still gets every palette's muted line at full strength`() {
        Palettes.forEach { palette ->
            val line = secondaryLook(palette.colorScheme, enabled = true).line
            assertEquals(palette.id, BorderStroke(1.dp, palette.muted), line)
            assertEquals(palette.id, 1f, (line.brush as SolidColor).value.alpha, 0f)
        }
    }

    @Test
    fun `its line is 1 dp of the given colour at full strength, for a 3 to 1 edge`() {
        val muted = Color(0xFF6A5B5E)
        assertEquals(BorderStroke(1.dp, muted), buttonLine(muted))
        assertEquals(1f, (buttonLine(muted).brush as SolidColor).value.alpha, 0f)
    }
}
