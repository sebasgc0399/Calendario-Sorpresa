package com.calendariosorpresas.app.ui.picker

import androidx.compose.ui.unit.sp
import com.calendariosorpresas.app.ui.AppButtonSize
import com.calendariosorpresas.app.ui.destructiveLook
import com.calendariosorpresas.app.ui.secondaryLook
import com.calendariosorpresas.app.ui.theme.AlmanacTypography
import com.calendariosorpresas.app.ui.theme.Palettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The picker's part of the UX audit batch: its days' size with the 20 dp
 * margins (K7), its step caption at a larger font (K8, K11), its result
 * buttons on the button set's tokens (F2), and «Quitar»'s question (K4).
 */
class AuditPairingPickerTest {

    @Test
    fun `with the 20 dp margins a day on a 384 dp phone is 49 dp, the days reaching the page's edges`() {
        val phone = PickerGeometry(width = 384f - 2 * 20f)
        assertEquals(0f, PickerSize.DAYS_X)
        assertEquals(344f / 7f, phone.columnWidth, 0.001f)
        assertTrue(phone.columnWidth >= 49f)
        assertEquals(0f, phone.dayCell(1).left, 0.001f)
        assertEquals(344f, phone.dayCell(7).right, 0.001f)
    }

    // AlmanacTypography, never AppType first: AppType's initializer starts Type.kt's, which reads AppType half-built.
    @Test
    fun `the step caption is the small role, Roboto 13 on 18, no size of its own`() {
        val caption = captionStyle(AlmanacTypography)
        assertEquals(AlmanacTypography.bodySmall, caption)
        assertEquals(13.sp, caption.fontSize)
        assertEquals(18.sp, caption.lineHeight)
    }

    @Test
    fun `the caption's box keeps its 20 dp line, and grows with the text past it so it never reaches the grid`() {
        val line = captionStyle(AlmanacTypography).lineHeight.value
        assertEquals(20f, captionBoxHeight(line * 1f), 0.001f)
        assertEquals(line * 1.3f, captionBoxHeight(line * 1.3f), 0.001f)
        assertTrue(captionBoxHeight(line * 2f) >= line * 2f)
    }

    @Test
    fun `«Cambiar» takes the Secondary's look and «Quitar» the Destructive's, on every palette`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            assertEquals(palette.id, secondaryLook(scheme, enabled = true), resultButtonLook(scheme, ResultButton.CAMBIAR))
            assertEquals(palette.id, destructiveLook(scheme, enabled = true), resultButtonLook(scheme, ResultButton.QUITAR))
        }
    }

    @Test
    fun `on «Tu cuenta»'s hero the full-width «Cambiar» and «Quitar» are the set's 52, drawn whole`() {
        val hero = PickerGeometry(width = 344f, mode = PickerMode.ANNIVERSARY, layout = ResultLayout.HERO)
        assertEquals(AppButtonSize.Full.value, hero.buttonHeight, 0f)
        assertEquals(AppButtonSize.Full.value, hero.buttonFace, 0f)
        assertEquals(AppButtonSize.FullPadding.value, hero.buttonPadding, 0f)
        ResultButton.entries.forEach { assertEquals(52f, hero.button(it).height, 0.001f) }
    }

    @Test
    fun `beside the inline sheet they are the compact Secondary, 44 drawn in a 48 touch box, 14 dp to the words`() {
        val inline = PickerGeometry(width = 344f, mode = PickerMode.ANNIVERSARY)
        assertEquals(AppButtonSize.CompactTouch.value, inline.buttonHeight, 0f)
        assertEquals(AppButtonSize.Compact.value, inline.buttonFace, 0f)
        assertEquals(AppButtonSize.SecondaryCompactPadding.value, inline.buttonPadding, 0f)
        resultButtons(inline.mode, inline.layout).forEach { assertEquals(48f, inline.button(it).height, 0.001f) }
    }

    @Test
    fun `«Quitar»'s leading cross is the set's 18 dp icon, 8 dp before its word`() {
        assertEquals(AppButtonSize.Icon.value, PickerSize.QUITAR_ICON, 0f)
        assertEquals(AppButtonSize.IconGap.value, PickerSize.QUITAR_ICON_GAP, 0f)
    }

    @Test
    fun `«Quitar» asks the screen first, and removes only once the screen goes on`() {
        var removed = 0
        var goOn: (() -> Unit)? = null
        tapQuitar(ask = { remove -> goOn = remove }, remove = { removed++ })
        assertEquals(0, removed)
        checkNotNull(goOn).invoke()
        assertEquals(1, removed)
    }

    @Test
    fun `with no question, «Quitar» removes at once, as before`() {
        var removed = 0
        tapQuitar(ask = null, remove = { removed++ })
        assertEquals(1, removed)
    }
}
