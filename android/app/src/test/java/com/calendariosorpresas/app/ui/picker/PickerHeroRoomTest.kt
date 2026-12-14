package com.calendariosorpresas.app.ui.picker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * UX 1.1.0, item a: on «Tu cuenta»'s date pages the hero had a fixed height,
 * so on a phone the action block started under the fold. The hero's region
 * now takes the room the screen gives it under the title: the block ends it,
 * where the thumb is, and the sheet centres between the title and the block.
 */
class PickerHeroRoomTest {

    private fun hero(room: Float?, mode: PickerMode = PickerMode.ANNIVERSARY) =
        PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = mode, layout = ResultLayout.HERO, room = room)

    /** The block's bottom: the lowest of the result's buttons. */
    private fun PickerGeometry.blockBottom(): Float = resultButtons(mode, layout).maxOf { button(it).bottom }

    private fun PickerGeometry.assertCentredBetweenTitleAndBlock() {
        val sheet = result.bounds
        val above = sheet.top + PickerSize.REGION_TOP
        val below = actionsTop - sheet.bottom
        assertEquals(above, below, 0.01f)
        assertEquals(width / 2f, sheet.center.x, 0.01f)
    }

    @Test
    fun `with room for the grid the region is the room, in every view, and the block ends it`() {
        for (mode in PickerMode.entries) {
            val g = hero(room = 520f, mode = mode)
            assertEquals(520f, g.pickingHeight, 0f)
            assertEquals(520f, g.resultHeight, 0f)
            assertEquals(520f, g.blockBottom(), 0.01f)
            // The buttons keep their order, «Cambiar fecha» nearest the thumb.
            assertEquals(ResultButton.CAMBIAR, resultButtons(mode, ResultLayout.HERO).maxBy { g.button(it).bottom })
            assertEquals(PickerSize.HERO_HEIGHT, g.result.bounds.height, 0.01f)
            g.assertCentredBetweenTitleAndBlock()
        }
    }

    @Test
    fun `with less room than the grid the picking views keep the grid's height and the result fits the room`() {
        val g = hero(room = 400f)
        assertEquals(PickerSize.GRID_HEIGHT, g.pickingHeight, 0f)
        assertEquals(400f, g.resultHeight, 0f)
        assertEquals(400f, g.blockBottom(), 0.01f)
        assertEquals(PickerSize.HERO_HEIGHT, g.result.bounds.height, 0.01f)
        assertEquals(80f, g.result.number, 0.01f)
        g.assertCentredBetweenTitleAndBlock()
    }

    @Test
    fun `only when the hero truly does not fit it shrinks, to 0_6 at least, and below that the region outgrows the room`() {
        // 330 dp: the block leaves 150 dp over it, the sheet shrinks to fit between the title and the block.
        val tight = hero(room = 330f)
        val scale = (330f - 180f - PickerSize.REGION_TOP) / PickerSize.HERO_HEIGHT
        assertTrue("scale $scale", scale in 0.6f..1f)
        assertEquals(330f, tight.resultHeight, 0f)
        assertEquals(PickerSize.HERO_HEIGHT * scale, tight.result.bounds.height, 0.01f)
        assertEquals(PickerSize.HERO_WIDTH * scale, tight.result.bounds.width, 0.01f)
        assertEquals(PickerSize.HERO_NUMBER * scale, tight.result.number, 0.01f)
        assertEquals(PickerSize.HERO_RING_HEIGHT * scale, tight.result.ringHeight, 0.01f)
        assertTrue(tight.result.bounds.top >= -0.01f)
        tight.assertCentredBetweenTitleAndBlock()

        // 250 dp: at 0.6 the sheet still does not fit; the region grows past the room and the page scrolls.
        val tiny = hero(room = 250f)
        assertEquals(PickerSize.HERO_HEIGHT * 0.6f, tiny.result.bounds.height, 0.01f)
        assertEquals(0.6f * PickerSize.HERO_HEIGHT + PickerSize.REGION_TOP + 180f, tiny.resultHeight, 0.01f)
        assertEquals(tiny.resultHeight, tiny.blockBottom(), 0.01f)
    }

    @Test
    fun `without a room the hero keeps its old fixed height`() {
        val g = hero(room = null)
        val fixed = PickerSize.GRID_HEIGHT + PickerSize.ACTIONS_GAP + 180f
        assertEquals(fixed, g.pickingHeight, 0.01f)
        assertEquals(fixed, g.resultHeight, 0.01f)
        assertEquals(PickerSize.GRID_HEIGHT + PickerSize.ACTIONS_GAP, g.actionsTop, 0.01f)
    }
}
