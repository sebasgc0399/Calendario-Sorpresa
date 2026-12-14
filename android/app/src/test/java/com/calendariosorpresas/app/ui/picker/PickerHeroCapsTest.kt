package com.calendariosorpresas.app.ui.picker

import com.calendariosorpresas.app.ui.almanac.PencilAsset
import com.calendariosorpresas.app.ui.almanac.parsePencilShape
import com.calendariosorpresas.app.ui.almanac.todayCircleWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * UX window 2, item 7: on «Tu cuenta»'s birthday and anniversary pages the
 * hand-drawn circle crossed the month's label («JULIO», «NOVIEMBRE»). The
 * circle's top keeps at least 6 dp under the label's baseline; the label
 * moves up, the circle keeps its size.
 */
class PickerHeroCapsTest {

    /**
     * Where the circle's ink starts, as a share of its box's height, read from
     * the asset it is drawn from: each stroke's top less its half width, as
     * the pen stretches the viewBox over the box.
     */
    private val inkTop: Float = run {
        // Unit tests run from the module's directory (android/app).
        val shape = parsePencilShape(File("src/main/assets/pencil/${PencilAsset.TODAY_CIRCLE.file}.txt").readText())
        val top = shape.strokes.minOf { stroke ->
            val core = stroke.main.minOf { it.y } - shape.coreWidth / 2f
            val edges = stroke.graphite.flatten().minOfOrNull { it.y - shape.graphiteWidth / 2f } ?: core
            minOf(core, edges)
        }
        (maxOf(top, shape.clip.top) - shape.viewBox.top) / shape.viewBox.height
    }

    private fun hero(mode: PickerMode, width: Float) = PickerGeometry(width = width, mode = mode, layout = ResultLayout.HERO).result

    @Test
    fun `on the hero the circle's ink starts at least 6 dp under the month's baseline`() {
        for (mode in PickerMode.entries) {
            for (width in listOf(320f, 344f, PickerSize.DESIGN_WIDTH)) {
                val hero = hero(mode, width)
                val baseline = (hero.capsPlace as CapsPlace.Baseline).y
                // The ring in the sheet's own coordinates, where the caps are placed.
                val ink = hero.ring.top - hero.bounds.top + inkTop * hero.ring.height
                assertTrue("$mode at $width dp: ${ink - baseline} dp", ink - baseline >= 6f)
            }
        }
    }

    @Test
    fun `the label moves up, under the band, and the circle keeps its size`() {
        val hero = hero(PickerMode.ANNIVERSARY, PickerSize.DESIGN_WIDTH)
        assertEquals(127f, hero.ring.width, 0.001f)
        assertEquals(108f, hero.ring.height, 0.001f)
        val baseline = (hero.capsPlace as CapsPlace.Baseline).y
        // Above the old line's baseline (31 × 1.38 to its top, about 11 dp more to the baseline)…
        assertTrue("baseline at $baseline dp", baseline < 31f * 1.38f + 11f)
        // …with a whole caps line still under the band.
        assertTrue("baseline at $baseline dp", baseline - hero.caps >= hero.band)
    }

    @Test
    fun `on the pairing screens' inline result too the circle's ink starts at least 6 dp under the month's baseline`() {
        // P1 and P4: the storyboard's caps sat about 0,2 dp over the ink (Video Studio: no decision set that clearance).
        for (mode in PickerMode.entries) {
            val inline = PickerGeometry(width = PickerSize.DESIGN_WIDTH, mode = mode).result
            val baseline = (inline.capsPlace as CapsPlace.Baseline).y
            val ink = inline.ring.top - inline.bounds.top + inkTop * inline.ring.height
            assertTrue("$mode: ${ink - baseline} dp", ink - baseline >= 6f)
            // A whole caps line still under the band, and the circle keeps its size.
            assertTrue("baseline at $baseline dp", baseline - inline.caps >= inline.band)
            assertEquals(78f, inline.ring.height, 0.001f)
        }
    }

    @Test
    fun `a two-digit day widens the result's circle around its number, and the caps stay put (UX 1_1_0, item d)`() {
        // «10» in Alfa Slab is about 1.29 em wide, a single digit about 0.65 em.
        val numeralEm = { day: Int -> if (day >= 10) 1.29f else 0.65f }
        for (layout in ResultLayout.entries) {
            val plain = PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = layout)
            val g = PickerGeometry(width = PickerSize.DESIGN_WIDTH, layout = layout, numeralEm = numeralEm)
            val result = g.result
            val ten = g.resultRing(10)
            assertEquals(todayCircleWidth(1.29f * result.number, result.ringWidth), ten.width, 0.001f)
            assertTrue("$layout: ${ten.width} dp", ten.width > result.ringWidth)
            assertEquals(result.ringHeight, ten.height, 0.001f)
            assertEquals(result.numberCentre.x, ten.center.x, 0.001f)
            assertEquals(result.numberCentre.y, ten.center.y, 0.001f)
            assertTrue("$layout: ${ten.width} dp", ten.width <= result.bounds.width)
            // A single digit keeps the circle's own size, and the caps' place never moves.
            assertEquals(result.ring, g.resultRing(9))
            assertEquals(plain.result.capsPlace, result.capsPlace)
        }
    }
}
