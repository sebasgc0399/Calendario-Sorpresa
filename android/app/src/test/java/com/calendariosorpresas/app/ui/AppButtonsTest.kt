package com.calendariosorpresas.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.calendariosorpresas.app.ui.theme.AppShapes
import com.calendariosorpresas.app.ui.theme.Brand
import com.calendariosorpresas.app.ui.theme.DefaultPalette
import com.calendariosorpresas.app.ui.theme.Paper
import com.calendariosorpresas.app.ui.theme.Palettes
import com.calendariosorpresas.app.ui.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Test

/** The button set's colours and sizes (UX batch F2), as pure values a screen can't drift from. */
class AppButtonsTest {

    private val classic = DefaultPalette.colorScheme

    @Test
    fun `a busy Primary is the primary at 85 percent over the background, 5,48 to 1 on the classic palette`() {
        val busy = primaryLook(classic, PrimaryState.BUSY, pressed = false)
        assertEquals(Brand.copy(alpha = 0.85f).compositeOver(Paper), busy.container)
        assertEquals(1f, busy.container.alpha, 0f)
        assertEquals(Color.White, busy.content)
        // The batch's 5.48 is the blend before rounding; Compose keeps sRGB at 8 bits a channel, which gives 5.51.
        assertEquals(5.48, contrast(busy.content, busy.container), 0.05)
    }

    @Test
    fun `a disabled Primary sits on surfaceVariant with onSurfaceVariant words and no shadow`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            val disabled = primaryLook(scheme, PrimaryState.DISABLED, pressed = false)
            assertEquals(palette.id, scheme.surfaceVariant, disabled.container)
            assertEquals(palette.id, scheme.onSurfaceVariant, disabled.content)
            assertEquals(palette.id, 0.dp, disabled.shadow)
        }
    }

    @Test
    fun `a ready Primary is filled primary with a 4 dp shadow, 1 dp while pressed`() {
        val ready = primaryLook(classic, PrimaryState.READY, pressed = false)
        assertEquals(classic.primary, ready.container)
        assertEquals(classic.onPrimary, ready.content)
        assertEquals(4.dp, ready.shadow)
        assertEquals(1.dp, primaryLook(classic, PrimaryState.READY, pressed = true).shadow)
    }

    @Test
    fun `busy wins over enabled false, and enabled false alone is the disabled look`() {
        assertEquals(PrimaryState.READY, primaryState(enabled = true, busy = false))
        assertEquals(PrimaryState.BUSY, primaryState(enabled = true, busy = true))
        assertEquals(PrimaryState.BUSY, primaryState(enabled = false, busy = true))
        assertEquals(PrimaryState.DISABLED, primaryState(enabled = false, busy = false))
    }

    @Test
    fun `the busy label replaces the words only while busy`() {
        assertEquals("Saliendo…", primaryLabel("Salir", busy = true, busyText = "Saliendo…"))
        assertEquals("Salir", primaryLabel("Salir", busy = false, busyText = "Saliendo…"))
        assertEquals("Guardando…", primaryLabel("Guardando…", busy = true, busyText = null))
    }

    @Test
    fun `a full-width button is at least 52 dp tall`() {
        assertEquals(52.dp, AppButtonSize.Full)
        assertEquals(52.dp, buttonMinHeight(compact = false))
        assertEquals(52.dp, touchMinHeight(compact = false))
    }

    @Test
    fun `a compact button draws 44 dp inside a 48 dp touch target`() {
        assertEquals(44.dp, buttonMinHeight(compact = true))
        assertEquals(48.dp, touchMinHeight(compact = true))
        assertEquals(14.dp, AppButtonSize.SecondaryCompactPadding)
    }

    @Test
    fun `Secondary's line is 1 dp of the outline at full strength, with ink words`() {
        val look = secondaryLook(classic, enabled = true)
        assertEquals(BorderStroke(1.dp, classic.outline), look.line)
        assertEquals(1f, (look.line.brush as SolidColor).value.alpha, 0f)
        assertEquals(classic.onBackground, look.content)
    }

    @Test
    fun `Destructive's line and words are the primary at full strength`() {
        val look = destructiveLook(classic, enabled = true)
        assertEquals(BorderStroke(1.dp, classic.primary), look.line)
        assertEquals(1f, (look.line.brush as SolidColor).value.alpha, 0f)
        assertEquals(classic.primary, look.content)
    }

    @Test
    fun `a disabled outlined button keeps an opaque softer line and muted words`() {
        listOf(secondaryLook(classic, enabled = false), destructiveLook(classic, enabled = false)).forEach { look ->
            assertEquals(BorderStroke(1.dp, classic.outlineVariant), look.line)
            assertEquals(classic.onSurfaceVariant, look.content)
        }
    }

    @Test
    fun `the set's icons are 18 dp and its corners the theme's small shape, 6 dp`() {
        assertEquals(18.dp, AppButtonSize.Icon)
        assertEquals(RoundedCornerShape(6.dp), AppShapes.small)
    }

    @Test
    fun `stacked buttons are 12 dp apart`() {
        assertEquals(12.dp, Spacing.StackedButtons)
    }
}
