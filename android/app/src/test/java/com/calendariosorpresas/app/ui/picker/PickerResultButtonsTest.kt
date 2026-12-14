package com.calendariosorpresas.app.ui.picker

import androidx.compose.ui.geometry.Rect
import com.calendariosorpresas.app.ui.destructiveLook
import com.calendariosorpresas.app.ui.secondaryLook
import com.calendariosorpresas.app.ui.theme.Palettes
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The result's buttons per mode and layout (special-day-names S6, answer
 * 105): an anniversary's page in «Tu cuenta» pins «Quitar», «Cambiar nombre»
 * and «Cambiar fecha»; the birthday, in «Tu cuenta» and on the pairing
 * screens P1 and P4, keeps its one bare «Cambiar» where it was.
 */
class PickerResultButtonsTest {

    private val anniversaryHero = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = PickerMode.ANNIVERSARY, layout = ResultLayout.HERO)

    /** [g]'s buttons as they read down the screen, with their labels. */
    private fun topToBottom(g: PickerGeometry): List<String> =
        resultButtons(g.mode, g.layout).sortedBy { g.button(it).top }.map { buttonLabel(it, g.mode) }

    // ── The anniversary's page in «Tu cuenta» (answer 105) ──

    @Test
    fun `an anniversary's pinned block reads «Quitar», «Cambiar nombre», «Cambiar fecha», top to bottom`() {
        assertEquals(listOf("Quitar", "Cambiar nombre", "Cambiar fecha"), topToBottom(anniversaryHero))
    }

    private fun assertRect(expected: Rect, actual: Rect) {
        assertEquals(expected.left, actual.left, 0.001f)
        assertEquals(expected.top, actual.top, 0.001f)
        assertEquals(expected.right, actual.right, 0.001f)
        assertEquals(expected.bottom, actual.bottom, 0.001f)
    }

    @Test
    fun `its buttons are 52 dp tall, full width, 12 dp apart, the block ending the region`() {
        assertEquals(3, resultButtons(PickerMode.ANNIVERSARY, ResultLayout.HERO).size)
        assertRect(Rect(0f, 488.8f, 372f, 540.8f), anniversaryHero.button(ResultButton.QUITAR))
        assertRect(Rect(0f, 552.8f, 372f, 604.8f), anniversaryHero.button(ResultButton.RENAME))
        assertRect(Rect(0f, 616.8f, 372f, 668.8f), anniversaryHero.button(ResultButton.CAMBIAR))
        assertEquals(anniversaryHero.resultHeight, anniversaryHero.button(ResultButton.CAMBIAR).bottom, 0.001f)
        assertEquals(anniversaryHero.pickingHeight, anniversaryHero.resultHeight, 0f)
    }

    @Test
    fun `«Quitar» is the Destructive, «Cambiar nombre» and «Cambiar fecha» the Secondary, on every palette`() {
        Palettes.forEach { palette ->
            val scheme = palette.colorScheme
            assertEquals(palette.id, destructiveLook(scheme, enabled = true), resultButtonLook(scheme, ResultButton.QUITAR))
            assertEquals(palette.id, secondaryLook(scheme, enabled = true), resultButtonLook(scheme, ResultButton.RENAME))
            assertEquals(palette.id, secondaryLook(scheme, enabled = true), resultButtonLook(scheme, ResultButton.CAMBIAR))
        }
    }

    // ── The modes that do not change ──

    @Test
    fun `the birthday keeps its one bare «Cambiar», on P1 and P4 and in «Tu cuenta»`() {
        listOf(ResultLayout.INLINE, ResultLayout.HERO).forEach { layout ->
            assertEquals(listOf(ResultButton.CAMBIAR), resultButtons(PickerMode.BIRTHDAY, layout))
            assertEquals(listOf("Cambiar"), topToBottom(PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = layout)))
        }
        // Where they were: beside P1 and P4's sheet, centred on its height; the hero's block ending the region.
        assertRect(Rect(194f, 35f, 372f, 83f), PickerGeometry(width = PickerSize.DESIGN_WIDTH).button(ResultButton.CAMBIAR))
        assertRect(
            Rect(0f, 488.8f, 372f, 540.8f),
            PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = ResultLayout.HERO).button(ResultButton.CAMBIAR),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a birthday's result has no «Cambiar nombre» to place`() {
        PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = ResultLayout.HERO).button(ResultButton.RENAME)
    }

    @Test
    fun `beside an inline sheet an anniversary keeps «Cambiar» over «Quitar», with no «Cambiar nombre»`() {
        // Only «Tu cuenta»'s hero shows an anniversary; the inline result keeps the pair that fits beside its sheet.
        assertEquals(listOf(ResultButton.CAMBIAR, ResultButton.QUITAR), resultButtons(PickerMode.ANNIVERSARY, ResultLayout.INLINE))
    }
}
